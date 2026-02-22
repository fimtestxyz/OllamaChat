package com.ollamachat.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    error = Error,
    onError = OnError,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
    background = Background,
    onBackground = OnBackground,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = OnSurfaceVariant,
    outline = Outline,
    outlineVariant = OutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline
)

private val TokyoNightColorScheme = darkColorScheme(
    primary = TokyoNightPrimary,
    onPrimary = TokyoNightOnPrimary,
    primaryContainer = TokyoNightPrimaryContainer,
    onPrimaryContainer = TokyoNightOnPrimaryContainer,
    secondary = TokyoNightSecondary,
    onSecondary = TokyoNightOnSecondary,
    secondaryContainer = TokyoNightSecondaryContainer,
    onSecondaryContainer = TokyoNightOnSecondaryContainer,
    tertiary = TokyoNightTertiary,
    onTertiary = TokyoNightOnTertiary,
    tertiaryContainer = TokyoNightTertiaryContainer,
    onTertiaryContainer = TokyoNightOnTertiaryContainer,
    error = TokyoNightError,
    onError = TokyoNightOnError,
    errorContainer = TokyoNightErrorContainer,
    onErrorContainer = TokyoNightOnErrorContainer,
    background = TokyoNightBackground,
    onBackground = TokyoNightOnBackground,
    surface = TokyoNightSurface,
    onSurface = TokyoNightOnSurface,
    surfaceVariant = TokyoNightSurfaceVariant,
    onSurfaceVariant = TokyoNightOnSurfaceVariant,
    outline = TokyoNightOutline,
    outlineVariant = TokyoNightOutlineVariant
)

enum class AppTheme {
    LIGHT,
    DARK,
    TOKYO_NIGHT
}

@Composable
fun OllamaChatTheme(
    theme: AppTheme = AppTheme.LIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = when (theme) {
        AppTheme.LIGHT -> LightColorScheme
        AppTheme.DARK -> DarkColorScheme
        AppTheme.TOKYO_NIGHT -> TokyoNightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
