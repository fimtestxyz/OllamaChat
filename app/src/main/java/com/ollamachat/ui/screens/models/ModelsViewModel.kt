package com.ollamachat.ui.screens.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.domain.model.OllamaModel
import com.ollamachat.domain.usecase.DeleteModelUseCase
import com.ollamachat.domain.usecase.GetInstalledModelsUseCase
import com.ollamachat.domain.usecase.PullModelUseCase
import com.ollamachat.domain.usecase.TestConnectionUseCase
import com.ollamachat.service.ConnectionStatusTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ModelsUiState(
    val isLoading: Boolean = true,
    val installedModels: List<OllamaModel> = emptyList(),
    val availableModels: List<String> = emptyList(),
    val connectionStatus: ConnectionResult? = null,
    val isPulling: String? = null,
    val pullProgress: Float = 0f,
    val customModelName: String = "",
    val deletingModelName: String? = null,
    val error: String? = null
)

@HiltViewModel
class ModelsViewModel @Inject constructor(
    private val getInstalledModelsUseCase: GetInstalledModelsUseCase,
    private val pullModelUseCase: PullModelUseCase,
    private val deleteModelUseCase: DeleteModelUseCase,
    private val testConnectionUseCase: TestConnectionUseCase,
    private val connectionStatusTracker: ConnectionStatusTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModelsUiState())
    val uiState: StateFlow<ModelsUiState> = _uiState.asStateFlow()

    init {
        loadModels()
        testConnection()
    }

    fun loadModels() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            try {
                val installedModels = getInstalledModelsUseCase()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    installedModels = installedModels
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message
                )
            }
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            val result = testConnectionUseCase()
            connectionStatusTracker.updateStatus(result)
            _uiState.value = _uiState.value.copy(connectionStatus = result)
        }
    }

    fun pullModel(modelName: String) {
        viewModelScope.launch {
            // mark which model is being pulled
            _uiState.value = _uiState.value.copy(isPulling = modelName, pullProgress = 0f)

            val result = pullModelUseCase(modelName) { progress ->
                // Update progress in UI (both global and for any installed entry)
                _uiState.value = _uiState.value.copy(
                    pullProgress = progress,
                    installedModels = _uiState.value.installedModels.map { model ->
                        if (model.name == modelName) {
                            model.copy(isDownloading = true, downloadProgress = progress)
                        } else {
                            model
                        }
                    }
                )
            }

            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(isPulling = null, pullProgress = 0f)
                    loadModels() // Refresh list
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isPulling = null,
                        pullProgress = 0f,
                        error = error.message
                    )
                }
            )
        }
    }

    fun onCustomModelNameChange(name: String) {
        _uiState.value = _uiState.value.copy(customModelName = name)
    }

    fun pullCustomModel() {
        val name = _uiState.value.customModelName.trim()
        if (name.isEmpty()) return
        pullModel(name)
    }

    fun deleteModel(modelName: String) {
        viewModelScope.launch {
            // mark as deleting for immediate UI feedback
            _uiState.value = _uiState.value.copy(deletingModelName = modelName)

            val result = deleteModelUseCase(modelName)
            result.fold(
                onSuccess = {
                    // clear deleting flag and refresh list
                    _uiState.value = _uiState.value.copy(deletingModelName = null)
                    loadModels()
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        deletingModelName = null,
                        error = error.message
                    )
                }
            )
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
