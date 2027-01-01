package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val PixelCameraColorScheme = darkColorScheme(
    primary = PixelIceBlue,
    onPrimary = PixelOnIceBlue,
    primaryContainer = PixelSkyContainer,
    onPrimaryContainer = PixelTextPrimary,
    secondary = PixelMacroTeal,
    onSecondary = PixelMacroContainer,
    secondaryContainer = PixelMacroContainer,
    onSecondaryContainer = PixelMacroTeal,
    tertiary = PixelAmber,
    onTertiary = PixelVoidBlack,
    background = PixelVoidBlack,
    onBackground = PixelTextPrimary,
    surface = PixelObsidianBg,
    onSurface = PixelTextPrimary,
    surfaceVariant = PixelSurfaceContainer,
    onSurfaceVariant = PixelTextSecondary,
    surfaceContainerLowest = PixelVoidBlack,
    surfaceContainerLow = PixelSurfaceLow,
    surfaceContainer = PixelSurfaceContainer,
    surfaceContainerHigh = PixelSurfaceHigh,
    surfaceContainerHighest = PixelSurfaceHighest,
    outline = PixelOutline,
    outlineVariant = PixelGlassBorder,
    error = PixelCrimsonSoft,
    onError = PixelVoidBlack,
)

private val PixelCameraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun PixelCamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PixelCameraColorScheme,
        typography = Typography,
        shapes = PixelCameraShapes,
        content = content,
    )
}
