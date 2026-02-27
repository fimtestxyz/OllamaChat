package com.ollamachat.data.model

import java.util.concurrent.TimeUnit

data class HistoryDrawerState(
    val scrollIndex: Int = 0,
    val expandedEntryId: String? = null
)

enum class HistoryDateFilter(val label: String, private val durationMs: Long?) {
    ALL("All", null),
    LAST_24H("24h", TimeUnit.HOURS.toMillis(24)),
    LAST_7D("7 days", TimeUnit.DAYS.toMillis(7)),
    LAST_30D("30 days", TimeUnit.DAYS.toMillis(30));

    fun matches(entryTimestamp: Long): Boolean {
        val cutoff = durationMs?.let { System.currentTimeMillis() - it }
        return cutoff == null || entryTimestamp >= cutoff
    }
}
