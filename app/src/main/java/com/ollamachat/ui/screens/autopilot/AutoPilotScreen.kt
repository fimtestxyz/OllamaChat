package com.ollamachat.ui.screens.autopilot

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ollamachat.domain.model.ChatSession
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoPilotScreen(
    viewModel: AutoPilotViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // State for the confirmation dialog
    var sessionToDelete by remember { mutableStateOf<ChatSession?>(null) }
    val templateSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showTemplateEditor by remember { mutableStateOf(false) }

    // Show confirmation dialog when a session is marked for deletion
    if (sessionToDelete != null) {
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            title = { Text("Delete Session") },
            text = { Text("Are you sure you want to delete the session titled \"${sessionToDelete?.title}\"? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        sessionToDelete?.let { viewModel.deleteSession(it) }
                        sessionToDelete = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AutoPilot Sessions",
                        style = MaterialTheme.typography.titleMedium
                    )
                    IconButton(onClick = {
                        viewModel.prepareNewSession()
                        scope.launch { drawerState.close() }
                    }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Start new session"
                        )
                    }
                }
                OutlinedTextField(
                    value = uiState.sessionSearchQuery,
                    onValueChange = viewModel::onSessionSearchQueryChange,
                    shape = RoundedCornerShape(14.dp),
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
                    val filtered = rankSessions(uiState.sessions, uiState.sessionSearchQuery)
                    itemsIndexed(filtered) { _, session ->
                        ListItem(
                            headlineContent = { Text(session.title, maxLines = 1) },
                            supportingContent = {
                                Text(
                                    text = session.preview,
                                    maxLines = 2,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            trailingContent = {
                                IconButton(onClick = { sessionToDelete = session }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete session",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            },
                            modifier = Modifier.clickable {
                                viewModel.startFromSession(session)
                                scope.launch { drawerState.close() }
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
                        IconButton(onClick = {
                            Toast.makeText(context, "Autopilot settings", Toast.LENGTH_SHORT).show()
                            showTemplateEditor = true
                        }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit prompt templates"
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
                // Collapsible controls
                val showControls = remember { mutableStateOf(true) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Topic & Settings",
                        style = MaterialTheme.typography.titleSmall
                    )
                    TextButton(onClick = { showControls.value = !showControls.value }) {
                        Text(if (showControls.value) "Hide" else "Show")
                    }
                }

                AnimatedVisibility(visible = showControls.value) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Topic input
                        OutlinedTextField(
                            value = uiState.topic,
                            onValueChange = viewModel::onTopicChange,
                            label = { Text("Topic") },
                            placeholder = { Text("e.g. Scraping strategy for e-commerce price monitoring") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            enabled = !uiState.isTopicLocked,
                            colors = OutlinedTextFieldDefaults.colors(
                                disabledTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                disabledBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                shape = RoundedCornerShape(14.dp),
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

                        // Max steps (advanced)
                        OutlinedTextField(
                            value = uiState.maxSteps.toString(),
                            onValueChange = viewModel::onMaxStepsChange,
                            label = { Text("Max steps") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true
                        )

                        // Controls
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.start() },
                                enabled = uiState.topic.isNotBlank() && !uiState.isRunning
                            ) { Text("Start") }

                            OutlinedButton(
                                onClick = viewModel::stop,
                                enabled = uiState.isRunning
                            ) { Text("Stop") }
                        }

                        if (uiState.isRunning) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            )
                        }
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

                // Chat area
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(uiState.turns) { index, turn ->
                            AutoPilotTurnItem(step = index + 1, turn = turn)
                        }
                    }
                }
            }
        }

        if (showTemplateEditor) {
            ModalBottomSheet(
                onDismissRequest = { showTemplateEditor = false },
                sheetState = templateSheetState,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val timeoutText = remember { mutableStateOf(uiState.autopilotTimeoutSeconds.toString()) }
                    Text(
                        text = "Autopilot settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Placeholders: {topic} inserts the current topic; {lastAnswer} inserts the previous answer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = timeoutText.value,
                        onValueChange = { text ->
                            val sanitized = text.filter { it.isDigit() }
                            timeoutText.value = sanitized
                            val seconds = sanitized.toIntOrNull() ?: uiState.autopilotTimeoutSeconds
                            if (seconds != uiState.autopilotTimeoutSeconds) {
                                viewModel.onAutopilotTimeoutChange(seconds)
                            }
                        },
                        label = { Text("Autopilot timeout (seconds)") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = uiState.initialPromptTemplate,
                        onValueChange = viewModel::onInitialPromptTemplateChange,
                        label = { Text("Initial question template") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 8
                    )
                    OutlinedTextField(
                        value = uiState.nextPromptTemplate,
                        onValueChange = viewModel::onNextPromptTemplateChange,
                        label = { Text("Next question template") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 10
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.restorePromptTemplates()
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Restore defaults")
                    }
                }
            }
        }

        if (showTemplateEditor) {
            ModalBottomSheet(
                onDismissRequest = { showTemplateEditor = false },
                sheetState = templateSheetState,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Autopilot settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val timeoutText = remember { mutableStateOf(uiState.autopilotTimeoutSeconds.toString()) }
                    OutlinedTextField(
                        value = timeoutText.value,
                        onValueChange = { text ->
                            val sanitized = text.filter { it.isDigit() }
                            timeoutText.value = sanitized
                            val seconds = sanitized.toIntOrNull() ?: uiState.autopilotTimeoutSeconds
                            if (seconds != uiState.autopilotTimeoutSeconds) {
                                viewModel.onAutopilotTimeoutChange(seconds.coerceAtLeast(1))
                            }
                        },
                        label = { Text("Autopilot timeout (seconds)") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Text(
                        text = "Placeholders: {topic} inserts the current topic; {lastAnswer} inserts the previous answer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = uiState.initialPromptTemplate,
                        onValueChange = viewModel::onInitialPromptTemplateChange,
                        label = { Text("Initial question template") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 8
                    )
                    OutlinedTextField(
                        value = uiState.nextPromptTemplate,
                        onValueChange = viewModel::onNextPromptTemplateChange,
                        label = { Text("Next question template") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 10
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.restorePromptTemplates()
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Restore defaults")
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

            Text(
                text = turn.question,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.widthIn(max = 320.dp)
            )

            if (turn.followUpQuestion.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Next question",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = turn.followUpQuestion,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(max = 320.dp)
                )
            }

            if (expandedState.value) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Answer",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = turn.answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.widthIn(max = 320.dp)
                )
                if (turn.followUpQuestion.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Follow-up question",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = turn.followUpQuestion,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.widthIn(max = 320.dp)
                    )
                }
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

private fun rankSessions(
    sessions: List<com.ollamachat.domain.model.ChatSession>,
    query: String
): List<com.ollamachat.domain.model.ChatSession> {
    val q = query.trim().lowercase()
    if (q.isBlank()) return sessions

    return sessions.map { session ->
        val text = buildString {
            append(session.title)
            append('\n')
            session.messages.forEach { msg ->
                append(msg.content)
                append('\n')
            }
        }.lowercase()

        val score = if (text.contains(q)) {
            text.windowed(q.length) { window -> if (window == q) 1 else 0 }.sum()
        } else 0

        session to score
    }
        .filter { it.second > 0 }
        .sortedByDescending { it.second } // Corrected: should be sorted by descending score
        .map { it.first }
}


// In AutoPilotScreen.kt (at the end of the file)

private fun buildMarkdownExport(uiState: AutoPilotUiState): String {
    return buildString {
        appendLine("# AutoPilot Session: ${uiState.topic}")
        appendLine()
        appendLine("## Model: `${uiState.modelName}`")
        appendLine("## Max Iterations: `${uiState.maxSteps}`")
        appendLine()
        appendLine("---")
        appendLine()

        uiState.turns.forEachIndexed { index, turn ->
            appendLine("### Step ${index + 1}")
            appendLine()
            appendLine("**Question:**")
            appendLine(turn.question)
            appendLine()
            appendLine("**Answer:**")
            appendLine(turn.answer)
            appendLine()
            appendLine("*Duration: ${turn.durationMs / 1000.0}s*")
            appendLine()
            appendLine("---")
            appendLine()
        }
    }
}

private fun shareMarkdown(context: android.content.Context, markdown: String) {
    val sendIntent: Intent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, markdown)
        type = "text/plain"
    }

    val shareIntent = Intent.createChooser(sendIntent, "Share AutoPilot Session")
    context.startActivity(shareIntent)
}

