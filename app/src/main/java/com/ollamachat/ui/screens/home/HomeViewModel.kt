package com.ollamachat.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.domain.model.ChatSession
import com.ollamachat.domain.usecase.CreateChatSessionUseCase
import com.ollamachat.domain.usecase.DeleteChatSessionUseCase
import com.ollamachat.domain.usecase.GetChatSessionsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val sessions: List<ChatSession> = emptyList(),
    val error: String? = null,
    val newSessionCreated: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getChatSessionsUseCase: GetChatSessionsUseCase,
    private val createChatSessionUseCase: CreateChatSessionUseCase,
    private val deleteChatSessionUseCase: DeleteChatSessionUseCase,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val sessions: StateFlow<List<ChatSession>> = getChatSessionsUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun createNewSession() {
        viewModelScope.launch {
            try {
                // Get default model from settings
                val defaultModel = preferencesManager.getDefaultModel()
                val systemPrompt = preferencesManager.systemPrompt.first()

                val session = createChatSessionUseCase(
                    title = "New Chat",
                    modelName = defaultModel,
                    systemPrompt = systemPrompt
                )
                _uiState.value = _uiState.value.copy(newSessionCreated = session.id)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            try {
                deleteChatSessionUseCase(sessionId)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    fun clearNewSession() {
        _uiState.value = _uiState.value.copy(newSessionCreated = null)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
