package com.ollamachat.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.ui.status.ConnectionStatusViewModel

@Composable
fun ConnectionStatusIndicator(modifier: Modifier = Modifier) {
    val viewModel: ConnectionStatusViewModel = hiltViewModel()
    val status by viewModel.status.collectAsState()
    val (icon, tint, desc) = when (status) {
        is ConnectionResult.Success -> Triple(Icons.Default.CheckCircle, MaterialTheme.colorScheme.tertiary, "Connected")
        is ConnectionResult.Error -> Triple(Icons.Default.Warning, MaterialTheme.colorScheme.error, "Disconnected")
        else -> Triple(Icons.Default.Help, MaterialTheme.colorScheme.onSurfaceVariant, "Unknown")
    }

    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = modifier
            .size(24.dp)
    )
}
