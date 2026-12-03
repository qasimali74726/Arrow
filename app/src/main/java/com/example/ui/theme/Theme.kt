package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode { DARK, LIGHT, SYSTEM }

private val ObsidianDarkScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF002028),
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = Color(0xFFB5F5FF),
    secondary = ElectricAmber,
    onSecondary = Color(0xFF281A00),
    secondaryContainer = ElectricAmberContainer,
    onSecondaryContainer = Color(0xFFFFE082),
    tertiary = NeonViolet,
    onTertiary = Color.White,
    tertiaryContainer = NeonVioletContainer,
    onTertiaryContainer = Color(0xFFE9D5FF),
    background = DarkBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = DarkOutline,
    error = CoralError,
    onError = Color.White
)

private val DaylightLightScheme = lightColorScheme(
    primary = DeepCyan,
    onPrimary = Color.White,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = Color(0xFF003350),
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = WarmAmberContainer,
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = DeepViolet,
    onTertiary = Color.White,
    tertiaryContainer = DeepVioletContainer,
    onTertiaryContainer = Color(0xFF2E1065),
    background = LightBackground,
    onBackground = Color(0xFF0F172A),
    surface = LightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    outline = LightOutline,
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val HighContrastDarkScheme = ObsidianDarkScheme.copy(
    primary = HighContrastCyan,
    secondary = HighContrastYellow,
    tertiary = HighContrastMagenta,
    background = Color.Black,
    surface = Color(0xFF090D16),
    outline = Color.White.copy(alpha = 0.7f)
)

private val HighContrastLightScheme = DaylightLightScheme.copy(
    primary = Color(0xFF003B73),
    secondary = Color(0xFFB45309),
    background = Color.White,
    surface = Color(0xFFF8FAFC),
    outline = Color.Black
)

val ArrowDriftShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ArrowDriftTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = when {
        highContrast && isDark -> HighContrastDarkScheme
        highContrast && !isDark -> HighContrastLightScheme
        isDark -> ObsidianDarkScheme
        else -> DaylightLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ArrowDriftTypography,
        shapes = ArrowDriftShapes,
        content = content
    )
}
