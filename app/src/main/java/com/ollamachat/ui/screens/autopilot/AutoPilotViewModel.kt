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
    val error: String? = null,
    val sessions: List<ChatSession> = emptyList(),
    val sessionSearchQuery: String = ""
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

    fun start() {
        val topic = _uiState.value.topic.trim()
        if (topic.isEmpty() || _uiState.value.isRunning) return

        _uiState.value = _uiState.value.copy(
            isRunning = true,
            turns = emptyList(),
            currentStep = 0,
            error = null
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

    fun stop() {
        autopilotJob?.cancel()
        _uiState.value = _uiState.value.copy(isRunning = false)
    }

    private suspend fun runLoop(maxSteps: Int = 12) {
        var step = 0
        var lastAnswer: String? = null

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

            lastAnswer = answer
            step += 1
        }

        _uiState.value = _uiState.value.copy(isRunning = false)
        saveSessionToHistory(_uiState.value.topic)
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

    private fun toChatSession(topic: String): ChatSession? {
        val turns = _uiState.value.turns
        if (turns.isEmpty()) return null

        val messages = buildList {
            add(
                Message(
                    role = MessageRole.SYSTEM,
                    content = "AutoPilot session on topic: \"$topic\".",
                )
            )
            turns.forEach { turn ->
                add(
                    Message(
                        role = MessageRole.USER,
                        content = turn.question
                    )
                )
                add(
                    Message(
                        role = MessageRole.ASSISTANT,
                        content = turn.answer
                    )
                )
            }
        }

        val now = System.currentTimeMillis()
        return ChatSession(
            title = "AutoPilot: $topic",
            modelName = _uiState.value.modelName,
            systemPrompt = "AutoPilot research session.",
            messages = messages,
            createdAt = now,
            updatedAt = now
        )
    }

    private fun saveSessionToHistory(topic: String) {
        val session = toChatSession(topic) ?: return
        viewModelScope.launch {
            chatRepository.saveSession(session)
        }
    }

    fun onSessionSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(sessionSearchQuery = query)
    }
}

