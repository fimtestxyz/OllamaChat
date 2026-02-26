package com.ollamachat.ui.screens.autopilot

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.autopilot.AutoPilotPromptTemplates
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import com.ollamachat.domain.repository.ChatRepository
import com.ollamachat.domain.usecase.GetInstalledModelsUseCase
import com.ollamachat.domain.usecase.SendMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AutoPilotTurn(
    val question: String,
    val answer: String,
    val followUpQuestion: String,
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
    val isTopicLocked: Boolean = false,

    // Settings
    val initialPromptTemplate: String = AutoPilotPromptTemplates.DEFAULT.initialPrompt,
    val nextPromptTemplate: String = AutoPilotPromptTemplates.DEFAULT.nextPrompt,
    val autopilotTimeoutSeconds: Int = 90,
    val isPromptEditorExpanded: Boolean = false,
    val maxSteps: Int = 12
)

@HiltViewModel
class AutoPilotViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val preferencesManager: PreferencesManager,
    private val getInstalledModelsUseCase: GetInstalledModelsUseCase,
    private val sendMessageUseCase: SendMessageUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AutoPilotUiState())
    val uiState: StateFlow<AutoPilotUiState> = _uiState.asStateFlow()

    private var installedModelNames: List<String> = emptyList()

    private var autopilotJob: Job? = null

    init {
        // Initialize model from Settings default + load available models
        viewModelScope.launch {
            try {
                val installed = getInstalledModelsUseCase().map { it.name }
                installedModelNames = installed
                _uiState.update { state ->
                    state.copy(
                        availableModels = mergeAvailableModels(state.modelName, installedModelNames)
                    )
                }
            } catch (_: Exception) {
                // keep the default list
            }
        }

        viewModelScope.launch {
            preferencesManager.defaultModel.collect { defaultModel ->
                _uiState.update { state ->
                    state.copy(
                        modelName = defaultModel,
                        availableModels = mergeAvailableModels(defaultModel, installedModelNames)
                    )
                }
            }
        }

        // Collect all sessions and filter AutoPilot ones
        viewModelScope.launch {
            chatRepository.getAllSessions().collect { allSessions ->
                val autoSessions = allSessions.filter { it.title.startsWith("AutoPilot:") }
                _uiState.value = _uiState.value.copy(sessions = autoSessions)
            }
        }

        viewModelScope.launch {
            preferencesManager.autopilotInitialPrompt.collect { prompt ->
                _uiState.value = _uiState.value.copy(initialPromptTemplate = prompt)
            }
        }

        viewModelScope.launch {
            preferencesManager.autopilotNextPrompt.collect { prompt ->
                _uiState.value = _uiState.value.copy(nextPromptTemplate = prompt)
            }
        }

        viewModelScope.launch {
            preferencesManager.autopilotTimeoutSeconds.collect { timeout ->
                _uiState.value = _uiState.value.copy(autopilotTimeoutSeconds = timeout)
            }
        }
    }

    fun onTopicChange(topic: String) {
        if (_uiState.value.isTopicLocked) return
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

    fun togglePromptEditor() {
        _uiState.value = _uiState.value.copy(
            isPromptEditorExpanded = !_uiState.value.isPromptEditorExpanded
        )
    }

    fun onInitialPromptTemplateChange(text: String) {
        _uiState.value = _uiState.value.copy(initialPromptTemplate = text)
        viewModelScope.launch {
            preferencesManager.saveAutopilotInitialPrompt(text)
        }
    }

    fun onNextPromptTemplateChange(text: String) {
        _uiState.value = _uiState.value.copy(nextPromptTemplate = text)
        viewModelScope.launch {
            preferencesManager.saveAutopilotNextPrompt(text)
        }
    }

    fun onAutopilotTimeoutChange(seconds: Int) {
        _uiState.value = _uiState.value.copy(autopilotTimeoutSeconds = seconds)
        viewModelScope.launch {
            preferencesManager.saveAutopilotTimeout(seconds)
        }
    }

    fun restorePromptTemplates() {
        _uiState.value = _uiState.value.copy(
            initialPromptTemplate = AutoPilotPromptTemplates.DEFAULT.initialPrompt,
            nextPromptTemplate = AutoPilotPromptTemplates.DEFAULT.nextPrompt
        )
        viewModelScope.launch {
            preferencesManager.resetAutopilotPrompts()
        }
    }

    fun start() {
        startFromSession(null)
    }

    fun prepareNewSession() {
        autopilotJob?.cancel()
        _uiState.value = _uiState.value.copy(
            topic = _uiState.value.topic,
            isRunning = false,
            turns = emptyList(),
            currentStep = 0,
            error = null,
            currentSessionId = null,
            isTopicLocked = false
        )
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
                currentSessionId = sessionId,
                isTopicLocked = session != null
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
        _uiState.value = _uiState.value.copy(
            isRunning = false,
            isTopicLocked = _uiState.value.currentSessionId != null
        )
    }

    private suspend fun runLoop() {
        var step = _uiState.value.currentStep
        var lastAnswer: String? = _uiState.value.turns.lastOrNull()?.answer
        val maxSteps = _uiState.value.maxSteps
        val initialTopic = _uiState.value.topic

        var nextQuestion = if (step == 0) {
            buildInitialQuestion(initialTopic, _uiState.value.initialPromptTemplate)
        } else {
            val lastTurn = _uiState.value.turns.last()
            lastTurn.followUpQuestion.ifBlank {
                buildNextQuestion(
                    topic = initialTopic,
                    lastAnswer = lastAnswer ?: "",
                    template = _uiState.value.nextPromptTemplate
                )
            }
        }

        while (_uiState.value.isRunning && step < maxSteps) {
            val state = _uiState.value
            val sessionId = state.currentSessionId ?: break

            val startedAt = System.currentTimeMillis()
            val placeholderTurn = AutoPilotTurn(
                question = nextQuestion,
                answer = "",
                followUpQuestion = "",
                startedAtMs = startedAt,
                finishedAtMs = startedAt
            )

            _uiState.value = state.copy(
                turns = state.turns + placeholderTurn
            )
            val stateWithPlaceholder = _uiState.value

            val modelResponse = askModel(nextQuestion, stateWithPlaceholder.autopilotTimeoutSeconds)
            val finishedAt = System.currentTimeMillis()

            val parsed = parseModelResponse(modelResponse)
            val followUpQuestion = parsed.followUpQuestion.ifBlank {
                buildNextQuestion(
                    topic = state.topic,
                    lastAnswer = parsed.answer,
                    template = state.nextPromptTemplate
                )
            }

            val updatedTurn = placeholderTurn.copy(
                answer = parsed.answer,
                followUpQuestion = followUpQuestion,
                finishedAtMs = finishedAt
            )

            val updatedTurns = stateWithPlaceholder.turns.dropLast(1) + updatedTurn

            _uiState.value = stateWithPlaceholder.copy(
                turns = updatedTurns,
                currentStep = step + 1
            )

            appendTurnToSession(
                sessionId = sessionId,
                question = nextQuestion,
                answer = modelResponse
            )

            nextQuestion = followUpQuestion
            lastAnswer = parsed.answer
            step += 1
        }

        _uiState.value = _uiState.value.copy(isRunning = false)
    }

    private fun buildInitialQuestion(topic: String, template: String): String {
        val prompt = template.ifBlank { AutoPilotPromptTemplates.DEFAULT.initialPrompt }
        return prompt.replace("{topic}", topic)
    }

    private fun buildNextQuestion(topic: String, lastAnswer: String, template: String): String {
        val prompt = template.ifBlank { AutoPilotPromptTemplates.DEFAULT.nextPrompt }
        return prompt
            .replace("{topic}", topic)
            .replace("{lastAnswer}", lastAnswer)
    }

    private data class ParsedModelResponse(
        val answer: String,
        val followUpQuestion: String
    )

    private fun parseModelResponse(raw: String): ParsedModelResponse {
        val answerLabel = "Answer:"
        val followUpLabel = "Follow-up question:"
        val answerStart = raw.indexOf(answerLabel)
        val followUpStart = raw.indexOf(followUpLabel)
        val answer = when {
            answerStart >= 0 -> {
                val start = answerStart + answerLabel.length
                val end = if (followUpStart >= 0) followUpStart else raw.length
                raw.substring(start, end).trim()
            }
            followUpStart >= 0 -> raw.substring(0, followUpStart).trim()
            else -> raw.trim()
        }
        val followUp = if (followUpStart >= 0) {
            raw.substring(followUpStart + followUpLabel.length).trim()
        } else ""
        return ParsedModelResponse(answer, followUp)
    }

    private suspend fun askModel(prompt: String, timeoutSeconds: Int): String {
        val state = _uiState.value
        val sessionId = state.currentSessionId ?: throw IllegalStateException("No session")
        val session = chatRepository.getSession(sessionId) ?: throw IllegalStateException("Session not found")
        val model = state.modelName.ifBlank { "llama3.2:latest" }
        
        Log.d("AutoPilot", "Asking model: $model, prompt length: ${prompt.length}")

        val flow = sendMessageUseCase(session, prompt)
        var resultText = ""
        var error: Throwable? = null

        val collected = withTimeoutOrNull(timeoutSeconds * 1000L) {
            flow.collect { result ->
                result.fold(
                    onSuccess = { text -> 
                        Log.d("AutoPilot", "Got response, length: ${text.length}")
                        resultText = text 
                    },
                    onFailure = { e -> 
                        Log.e("AutoPilot", "Error in flow", e)
                        error = e 
                    }
                )
            }
        }

        if (collected == null) {
            Log.e("AutoPilot", "Ollama request timed out")
            throw CancellationException("Ollama request timed out after ${timeoutSeconds}s")
        }

        if (error != null) {
            throw error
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
                val parsed = parseModelResponse(a)
                turns.add(
                    AutoPilotTurn(
                        question = q,
                        answer = parsed.answer,
                        followUpQuestion = parsed.followUpQuestion,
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

    private fun mergeAvailableModels(selectedModel: String, models: List<String>): List<String> {
        val base = if (models.isEmpty()) listOf(selectedModel) else models
        return if (base.contains(selectedModel)) base else base + selectedModel
    }

}
