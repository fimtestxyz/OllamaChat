package com.ollamachat.ui.screens.advancedsearch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.domain.repository.ModelRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdvancedSearchUiState(
    val serverUrl: String = "http://10.0.2.2:11434",
    val availableModels: List<String> = emptyList(),
    val selectedModel: String = "llama3",
    val isLoading: Boolean = false,
    val showModelDropdown: Boolean = false
)

@HiltViewModel
class AdvancedSearchViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val modelRepository: ModelRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdvancedSearchUiState())
    val uiState: StateFlow<AdvancedSearchUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val serverUrl = preferencesManager.getServerUrl()
            val models = modelRepository.getAvailableModels()
            
            _uiState.value = _uiState.value.copy(
                serverUrl = serverUrl,
                availableModels = models,
                selectedModel = models.firstOrNull() ?: "llama3",
                isLoading = false
            )
        }
    }

    fun onModelChange(model: String) {
        _uiState.value = _uiState.value.copy(selectedModel = model, showModelDropdown = false)
    }

    fun toggleModelDropdown() {
        _uiState.value = _uiState.value.copy(showModelDropdown = !_uiState.value.showModelDropdown)
    }

    fun dismissModelDropdown() {
        _uiState.value = _uiState.value.copy(showModelDropdown = false)
    }

    fun refreshModels() {
        loadSettings()
    }
}
