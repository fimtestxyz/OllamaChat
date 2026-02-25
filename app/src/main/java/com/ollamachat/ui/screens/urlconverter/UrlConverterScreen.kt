package com.ollamachat.ui.screens.urlconverter

import android.content.Context
import android.content.Intent
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.gson.Gson
import com.vladsch.flexmark.html2md.converter.FlexmarkHtmlConverter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// ── Model ─────────────────────────────────────────────────────────────────────
data class UrlFetchRecord(
    val id: String,
    val url: String,
    val markdown: String,
    val timestamp: Long
)

private val viewportOptions = listOf("Mobile", "Tablet", "Desktop")
private val STRUCTURAL_TAGS = setOf("html", "head", "body")
private val timestampFmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

// ── Apple Style Colors ────────────────────────────────────────────────────────
private object AppleColors {
    val Background = Color(0xFFF2F2F7)
    val InputBackground = Color(0xFFE3E3E8)
    val Accent = Color(0xFF007AFF)
    val Error = Color(0xFFFF3B30)
    val Surface = Color.White
    val TextPrimary = Color(0xFF1C1C1E)
    val TextSecondary = Color(0xFF8E8E93)
}

// ── Screen ────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlConverterScreen(
    sharedUrl: String? = null,
    onUrlHandled: () -> Unit = {},
    onInsertIntoChat: (String) -> Unit = {},
    viewModel: UrlConverterViewModel = hiltViewModel()
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val htmlConverter = remember { FlexmarkHtmlConverter.builder().build() }
    val apiGson = remember { Gson() }
    val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var urlInput by remember { mutableStateOf("") }
    var batchInput by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    
    val history = viewModel.history
    val batchQueue = viewModel.batchQueue
    
    val cleanContent by viewModel.cleanContent.collectAsState()
    val removeImages by viewModel.removeImages.collectAsState()
    val removeLinks by viewModel.removeLinks.collectAsState()
    val waitSeconds by viewModel.waitSeconds.collectAsState()
    val viewport by viewModel.viewport.collectAsState()
    val includeTags by viewModel.includeTags.collectAsState()
    val excludeTags by viewModel.excludeTags.collectAsState()

    var showSettings by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf("") }
    var isConverting by remember { mutableStateOf(false) }
    var batchIsRunning by remember { mutableStateOf(false) }
    var showViewportDropdown by remember { mutableStateOf(false) }

    val previewScrollState = rememberScrollState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val colorScheme = MaterialTheme.colorScheme

    val annotatedMarkdown = remember(preview, colorScheme) {
        if (preview.isNotEmpty()) buildAnnotatedMarkdown(preview, colorScheme)
        else AnnotatedString("")
    }
    val wordCount = remember(preview) {
        if (preview.isBlank()) 0 else preview.trim().split("\\s+".toRegex()).size
    }

    // Handle incoming shared URL
    LaunchedEffect(sharedUrl) {
        if (sharedUrl != null && sharedUrl != urlInput) {
            urlInput = sharedUrl
            selectedTab = 0 // Switch to Single tab
            onUrlHandled()
            
            // Auto-trigger fetch for shared URL
            if (sharedUrl.startsWith("http")) {
                performSingleFetch(
                    context = context,
                    url = sharedUrl,
                    htmlConverter = htmlConverter,
                    apiGson = apiGson,
                    cleanContent = cleanContent,
                    includeTags = includeTags,
                    excludeTags = excludeTags,
                    waitSeconds = waitSeconds,
                    onStart = { 
                        isConverting = true 
                        snackbarHostState.currentSnackbarData?.dismiss()
                    },
                    onSuccess = { markdown ->
                        preview = markdown
                        history.add(0, UrlFetchRecord(UUID.randomUUID().toString(), sharedUrl, markdown, System.currentTimeMillis()))
                        onInsertIntoChat(markdown)
                    },
                    onFailure = { error ->
                        snackbarHostState.showSnackbar(error.message ?: "Failed to fetch")
                    },
                    onComplete = { isConverting = false }
                )
            }
        }
    }

    // ── History drawer ─────────────────────────────────────────────────────
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(320.dp),
                drawerContainerColor = AppleColors.Background
            ) {
                // Drawer header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = AppleColors.Accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            "History",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = AppleColors.TextPrimary
                        )
                        if (history.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = AppleColors.Accent.copy(alpha = 0.1f)
                            ) {
                                Text(
                                    "${history.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppleColors.Accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (history.isNotEmpty()) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear all",
                                tint = AppleColors.Error
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = AppleColors.TextSecondary.copy(alpha = 0.2f))

                if (history.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = AppleColors.TextSecondary.copy(alpha = 0.3f)
                            )
                            Text(
                                "No history yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppleColors.TextSecondary
                            )
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(
                            items = history,
                            key = { _, record -> record.id }
                        ) { index, record ->
                            HistoryItem(
                                record = record,
                                onSelect = {
                                    preview = record.markdown
                                    urlInput = record.url
                                    selectedTab = 0
                                    scope.launch { drawerState.close() }
                                },
                                onDelete = { history.removeAt(index) },
                                onCopy = {
                                    clipboardManager.setText(AnnotatedString(record.markdown))
                                }
                            )
                            if (index < history.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    thickness = 0.5.dp,
                                    color = AppleColors.TextSecondary.copy(alpha = 0.1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
        // ── Main scaffold ──────────────────────────────────────────────────
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Converter",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = AppleColors.TextPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Box {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = "History",
                                    tint = AppleColors.Accent
                                )
                                if (history.isNotEmpty()) {
                                    Surface(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp),
                                        shape = CircleShape,
                                        color = AppleColors.Error,
                                        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White)
                                    ) {}
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Settings",
                                tint = AppleColors.TextSecondary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.White.copy(alpha = 0.95f)
                    )
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = AppleColors.Background
        ) { innerPadding ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // ── iOS Style Segmented Control ──────────────────────────────
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AppleColors.InputBackground),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val indicatorOffset by animateDpAsState(
                        targetValue = if (selectedTab == 0) 2.dp else (1.dp + (360.dp / 2)) // Rough estimate
                    )
                    
                    // Sliding background for selected tab
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .fillMaxHeight()
                            .padding(2.dp)
                            .offset(x = if (selectedTab == 0) 0.dp else (160.dp)) // Better estimate
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White)
                            .zIndex(1f)
                    )

                    Row(modifier = Modifier.fillMaxSize().zIndex(2f)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { selectedTab = 0 },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Single",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTab == 0) AppleColors.TextPrimary else AppleColors.TextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { selectedTab = 1 },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Batch",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selectedTab == 1) AppleColors.TextPrimary else AppleColors.TextSecondary
                                )
                                if (batchQueue.isNotEmpty()) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selectedTab == 1) AppleColors.Accent else AppleColors.TextSecondary.copy(alpha = 0.2f),
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Text(
                                            "${batchQueue.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            textAlign = TextAlign.Center,
                                            color = if (selectedTab == 1) Color.White else AppleColors.TextSecondary,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(top = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    SingleConverterView(
                        urlInput = urlInput,
                        onUrlChange = { urlInput = it },
                        preview = preview,
                        onPreviewChange = { preview = it },
                        isConverting = isConverting,
                        onConvertClick = {
                            scope.launch {
                                performSingleFetch(
                                    context = context,
                                    url = urlInput,
                                    htmlConverter = htmlConverter,
                                    apiGson = apiGson,
                                    cleanContent = cleanContent,
                                    includeTags = includeTags,
                                    excludeTags = excludeTags,
                                    waitSeconds = waitSeconds,
                                    onStart = { 
                                        isConverting = true
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                    },
                                    onSuccess = { markdown ->
                                        preview = markdown
                                        history.add(0, UrlFetchRecord(UUID.randomUUID().toString(), urlInput, markdown, System.currentTimeMillis()))
                                        onInsertIntoChat(markdown)
                                    },
                                    onFailure = { error ->
                                        snackbarHostState.showSnackbar(error.message ?: "Failed to fetch")
                                    },
                                    onComplete = { isConverting = false }
                                )
                            }
                        },
                        annotatedMarkdown = annotatedMarkdown,
                        wordCount = wordCount,
                        previewScrollState = previewScrollState,
                        clipboardManager = clipboardManager,
                        context = context
                    )
                } else {
                    BatchConverterView(
                        batchInput = batchInput,
                        onBatchInputChange = { batchInput = it },
                        batchQueue = batchQueue,
                        isRunning = batchIsRunning,
                        onAddClick = {
                            val urls = batchInput.lines().map { it.trim() }.filter { it.startsWith("http") }
                            var addedCount = 0
                            urls.forEach { url ->
                                if (batchQueue.none { it.url == url }) {
                                    batchQueue.add(BatchItem(UUID.randomUUID().toString(), url))
                                    addedCount++
                                }
                            }
                            batchInput = ""
                            if (addedCount > 0) {
                                scope.launch { snackbarHostState.showSnackbar("Added $addedCount URLs to queue") }
                            }
                        },
                        onStartClick = {
                            scope.launch {
                                batchIsRunning = true
                                val pendingItems = batchQueue.filter { it.status == BatchStatus.PENDING || it.status == BatchStatus.FAILED }
                                for (item in pendingItems) {
                                    if (!batchIsRunning) break
                                    
                                    val index = batchQueue.indexOfFirst { it.id == item.id }
                                    if (index == -1) continue
                                    
                                    batchQueue[index] = batchQueue[index].copy(status = BatchStatus.RUNNING)
                                    
                                    runCatching {
                                        fetchMarkdown(
                                            context = context,
                                            converter = htmlConverter,
                                            gson = apiGson,
                                            url = item.url,
                                            clean = cleanContent,
                                            includeTags = includeTags,
                                            excludeTags = excludeTags,
                                            waitSeconds = waitSeconds
                                        )
                                    }.onSuccess { markdown ->
                                        val wCount = markdown.trim().split("\\s+".toRegex()).size
                                        batchQueue[index] = batchQueue[index].copy(
                                            status = BatchStatus.SUCCESS,
                                            result = markdown,
                                            wordCount = wCount
                                        )
                                        history.add(0, UrlFetchRecord(UUID.randomUUID().toString(), item.url, markdown, System.currentTimeMillis()))
                                    }.onFailure { error ->
                                        batchQueue[index] = batchQueue[index].copy(
                                            status = BatchStatus.FAILED,
                                            error = error.message ?: "Unknown error"
                                        )
                                    }
                                }
                                batchIsRunning = false
                            }
                        },
                        onStopClick = { batchIsRunning = false },
                        onClearClick = { batchQueue.clear() },
                        onRemoveItem = { id -> batchQueue.removeAll { it.id == id } },
                        onViewItem = { item ->
                            if (item.result != null) {
                                preview = item.result!!
                                urlInput = item.url
                                selectedTab = 0
                            }
                        }
                    )
                }
            }
        }
    }

    // ── Settings bottom sheet ──────────────────────────────────────────────
    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = settingsSheetState,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            containerColor = AppleColors.Background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AppleColors.TextPrimary
                )

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsToggleRow(
                            label = "Clean content",
                            description = "Remove scripts, styles & metadata",
                            checked = cleanContent,
                            onCheckedChange = { viewModel.cleanContent.value = it }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = AppleColors.TextSecondary.copy(alpha = 0.1f)
                        )
                        SettingsToggleRow(
                            label = "Remove images",
                            description = "Strip all image tags",
                            checked = removeImages,
                            onCheckedChange = { viewModel.removeImages.value = it }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = AppleColors.TextSecondary.copy(alpha = 0.1f)
                        )
                        SettingsToggleRow(
                            label = "Remove links",
                            description = "Strip all hyperlinks",
                            checked = removeLinks,
                            onCheckedChange = { viewModel.removeLinks.value = it }
                        )
                    }
                }

                // Wait time slider
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Wait for JavaScript",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${waitSeconds.toInt()}s", color = AppleColors.Accent, fontWeight = FontWeight.Bold)
                                Text("10s", color = AppleColors.TextSecondary)
                            }
                            Slider(
                                value = waitSeconds,
                                onValueChange = { viewModel.waitSeconds.value = it },
                                valueRange = 0f..10f,
                                steps = 9,
                                modifier = Modifier.fillMaxWidth(),
                                colors = androidx.compose.material3.SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = AppleColors.Accent,
                                    inactiveTrackColor = AppleColors.InputBackground
                                )
                            )
                        }
                    }
                }

                // Tag filters
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Filters",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            AppleStyleTextField(
                                value = includeTags,
                                onValueChange = { viewModel.includeTags.value = it },
                                label = "Include tags",
                                placeholder = "article, main, section"
                            )
                            AppleStyleTextField(
                                value = excludeTags,
                                onValueChange = { viewModel.excludeTags.value = it },
                                label = "Exclude tags",
                                placeholder = "nav, footer, aside"
                            )
                        }
                    }
                }

                Button(
                    onClick = { showSettings = false },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppleColors.Accent)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // ── Clear-all confirmation dialog ──────────────────────────────────────
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear History") },
            text = { Text("This will permanently remove all fetched records from this session.") },
            confirmButton = {
                TextButton(onClick = { history.clear(); showClearConfirm = false }) {
                    Text("Clear All", color = AppleColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = AppleColors.Accent)
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(14.dp)
        )
    }
}

