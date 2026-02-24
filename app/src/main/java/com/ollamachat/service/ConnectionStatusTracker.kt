package com.ollamachat.service

import com.ollamachat.domain.model.ConnectionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConnectionStatusTracker @Inject constructor() {
    private val _status = MutableStateFlow<ConnectionResult?>(null)
    val status: StateFlow<ConnectionResult?> = _status.asStateFlow()

    fun updateStatus(status: ConnectionResult?) {
        _status.value = status
    }
}
