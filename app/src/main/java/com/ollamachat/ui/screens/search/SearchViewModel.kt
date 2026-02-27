package com.ollamachat.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.data.local.PreferencesManager
import com.ollamachat.data.model.HistoryDateFilter
import com.ollamachat.data.model.HistoryDrawerState
import com.ollamachat.data.model.SearchHistoryEntry
import com.ollamachat.data.model.SearchHistoryResult
import com.ollamachat.data.repository.SearchEntry
import com.ollamachat.data.repository.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchResult(
    val url: String,
    val title: String,
    val snippet: String?,
    val markdown: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

data class SearchUiState(
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val resultLimit: Int = 6,           // user-configurable top-N
    val history: List<SearchHistoryEntry> = emptyList(),
    val historyFilterQuery: String = "",
    val historyDateFilter: HistoryDateFilter = HistoryDateFilter.ALL,
    val historyDrawerState: HistoryDrawerState = HistoryDrawerState()
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: SearchRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var latestHistory: List<SearchHistoryEntry> = emptyList()

    init {
        viewModelScope.launch {
            preferencesManager.searchHistory.collect { history ->
                latestHistory = history
                refreshHistoryList()
            }
        }

        viewModelScope.launch {
            preferencesManager.historyDrawerState.collect { drawerState ->
                _state.update { it.copy(historyDrawerState = drawerState) }
            }
        }
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun onResultLimitChange(limit: Int) {
        _state.update { it.copy(resultLimit = limit) }
    }

    fun resetSearch() {
        _state.update { it.copy(query = "", results = emptyList(), hasSearched = false) }
    }

    fun search(keyword: String = _state.value.query) {
        if (keyword.isBlank()) return
        val limit = _state.value.resultLimit
        viewModelScope.launch {
            _state.update { it.copy(isSearching = true, results = emptyList(), hasSearched = false) }
            try {
                val entries = repository.searchGoogle(keyword, limit = limit)
                val initial = entries.map { entry ->
                    SearchResult(url = entry.url, title = entry.title, snippet = entry.snippet)
                }
                _state.update { it.copy(results = initial, hasSearched = true) }

                entries.forEachIndexed { index, entry ->
                    try {
                        val markdown = repository.convertUrlToMarkdown(entry.url)
                        _state.update { state ->
                            val next = state.results.toMutableList()
                            if (index < next.size) {
                                next[index] = next[index].copy(markdown = markdown, isLoading = false)
                            }
                            state.copy(results = next)
                        }
                    } catch (e: Exception) {
                        _state.update { state ->
                            val next = state.results.toMutableList()
                            if (index < next.size) {
                                next[index] = next[index].copy(error = e.message, isLoading = false)
                            }
                            state.copy(results = next)
                        }
                    }
                }

                try {
                    val finalResults = _state.value.results
                    val historyEntry = SearchHistoryEntry(
                        query = keyword,
                        resultLimit = limit,
                        timestamp = System.currentTimeMillis(),
                        results = finalResults.map { result ->
                            SearchHistoryResult(
                                title = result.title,
                                url = result.url,
                                snippet = result.snippet,
                                markdown = result.markdown,
                                error = result.error
                            )
                        }
                    )
                    preferencesManager.appendSearchHistory(historyEntry)
                } catch (_: Exception) {
                    // ignore history persistence failures
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        hasSearched = true,
                        results = listOf(
                            SearchResult(
                                url = "",
                                title = "Search Error",
                                snippet = null,
                                isLoading = false,
                                error = e.message ?: "Unknown error"
                            )
                        )
                    )
                }
            } finally {
                _state.update { it.copy(isSearching = false) }
            }
        }
    }

    fun restoreHistory(entry: SearchHistoryEntry) {
        val restored = entry.results.map { result ->
            SearchResult(
                url = result.url,
                title = result.title,
                snippet = result.snippet,
                markdown = result.markdown,
                isLoading = false,
                error = result.error
            )
        }
        _state.update {
            it.copy(
                query = entry.query,
                resultLimit = entry.resultLimit,
                results = restored,
                hasSearched = true
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            preferencesManager.clearSearchHistory()
        }
    }

    fun toggleHistoryPin(entryId: String) {
        viewModelScope.launch {
            preferencesManager.toggleSearchHistoryPin(entryId)
        }
    }

    fun updateHistoryFilter(query: String, dateFilter: HistoryDateFilter) {
        refreshHistoryList(query, dateFilter)
    }

    fun onHistoryScroll(index: Int) {
        persistDrawerState(_state.value.historyDrawerState.copy(scrollIndex = index))
    }

    fun onHistoryEntryExpand(entryId: String?) {
        persistDrawerState(_state.value.historyDrawerState.copy(expandedEntryId = entryId))
    }

    fun getAggregatedMarkdown(): String {
        val sb = StringBuilder()
        sb.append("# Search Results for: ${_state.value.query}\n\n")
        _state.value.results.forEachIndexed { index, result ->
            sb.append("## ${index + 1}. ${result.title}\n")
            sb.append("- **URL:** ${result.url}\n")
            result.snippet?.let { sb.append("- **Snippet:** $it\n") }
            sb.append("\n")
            result.markdown?.let {
                sb.append("### Content\n")
                sb.append(it)
                sb.append("\n\n")
            }
            result.error?.let {
                sb.append("> **Error:** $it\n\n")
            }
            sb.append("---\n\n")
        }
        return sb.toString()
    }

    private fun refreshHistoryList(
        query: String = _state.value.historyFilterQuery,
        dateFilter: HistoryDateFilter = _state.value.historyDateFilter
    ) {
        val filtered = applyHistoryFilters(latestHistory, query, dateFilter)
        _state.update {
            it.copy(
                history = filtered,
                historyFilterQuery = query,
                historyDateFilter = dateFilter
            )
        }
    }

    private fun applyHistoryFilters(
        history: List<SearchHistoryEntry>,
        query: String,
        dateFilter: HistoryDateFilter
    ): List<SearchHistoryEntry> {
        val trimmed = query.trim()
        return history
            .filter { entry ->
                val matchesQuery = trimmed.isEmpty() || entry.query.contains(trimmed, ignoreCase = true)
                val matchesDate = dateFilter.matches(entry.timestamp)
                matchesQuery && matchesDate
            }
            .sortedWith(compareByDescending<SearchHistoryEntry> { it.pinned }.thenByDescending { it.timestamp })
    }

    private fun persistDrawerState(state: HistoryDrawerState) {
        _state.update { it.copy(historyDrawerState = state) }
        viewModelScope.launch {
            preferencesManager.saveHistoryDrawerState(state)
        }
    }
}