// ── Apple Style TextField ────────────────────────────────────────────────────
@Composable
private fun AppleStyleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    singleLine: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppleColors.TextSecondary, fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = AppleColors.TextSecondary.copy(alpha = 0.5f)) },
            singleLine = singleLine,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = AppleColors.Background,
                unfocusedContainerColor = AppleColors.Background,
                cursorColor = AppleColors.Accent
            )
        )
    }
}

// ── Single Converter View ──────────────────────────────────────────────────
@Composable
fun SingleConverterView(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    preview: String,
    onPreviewChange: (String) -> Unit,
    isConverting: Boolean,
    onConvertClick: () -> Unit,
    annotatedMarkdown: AnnotatedString,
    wordCount: Int,
    previewScrollState: androidx.compose.foundation.ScrollState,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    context: android.content.Context
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Input Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    placeholder = { Text("https://example.com/article", color = AppleColors.TextSecondary.copy(alpha = 0.5f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = AppleColors.Background,
                        unfocusedContainerColor = AppleColors.Background,
                        cursorColor = AppleColors.Accent
                    ),
                    leadingIcon = {
                        Icon(Icons.Filled.Link, contentDescription = null, tint = AppleColors.Accent, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (urlInput.isNotEmpty()) {
                            IconButton(onClick = { onUrlChange("") }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp), tint = AppleColors.TextSecondary)
                            }
                        }
                    }
                )

                Button(
                    onClick = onConvertClick,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    enabled = urlInput.isNotBlank() && !isConverting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppleColors.Accent,
                        disabledContainerColor = AppleColors.Accent.copy(alpha = 0.3f)
                    )
                ) {
                    if (isConverting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.5.dp)
                    } else {
                        Text("Fetch & Convert", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Result Area
        AnimatedVisibility(
            visible = preview.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            modifier = Modifier.weight(1f)
        ) {
            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Markdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (wordCount > 0) {
                                Surface(shape = RoundedCornerShape(50), color = AppleColors.Accent.copy(alpha = 0.1f)) {
                                    Text("$wordCount words", style = MaterialTheme.typography.labelSmall, color = AppleColors.Accent, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = { clipboardManager.setText(AnnotatedString(preview)) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp), tint = AppleColors.Accent)
                            }
                            IconButton(onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, preview) }
                                context.startActivity(Intent.createChooser(intent, "Share"))
                            }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Share, contentDescription = "Share", modifier = Modifier.size(18.dp), tint = AppleColors.Accent)
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = AppleColors.TextSecondary.copy(alpha = 0.1f))
                    SelectionContainer {
                        Text(
                            text = annotatedMarkdown,
                            modifier = Modifier.fillMaxWidth().verticalScroll(previewScrollState).padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 22.sp
                        )
                    }
                }
            }
        }

        if (preview.isEmpty() && !isConverting) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(48.dp), tint = AppleColors.TextSecondary.copy(alpha = 0.2f))
                    Text("Enter a URL to begin", color = AppleColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// ── Batch Converter View ──────────────────────────────────────────────────
@Composable
fun BatchConverterView(
    batchInput: String,
    onBatchInputChange: (String) -> Unit,
    batchQueue: List<BatchItem>,
    isRunning: Boolean,
    onAddClick: () -> Unit,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit,
    onClearClick: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onViewItem: (BatchItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = batchInput,
                    onValueChange = onBatchInputChange,
                    placeholder = { Text("Paste URLs (one per line)", color = AppleColors.TextSecondary.copy(alpha = 0.5f)) },
                    modifier = Modifier.fillMaxWidth().height(100.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = AppleColors.Background,
                        unfocusedContainerColor = AppleColors.Background,
                        cursorColor = AppleColors.Accent
                    )
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAddClick,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        enabled = batchInput.isNotBlank() && !isRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppleColors.Accent.copy(alpha = 0.1f),
                            contentColor = AppleColors.Accent
                        )
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add", fontWeight = FontWeight.Bold)
                    }
                    
                    Button(
                        onClick = if (isRunning) onStopClick else onStartClick,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        enabled = batchQueue.any { it.status == BatchStatus.PENDING || it.status == BatchStatus.FAILED } || isRunning,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRunning) AppleColors.Error else AppleColors.Accent,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(if (isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isRunning) "Stop" else "Process All", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Queue (${batchQueue.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (batchQueue.isNotEmpty() && !isRunning) {
                TextButton(onClick = onClearClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) {
                    Text("Clear All", fontSize = 13.sp, color = AppleColors.Error, fontWeight = FontWeight.Bold)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(batchQueue, key = { it.id }) { item ->
                BatchQueueItem(item, onRemove = { onRemoveItem(item.id) }, onView = { onViewItem(item) })
            }
        }
    }
}

@Composable
fun BatchQueueItem(item: BatchItem, onRemove: () -> Unit, onView: () -> Unit) {
    val statusColor by animateColorAsState(
        when (item.status) {
            BatchStatus.SUCCESS -> AppleColors.Accent.copy(alpha = 0.05f)
            BatchStatus.FAILED -> AppleColors.Error.copy(alpha = 0.05f)
            BatchStatus.RUNNING -> AppleColors.Accent.copy(alpha = 0.1f)
            else -> Color.White
        }
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = statusColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                when (item.status) {
                    BatchStatus.PENDING -> Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp), tint = AppleColors.TextSecondary.copy(alpha = 0.4f))
                    BatchStatus.RUNNING -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AppleColors.Accent)
                    BatchStatus.SUCCESS -> Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF34C759))
                    BatchStatus.FAILED -> Icon(Icons.Filled.Error, contentDescription = null, modifier = Modifier.size(18.dp), tint = AppleColors.Error)
                }
            }
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.url,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                    color = AppleColors.TextPrimary
                )
                if (item.status == BatchStatus.SUCCESS) {
                    Text("${item.wordCount} words", style = MaterialTheme.typography.labelSmall, color = AppleColors.Accent)
                } else if (item.status == BatchStatus.FAILED) {
                    Text(item.error ?: "Failed", style = MaterialTheme.typography.labelSmall, color = AppleColors.Error)
                }
            }

            if (item.status == BatchStatus.SUCCESS) {
                IconButton(onClick = onView, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "View", modifier = Modifier.size(16.dp), tint = AppleColors.Accent)
                }
            }
            
            if (item.status != BatchStatus.RUNNING) {
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Clear, contentDescription = "Remove", modifier = Modifier.size(16.dp), tint = AppleColors.TextSecondary)
                }
            }
        }
    }
}

