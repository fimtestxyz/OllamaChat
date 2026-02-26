package com.ollamachat.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ollamachat.data.repository.SearchEntry
import com.ollamachat.data.repository.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    val resultLimit: Int = 6            // user-configurable top-N
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: SearchRepository
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun onResultLimitChange(limit: Int) {
        _state.update { it.copy(resultLimit = limit) }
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
    }
    