package com.ollamachat.ui.screens.urlconverter

import android.content.Context
import android.content.Intent
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val viewportOptions = listOf("Mobile", "Tablet", "Desktop")
private val STRUCTURAL_TAGS = setOf("html", "head", "body")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlConverterScreen(
    onInsertIntoChat: (String) -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val htmlConverter = remember { FlexmarkHtmlConverter.builder().build() }
    val apiGson = remember { Gson() }
    val settingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showSettings by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var cleanContent by remember { mutableStateOf(true) }
    var removeImages by remember { mutableStateOf(false) }
    var removeLinks by remember { mutableStateOf(false) }
    var waitSeconds by remember { mutableStateOf(2f) }
    var viewport by remember { mutableStateOf(viewportOptions.first()) }
    var includeTags by remember { mutableStateOf("article,main,section") }
    var excludeTags by remember { mutableStateOf("nav,footer,aside") }
    var preview by remember { mutableStateOf("") }
    var isConverting by remember { mutableStateOf(false) }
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "URL to Markdown",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            // URL input
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Webpage URL") },
                placeholder = { Text("https://example.com/article") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            )

            // Fetch button
            Button(
                onClick = {
                    scope.launch {
                        isConverting = true
                        snackbarHostState.currentSnackbarData?.dismiss()
                        runCatching {
                            fetchMarkdown(
                                context = context,
                                converter = htmlConverter,
                                gson = apiGson,
                                url = url,
                                clean = cleanContent,
                                includeTags = includeTags,
                                excludeTags = excludeTags,
                                waitSeconds = waitSeconds
                            )
                        }.onSuccess { markdown ->
                            preview = markdown
                            onInsertIntoChat(markdown)
                        }.onFailure { error ->
                            snackbarHostState.showSnackbar(error.message ?: "Failed to fetch")
                        }
                        isConverting = false
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = url.isNotBlank() && !isConverting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                if (isConverting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Fetching\u2026", fontWeight = FontWeight.Medium)
                } else {
                    Text("Fetch & Convert", fontWeight = FontWeight.Medium, fontSize = 15.sp)
                }
            }

            // Animated progress bar
            AnimatedVisibility(visible = isConverting) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            // Markdown result card — full width, fills remaining space, scrollable
            AnimatedVisibility(
                visible = preview.isNotEmpty(),
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 4 }),
                exit = fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Card(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {

                        // Header: title + word count chip + action icons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Markdown",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (wordCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            "$wordCount words",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Row {
                                IconButton(onClick = {
                                    clipboardManager.setText(AnnotatedString(preview))
                                }) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy to clipboard",
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, preview)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Markdown"))
                                }) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = "Share",
                                        modifier = Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Divider(
                            modifier = Modifier.padding(horizontal = 1.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        // Scrollable, selectable, colour-coded markdown text
                        SelectionContainer {
                            Text(
                                text = annotatedMarkdown,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(previewScrollState)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }
            }

            // Empty state
            if (preview.isEmpty() && !isConverting) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(20.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Enter a URL and tap Fetch",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "The page will be converted to clean Markdown",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }

    // Settings bottom sheet
    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = settingsSheetState,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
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
                    fontWeight = FontWeight.SemiBold
                )

                // Toggle options card (iOS grouped style)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsToggleRow(
                            label = "Clean content",
                            description = "Remove scripts, styles & metadata",
                            checked = cleanContent,
                            onCheckedChange = { cleanContent = it }
                        )
                        Divider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        SettingsToggleRow(
                            label = "Remove images",
                            description = "Strip all image tags",
                            checked = removeImages,
                            onCheckedChange = { removeImages = it }
                        )
                        Divider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        SettingsToggleRow(
                            label = "Remove links",
                            description = "Strip all hyperlinks",
                            checked = removeLinks,
                            onCheckedChange = { removeLinks = it }
                        )
                    }
                }

                // Wait time slider
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Wait for JavaScript",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                "${waitSeconds.toInt()}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Slider(
                        value = waitSeconds,
                        onValueChange = { waitSeconds = it },
                        valueRange = 0f..10f,
                        steps = 9,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                        Text("10s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    }
                }

                // Viewport dropdown
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Viewport",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                    ExposedDropdownMenuBox(
                        expanded = showViewportDropdown,
                        onExpandedChange = { showViewportDropdown = !showViewportDropdown },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = viewport,
                            onValueChange = {},
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showViewportDropdown) },
                            readOnly = true,
                            colors = ExposedDropdownMenuDefaults.textFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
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
                }

                // Tag filters
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Tag Filters",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                    OutlinedTextField(
                        value = includeTags,
                        onValueChange = { includeTags = it },
                        label = { Text("Include tags") },
                        placeholder = { Text("article, main, section") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = excludeTags,
                        onValueChange = { excludeTags = it },
                        label = { Text("Exclude tags") },
                        placeholder = { Text("nav, footer, aside") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                // Done button
                Button(
                    onClick = { showSettings = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Done", fontWeight = FontWeight.Medium, fontSize = 15.sp)
                }
            }
        }
    }
}

