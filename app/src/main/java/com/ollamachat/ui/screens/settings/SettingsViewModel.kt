package com.ollamachat.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.domain.repository.ModelRepository
import com.ollamachat.service.ConnectionStatusTracker
import com.ollamachat.domain.usecase.GetInstalledModelsUseCase
import com.ollamachat.domain.usecase.TestConnectionUseCase
import com.ollamachat.ui.theme.AppTheme
import com.ollamachat.util.YamlUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val serverUrl: String = "",
    val defaultModel: String = "llama3.2:latest",
    val systemPrompt: String = "You are a helpful AI assistant.",
    val temperature: Float = 0.7f,
    val connectionStatus: ConnectionResult? = null,
    val isTesting: Boolean = false,
    val isSaving: Boolean = false,
    val availableModels: List<String> = emptyList(),
    val isLoadingModels: Boolean = false,
    val showModelDropdown: Boolean = false,
    val selectedTheme: AppTheme = AppTheme.LIGHT,
    val showThemeDropdown: Boolean = false,
    val transientError: String? = null,
    val showSettingsSaved: Boolean = false,
    val autoSetDefaultModelFromTest: Boolean = false,
    val systemProfiles: List<SystemPromptProfile> = emptyList(),
    val selectedProfileId: String? = null,
    val showProfileDropdown: Boolean = false,
    val systemPromptsYaml: String = ""
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val testConnectionUseCase: TestConnectionUseCase,
    private val getInstalledModelsUseCase: GetInstalledModelsUseCase,
    private val modelRepository: ModelRepository,
    private val connectionStatusTracker: ConnectionStatusTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
    }

    private fun loadSettings() {
        viewModelScope.launch {
            val serverUrl = preferencesManager.getServerUrl()
            val defaultModel = preferencesManager.getDefaultModel()
            val systemPrompt = preferencesManager.systemPrompt.first()
            val temperature = preferencesManager.temperature.first()
            val availableModels = modelRepository.getAvailableModels()
            val theme = preferencesManager.getTheme()
            val selectedProfileId = preferencesManager.selectedProfileId.first()
            val customYaml = preferencesManager.systemPromptsYaml.first()

            val profiles = if (customYaml != null) {
                YamlUtils.fromYaml(customYaml)
            } else {
                PreloadedSystemProfiles
            }

            val yamlToDisplay = customYaml ?: YamlUtils.toYaml(PreloadedSystemProfiles)

            _uiState.value = _uiState.value.copy(
                serverUrl = serverUrl,
                defaultModel = defaultModel,
                systemPrompt = systemPrompt,
                temperature = temperature,
                availableModels = availableModels,
                selectedTheme = theme,
                systemProfiles = profiles,
                selectedProfileId = selectedProfileId,
                systemPromptsYaml = yamlToDisplay
            )
        }
    }

    fun onServerUrlChange(url: String) {
        _uiState.value = _uiState.value.copy(serverUrl = url)
    }

    fun onDefaultModelChange(model: String) {
        _uiState.value = _uiState.value.copy(defaultModel = model, showModelDropdown = false)
    }

    fun onSystemPromptChange(prompt: String) {
        _uiState.value = _uiState.value.copy(systemPrompt = prompt)
    }

    fun onSystemPromptsYamlChange(yaml: String) {
        _uiState.value = _uiState.value.copy(systemPromptsYaml = yaml)
    }

    fun onTemperatureChange(temp: Float) {
        _uiState.value = _uiState.value.copy(temperature = temp)
    }

    fun onThemeChange(theme: AppTheme) {
        _uiState.value = _uiState.value.copy(selectedTheme = theme, showThemeDropdown = false)
    }

    fun toggleModelDropdown() {
        _uiState.value = _uiState.value.copy(showModelDropdown = !_uiState.value.showModelDropdown)
    }

    fun dismissModelDropdown() {
        _uiState.value = _uiState.value.copy(showModelDropdown = false)
    }

    fun toggleThemeDropdown() {
        _uiState.value = _uiState.value.copy(showThemeDropdown = !_uiState.value.showThemeDropdown)
    }

    fun dismissThemeDropdown() {
        _uiState.value = _uiState.value.copy(showThemeDropdown = false)
    }

    fun testConnection() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isTesting = true)

            val result = testConnectionUseCase()
            connectionStatusTracker.updateStatus(result)

            _uiState.value = _uiState.value.copy(
                isTesting = false,
                connectionStatus = result
            )
        }
    }

    fun testConnectionAndLoadModels() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isTesting = true, isLoadingModels = true)

            val result = testConnectionUseCase()
            connectionStatusTracker.updateStatus(result)

            _uiState.value = _uiState.value.copy(
                isTesting = false,
                connectionStatus = result,
                isLoadingModels = false,
                transientError = (result as? ConnectionResult.Error)?.message
            )

            if (result is ConnectionResult.Success) {
                loadModels()
            }
        }
    }

    fun dismissTransientError() {
        _uiState.value = _uiState.value.copy(transientError = null)
    }

    private suspend fun loadModels() {
        try {
            _uiState.value = _uiState.value.copy(isLoadingModels = true)
            val models = getInstalledModelsUseCase()
            val modelNames = models.map { it.name }

            var newDefault = _uiState.value.defaultModel
            if (_uiState.value.autoSetDefaultModelFromTest && modelNames.isNotEmpty()) {
                newDefault = modelNames.first()
                saveDefaultModelOnly(newDefault)
            }

            _uiState.value = _uiState.value.copy(
                availableModels = modelNames,
                defaultModel = newDefault,
                isLoadingModels = false,
                autoSetDefaultModelFromTest = false,
                showSettingsSaved = true
            )
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(isLoadingModels = false)
        }
    }

    fun refreshModels() {
        viewModelScope.launch {
            loadModels()
        }
    }

    private suspend fun saveSettingsInternal() {
        preferencesManager.saveServerUrl(_uiState.value.serverUrl)
        preferencesManager.saveDefaultModel(_uiState.value.defaultModel)
        preferencesManager.saveSystemPrompt(_uiState.value.systemPrompt)
        preferencesManager.saveTemperature(_uiState.value.temperature)
        preferencesManager.saveTheme(_uiState.value.selectedTheme)
        preferencesManager.saveSelectedProfileId(_uiState.value.selectedProfileId ?: "")
        preferencesManager.saveSystemPromptsYaml(_uiState.value.systemPromptsYaml)
    }

    private suspend fun saveDefaultModelOnly(model: String) {
        preferencesManager.saveDefaultModel(model)
    }

    fun saveSettings() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            try {
                // Before saving, parse YAML to ensure it's valid and update system profiles
                val profiles = YamlUtils.fromYaml(_uiState.value.systemPromptsYaml)
                if (profiles.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(systemProfiles = profiles)
                }

                saveSettingsInternal()
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    showSettingsSaved = true
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isSaving = false)
            }
        }
    }

    fun dismissSettingsSaved() {
        _uiState.value = _uiState.value.copy(showSettingsSaved = false)
    }

    /**
     * Save settings, then test connection and load models.
     * Used when the user taps "Test & Load Models".
     */
    fun saveAndTestConnectionAndLoadModels() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            try {
                // Also update system profiles from YAML here
                val profiles = YamlUtils.fromYaml(_uiState.value.systemPromptsYaml)
                if (profiles.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(systemProfiles = profiles)
                }
                saveSettingsInternal()
            } catch (_: Exception) {
                // ignore here; testConnection will show failure if needed
            } finally {
                _uiState.value = _uiState.value.copy(isSaving = false)
            }

            _uiState.value = _uiState.value.copy(autoSetDefaultModelFromTest = true)
            testConnectionAndLoadModels()
        }
    }

    // Profile dropdown handlers (UI not yet wired)
    fun toggleProfileDropdown() {
        _uiState.value = _uiState.value.copy(
            showProfileDropdown = !_uiState.value.showProfileDropdown
        )
    }

    fun dismissProfileDropdown() {
        _uiState.value = _uiState.value.copy(showProfileDropdown = false)
    }

    fun selectSystemProfile(id: String) {
        val profile = _uiState.value.systemProfiles.find { it.id == id } ?: return
        _uiState.value = _uiState.value.copy(
            selectedProfileId = id,
            showProfileDropdown = false,
            systemPrompt = profile.instruction
        )
    }
}
