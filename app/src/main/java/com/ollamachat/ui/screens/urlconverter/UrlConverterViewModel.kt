package com.ollamachat.ui.screens.urlconverter

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@HiltViewModel
class UrlConverterViewModel @Inject constructor() : ViewModel() {
    val pendingShareUrl = MutableStateFlow<String?>(null)
    
    // In-memory history for now
    val history = mutableStateListOf<UrlFetchRecord>()
    
    // Batch queue
    val batchQueue = mutableStateListOf<BatchItem>()
    
    // Settings (could be backed by PreferencesManager later)
    val cleanContent = MutableStateFlow(true)
    val removeImages = MutableStateFlow(false)
    val removeLinks = MutableStateFlow(false)
    val waitSeconds = MutableStateFlow(2f)
    val viewport = MutableStateFlow("Mobile")
    val includeTags = MutableStateFlow("article,main,section")
    val excludeTags = MutableStateFlow("nav,footer,aside")
}

data class BatchItem(
    val id: String,
    val url: String,
    var status: BatchStatus = BatchStatus.PENDING,
    var result: String? = null,
    var error: String? = null,
    var wordCount: Int = 0
)

enum class BatchStatus {
    PENDING, RUNNING, SUCCESS, FAILED
}
