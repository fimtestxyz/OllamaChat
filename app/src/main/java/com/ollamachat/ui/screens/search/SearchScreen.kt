package com.ollamachat.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch

private val RESULT_LIMIT_OPTIONS = listOf(3, 5, 6, 8, 10, 15, 20)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state        by viewModel.state.collectAsState()
    val clipboard    = LocalClipboardManager.current
    val snackbar     = remember { SnackbarHostState() }
    val scope        = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SnackbarHost(hostState = snackbar)

        // ── Search bar ────────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value          = state.query,
                onValueChange  = { viewModel.onQueryChange(it) },
                modifier       = Modifier.weight(1f),
                label          = { Text("Search keyword") },
                shape          = RoundedCornerShape(12.dp),
                singleLine     = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    viewModel.search(); focusManager.clearFocus()
                }),
                trailingIcon = {
                    IconButton(onClick = { viewModel.search(); focusManager.clearFocus() }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search")
                    }
                },
                colors = OutlinedTextFieldDefaults.colors()
            )
            Button(onClick = { viewModel.search(); focusManager.clearFocus() }) {
                Text("Search")
            }
        }

        // ── Top-N picker ──────────────────────────────────────────────────────
        TopNPicker(
            selected  = state.resultLimit,
            options   = RESULT_LIMIT_OPTIONS,
            onSelect  = { viewModel.onResultLimitChange(it) }
        )

        // ── Status row ────────────────────────────────────────────────────────
        when {
            state.isSearching -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            state.hasSearched && state.results.isEmpty() ->
                Text(
                    "No results found for \"${state.query}\"",
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style    = MaterialTheme.typography.bodyMedium
                )
        }

        // ── Results list — weight(1f) makes it fill remaining space and scroll ─
        LazyColumn(
            modifier            = Modifier
                .fillMaxWidth()
                .weight(1f),        // ← KEY: lets the Column measure correctly
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(state.results) { index, result ->
                ResultCard(
                    index    = index,
                    result   = result,
                    onCopy   = { text ->
                        clipboard.setText(AnnotatedString(text))
                        scope.launch { snackbar.showSnackbar("Copied markdown") }
                    }
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Top-N dropdown
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopNPicker(
    selected : Int,
    options  : List<Int>,
    onSelect : (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        verticalAlignment    = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "Top results:",
            style = MaterialTheme.typography.bodyMedium
        )
        ExposedDropdownMenuBox(
            expanded        = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value         = selected.toString(),
                onValueChange = {},
                readOnly      = true,
                modifier      = Modifier.menuAnchor(),
                trailingIcon  = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                shape         = RoundedCornerShape(10.dp),
                colors        = OutlinedTextFieldDefaults.colors(),
                singleLine    = true
            )
            ExposedDropdownMenu(
                expanded        = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { n ->
                    DropdownMenuItem(
                        text    = { Text("$n") },
                        onClick = { onSelect(n); expanded = false }
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Individual result card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ResultCard(
    index  : Int,
    result : SearchResult,
    onCopy : (String) -> Unit
) {
    Card(
        shape     = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier  = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier  = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "#${index + 1}  ${result.title}",
                fontWeight = FontWeight.SemiBold,
                maxLines   = 2,
                overflow   = TextOverflow.Ellipsis
            )
            Text(
                result.url,
                style    = MaterialTheme.typography.bodySmall,
                color    = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            result.snippet?.let {
                Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }

            if (result.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            result.markdown?.let { markdown ->
                Text(
                    AnnotatedString(markdown),
                    style    = MaterialTheme.typography.bodySmall,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis
                )
                Button(onClick = { onCopy(markdown) }) {
                    Text("Copy Markdown")
                }
            }

            result.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}