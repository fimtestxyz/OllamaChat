package com.ollamachat.ui.screens.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import com.ollamachat.domain.repository.ChatRepository
import com.ollamachat.domain.usecase.GetAvailableModelsUseCase
import com.ollamachat.domain.usecase.GetChatSessionUseCase
import com.ollamachat.domain.usecase.SendMessageUseCase
import com.ollamachat.ui.screens.settings.PreloadedSystemProfiles
import com.ollamachat.ui.screens.settings.SystemPromptProfile
import com.ollamachat.util.YamlUtils
import com.ollamachat.data.local.PreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatUiState(
    val isLoading: Boolean = true,
    val session: ChatSession? = null,
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val isSending: Boolean = false,
    val attachedImageLabel: String? = null,
    val attachedImageUri: String? = null,
    val attachedImageBase64: String? = null,
    val error: String? = null,
    val currentSystemPrompt: String = "",
    val selectedProfile: SystemPromptProfile? = null,
    val availableProfiles: List<SystemPromptProfile> = emptyList(),
    val showProfileSelector: Boolean = false,
    val availableModels: List<String> = emptyList()
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getChatSessionUseCase: GetChatSessionUseCase,
    private val getAvailableModelsUseCase: GetAvailableModelsUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val chatRepository: ChatRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val sessionId: String = savedStateHandle["sessionId"] ?: ""

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var streamingJob: Job? = null

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            try {
                val availableModels = getAvailableModelsUseCase()

                // First, load system settings (profiles)
                val selectedProfileId = preferencesManager.selectedProfileId.first()
                val customYaml = preferencesManager.systemPromptsYaml.first()

                val profiles = if (customYaml != null) {
                    YamlUtils.fromYaml(customYaml)
                } else {
                    PreloadedSystemProfiles
                }

                // Then, load the session
                val session = getChatSessionUseCase(sessionId)
                if (session != null) {
                    val profile = profiles.find { it.instruction == session.systemPrompt } ?:
                                  profiles.find { it.id == selectedProfileId }

                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        session = session,
                        messages = session.messages,
                        availableProfiles = profiles,
                        selectedProfile = profile,
                        currentSystemPrompt = session.systemPrompt,
                        availableModels = availableModels
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        availableProfiles = profiles,
                        availableModels = availableModels
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message
                )
            }
        }
    }

    fun onInputChange(text: String) {
        _uiState.value = _uiState.value.copy(inputText = text)
    }

    fun sendMessage() {
        val currentState = _uiState.value
        val rawText = currentState.inputText.trim()

        if (rawText.isEmpty() || currentState.isSending) return

        val session = currentState.session ?: return

        // Build message with optional image
        val images = currentState.attachedImageBase64?.let { listOf(it) } ?: emptyList()
        val messageText = rawText

        // Add user message to UI history (including local URI for thumbnail)
        val userMessage = Message(
            role = MessageRole.USER,
            content = messageText,
            images = images,
            imageUris = currentState.attachedImageUri?.let { listOf(it) } ?: emptyList()
        )

        _uiState.value = currentState.copy(
            inputText = "",
            isSending = true,
            attachedImageLabel = null,
            attachedImageUri = null,
            attachedImageBase64 = null,
            messages = currentState.messages + userMessage
        )

        streamingJob = viewModelScope.launch {
            val responseStartTime = System.currentTimeMillis()
            try {
                // Send message and collect streaming response
                sendMessageUseCase(session, messageText, images).collect { result ->
                    result.fold(
                        onSuccess = { response ->
                            val latency = System.currentTimeMillis() - responseStartTime
                            // Add assistant message
                            val assistantMessage = Message(
                                role = MessageRole.ASSISTANT,
                                content = response,
                                responseLatencyMs = latency
                            )

                            val updatedMessages = _uiState.value.messages + assistantMessage

                            _uiState.value = _uiState.value.copy(
                                isSending = false,
                                messages = updatedMessages
                            )

                            // Save session
                            val updatedSession = session.copy(
                                messages = updatedMessages,
                                updatedAt = System.currentTimeMillis()
                            )
                            chatRepository.saveSession(updatedSession)
                            _uiState.value = _uiState.value.copy(session = updatedSession)
                        },
                        onFailure = { error ->
                            _uiState.value = _uiState.value.copy(
                                isSending = false,
                                error = error.message
                            )
                        }
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSending = false,
                    error = e.message
                )
            }
        }
    }

    fun retry() {
        _uiState.value = _uiState.value.copy(error = null)
        sendMessage()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun toggleProfileSelector() {
        _uiState.value = _uiState.value.copy(showProfileSelector = !_uiState.value.showProfileSelector)
    }

    fun changeModel(modelName: String) {
        val currentState = _uiState.value
        val session = currentState.session ?: return
        if (session.modelName == modelName) return

        viewModelScope.launch {
            val updatedSession = session.copy(modelName = modelName)
            chatRepository.saveSession(updatedSession)
            _uiState.value = _uiState.value.copy(session = updatedSession)
        }
    }

    fun selectProfile(profile: SystemPromptProfile) {
        viewModelScope.launch {
            preferencesManager.saveSelectedProfileId(profile.id)
            preferencesManager.saveSystemPrompt(profile.instruction)

            val currentSession = _uiState.value.session
            val updatedSession = currentSession?.copy(systemPrompt = profile.instruction)

            if (updatedSession != null) {
                chatRepository.saveSession(updatedSession)
            }

            _uiState.value = _uiState.value.copy(
                selectedProfile = profile,
                currentSystemPrompt = profile.instruction,
                showProfileSelector = false,
                session = updatedSession
            )
        }
    }

    fun attachImage(uri: String, label: String, base64: String) {
        val current = _uiState.value
        _uiState.value = current.copy(
            attachedImageLabel = label,
            attachedImageUri = uri,
            attachedImageBase64 = base64
        )
    }

    override fun onCleared() {
        super.onCleared()
        streamingJob?.cancel()
    }
}
