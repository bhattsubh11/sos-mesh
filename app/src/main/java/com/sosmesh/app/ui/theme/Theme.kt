package com.sosmesh.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Why a fixed light scheme: in an emergency we want predictable, high-contrast visuals,
// not colors that change with the phone's wallpaper (dynamic color).
private val AppColors = lightColorScheme(
    primary = SosRed,
    onPrimary = Color.White,
    primaryContainer = SosRedContainer,
    onPrimaryContainer = OnSosRedContainer,
    secondary = Ink,
    onSecondary = Color.White,
    secondaryContainer = InkContainer,
    onSecondaryContainer = Ink,
    background = SurfaceBase,
    onBackground = TextMain,
    surface = SurfaceBase,
    onSurface = TextMain,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainer = SurfaceGrey,
    outline = Outline,
    outlineVariant = OutlineSoft,
    error = SosRed,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp), // cards
    large = RoundedCornerShape(28.dp),  // big buttons
)

@Composable
fun SosMeshTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, typography = SosTypography, shapes = AppShapes, content = content)
}
