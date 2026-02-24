package com.ollamachat.ui.status

import androidx.lifecycle.ViewModel
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.service.ConnectionStatusTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class ConnectionStatusViewModel @Inject constructor(
    tracker: ConnectionStatusTracker
) : ViewModel() {
    val status: StateFlow<ConnectionResult?> = tracker.status
}
