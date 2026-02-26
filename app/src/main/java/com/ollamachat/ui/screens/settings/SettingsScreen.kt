package com.ollamachat.ui.screens.settings

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ollamachat.domain.model.ConnectionResult
import com.ollamachat.ui.components.ConnectionStatusIndicator
import com.ollamachat.ui.theme.AppTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onViewLogs: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var shouldShake by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.connectionStatus) {
        if (uiState.connectionStatus == null) {
            Toast.makeText(context, "Server connection status: Not tested", Toast.LENGTH_SHORT).show()
        } else if (uiState.connectionStatus is ConnectionResult.Error) {
            shouldShake = true
            delay(500)
            shouldShake = false
        }
    }

    Scaffold(
        topBar = {
// ... (rest of Scaffold stays similar, but I'll update the Badge and the Card)
            TopAppBar(
                navigationIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ConnectionStatusIndicator(modifier = Modifier.padding(start = 8.dp))
                    }
                },
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.showSettingsSaved) {
                SettingsSavedBanner(onDismiss = { viewModel.dismissSettingsSaved() })
            }
            // Transient error modal/banner for connection test failures
            uiState.transientError?.let { errorMessage ->
                ErrorModal(
                    message = errorMessage,
                    onDismiss = { viewModel.dismissTransientError() }
                )
            }
            // Server Section
            SectionCard(
                title = "Server",
                modifier = Modifier.shake(shouldShake)
            ) {
                OutlinedTextField(
                    value = uiState.serverUrl,
                    onValueChange = viewModel::onServerUrlChange,
                    label = { Text("Ollama Server URL") },
                    placeholder = { Text("http://localhost:11434") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null
                        )
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // ConnectionStatusBadge(status = uiState.connectionStatus)

                    Button(
                        onClick = { viewModel.saveAndTestConnectionAndLoadModels() },
                        enabled = !uiState.isTesting && !uiState.isLoadingModels && !uiState.isSaving
                    ) {
                        if (uiState.isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .height(16.dp)
                                    .padding(end = 8.dp),
                                strokeWidth = 2.dp
                            )
                        }
                        Text("Test & Load Models")
                    }
                }
            }

            // Model Section
            SectionCard(title = "Default Model") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = uiState.defaultModel,
                        onValueChange = {},
                        label = { Text("Model") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleModelDropdown() },
                        readOnly = true,
                        shape = RoundedCornerShape(14.dp),
                        trailingIcon = {
                            Row {
                                if (uiState.availableModels.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.refreshModels() }) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Refresh models"
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null
                                )
                            }
                        },
                        enabled = false,
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )

                    // Invisible clickable overlay
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clickable { viewModel.toggleModelDropdown() }
                    )

                    // Dropdown menu
                    DropdownMenu(
                        expanded = uiState.showModelDropdown,
                        onDismissRequest = { viewModel.dismissModelDropdown() },
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        if (uiState.isLoadingModels) {
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .height(16.dp)
                                                .padding(end = 8.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text("Loading models...")
                                    }
                                },
                                onClick = {}
                            )
                        } else if (uiState.availableModels.isEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "No models available. Test connection first!",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {}
                            )
                        } else {
                            uiState.availableModels.forEach { model ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = model,
                                                fontWeight = if (model == uiState.defaultModel) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            )
                                            if (model == uiState.defaultModel) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        viewModel.onDefaultModelChange(model)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Theme Section
            SectionCard(title = "Theme") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = getThemeDisplayName(uiState.selectedTheme),
                        onValueChange = {},
                        label = { Text("Theme") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleThemeDropdown() },
                        readOnly = true,
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null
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

                    // Invisible clickable overlay
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clickable { viewModel.toggleThemeDropdown() }
                    )

                    // Theme dropdown menu
                    DropdownMenu(
                        expanded = uiState.showThemeDropdown,
                        onDismissRequest = { viewModel.dismissThemeDropdown() },
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        ThemeOption.entries.forEach { themeOption ->
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = themeOption.icon,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .padding(end = 8.dp),
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = themeOption.displayName,
                                                fontWeight = if (uiState.selectedTheme == themeOption.theme) {
                                                    FontWeight.Bold
                                                } else {
                                                    FontWeight.Normal
                                                }
                                            )
                                        }
                                        if (uiState.selectedTheme == themeOption.theme) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    viewModel.onThemeChange(themeOption.theme)
                                }
                            )
                        }
                    }
                }

                // Theme preview
                Spacer(modifier = Modifier.height(8.dp))

                ThemePreview(selectedTheme = uiState.selectedTheme)
            }

            // System Prompt Section
            SectionCard(title = "System Prompt") {
                if (uiState.systemProfiles.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = uiState.systemProfiles.find { it.id == uiState.selectedProfileId }?.name
                                ?: "Custom / None",
                            onValueChange = {},
                            label = { Text("Profile") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleProfileDropdown() },
                            readOnly = true,
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Choose system prompt profile"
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
                                .clickable { viewModel.toggleProfileDropdown() }
                        )

                        DropdownMenu(
                            expanded = uiState.showProfileDropdown,
                            onDismissRequest = { viewModel.dismissProfileDropdown() },
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            uiState.systemProfiles.forEach { profile ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = profile.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (profile.id == uiState.selectedProfileId)
                                                    FontWeight.SemiBold else FontWeight.Normal
                                            )
                                            Text(
                                                text = profile.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = { viewModel.selectSystemProfile(profile.id) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = uiState.systemPrompt,
                    onValueChange = viewModel::onSystemPromptChange,
                    label = { Text("System Prompt") },
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("You are a helpful AI assistant.") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6
                )
            }

            // System Prompt Profiles YAML Section
            SectionCard(title = "System Prompt Profiles (YAML)") {
                Text(
                    text = "Edit the YAML below to customize available profiles. Use 'Save Settings' to apply changes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                OutlinedTextField(
                    value = uiState.systemPromptsYaml,
                    onValueChange = viewModel::onSystemPromptsYamlChange,
                    label = { Text("Profiles YAML") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    textStyle = MaterialTheme.typography.bodySmall,
                    minLines = 10
                )
            }

            // Temperature Section
            SectionCard(title = "Temperature") {
                Text(
                    text = String.format("%.1f", uiState.temperature),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Slider(
                    value = uiState.temperature,
                    onValueChange = viewModel::onTemperatureChange,
                    valueRange = 0f..2f,
                    steps = 18,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Lower = more focused, Higher = more creative",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = "Logging") {
                Button(
                    onClick = onViewLogs,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("View HTTP Logs")
                }
                Text(
                    text = "See the raw request/responses between the app and Ollama.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // Save Button
            Button(
                onClick = { viewModel.saveSettings() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isSaving
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .height(16.dp)
                            .padding(end = 8.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Text("Save Settings")
            }
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(12.dp))

            content()
        }
    }
}

@Composable
fun ConnectionStatusBadge(
    status: ConnectionResult?,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = status,
        transitionSpec = {
            (fadeIn(animationSpec = tween(300)) + scaleIn())
                .togetherWith(fadeOut(animationSpec = tween(300)) + scaleOut())
        },
        label = "ConnectionStatusBadgeAnimation"
    ) { targetStatus ->
        if (targetStatus == null) {
            Spacer(modifier = Modifier.size(0.dp))
        } else {
            val (icon, text, color) = when (targetStatus) {
                is ConnectionResult.Success -> Triple(
                    Icons.Default.Check,
                    "Connected (${targetStatus.version})",
                    MaterialTheme.colorScheme.tertiary
                )
                is ConnectionResult.Error -> Triple(
                    Icons.Default.Close,
                    "Failed: ${targetStatus.message}",
                    MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.padding(end = 4.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = color
                )
            }
        }
    }
}

@Composable
fun Modifier.shake(enabled: Boolean): Modifier {
    val transition = updateTransition(targetState = enabled, label = "shake")
    val shakeOffset by transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                keyframes {
                    durationMillis = 500
                    0f at 0
                    -10f at 50
                    10f at 100
                    -10f at 150
                    10f at 200
                    -10f at 250
                    10f at 300
                    -5f at 350
                    5f at 400
                    0f at 500
                }
            } else {
                tween(0)
            }
        },
        label = "shakeOffset"
    ) {
        0f
    }
    return this.offset(x = shakeOffset.dp)
}

@Composable
fun ThemePreview(
    selectedTheme: AppTheme,
    modifier: Modifier = Modifier
) {
    val previewColor = when (selectedTheme) {
        AppTheme.LIGHT -> MaterialTheme.colorScheme.primary
        AppTheme.DARK -> MaterialTheme.colorScheme.surfaceVariant
        AppTheme.TOKYO_NIGHT -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThemePreviewBubble(
            color = MaterialTheme.colorScheme.primary,
            label = "User"
        )
        ThemePreviewBubble(
            color = MaterialTheme.colorScheme.surfaceVariant,
            label = "AI"
        )
    }
}

@Composable
fun ThemePreviewBubble(
    color: androidx.compose.ui.graphics.Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(
                color = color,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (color == MaterialTheme.colorScheme.surfaceVariant) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onPrimary
            }
        )
    }
}

enum class ThemeOption(
    val theme: AppTheme,
    val displayName: String,
    val icon: ImageVector
) {
    LIGHT(AppTheme.LIGHT, "Bright", Icons.Default.WbSunny),
    DARK(AppTheme.DARK, "Dark", Icons.Default.DarkMode),
    TOKYO_NIGHT(AppTheme.TOKYO_NIGHT, "Tokyo Night", Icons.Default.Nightlight)
}

fun getThemeDisplayName(theme: AppTheme): String {
    return when (theme) {
        AppTheme.LIGHT -> "Bright"
        AppTheme.DARK -> "Dark"
        AppTheme.TOKYO_NIGHT -> "Tokyo Night"
    }
}
