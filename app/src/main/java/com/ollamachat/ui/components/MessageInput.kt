package com.ollamachat.ui.components
import androidx.compose.foundation.layout.*; import androidx.compose.foundation.shape.RoundedCornerShape; import androidx.compose.foundation.text.KeyboardActions; import androidx.compose.foundation.text.KeyboardOptions; import androidx.compose.material.icons.Icons; import androidx.compose.material.icons.automirrored.filled.Send; import androidx.compose.material.icons.filled.Clear; import androidx.compose.material.icons.filled.AttachFile; import androidx.compose.material3.*; import androidx.compose.runtime.Composable; import androidx.compose.ui.Alignment; import androidx.compose.ui.Modifier; import androidx.compose.ui.platform.LocalFocusManager; import androidx.compose.ui.text.input.ImeAction; import androidx.compose.ui.unit.dp
@Composable fun MessageInput(value: String, onValueChange: (String)->Unit, onSend: ()->Unit, onAttachClick: () -> Unit, isLoading: Boolean, modifier: Modifier=Modifier, placeholder: String="Type your message...", attachedHint: String? = null) {
    val focusManager = LocalFocusManager.current
    Row(modifier=modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=8.dp), verticalAlignment=Alignment.CenterVertically) {
        // Attach button (images/files)
        IconButton(onClick = onAttachClick, enabled = !isLoading) {
            Icon(imageVector = Icons.Filled.AttachFile, contentDescription = "Attach file")
        }
        val effectivePlaceholder = attachedHint ?: placeholder
        OutlinedTextField(value, onValueChange, Modifier.weight(1f).heightIn(min=48.dp), placeholder={Text(effectivePlaceholder, style=MaterialTheme.typography.bodyMedium)}, shape=RoundedCornerShape(24.dp), colors=OutlinedTextFieldDefaults.colors(focusedContainerColor=MaterialTheme.colorScheme.surface, unfocusedContainerColor=MaterialTheme.colorScheme.surfaceVariant, focusedBorderColor=MaterialTheme.colorScheme.primary), singleLine=false, maxLines=4, enabled=!isLoading, keyboardOptions=KeyboardOptions(imeAction=ImeAction.Send), keyboardActions=KeyboardActions(onSend={ if(value.isNotBlank()){ onSend(); focusManager.clearFocus() } }), trailingIcon={ if(value.isNotEmpty()){ IconButton(onClick={onValueChange("")}){ Icon(Icons.Default.Clear, "Clear", tint=MaterialTheme.colorScheme.onSurfaceVariant) } } })
        IconButton(onClick=onSend, enabled=value.isNotBlank() && !isLoading) { Icon(Icons.AutoMirrored.Filled.Send, "Send", tint=if(value.isNotBlank() && !isLoading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) }
    }
}
