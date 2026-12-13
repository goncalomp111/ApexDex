package com.apexdex.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.apexdex.app.core.datastore.ThemeMode

@Immutable
data class ApexDexExtendedColors(
    val borderSubtle: Color,
    val surfaceSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentTelemetry: Color,
    val statusSuccess: Color,
    val statusWarning: Color,
    val statusError: Color,
    val isDark: Boolean
)

private val LightExtendedColors = ApexDexExtendedColors(
    borderSubtle = LightBorderSubtle,
    surfaceSecondary = LightSurfaceSecondary,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    accentTelemetry = LightAccentTelemetry,
    statusSuccess = StatusSuccess,
    statusWarning = StatusWarning,
    statusError = StatusError,
    isDark = false
)

private val DarkExtendedColors = ApexDexExtendedColors(
    borderSubtle = DarkBorderSubtle,
    surfaceSecondary = DarkSurfaceSecondary,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    accentTelemetry = DarkAccentTelemetry,
    statusSuccess = StatusSuccess,
    statusWarning = StatusWarning,
    statusError = StatusError,
    isDark = true
)

val LocalApexDexColors = staticCompositionLocalOf { LightExtendedColors }

private val LightMaterialColors = lightColorScheme(
    primary = LightAccentPrimary,
    onPrimary = Color.White,
    primaryContainer = LightSurfaceSecondary,
    onPrimaryContainer = LightTextPrimary,
    secondary = LightAccentTelemetry,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceSecondary,
    onSecondaryContainer = LightTextPrimary,
    background = LightBackgroundPrimary,
    onBackground = LightTextPrimary,
    surface = LightSurfaceCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSecondary,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightBackgroundPrimary,
    surfaceContainerLow = LightSurfaceSecondary,
    surfaceContainer = LightSurfaceSecondary,
    surfaceContainerHigh = LightSurfaceSecondary,
    surfaceContainerHighest = LightBorderSubtle,
    outline = LightBorderSubtle,
    outlineVariant = LightBorderSubtle,
    error = StatusError,
    onError = Color.White
)

private val DarkMaterialColors = darkColorScheme(
    primary = DarkAccentPrimary,
    onPrimary = Color.White,
    primaryContainer = DarkSurfaceSecondary,
    onPrimaryContainer = DarkTextPrimary,
    secondary = DarkAccentTelemetry,
    onSecondary = Color.White,
    secondaryContainer = DarkSurfaceSecondary,
    onSecondaryContainer = DarkTextPrimary,
    background = DarkBackgroundPrimary,
    onBackground = DarkTextPrimary,
    surface = DarkSurfaceCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceSecondary,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackgroundPrimary,
    surfaceContainerLow = DarkSurfaceCard,
    surfaceContainer = DarkSurfaceCard,
    surfaceContainerHigh = DarkSurfaceCard,
    surfaceContainerHighest = DarkBorderSubtle,
    outline = DarkBorderSubtle,
    outlineVariant = DarkBorderSubtle,
    error = StatusError,
    onError = Color.White
)

@Composable
fun ApexDexTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val materialScheme = if (useDark) DarkMaterialColors else LightMaterialColors
    val extendedColors = if (useDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalApexDexColors provides extendedColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = ApexDexTypography,
            shapes = ApexDexShapes,
            content = content
        )
    }
}

object ApexDexThemeTokens {
    val colors: ApexDexExtendedColors
        @Composable get() = LocalApexDexColors.current
}