// ── History item ──────────────────────────────────────────────────────────────
@Composable
private fun HistoryItem(
    record: UrlFetchRecord,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit
) {
    val wordCount = remember(record.markdown) {
        record.markdown.trim().split("\\s+".toRegex()).size
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = record.url.removePrefix("https://").removePrefix("http://").trimEnd('/'),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = AppleColors.TextPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = timestampFmt.format(Date(record.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppleColors.TextSecondary
                )
                Text(text = "·", color = AppleColors.TextSecondary)
                Text(
                    text = "$wordCount words",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppleColors.Accent
                )
            }
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp), tint = AppleColors.Accent)
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp), tint = AppleColors.Error.copy(alpha = 0.7f))
        }
    }
}

// ── Settings toggle row ───────────────────────────────────────────────────────
@Composable
private fun SettingsToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = AppleColors.TextPrimary)
            Text(description, style = MaterialTheme.typography.labelSmall, color = AppleColors.TextSecondary)
        }
        Switch(
            checked = checked, 
            onCheckedChange = onCheckedChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AppleColors.Accent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = AppleColors.InputBackground,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

// ── Markdown colour coding ────────────────────────────────────────────────────
private fun buildAnnotatedMarkdown(text: String, colors: ColorScheme): AnnotatedString =
    buildAnnotatedString {
        val lines = text.lines()
        lines.forEachIndexed { index, line ->
            when {
                line.startsWith("# ") -> withStyle(
                    SpanStyle(color = AppleColors.Accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                ) { append(line) }
                line.startsWith("## ") -> withStyle(
                    SpanStyle(color = AppleColors.Accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                ) { append(line) }
                line.startsWith("#") -> withStyle(
                    SpanStyle(color = AppleColors.Accent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                ) { append(line) }
                line.startsWith("```") -> withStyle(
                    SpanStyle(color = AppleColors.TextSecondary, fontFamily = FontFamily.Monospace, background = AppleColors.InputBackground.copy(alpha = 0.5f))
                ) { append(line) }
                line.startsWith("    ") && line.isNotBlank() -> withStyle(
                    SpanStyle(color = AppleColors.TextSecondary, fontFamily = FontFamily.Monospace, background = AppleColors.InputBackground.copy(alpha = 0.3f))
                ) { append(line) }
                line.startsWith("> ") -> withStyle(
                    SpanStyle(color = AppleColors.TextSecondary, fontStyle = FontStyle.Italic)
                ) { append(line) }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ") ->
                    withStyle(SpanStyle(color = AppleColors.TextSecondary)) { append(line) }
                line.matches(Regex("^\\d+\\.\\s.*")) ->
                    withStyle(SpanStyle(color = AppleColors.TextSecondary)) { append(line) }
                line.matches(Regex("^[-*_]{3,}$")) ->
                    withStyle(SpanStyle(color = AppleColors.InputBackground)) { append(line) }
                else -> withStyle(SpanStyle(color = AppleColors.TextPrimary)) { append(line) }
            }
            if (index < lines.lastIndex) append('\n')
        }
    }

// ── Fetch logic ───────────────────────────────────────────────────────────────
private suspend fun performSingleFetch(
    context: Context,
    url: String,
    htmlConverter: FlexmarkHtmlConverter,
    apiGson: Gson,
    cleanContent: Boolean,
    includeTags: String,
    excludeTags: String,
    waitSeconds: Float,
    onStart: suspend () -> Unit,
    onSuccess: suspend (String) -> Unit,
    onFailure: suspend (Throwable) -> Unit,
    onComplete: suspend () -> Unit
) {
    onStart()
    try {
        val markdown = fetchMarkdown(
            context = context,
            converter = htmlConverter,
            gson = apiGson,
            url = url,
            clean = cleanContent,
            includeTags = includeTags,
            excludeTags = excludeTags,
            waitSeconds = waitSeconds
        )
        onSuccess(markdown)
    } catch (e: Exception) {
        onFailure(e)
    } finally {
        onComplete()
    }
}

private suspend fun fetchMarkdown(
    context: Context,
    converter: FlexmarkHtmlConverter,
    gson: Gson,
    url: String,
    clean: Boolean,
    includeTags: String,
    excludeTags: String,
    waitSeconds: Float
): String {
    val html = fetchHtmlWithWebView(context, url, waitSeconds, gson)
    if (html.isBlank()) throw RuntimeException("Empty response from page")

    return withContext(Dispatchers.IO) {
        val document = Jsoup.parse(html)
        sanitizeDocument(document, clean, includeTags, excludeTags)
        val bodyHtml = document.body()?.html() ?: throw RuntimeException("No content found")
        val markdown = converter.convert(bodyHtml) ?: throw RuntimeException("Conversion failed")
        if (markdown.isBlank()) throw RuntimeException("Content was empty after filtering")
        markdown
    }
}

private suspend fun fetchHtmlWithWebView(
    context: Context,
    url: String,
    waitSeconds: Float,
    gson: Gson
): String = withContext(Dispatchers.Main) {
    suspendCancellableCoroutine { cont ->
        val webViewScope = CoroutineScope(Dispatchers.Main.immediate)
        val webView = WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            // Standard mobile user agent to avoid some anti-bot measures
            settings.userAgentString = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
        }
        val timeoutMs = (waitSeconds * 1000L).toLong().coerceAtLeast(2000L)
        var fetchJob: Job? = null

        fun scheduleCapture() {
            fetchJob?.cancel()
            fetchJob = webViewScope.launch {
                delay(timeoutMs)
                webView.evaluateJavascript(
                    "(function(){return document.documentElement.outerHTML;})()"
                ) { result ->
                    try {
                        val html = if (!result.isNullOrBlank() && result != "null") {
                            gson.fromJson(result, String::class.java) ?: ""
                        } else ""
                        if (!cont.isCompleted) cont.resume(html) {}
                    } catch (e: Exception) {
                        if (!cont.isCompleted) cont.resumeWithException(e)
                    } finally {
                        webView.stopLoading()
                        webView.destroy()
                    }
                }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) { scheduleCapture() }
            override fun onReceivedError(
                view: WebView?, errorCode: Int, description: String?, failingUrl: String?
            ) {
                if (!cont.isCompleted) {
                    val errorMsg = when (errorCode) {
                        ERROR_HOST_LOOKUP, ERROR_CONNECT, ERROR_TIMEOUT -> 
                            "Connection error: The site is unreachable. Please check your internet."
                        else -> "Could not load page ($errorCode)"
                    }
                    cont.resumeWithException(RuntimeException(errorMsg))
                }
                fetchJob?.cancel()
                webView.stopLoading()
                webView.destroy()
            }
        }

        try {
            webView.loadUrl(url)
        } catch (e: Exception) {
            if (!cont.isCompleted) cont.resumeWithException(e)
            webView.destroy()
        }
        
        cont.invokeOnCancellation {
            fetchJob?.cancel()
            webView.stopLoading()
            webView.destroy()
        }
    }
}

private fun sanitizeDocument(
    document: org.jsoup.nodes.Document,
    clean: Boolean,
    includeTags: String,
    excludeTags: String
) {
    if (clean) document.select("script,style,meta,noscript,link").remove()

    excludeTags.split(',')
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .forEach { document.select(it).remove() }

    val includeList = includeTags.split(',')
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }

    if (includeList.isNotEmpty()) {
        val anyPresent = includeList.any { document.select(it).isNotEmpty() }
        if (!anyPresent) return

        val toUnwrap = document.select("*")
            .filter { el ->
                val tag = el.tagName().lowercase()
                tag !in STRUCTURAL_TAGS && tag !in includeList
            }
            .reversed()

        for (el in toUnwrap) {
            if (el.parent() != null) el.unwrap()
        }
    }
}