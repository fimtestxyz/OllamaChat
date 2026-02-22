package com.ollamachat.domain.model
data class OllamaModel(val name: String, val size: Long, val digest: String, val modifiedAt: String, val isDownloading: Boolean = false, val downloadProgress: Float = 0f) {
    val sizeFormatted: String get() = when { size >= 1_000_000_000_000L -> "%.1f TB".format(size / 1_000_000_000_000.0); size >= 1_000_000_000L -> "%.1f GB".format(size / 1_000_000_000.0); size >= 1_000_000L -> "%.1f MB".format(size / 1_000_000.0); else -> "$size B" }
    val shortName: String get() = name.substringBefore(":")
}
sealed class ConnectionResult { data class Success(val version: String) : ConnectionResult(); data class Error(val message: String) : ConnectionResult() }
