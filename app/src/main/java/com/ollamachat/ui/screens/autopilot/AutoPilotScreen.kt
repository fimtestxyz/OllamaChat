package com.ollamachat.ui.screens.autopilot

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import android.content.Intent
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoPilotScreen(
    viewModel: AutoPilotViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Reset state when entering the AutoPilot screen via bottom nav if it's empty
    LaunchedEffect(Unit) {
        if (uiState.currentSessionId == null && uiState.turns.isEmpty()) {
             viewModel.reset()
        }
    }

    // Side drawer state for AutoPilot session history
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AutoPilot Sessions",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = {
                        viewModel.reset()
                        scope.launch { drawerState.close() }
                    }) {
                        Text("New")
                    }
                }
                OutlinedTextField(
                    value = uiState.sessionSearchQuery,
                    onValueChange = viewModel::onSessionSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    label = { Text("Search sessions") }
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val q = uiState.sessionSearchQuery.trim()
                    val filtered = if (q.isBlank()) {
                        uiState.sessions
                    } else {
                        uiState.sessions.map { session ->
                            val titleMatchCount = session.title.split(Regex("\\s+")).count { it.contains(q, ignoreCase = true) }
                            val messageMatchCount = session.messages.count { it.content.contains(q, ignoreCase = true) }
                            val score = (titleMatchCount * 5) + messageMatchCount
                            session to score
                        }.filter { it.second > 0 }
                        .sortedByDescending { it.second }
                        .map { it.first }
                    }
                    itemsIndexed(filtered) { _, session ->
                        ListItem(
                            modifier = Modifier.clickable {
                                viewModel.selectSession(session)
                                scope.launch { drawerState.close() }
                            },
                            headlineContent = { Text(session.title) },
                            supportingContent = {
                                Text(
                                    text = session.preview,
                                    maxLines = 2,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        )
                        Divider()
                    }
                }
            }
        }
    ) {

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
                navigationIcon = {
                    IconButton(onClick = {
                        scope.launch {
                            if (drawerState.isOpen) {
                                drawerState.close()
                            } else {
                                drawerState.open()
                            }
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "AutoPilot sessions"
                        )
                    }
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

            // Configurable Max Steps
            OutlinedTextField(
                value = uiState.maxSteps.toString(),
                onValueChange = { newValue ->
                    newValue.toIntOrNull()?.let { viewModel.onMaxStepsChange(it) }
                },
                label = { Text("Max Iterations") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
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
                ) { Text("Start") }

                OutlinedButton(
                    onClick = viewModel::stop,
                    enabled = uiState.isRunning
                ) { Text("Stop") }
            }

            // New: linear progress bar when running
            if (uiState.isRunning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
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

            // Question in primary color
            Text(
                text = turn.question,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )

            if (expandedState.value) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Answer",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                // Answer in onSurface color
                Text(
                    text = turn.answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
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
    try {
        // Write to a temp file in cache
        val fileName = "autopilot_session_${System.currentTimeMillis()}.md"
        val file = java.io.File(context.cacheDir, fileName)
        file.writeText(markdown)

        // Use FileProvider (make sure you have one configured in Manifest)
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export AutoPilot session"))
    } catch (e: Exception) {
        // Fallback to plain text share if something goes wrong
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, markdown)
        }
        context.startActivity(Intent.createChooser(intent, "Export AutoPilot session"))
    }
}

