package com.ollamachat.ui.screens.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.domain.model.OllamaModel
import com.ollamachat.domain.usecase.DeleteModelUseCase
import com.ollamachat.domain.usecase.GetInstalledModelsUseCase
import com.ollamachat.domain.usecase.PullModelUseCase
import com.ollamachat.domain.usecase.TestConnectionUseCase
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
    val error: String? = null
)

@HiltViewModel
class ModelsViewModel @Inject constructor(
    private val getInstalledModelsUseCase: GetInstalledModelsUseCase,
    private val pullModelUseCase: PullModelUseCase,
    private val deleteModelUseCase: DeleteModelUseCase,
    private val testConnectionUseCase: TestConnectionUseCase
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
            _uiState.value = _uiState.value.copy(connectionStatus = result)
        }
    }

    fun pullModel(modelName: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isPulling = modelName)

            val result = pullModelUseCase(modelName) { progress ->
                // Update progress in UI
                _uiState.value = _uiState.value.copy(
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
                    _uiState.value = _uiState.value.copy(isPulling = null)
                    loadModels() // Refresh list
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isPulling = null,
                        error = error.message
                    )
                }
            )
        }
    }

    fun deleteModel(modelName: String) {
        viewModelScope.launch {
            val result = deleteModelUseCase(modelName)
            result.fold(
                onSuccess = {
                    loadModels()
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(error = error.message)
                }
            )
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
