package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SmartHzDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = AmoledBlack,
    primaryContainer = CyanDeep,
    onPrimaryContainer = ElectricCyan,
    secondary = EmeraldGlow,
    onSecondary = AmoledBlack,
    secondaryContainer = EmeraldMuted,
    onSecondaryContainer = EmeraldGlow,
    tertiary = Mode60Accent,
    onTertiary = AmoledBlack,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = GlassCardSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassCardElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = GlassCardSubtle,
    surfaceContainer = GlassCardSurface,
    surfaceContainerHigh = GlassCardElevated,
    outline = GlassBorder,
    outlineVariant = GlassBorderStrong,
    error = StatusError,
    onError = AmoledBlack,
    errorContainer = StatusErrorMuted,
    onErrorContainer = StatusError
)

private val SmartHzShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/**
 * Intentionally pitch-black AMOLED dark theme for hardware display utility ergonomics.
 */
@Composable
fun SmartHzTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SmartHzDarkColorScheme,
        typography = AppTypography,
        shapes = SmartHzShapes,
        content = content
    )
}
