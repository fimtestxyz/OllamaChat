package com.ollamachat.ui.screens.advancedsearch

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

// ── Models ─────────────────────────────────────────────────────────────────────

data class SearchQuerySuggestion(
    val query: String,          // the actual Google search string
    val angle: String,          // short label: "Beginner", "Technical", "News", etc.
    val rationale: String       // one-sentence explanation of why this angle is useful
)

data class SearchIntentResult(
    val id: String = UUID.randomUUID().toString(),
    val originalIntent: String,
    val suggestions: List<SearchQuerySuggestion>,
    val timestamp: Long = System.currentTimeMillis()
)

// Ollama streaming response chunk
private data class OllamaChunk(
    @SerializedName("response") val response: String? = null,
    @SerializedName("done") val done: Boolean = false
)

private data class OllamaRequest(
    @SerializedName("model") val model: String,
    @SerializedName("prompt") val prompt: String,
    @SerializedName("stream") val stream: Boolean = true,
    @SerializedName("options") val options: Map<String, Any> = mapOf("temperature" to 0.3)
)

// ── Constants ─────────────────────────────────────────────────────────────────

private val timestampFmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

private val ANGLE_COLORS: Map<String, Color> = mapOf(
    "beginner"     to Color(0xFF1565C0),
    "technical"    to Color(0xFF6A1B9A),
    "news"         to Color(0xFFC62828),
    "tutorial"     to Color(0xFF2E7D32),
    "comparison"   to Color(0xFFE65100),
    "research"     to Color(0xFF004D40),
    "community"    to Color(0xFF37474F),
    "visual"       to Color(0xFF880E4F),
    "official"     to Color(0xFF1A237E),
    "example"      to Color(0xFF33691E),
)

private fun angleColor(angle: String): Color =
    ANGLE_COLORS[angle.lowercase().trim()] ?: Color(0xFF455A64)

// ── System prompt ──────────────────────────────────────────────────────────────

private fun buildPrompt(intent: String, count: Int, focusMode: String): String = """
You are a Google search expert. A user has this information need:

"$intent"

Generate exactly $count focused Google search queries that together cover the most useful angles for this need.
Focus mode: $focusMode

Return ONLY valid JSON — no markdown, no explanation, no extra text.
Format:
[
  {
    "query": "exact google search string",
    "angle": "short label (1-2 words, e.g. Beginner, Technical, News, Tutorial, Comparison, Research, Community, Visual, Official, Example)",
    "rationale": "one sentence explaining why this angle is useful"
  }
]

Rules:
- Each query must be a real Google search string a human would type
- Queries must be diverse — cover different aspects, audiences, or formats
- Use Google search operators when helpful (site:, filetype:, "exact phrase", -exclude, intitle:)
- Keep queries concise (3-8 words ideal)
- The angle label must be a single word or two short words
""".trimIndent()

// ── Screen ────────────────────────────────────────────────────────────────────

