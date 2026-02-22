package com.ollamachat.ui.screens.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * Helper composable that wires the system image picker to the ChatViewModel.
 * Only used when the current model has vision capabilities.
 */
@Composable
fun rememberImagePicker(onImagePicked: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri: Uri? ->
            if (uri != null) {
                onImagePicked(uri)
            }
        }
    )
    // Return a lambda the UI can call to open the picker
    return {
        launcher.launch("image/*")
    }
}
