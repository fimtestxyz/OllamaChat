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
    val isSearching: Boolean = false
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

    fun search(keyword: String = _state.value.query) {
        if (keyword.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(isSearching = true, results = emptyList()) }
            try {
                val entries = repository.searchGoogle(keyword, limit = 5)
                val initial = entries.map { entry ->
                    SearchResult(url = entry.url, title = entry.title, snippet = entry.snippet)
                }
                _state.update { it.copy(results = initial) }
                entries.forEachIndexed { index, entry ->
                    try {
                        val markdown = repository.convertUrlToMarkdown(entry.url)
                        _state.update { state ->
                            val next = state.results.toMutableList()
                            next[index] = next[index].copy(markdown = markdown, isLoading = false)
                            state.copy(results = next)
                        }
                    } catch (e: Exception) {
                        _state.update { state ->
                            val next = state.results.toMutableList()
                            next[index] = next[index].copy(error = e.message, isLoading = false)
                            state.copy(results = next)
                        }
                    }
                }
            } catch (e: Exception) {
                _state.update { it.copy(results = listOf(SearchResult(url = "", title = "Search Error", snippet = null, markdown = null, isLoading = false, error = e.message ?: "Unknown error"))) }
            } finally {
                _state.update { it.copy(isSearching = false) }
            }
        }
    }
}
