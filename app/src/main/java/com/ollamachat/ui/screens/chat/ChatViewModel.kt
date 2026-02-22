package com.ollamachat.ui.screens.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.model.Message
import com.ollamachat.domain.model.MessageRole
import com.ollamachat.domain.repository.ChatRepository
import com.ollamachat.domain.usecase.GetChatSessionUseCase
import com.ollamachat.domain.usecase.SendMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatUiState(
    val isLoading: Boolean = true,
    val session: ChatSession? = null,
    val messages: List<Message> = emptyList(),
    val inputText: String = "",
    val isSending: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getChatSessionUseCase: GetChatSessionUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val chatRepository: ChatRepository
) : ViewModel() {

    private val sessionId: String = savedStateHandle["sessionId"] ?: ""

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var streamingJob: Job? = null

    init {
        loadSession()
    }

    private fun loadSession() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            try {
                val session = getChatSessionUseCase(sessionId)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    session = session,
                    messages = session?.messages ?: emptyList()
                )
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
        val messageText = currentState.inputText.trim()

        if (messageText.isEmpty() || currentState.isSending) return

        val session = currentState.session ?: return

        // Add user message
        val userMessage = Message(
            role = MessageRole.USER,
            content = messageText
        )

        _uiState.value = currentState.copy(
            inputText = "",
            isSending = true,
            messages = currentState.messages + userMessage
        )

        streamingJob = viewModelScope.launch {
            try {
                // Send message and collect streaming response
                sendMessageUseCase(session, messageText).collect { result ->
                    result.fold(
                        onSuccess = { response ->
                            // Add assistant message
                            val assistantMessage = Message(
                                role = MessageRole.ASSISTANT,
                                content = response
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

    override fun onCleared() {
        super.onCleared()
        streamingJob?.cancel()
    }
}
