package com.ollamachat.data.model

data class SearchHistoryResult(
    val title: String,
    val url: String,
    val snippet: String?,
    val markdown: String?,
    val error: String?
)

data class SearchHistoryEntry(
    val query: String,
    val resultLimit: Int,
    val timestamp: Long,
    val results: List<SearchHistoryResult>
)
