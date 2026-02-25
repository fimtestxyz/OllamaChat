package com.ollamachat.ui.screens.models

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.ui.components.ConnectionStatusIndicator
import com.ollamachat.ui.components.ModelCard
import com.ollamachat.ui.components.PullableModelCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelsScreen(
    viewModel: ModelsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ConnectionStatusIndicator(modifier = Modifier.padding(start = 8.dp))
                    }
                },
                title = {
                    Text(
                        text = "Models",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = {
                        viewModel.testConnection()
                        viewModel.loadModels()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(paddingValues)
        ) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.connectionStatus is ConnectionResult.Error -> {
                    ConnectionError(
                        message = (uiState.connectionStatus as ConnectionResult.Error).message,
                        onRetry = { viewModel.testConnection() },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Custom model pull section
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Pull model by name",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = uiState.customModelName,
                                    onValueChange = { viewModel.onCustomModelNameChange(it) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    label = { Text("e.g. qwen3:latest, glm-4.6:cloud") },
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                val isPullingThis = uiState.isPulling == uiState.customModelName.trim()
                                Button(
                                    onClick = { viewModel.pullCustomModel() },
                                    enabled = uiState.customModelName.isNotBlank() && uiState.isPulling == null
                                ) {
                                    if (isPullingThis) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .height(16.dp)
                                                .padding(end = 8.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text("Pulling…")
                                    } else {
                                        Text("Pull Model")
                                    }
                                }
                            }
                        }
                        // Connection status
                        item {
                            ConnectionStatusCard(
                                status = uiState.connectionStatus,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Installed models section
                        if (uiState.installedModels.isNotEmpty()) {
                            item {
                                SectionHeader(title = "Installed (${uiState.installedModels.size})")
                            }

                            items(
                                items = uiState.installedModels,
                                key = { it.name }
                            ) { model ->
                                ModelCard(
                                    model = model,
                                    onPull = { viewModel.pullModel(model.name) },
                                    onDelete = { viewModel.deleteModel(model.name) },
                                    isDeleting = uiState.deletingModelName == model.name
                                )
                            }
                        }

                        // Available models section
                        item {
                            Spacer(modifier = Modifier.padding(8.dp))
                            SectionHeader(title = "Available Models")
                        }

                        items(
                            items = uiState.availableModels.ifEmpty {
                                listOf(
                                    "llama3.2:latest",
                                    "llama3.2:1b",
                                    "llama3.1:latest",
                                    "mistral:latest",
                                    "gemma2:latest",
                                    "qwen2:latest"
                                )
                            },
                            key = { it }
                        ) { modelName ->
                            val isInstalled = uiState.installedModels.any { it.name == modelName }
                            val isPulling = uiState.isPulling == modelName
                            PullableModelCard(
                                name = modelName,
                                isInstalled = isInstalled,
                                onPull = { viewModel.pullModel(modelName) },
                                isPulling = isPulling
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun ConnectionStatusCard(
    status: ConnectionResult?,
    modifier: Modifier = Modifier
) {
    val (text, color) = when (status) {
        is ConnectionResult.Success -> "Connected to Ollama ${status.version}" to MaterialTheme.colorScheme.tertiary
        is ConnectionResult.Error -> "Connection failed: ${status.message}" to MaterialTheme.colorScheme.error
        null -> "Checking connection..." to MaterialTheme.colorScheme.outline
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = color
            )
        }
    }
}

@Composable
fun ConnectionError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.CloudOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(16.dp)
        )

        Text(
            text = "Cannot connect to Ollama",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error
        )

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )

        Text(
            text = "Make sure Ollama is running on your Mac Mini",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