/**
 * Advanced Search Screen — translates a natural-language intent into focused
 * Google search queries using a locally-running Ollama model.
 *
 * @param ollamaBaseUrl   Base URL of Ollama, e.g. "http://10.0.2.2:11434" (emulator)
 *                        or "http://192.168.x.x:11434" (device on same network)
 * @param ollamaModel     Model to use, e.g. "llama3", "mistral", "gemma2"
 * @param onSearchInApp   Called when user taps "Search in App" on a query chip.
 *                        Receives the ready-to-use search query string.
 *                        Wire this to your existing SearchScreen navigation.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdvancedSearchScreen(
    viewModel: AdvancedSearchViewModel = hiltViewModel(),
    onSearchInApp: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val ollamaBaseUrl = uiState.serverUrl
    val ollamaModel = uiState.selectedModel

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    val httpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // ── Settings ───────────────────────────────────────────────────────────
    var queryCount by remember { mutableStateOf(6) }
    var focusMode by remember { mutableStateOf("Balanced") }
    var autoOpenFirst by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    // ── Input / result state ───────────────────────────────────────────────
    var intentInput by remember { mutableStateOf("") }
    var currentResult by remember { mutableStateOf<SearchIntentResult?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var streamingText by remember { mutableStateOf("") }     // live partial JSON
    var selectedQueries by remember { mutableStateOf(setOf<String>()) }

    // ── History ────────────────────────────────────────────────────────────
    val history = remember { mutableStateListOf<SearchIntentResult>() }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val colorScheme = MaterialTheme.colorScheme

    val focusModes = listOf("Balanced", "Beginner-friendly", "Deep technical", "Latest news", "Practical / how-to")

    // ── History drawer ─────────────────────────────────────────────────────
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.fillMaxHeight().width(320.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.History, contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)
                        )
                        Text("Search History", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        if (history.isNotEmpty()) {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                                Text("${history.size}", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                    }
                    if (history.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear all",
                                tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                if (history.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.History, contentDescription = null,
                                modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outlineVariant)
                            Text("No searches yet", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Past intents will appear here", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline)
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(items = history, key = { _, r -> r.id }) { index, record ->
                            HistoryEntry(
                                record = record,
                                onRestore = {
                                    intentInput = record.originalIntent
                                    currentResult = record
                                    selectedQueries = emptySet()
                                    scope.launch { drawerState.close() }
                                },
                                onDelete = { history.removeAt(index) }
                            )
                            if (index < history.lastIndex) {
                                Divider(modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text("Smart Search", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    },
                    actions = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Box {
                                Icon(Icons.Filled.History, contentDescription = "History",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (history.isNotEmpty()) {
                                    Surface(
                                        modifier = Modifier.size(8.dp).align(Alignment.TopEnd),
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {}
                                }
                            }
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Filled.Tune, contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->

            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                // ── Intent input ───────────────────────────────────────────
                OutlinedTextField(
                    value = intentInput,
                    onValueChange = { intentInput = it },
                    label = { Text("What are you trying to find?") },
                    placeholder = { Text("e.g. understand how transformers work in ML") },
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    shape = RoundedCornerShape(16.dp),
                    maxLines = 4,
                    trailingIcon = {
                        if (intentInput.isNotEmpty()) {
                            IconButton(onClick = { intentInput = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                )

                // Focus mode chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mode:", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(modifier = Modifier.height(36.dp)) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                focusModes.forEach { mode ->
                                    FilterChip(
                                        selected = focusMode == mode,
                                        onClick = { focusMode = mode },
                                        label = { Text(mode, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        shape = RoundedCornerShape(50)
                                    )
                                }
                            }
                        }
                    }
                }

                // ── Generate button ────────────────────────────────────────
                Button(
                    onClick = {
                        scope.launch {
                            isGenerating = true
                            streamingText = ""
                            currentResult = null
                            selectedQueries = emptySet()
                            snackbarHostState.currentSnackbarData?.dismiss()

                            runCatching {
                                generateSearchQueries(
                                    httpClient = httpClient,
                                    gson = gson,
                                    baseUrl = ollamaBaseUrl,
                                    model = ollamaModel,
                                    intent = intentInput,
                                    count = queryCount,
                                    focusMode = focusMode,
                                    onToken = { token -> streamingText += token }
                                )
                            }.onSuccess { suggestions ->
                                val result = SearchIntentResult(
                                    originalIntent = intentInput,
                                    suggestions = suggestions
                                )
                                currentResult = result
                                history.add(0, result)
                                // Auto-open first in browser if setting enabled
                                if (autoOpenFirst && suggestions.isNotEmpty()) {
                                    openInGoogle(context, suggestions.first().query)
                                }
                            }.onFailure { error ->
                                snackbarHostState.showSnackbar(
                                    "Failed to generate: ${error.message ?: "Unknown error"}"
                                )
                            }
                            streamingText = ""
                            isGenerating = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    enabled = intentInput.isNotBlank() && !isGenerating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Generating queries\u2026", fontWeight = FontWeight.Medium)
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate Search Queries", fontWeight = FontWeight.Medium, fontSize = 15.sp)
                    }
                }

                // ── Streaming preview ──────────────────────────────────────
                AnimatedVisibility(visible = isGenerating && streamingText.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            text = streamingText,
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // ── Results ────────────────────────────────────────────────
                val result = currentResult
                AnimatedVisibility(
                    visible = result != null,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 4 }),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxWidth().weight(1f)
                ) {
                    if (result != null) {
                        ResultPanel(
                            result = result,
                            selectedQueries = selectedQueries,
                            onToggleSelect = { query ->
                                selectedQueries = if (query in selectedQueries)
                                    selectedQueries - query
                                else
                                    selectedQueries + query
                            },
                            onOpenInGoogle = { query -> openInGoogle(context, query) },
                            onSearchInApp = onSearchInApp,
                            onCopyQuery = { query ->
                                clipboardManager.setText(AnnotatedString(query))
                            },
                            onOpenAllSelected = {
                                selectedQueries.forEach { q -> openInGoogle(context, q) }
                            },
                            onSearchAllInApp = {
                                // Pass each selected query to the app's search, comma-separated
                                // or handle however your SearchScreen supports multiple
                                selectedQueries.forEach { q -> onSearchInApp(q) }
                            },
                            clipboardManager = clipboardManager
                        )
                    }
                }

                // ── Empty state ────────────────────────────────────────────
                if (currentResult == null && !isGenerating) {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(80.dp).background(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(22.dp)
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null,
                                    modifier = Modifier.size(38.dp),
                                    tint = MaterialTheme.colorScheme.primary)
                            }
                            Text("Describe what you want to find",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "The AI translates your intent into focused Google search queries " +
                                "from multiple angles so you find exactly what you need.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            // Example prompts
                            listOf(
                                "Compare React vs Vue for a small team",
                                "Why does my sourdough bread stay dense",
                                "How do I negotiate a salary offer"
                            ).forEach { example ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.clickable { intentInput = example }
                                ) {
                                    Text(example,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Settings sheet ─────────────────────────────────────────────────────
    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = settingsSheetState,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    .padding(bottom = 40.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

                // Query count
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Queries to generate", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text("$queryCount", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                        }
                    }
                    androidx.compose.material3.Slider(
                        value = queryCount.toFloat(),
                        onValueChange = { queryCount = it.toInt() },
                        valueRange = 3f..10f, steps = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("3", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                        Text("10", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                }

                // Ollama connection info
                Card(shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ollama Connection", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                            IconButton(onClick = { viewModel.refreshModels() }) {
                                Icon(Icons.Default.Refresh, "Refresh models", modifier = Modifier.size(16.dp))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Base URL:", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline)
                            Text(ollamaBaseUrl, style = MaterialTheme.typography.bodySmall,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                                    .clickable { viewModel.toggleModelDropdown() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Model:", style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.outline)
                                    Text(ollamaModel, style = MaterialTheme.typography.bodySmall,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold)
                                }
                                Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(20.dp))
                            }

                            DropdownMenu(
                                expanded = uiState.showModelDropdown,
                                onDismissRequest = { viewModel.dismissModelDropdown() },
                                modifier = Modifier.fillMaxWidth(0.8f)
                            ) {
                                if (uiState.availableModels.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No models found") },
                                        onClick = { viewModel.dismissModelDropdown() }
                                    )
                                } else {
                                    uiState.availableModels.forEach { model ->
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(model, modifier = Modifier.weight(1f))
                                                    if (model == ollamaModel) {
                                                        Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                            },
                                            onClick = { viewModel.onModelChange(model) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Auto-open toggle
                Card(shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-open first result", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Open the top-ranked query in Google immediately after generation",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                        }
                        Switch(checked = autoOpenFirst, onCheckedChange = { autoOpenFirst = it })
                    }
                }

                Button(
                    onClick = { showSettings = false },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Done", fontWeight = FontWeight.Medium, fontSize = 15.sp)
                }
            }
        }
    }

    // ── Clear history confirm ──────────────────────────────────────────────
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear search history?") },
            text = { Text("This removes all ${history.size} saved search sessions.") },
            confirmButton = {
                TextButton(onClick = { history.clear(); showClearConfirm = false }) {
                    Text("Clear all", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

// ── Result panel ──────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultPanel(
    result: SearchIntentResult,
    selectedQueries: Set<String>,
    onToggleSelect: (String) -> Unit,
    onOpenInGoogle: (String) -> Unit,
    onSearchInApp: (String) -> Unit,
    onCopyQuery: (String) -> Unit,
    onOpenAllSelected: () -> Unit,
    onSearchAllInApp: () -> Unit,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {

        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("${result.suggestions.size} search queries",
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("for: \"${result.originalIntent.take(50)}${if (result.originalIntent.length > 50) "\u2026" else ""}\"",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selectedQueries.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("${selectedQueries.size} selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }

        // Bulk action bar — appears when items are selected
        AnimatedVisibility(visible = selectedQueries.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenAllSelected,
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open in Google", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
                Button(
                    onClick = onSearchAllInApp,
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Search in App", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
            }
        }

        // Query cards
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(items = result.suggestions, key = { i, _ -> i }) { _, suggestion ->
                QueryCard(
                    suggestion = suggestion,
                    isSelected = suggestion.query in selectedQueries,
                    onToggleSelect = { onToggleSelect(suggestion.query) },
                    onOpenInGoogle = { onOpenInGoogle(suggestion.query) },
                    onSearchInApp = { onSearchInApp(suggestion.query) },
                    onCopy = { onCopyQuery(suggestion.query) }
                )
            }
            // Copy all button at the bottom
            item {
                TextButton(
                    onClick = {
                        val allQueries = result.suggestions.joinToString("\n") { it.query }
                        clipboardManager.setText(AnnotatedString(allQueries))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy all queries", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

// ── Individual query card ──────────────────────────────────────────────────────

@Composable
private fun QueryCard(
    suggestion: SearchQuerySuggestion,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onOpenInGoogle: () -> Unit,
    onSearchInApp: () -> Unit,
    onCopy: () -> Unit
) {
    val accentColor = angleColor(suggestion.angle)
    val bgAlpha = if (isSelected) 0.12f else 0.05f

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleSelect),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            else
                MaterialTheme.colorScheme.surfaceVariant
        ),
        border = if (isSelected) androidx.compose.foundation.BorderStroke(
            1.5.dp, MaterialTheme.colorScheme.primary
        ) else null
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {

            // Angle badge + query text
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Angle label chip
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accentColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            suggestion.angle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    // The actual query
                    Text(
                        text = suggestion.query,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                // Selection indicator
                if (isSelected) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp).padding(start = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(3.dp)
                        )
                    }
                }
            }

            // Rationale
            Text(
                text = suggestion.rationale,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Divider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Open in Google
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenInGoogle)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(4.dp))
                        Text("Google", style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                // Search in app
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f).clickable(onClick = onSearchInApp)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.width(4.dp))
                        Text("In App", style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                // Copy
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable(onClick = onCopy).padding(horizontal = 2.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy query",
                        modifier = Modifier.padding(7.dp).size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ── History entry ──────────────────────────────────────────────────────────────

@Composable
private fun HistoryEntry(
    record: SearchIntentResult,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onRestore)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = record.originalIntent,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(timestampFmt.format(Date(record.timestamp)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                Text("\u00b7", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                Text("${record.suggestions.size} queries",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete",
                modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        }
    }
}

// ── Ollama API call ───────────────────────────────────────────────────────────

private suspend fun generateSearchQueries(
    httpClient: OkHttpClient,
    gson: Gson,
    baseUrl: String,
    model: String,
    intent: String,
    count: Int,
    focusMode: String,
    onToken: (String) -> Unit
): List<SearchQuerySuggestion> = withContext(Dispatchers.IO) {

    val requestBody = gson.toJson(
        OllamaRequest(
            model = model,
            prompt = buildPrompt(intent, count, focusMode),
            stream = true
        )
    ).toRequestBody("application/json".toMediaType())

    val request = Request.Builder()
        .url("$baseUrl/api/generate")
        .post(requestBody)
        .build()

    val fullResponse = StringBuilder()

    httpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
            throw RuntimeException("Ollama returned HTTP ${response.code}: ${response.message}")
        }
        val reader = BufferedReader(response.body!!.charStream())
        var line: String?
        while (reader.readLine().also { line = it } != null) {
            val chunk = runCatching {
                gson.fromJson(line, OllamaChunk::class.java)
            }.getOrNull() ?: continue
            chunk.response?.let { token ->
                fullResponse.append(token)
                withContext(Dispatchers.Main) { onToken(token) }
            }
            if (chunk.done) break
        }
    }

    // Extract JSON array from the raw response (model may wrap it in text)
    val raw = fullResponse.toString()
    val jsonStart = raw.indexOf('[')
    val jsonEnd = raw.lastIndexOf(']')
    if (jsonStart == -1 || jsonEnd == -1) {
        throw RuntimeException("Model did not return a valid JSON array.\nResponse: ${raw.take(200)}")
    }

    val jsonArray = raw.substring(jsonStart, jsonEnd + 1)
    val type = com.google.gson.reflect.TypeToken.getParameterized(
        List::class.java, SearchQuerySuggestion::class.java
    ).type
    val suggestions: List<SearchQuerySuggestion> = gson.fromJson(jsonArray, type)

    if (suggestions.isEmpty()) {
        throw RuntimeException("Model returned an empty list of suggestions")
    }
    suggestions
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun openInGoogle(context: Context, query: String) {
    val encoded = Uri.encode(query)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded"))
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}