package com.ollamachat.ui.screens.autopilot

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoPilotScreen(
    viewModel: AutoPilotViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "AutoPilot",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (uiState.turns.isNotEmpty()) {
                                val markdown = buildMarkdownExport(uiState)
                                shareMarkdown(context, markdown)
                            }
                        },
                        enabled = uiState.turns.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.IosShare,
                            contentDescription = "Export as Markdown"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Topic input
            OutlinedTextField(
                value = uiState.topic,
                onValueChange = viewModel::onTopicChange,
                label = { Text("Topic") },
                placeholder = { Text("e.g. Scraping strategy for e-commerce price monitoring") },
                modifier = Modifier.fillMaxWidth()
            )

            // Model selector: default from Settings, but user can switch
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = uiState.modelName,
                    onValueChange = {},
                    label = { Text("Model") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.toggleModelDropdown() },
                    readOnly = true,
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Choose model"
                        )
                    },
                    enabled = false,
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable { viewModel.toggleModelDropdown() }
                )

                DropdownMenu(
                    expanded = uiState.showModelDropdown,
                    onDismissRequest = { viewModel.dismissModelDropdown() },
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    if (uiState.availableModels.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("No models loaded. Use Test & Load in Settings.") },
                            onClick = {}
                        )
                    } else {
                        uiState.availableModels.forEach { model ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = model,
                                        fontWeight = if (model == uiState.modelName)
                                            FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = { viewModel.onModelChange(model) }
                            )
                        }
                    }
                }
            }

            // Controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = viewModel::start,
                    enabled = uiState.topic.isNotBlank() && !uiState.isRunning
                ) {
                    Text("Start")
                }
                OutlinedButton(
                    onClick = viewModel::stop,
                    enabled = uiState.isRunning
                ) {
                    Text("Stop")
                }
            }

            // Error
            uiState.error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Conversation
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(uiState.turns) { index, turn ->
                    AutoPilotTurnItem(step = index + 1, turn = turn)
                }
            }
        }
    }
}

@Composable
fun AutoPilotTurnItem(
    step: Int,
    turn: AutoPilotTurn
) {
    val expandedState = remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clickable { expandedState.value = !expandedState.value }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step $step",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                val seconds = turn.durationMs / 1000.0
                Text(
                    text = String.format("⏱ %.1fs", seconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = turn.question,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )

            if (expandedState.value) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Answer",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = turn.answer,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tap to expand answer",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


fun buildMarkdownExport(state: AutoPilotUiState): String {
    val sb = StringBuilder()
    sb.appendLine("# AutoPilot Session")
    sb.appendLine()
    sb.appendLine("**Topic:** ${state.topic}")
    sb.appendLine("**Model:** ${state.modelName}")
    sb.appendLine("**Steps:** ${state.turns.size}")
    sb.appendLine()

    state.turns.forEachIndexed { index, turn ->
        val step = index + 1
        val seconds = turn.durationMs / 1000.0
        sb.appendLine("## Step $step")
        sb.appendLine()
        sb.appendLine("**Question** (⏱ ${"%.1f".format(seconds)}s):")
        sb.appendLine()
        sb.appendLine("> ${turn.question}")
        sb.appendLine()
        sb.appendLine("**Answer:**")
        sb.appendLine()
        sb.appendLine(turn.answer)
        sb.appendLine()
    }

    return sb.toString()
}

fun shareMarkdown(context: android.content.Context, markdown: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/markdown"
        putExtra(Intent.EXTRA_TEXT, markdown)
    }
    context.startActivity(Intent.createChooser(intent, "Export AutoPilot session"))
}