// iOS-style settings row with Switch
@Composable
private fun SettingsToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

// Markdown syntax colour coding
private fun buildAnnotatedMarkdown(text: String, colors: ColorScheme): AnnotatedString =
    buildAnnotatedString {
        val lines = text.lines()
        lines.forEachIndexed { index, line ->
            when {
                line.startsWith("# ") -> withStyle(
                    SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                ) { append(line) }
                line.startsWith("## ") -> withStyle(
                    SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                ) { append(line) }
                line.startsWith("#") -> withStyle(
                    SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                ) { append(line) }
                line.startsWith("```") -> withStyle(
                    SpanStyle(
                        color = colors.tertiary,
                        fontFamily = FontFamily.Monospace,
                        background = colors.tertiaryContainer.copy(alpha = 0.35f)
                    )
                ) { append(line) }
                line.startsWith("    ") && line.isNotBlank() -> withStyle(
                    SpanStyle(
                        color = colors.tertiary,
                        fontFamily = FontFamily.Monospace,
                        background = colors.tertiaryContainer.copy(alpha = 0.20f)
                    )
                ) { append(line) }
                line.startsWith("> ") -> withStyle(
                    SpanStyle(color = colors.secondary, fontStyle = FontStyle.Italic)
                ) { append(line) }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ") -> withStyle(
                    SpanStyle(color = colors.secondary)
                ) { append(line) }
                line.matches(Regex("^\\d+\\.\\s.*")) -> withStyle(
                    SpanStyle(color = colors.secondary)
                ) { append(line) }
                line.matches(Regex("^[-*_]{3,}$")) -> withStyle(
                    SpanStyle(color = colors.outline)
                ) { append(line) }
                else -> withStyle(SpanStyle(color = colors.onSurface)) { append(line) }
            }
            if (index < lines.lastIndex) append('\n')
        }
    }

// Data fetching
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
    if (html.isBlank()) throw RuntimeException("Empty HTML received from WebView")

    return withContext(Dispatchers.IO) {
        val document = Jsoup.parse(html)
        sanitizeDocument(document, clean, includeTags, excludeTags)
        val bodyHtml = document.body()?.html()
            ?: throw RuntimeException("No body element in HTML")
        val markdown = converter.convert(bodyHtml)
            ?: throw RuntimeException("Markdown conversion returned null")
        if (markdown.isBlank()) throw RuntimeException("Page content was empty after filtering")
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
                        if (html.isBlank()) throw RuntimeException("Failed to fetch HTML – empty response")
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
                    cont.resumeWithException(RuntimeException("Failed to load page: $description"))
                }
                fetchJob?.cancel()
                webView.stopLoading()
                webView.destroy()
            }
        }

        webView.loadUrl(url)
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
    if (clean) {
        document.select("script,style,meta,noscript,link").remove()
    }

    excludeTags.split(',')
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .forEach { document.select(it).remove() }

    val includeList = includeTags.split(',')
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }

    if (includeList.isNotEmpty()) {
        // Fall back to full body if none of the requested tags exist in this page
        val anyPresent = includeList.any { document.select(it).isNotEmpty() }
        if (!anyPresent) return

        // Process bottom-up so children are handled before parents, preventing
        // parent.unwrap() from orphaning children and causing NPE in Jsoup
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