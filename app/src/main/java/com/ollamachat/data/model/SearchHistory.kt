package com.ollamachat.data.model

import java.util.UUID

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
    val results: List<SearchHistoryResult>,
    val pinned: Boolean = false,
    val id: String = UUID.randomUUID().toString()
)
