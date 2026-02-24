package com.ollamachat.ui.screens.urlconverter

import android.content.Intent
import android.os.Parcelable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val viewportOptions = listOf("Mobile", "Tablet", "Desktop")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlConverterScreen(
    onInsertIntoChat: (String) -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf("") }
    var cleanContent by remember { mutableStateOf(true) }
    var removeImages by remember { mutableStateOf(false) }
    var removeLinks by remember { mutableStateOf(false) }
    var waitSeconds by remember { mutableStateOf(2f) }
    var viewport by remember { mutableStateOf(viewportOptions.first()) }
    var includeTags by remember { mutableStateOf("article,main,section") }
    var excludeTags by remember { mutableStateOf("nav,footer,aside") }
    var includeExpanded by remember { mutableStateOf(true) }
    var preview by remember { mutableStateOf("Paste a URL and hit convert to see Markdown here.") }
    var isConverting by remember { mutableStateOf(false) }
    var showViewportDropdown by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "URL to Markdown",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.align(Alignment.Start)
        )

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Webpage URL") },
            placeholder = { Text("https://example.com/article") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Settings", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { includeExpanded = !includeExpanded }) {
                        Icon(
                            imageVector = if (includeExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle settings"
                        )
                    }
                }

                AnimatedVisibility(visible = includeExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                CheckboxRow(checked = cleanContent, label = "Clean content") { cleanContent = it }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                CheckboxRow(checked = removeImages, label = "No images") { removeImages = it }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                CheckboxRow(checked = removeLinks, label = "No links") { removeLinks = it }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Wait time: ${waitSeconds.toString().replace(".0", "")}")
                            SliderWithLabels(value = waitSeconds, onValueChange = { waitSeconds = it })
                        }

                        ExposedDropdownMenuBox(
                            expanded = showViewportDropdown,
                            onExpandedChange = { showViewportDropdown = !showViewportDropdown },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = viewport,
                                onValueChange = {},
                                label = { Text("Viewport") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showViewportDropdown) },
                                readOnly = true,
                                colors = ExposedDropdownMenuDefaults.textFieldColors(),
                                modifier = Modifier.menuAnchor()
                            )
                            ExposedDropdownMenu(
                                expanded = showViewportDropdown,
                                onDismissRequest = { showViewportDropdown = false }
                            ) {
                                viewportOptions.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option) },
                                        onClick = {
                                            viewport = option
                                            showViewportDropdown = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = includeTags,
                            onValueChange = { includeTags = it },
                            label = { Text("Include tags (comma separated)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = excludeTags,
                            onValueChange = { excludeTags = it },
                            label = { Text("Exclude tags (comma separated)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Preview", style = MaterialTheme.typography.titleSmall)
                    Row {
                        IconButton(onClick = { clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(preview)) }) {
                            Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = "Copy preview")
                        }
                        IconButton(onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/markdown"
                                putExtra(Intent.EXTRA_TEXT, preview)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Markdown"))
                        }) {
                            Icon(imageVector = Icons.Filled.Share, contentDescription = "Share preview")
                        }
                    }
                }
                Divider()
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 12,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isConverting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Button(
            onClick = {
                scope.launch {
                    isConverting = true
                    delay(1500)
                    preview = "# Extracted Markdown for $url\n\n- Clean content: $cleanContent\n- Images removed: $removeImages\n- Links removed: $removeLinks\n- Waited ${waitSeconds}s on $viewport" +
                        "\n\nInclude tags: $includeTags\nExclude tags: $excludeTags"
                    onInsertIntoChat(preview)
                    isConverting = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = url.isNotBlank() && !isConverting
        ) {
            Text("Convert & Insert")
        }
    }
}

@Composable
private fun CheckboxRow(checked: Boolean, label: String, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        androidx.compose.material3.Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Text(label)
    }
}

@Composable
private fun SliderWithLabels(value: Float, onValueChange: (Float) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..10f,
            steps = 19,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0s", style = MaterialTheme.typography.bodySmall)
            Text("5s", style = MaterialTheme.typography.bodySmall)
            Text("10s", style = MaterialTheme.typography.bodySmall)
        }
    }
}
