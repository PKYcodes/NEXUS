package com.nexus.attendance.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.nexus.attendance.domain.model.ThemeMode

@Immutable
data class NexusGlassColors(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orbCyan: Color,
    val orbViolet: Color,
    val orbBlue: Color,
    val glassFill: Color,
    val glassElevated: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentCyan: Color,
    val accentViolet: Color,
    val statusSuccess: Color,
    val statusWarning: Color,
    val statusAmber: Color,
    val navBarFill: Color,
    val divider: Color
)

private val DarkGlassColors = NexusGlassColors(
    isDark = true,
    bgTop = NexusDeepNavy,
    bgMid = Color(0xFF0E173B),
    bgBottom = Color(0xFF131438),
    orbCyan = NexusCyan.copy(alpha = 0.16f),
    orbViolet = NexusViolet.copy(alpha = 0.22f),
    orbBlue = NexusSecondaryBlue.copy(alpha = 0.55f),
    glassFill = NexusDarkGlassFill,
    glassElevated = NexusDarkGlassElevated,
    glassBorderTop = NexusDarkGlassBorderTop,
    glassBorderBottom = NexusDarkGlassBorderBottom,
    textPrimary = NexusDarkTextPrimary,
    textSecondary = NexusDarkTextSecondary,
    textMuted = NexusDarkTextMuted,
    accentCyan = NexusCyan,
    accentViolet = NexusViolet,
    statusSuccess = NexusMint,
    statusWarning = NexusCoral,
    statusAmber = NexusAmber,
    navBarFill = Color(0xCC101A40),
    divider = Color(0x26FFFFFF)
)

private val LightGlassColors = NexusGlassColors(
    isDark = false,
    bgTop = NexusLightBgTop,
    bgMid = NexusLightBgMid,
    bgBottom = NexusLightBgBottom,
    orbCyan = NexusCyan.copy(alpha = 0.32f),
    orbViolet = NexusViolet.copy(alpha = 0.22f),
    orbBlue = Color(0xFFBDD4FF).copy(alpha = 0.45f),
    glassFill = NexusLightGlassFill,
    glassElevated = NexusLightGlassElevated,
    glassBorderTop = NexusLightGlassBorderTop,
    glassBorderBottom = NexusLightGlassBorderBottom,
    textPrimary = NexusLightTextPrimary,
    textSecondary = NexusLightTextSecondary,
    textMuted = NexusLightTextMuted,
    accentCyan = NexusLightCyanAccent,
    accentViolet = NexusLightVioletAccent,
    statusSuccess = NexusLightMintAccent,
    statusWarning = NexusLightCoralAccent,
    statusAmber = NexusLightAmberAccent,
    navBarFill = Color(0xE6FFFFFF),
    divider = Color(0x1F0B1538)
)

val LocalNexusGlassColors = staticCompositionLocalOf { DarkGlassColors }

private val DarkMaterialColorScheme = darkColorScheme(
    primary = NexusCyan,
    onPrimary = NexusDeepNavy,
    secondary = NexusViolet,
    onSecondary = NexusDeepNavy,
    tertiary = NexusMint,
    onTertiary = NexusDeepNavy,
    background = NexusDeepNavy,
    onBackground = NexusWhite,
    surface = NexusDarkSurface,
    onSurface = NexusWhite,
    surfaceVariant = NexusSecondaryBlue,
    onSurfaceVariant = NexusDarkTextSecondary,
    error = NexusCoral,
    onError = NexusDeepNavy
)

private val LightMaterialColorScheme = lightColorScheme(
    primary = NexusLightVioletAccent,
    onPrimary = NexusWhite,
    secondary = NexusLightCyanAccent,
    onSecondary = NexusWhite,
    tertiary = NexusLightMintAccent,
    onTertiary = NexusWhite,
    background = NexusLightBgTop,
    onBackground = NexusLightTextPrimary,
    surface = NexusWhite,
    onSurface = NexusLightTextPrimary,
    surfaceVariant = NexusLightBgMid,
    onSurfaceVariant = NexusLightTextSecondary,
    error = NexusLightCoralAccent,
    onError = NexusWhite
)

object NexusTheme {
    val glass: NexusGlassColors
        @Composable get() = LocalNexusGlassColors.current
}

@Composable
fun NexusAppTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) DarkMaterialColorScheme else LightMaterialColorScheme
    val glassColors = if (isDark) DarkGlassColors else LightGlassColors

    CompositionLocalProvider(LocalNexusGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexusTypography,
            content = content
        )
    }
}
