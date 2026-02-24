package com.ollamachat.logging

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

// Captures HTTP exchanges between the app and Ollama
object ApiLogger {
    private val _logs = MutableStateFlow<List<ApiLogEntry>>(emptyList())
    val logs: StateFlow<List<ApiLogEntry>> = _logs

    fun log(entry: ApiLogEntry) {
        _logs.update { current ->
            (listOf(entry) + current).take(MAX_ENTRIES)
        }
    }

    fun remove(entryId: String) {
        _logs.update { current -> current.filterNot { it.id == entryId } }
    }

    fun clear() {
        _logs.value = emptyList()
    }

    private const val MAX_ENTRIES = 200
}

data class ApiLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val method: String,
    val url: String,
    val requestPayload: String,
    val responsePayload: String,
    val statusCode: Int,
    val durationMs: Long
)
