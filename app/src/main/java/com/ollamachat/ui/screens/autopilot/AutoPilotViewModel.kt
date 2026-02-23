package com.ollamachat.ui.screens.autopilot

import androidx.compose.animation.core.copy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import com.ollamachat.domain.repository.ChatRepository
import com.ollamachat.domain.usecase.GetInstalledModelsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AutoPilotTurn(
    val question: String,
    val answer: String,
    val startedAtMs: Long,
    val finishedAtMs: Long
) {
    val durationMs: Long get() = finishedAtMs - startedAtMs
}

data class AutoPilotUiState(
    val topic: String = "",
    val modelName: String = "llama3.2:latest",
    val availableModels: List<String> = emptyList(),
    val showModelDropdown: Boolean = false,
    val isRunning: Boolean = false,
    val turns: List<AutoPilotTurn> = emptyList(),
    val currentStep: Int = 0,
    val error: String? = null,

    // AutoPilot sessions
    val sessions: List<ChatSession> = emptyList(),
    val sessionSearchQuery: String = "",
    val currentSessionId: String? = null,

    // Settings
    val maxSteps: Int = 12
)

@HiltViewModel
class AutoPilotViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val preferencesManager: PreferencesManager,
    private val getInstalledModelsUseCase: GetInstalledModelsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AutoPilotUiState())
    val uiState: StateFlow<AutoPilotUiState> = _uiState.asStateFlow()

    private var autopilotJob: Job? = null

    init {
        // Initialize model from Settings default + load available models
        viewModelScope.launch {
            val defaultModel = preferencesManager.getDefaultModel()
            val installed = getInstalledModelsUseCase().map { it.name }
            _uiState.value = _uiState.value.copy(
                modelName = defaultModel,
                availableModels = installed.ifEmpty { listOf(defaultModel) }
            )
        }

        // Collect all sessions and filter AutoPilot ones
        viewModelScope.launch {
            chatRepository.getAllSessions().collect { allSessions ->
                val autoSessions = allSessions.filter { it.title.startsWith("AutoPilot:") }
                _uiState.value = _uiState.value.copy(sessions = autoSessions)
            }
        }
    }

    fun onTopicChange(topic: String) {
        _uiState.value = _uiState.value.copy(topic = topic)
    }

    fun onModelChange(model: String) {
        _uiState.value = _uiState.value.copy(modelName = model)
    }

    fun toggleModelDropdown() {
        _uiState.value = _uiState.value.copy(
            showModelDropdown = !_uiState.value.showModelDropdown
        )
    }

    fun dismissModelDropdown() {
        _uiState.value = _uiState.value.copy(showModelDropdown = false)
    }

    fun onMaxStepsChange(text: String) {
        val cleaned = text.filter { it.isDigit() }
        val value = cleaned.toIntOrNull() ?: _uiState.value.maxSteps
        _uiState.value = _uiState.value.copy(maxSteps = value.coerceIn(1, 100))
    }

    fun onSessionSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(sessionSearchQuery = query)
    }

    fun start() {
        startFromSession(null)
    }

    fun startFromSession(session: ChatSession?) {
        val topic = if (session != null) {
            session.title.removePrefix("AutoPilot:").trim().ifEmpty { _uiState.value.topic.trim() }
        } else {
            _uiState.value.topic.trim()
        }

        if (topic.isEmpty() || _uiState.value.isRunning) return

        viewModelScope.launch {
            val sessionId = if (session != null) {
                session.id
            } else {
                val newSession = chatRepository.createSession(
                    title = "AutoPilot: $topic",
                    modelName = _uiState.value.modelName,
                    systemPrompt = "AutoPilot research session."
                )
                newSession.id
            }

            val initialTurns = if (session != null) {
                reconstructTurnsFromSession(session)
            } else emptyList()

            _uiState.value = _uiState.value.copy(
                topic = topic,
                isRunning = true,
                turns = initialTurns,
                currentStep = initialTurns.size,
                error = null,
                currentSessionId = sessionId
            )

            autopilotJob = viewModelScope.launch {
                try {
                    runLoop()
                } catch (e: Exception) {
                    _uiState.value = _uiState.value.copy(
                        isRunning = false,
                        error = e.message
                    )
                }
            }
        }
    }

    fun stop() {
        autopilotJob?.cancel()
        _uiState.value = _uiState.value.copy(isRunning = false)
    }

    private suspend fun runLoop() {
        var step = _uiState.value.currentStep
        var lastAnswer: String? = _uiState.value.turns.lastOrNull()?.answer
        val maxSteps = _uiState.value.maxSteps

        while (_uiState.value.isRunning && step < maxSteps) {
            val state = _uiState.value
            val sessionId = state.currentSessionId ?: break

            val nextQuestion = if (step == 0) {
                buildInitialQuestion(state.topic)
            } else {
                buildNextQuestion(topic = state.topic, lastAnswer = lastAnswer!!)
            }

            val startedAt = System.currentTimeMillis()
            val answer = askModel(nextQuestion)
            val finishedAt = System.currentTimeMillis()

            val currentTurns = state.turns + AutoPilotTurn(
                question = nextQuestion,
                answer = answer,
                startedAtMs = startedAt,
                finishedAtMs = finishedAt
            )

            _uiState.value = state.copy(
                turns = currentTurns,
                currentStep = step + 1
            )

            appendTurnToSession(
                sessionId = sessionId,
                question = nextQuestion,
                answer = answer
            )

            lastAnswer = answer
            step += 1
        }

        _uiState.value = _uiState.value.copy(isRunning = false)
    }

    private fun buildInitialQuestion(topic: String): String {
        return """
            You are an expert research assistant.
            The user topic is: "$topic".

            Start by asking the single most useful clarifying question or proposing a
            high-level plan of attack in 1–2 paragraphs.
            Keep it focused and concrete.
        """.trimIndent()
    }

    private fun buildNextQuestion(topic: String, lastAnswer: String): String {
        return """
            You are an expert research assistant in an AUTO-PILOT loop.

            Topic: "$topic"

            Previous answer from the model:
            ---
            $lastAnswer
            ---

            Step into a meta role: reflect on the previous answer and determine
            the single most high-leverage next question to ask, to push the thinking
            forward intelligently.

            Return ONLY that question, nothing else.
        """.trimIndent()
    }

    private suspend fun askModel(prompt: String): String {
        val model = _uiState.value.modelName

        val messages = listOf(
            Message(
                role = MessageRole.USER,
                content = prompt
            )
        )

        val flow = chatRepository.sendMessage(model, messages, null)
        var resultText = ""

        flow.collect { result ->
            result.fold(
                onSuccess = { text -> resultText = text },
                onFailure = { e -> throw e }
            )
        }

        return resultText
    }

    private suspend fun appendTurnToSession(
        sessionId: String,
        question: String,
        answer: String
    ) {
        val session = chatRepository.getSession(sessionId) ?: return
        val updatedMessages = session.messages + listOf(
            Message(role = MessageRole.USER, content = question),
            Message(role = MessageRole.ASSISTANT, content = answer)
        )
        chatRepository.saveSession(
            session.copy(
                messages = updatedMessages,
                updatedAt = System.currentTimeMillis()
            )
        )
    }


    fun deleteSession(session: ChatSession) {
        viewModelScope.launch {        // 1. Delete the session from your persistent storage (database/repository)
            chatRepository.deleteSession(session.id)

            // 2. Update the UI state to immediately reflect the change.
            //    Using .value is the most direct way to update the state.
            _uiState.value = _uiState.value.copy(
                sessions = _uiState.value.sessions.filterNot { it.id == session.id }
            )
        }
    }

    private fun reconstructTurnsFromSession(session: ChatSession): List<AutoPilotTurn> {
        val turns = mutableListOf<AutoPilotTurn>()
        val msgs = session.messages
        var i = 0
        while (i < msgs.size) {
            if (msgs[i].role == MessageRole.USER && i + 1 < msgs.size && msgs[i + 1].role == MessageRole.ASSISTANT) {
                val q = msgs[i].content
                val a = msgs[i + 1].content
                val tsStart = msgs[i].timestamp
                val tsEnd = msgs[i + 1].timestamp
                turns.add(
                    AutoPilotTurn(
                        question = q,
                        answer = a,
                        startedAtMs = tsStart,
                        finishedAtMs = tsEnd
                    )
                )
                i += 2
            } else {
                i++
            }
        }
        return turns
    }

}






