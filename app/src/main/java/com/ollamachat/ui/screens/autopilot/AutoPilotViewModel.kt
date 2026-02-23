package com.ollamachat.ui.screens.autopilot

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
    val maxSteps: Int = 10,
    val error: String? = null,
    val sessions: List<ChatSession> = emptyList(),
    val sessionSearchQuery: String = "",
    val currentSessionId: String? = null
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

    fun onMaxStepsChange(steps: Int) {
        _uiState.value = _uiState.value.copy(maxSteps = steps.coerceIn(1, 50))
    }

    fun reset() {
        autopilotJob?.cancel()
        _uiState.value = _uiState.value.copy(
            topic = "",
            isRunning = false,
            turns = emptyList(),
            currentStep = 0,
            error = null,
            currentSessionId = null
        )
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

    fun stop() {
        autopilotJob?.cancel()
        _uiState.value = _uiState.value.copy(isRunning = false)
    }

    fun start(existingSession: ChatSession? = null) {
        val topic = _uiState.value.topic.trim()
        if (topic.isEmpty() || _uiState.value.isRunning) return

        viewModelScope.launch {
            val existingSessionId = existingSession?.id ?: _uiState.value.currentSessionId
            val isContinuing = existingSessionId != null

            val sessionId = if (isContinuing) {
                existingSessionId!!
            } else {
                // create a new session in the DB
                val newSession = chatRepository.createSession(
                    title = "AutoPilot: $topic",
                    modelName = _uiState.value.modelName,
                    systemPrompt = "AutoPilot research session."
                )
                newSession.id
            }

            _uiState.value = _uiState.value.copy(
                isRunning = true,
                turns = if (isContinuing) _uiState.value.turns else emptyList(),
                currentStep = if (isContinuing) _uiState.value.turns.size else 0,
                error = null,
                currentSessionId = sessionId
            )

            autopilotJob = viewModelScope.launch {
                try {
                    runLoop(sessionId, _uiState.value.maxSteps)
                } catch (e: Exception) {
                    _uiState.value = _uiState.value.copy(
                        isRunning = false,
                        error = e.message
                    )
                }
            }
        }
    }

    private suspend fun runLoop(sessionId: String, maxSteps: Int) {
        var step = _uiState.value.currentStep
        var lastAnswer: String? = _uiState.value.turns.lastOrNull()?.answer

        while (_uiState.value.isRunning && step < maxSteps) {
            val nextQuestion = if (step == 0) {
                buildInitialQuestion(_uiState.value.topic)
            } else {
                buildNextQuestion(topic = _uiState.value.topic, lastAnswer = lastAnswer!!)
            }

            val startedAt = System.currentTimeMillis()
            val answer = askModel(nextQuestion)
            val finishedAt = System.currentTimeMillis()

            val currentTurns = _uiState.value.turns + AutoPilotTurn(
                question = nextQuestion,
                answer = answer,
                startedAtMs = startedAt,
                finishedAtMs = finishedAt
            )

            _uiState.value = _uiState.value.copy(
                turns = currentTurns,
                currentStep = step + 1
            )

            // Persist into ChatSession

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

    fun onSessionSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(sessionSearchQuery = query)
    }

    fun selectSession(session: ChatSession) {
        val topic = session.title.removePrefix("AutoPilot: ").trim()
        val turns = mutableListOf<AutoPilotTurn>()

        // Reconstruct turns from messages
        // Messages are SYSTEM, then pairs of USER (question) and ASSISTANT (answer)
        val messages = session.messages.filter { it.role != MessageRole.SYSTEM }
        for (i in 0 until messages.size - 1 step 2) {
            val userMsg = messages[i]
            val assistantMsg = messages[i + 1]
            if (userMsg.role == MessageRole.USER && assistantMsg.role == MessageRole.ASSISTANT) {
                turns.add(
                    AutoPilotTurn(
                        question = userMsg.content,
                        answer = assistantMsg.content,
                        startedAtMs = 0,
                        finishedAtMs = 0
                    )
                )
            }
        }

        _uiState.value = _uiState.value.copy(
            topic = topic,
            modelName = session.modelName,
            turns = turns,
            currentStep = turns.size,
            currentSessionId = session.id
        )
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
    
}

