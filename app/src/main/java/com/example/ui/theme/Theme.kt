package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = StudioBlack,
    primaryContainer = NeonBlue,
    onPrimaryContainer = TextPrimary,
    secondary = NeonIce,
    onSecondary = StudioBlack,
    secondaryContainer = StudioGlassElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = TelemetryMint,
    onTertiary = StudioBlack,
    background = StudioBlack,
    onBackground = TextPrimary,
    surface = StudioNavyDeep,
    onSurface = TextPrimary,
    surfaceVariant = StudioNavySurface,
    onSurfaceVariant = TextSecondary,
    outline = SubtleBorder,
    outlineVariant = NeonBorder,
    error = ErrorCoral,
    onError = StudioBlack,
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun StudioTheme(
    isBengali: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioColorScheme,
        typography = buildStudioTypography(isBengali),
        shapes = StudioShapes,
        content = content
    )
}
