package com.ollamachat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.ollamachat.autopilot.AutoPilotPromptTemplates
import com.ollamachat.data.model.SearchHistoryEntry
import com.google.gson.reflect.TypeToken
import com.ollamachat.data.model.HistoryDrawerState
import com.ollamachat.ui.theme.AppTheme
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import java.util.UUID


private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ollamachat")

/**
 * Manager for app preferences using DataStore
 */
@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson
) {
    companion object {
        private val KEY_SERVER_URL = stringPreferencesKey("server_url")
        private val KEY_DEFAULT_MODEL = stringPreferencesKey("default_model")
        private val KEY_SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        private val KEY_TEMPERATURE = floatPreferencesKey("temperature")
        private val KEY_THEME = stringPreferencesKey("theme")
        private val KEY_SELECTED_PROFILE_ID = stringPreferencesKey("selected_profile_id")
        private val KEY_SYSTEM_PROMPTS_YAML = stringPreferencesKey("system_prompts_yaml")
        private val KEY_AUTOPILOT_INITIAL_PROMPT = stringPreferencesKey("autopilot_initial_prompt")
        private val KEY_AUTOPILOT_NEXT_PROMPT = stringPreferencesKey("autopilot_next_prompt")
        private val KEY_AUTOPILOT_TIMEOUT_SECONDS = intPreferencesKey("autopilot_timeout_seconds")
        private val KEY_SEARCH_HISTORY = stringPreferencesKey("search_history")
        private val KEY_HISTORY_DRAWER_STATE = stringPreferencesKey("history_drawer_state")

        private const val DEFAULT_SERVER_URL = "http://localhost:11434"
        private const val DEFAULT_MODEL_VALUE = "llama3.2:latest"
        private const val DEFAULT_TEMPERATURE = 0.7f
        private const val DEFAULT_THEME = "LIGHT"
        private const val DEFAULT_PROFILE_ID = "tech_lead"
        private const val MAX_SEARCH_HISTORY_ENTRIES = 30
    }

    private val _themeFlow = MutableStateFlow(AppTheme.LIGHT)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val searchHistoryType = object : TypeToken<List<SearchHistoryEntry>>() {}.type
    private val historyDrawerStateType = object : TypeToken<HistoryDrawerState>() {}.type

    init {
        scope.launch {
            theme.collect { theme ->
                _themeFlow.value = theme
            }
        }
    }

    val serverUrl: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_SERVER_URL] ?: DEFAULT_SERVER_URL
    }

    val defaultModel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_DEFAULT_MODEL] ?: DEFAULT_MODEL_VALUE
    }

    val systemPrompt: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_SYSTEM_PROMPT] ?: "You are a helpful AI assistant."
    }

    val selectedProfileId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_SELECTED_PROFILE_ID] ?: DEFAULT_PROFILE_ID
    }

    val systemPromptsYaml: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_SYSTEM_PROMPTS_YAML]
    }

    val temperature: Flow<Float> = context.dataStore.data.map { prefs ->
        prefs[KEY_TEMPERATURE] ?: DEFAULT_TEMPERATURE
    }

    val autopilotInitialPrompt: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTOPILOT_INITIAL_PROMPT] ?: AutoPilotPromptTemplates.DEFAULT.initialPrompt
    }

    val autopilotNextPrompt: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTOPILOT_NEXT_PROMPT] ?: AutoPilotPromptTemplates.DEFAULT.nextPrompt
    }

    val autopilotTimeoutSeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_AUTOPILOT_TIMEOUT_SECONDS] ?: 90
    }

    val searchHistory: Flow<List<SearchHistoryEntry>> = context.dataStore.data.map { prefs ->
        val json = prefs[KEY_SEARCH_HISTORY]
        if (json.isNullOrBlank()) emptyList() else gson.fromJson(json, searchHistoryType)
    }

    val historyDrawerState: Flow<HistoryDrawerState> = context.dataStore.data.map { prefs ->
        val json = prefs[KEY_HISTORY_DRAWER_STATE]
        if (json.isNullOrBlank()) HistoryDrawerState() else gson.fromJson(json, historyDrawerStateType)
    }

    val theme: Flow<AppTheme> = context.dataStore.data.map { prefs ->
        val themeString = prefs[KEY_THEME] ?: DEFAULT_THEME
        when (themeString) {
            "LIGHT" -> AppTheme.LIGHT
            "DARK" -> AppTheme.DARK
            "TOKYO_NIGHT" -> AppTheme.TOKYO_NIGHT
            else -> AppTheme.LIGHT
        }
    }

    // Expose theme as StateFlow for real-time updates
    val themeStateFlow: Flow<AppTheme>
        get() = _themeFlow

    suspend fun saveServerUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SERVER_URL] = url
        }
    }

    suspend fun saveDefaultModel(model: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_DEFAULT_MODEL] = model
        }
    }

    suspend fun saveSystemPrompt(prompt: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SYSTEM_PROMPT] = prompt
        }
    }

    suspend fun saveTemperature(temp: Float) {
        context.dataStore.edit { prefs ->
            prefs[KEY_TEMPERATURE] = temp
        }
    }

    suspend fun saveTheme(theme: AppTheme) {
        context.dataStore.edit { prefs ->
            prefs[KEY_THEME] = theme.name
        }
    }

    suspend fun saveSelectedProfileId(id: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SELECTED_PROFILE_ID] = id
        }
    }

    suspend fun saveSystemPromptsYaml(yaml: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SYSTEM_PROMPTS_YAML] = yaml
        }
    }

    suspend fun saveAutopilotInitialPrompt(prompt: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AUTOPILOT_INITIAL_PROMPT] = prompt
        }
    }

    suspend fun saveAutopilotNextPrompt(prompt: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AUTOPILOT_NEXT_PROMPT] = prompt
        }
    }

    suspend fun saveAutopilotTimeout(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AUTOPILOT_TIMEOUT_SECONDS] = seconds
        }
    }

    suspend fun resetAutopilotPrompts() {
        context.dataStore.edit { prefs ->
            prefs[KEY_AUTOPILOT_INITIAL_PROMPT] = AutoPilotPromptTemplates.DEFAULT.initialPrompt
            prefs[KEY_AUTOPILOT_NEXT_PROMPT] = AutoPilotPromptTemplates.DEFAULT.nextPrompt
        }
    }

    private suspend fun updateHistoryEntries(transform: (List<SearchHistoryEntry>) -> List<SearchHistoryEntry>) {
        context.dataStore.edit { prefs ->
            val existing = prefs[KEY_SEARCH_HISTORY]?.let { gson.fromJson<List<SearchHistoryEntry>>(it, searchHistoryType) } ?: emptyList()
            val next = transform(existing)
            prefs[KEY_SEARCH_HISTORY] = gson.toJson(next)
        }
    }

    suspend fun appendSearchHistory(entry: SearchHistoryEntry) {
        updateHistoryEntries { existing ->
            val normalized = entry.copy(id = entry.id.ifBlank { java.util.UUID.randomUUID().toString() })
            val deduped = existing.filterNot { it.query.equals(entry.query, ignoreCase = true) && !it.pinned }
            val combined = listOf(normalized) + deduped
            val pinned = combined.filter { it.pinned }
            val unpinned = combined.filter { !it.pinned }
            (pinned + unpinned).take(MAX_SEARCH_HISTORY_ENTRIES)
        }
    }

    suspend fun toggleSearchHistoryPin(entryId: String) {
        updateHistoryEntries { entries ->
            entries.map { entry ->
                if (entry.id == entryId) entry.copy(pinned = !entry.pinned) else entry
            }
        }
    }

    suspend fun clearSearchHistory(keepPinned: Boolean = true) {
        updateHistoryEntries { entries ->
            if (keepPinned) entries.filter { it.pinned } else emptyList()
        }
    }

    suspend fun saveHistoryDrawerState(state: HistoryDrawerState) {
        context.dataStore.edit { prefs ->
            prefs[KEY_HISTORY_DRAWER_STATE] = gson.toJson(state)
        }
    }

    suspend fun getServerUrl(): String {
        return serverUrl.first()
    }

    suspend fun getDefaultModel(): String {
        return defaultModel.first()
    }

    suspend fun getTheme(): AppTheme {
        return theme.first()
    }
}
