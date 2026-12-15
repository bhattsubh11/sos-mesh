package com.sosmesh.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Colors are named here once so every screen uses the same red.
val SosRed = Color(0xFFD32F2F)

// Why a fixed light scheme: in an emergency we want predictable, high-contrast visuals,
// not colors that change with the phone's wallpaper (dynamic color).
private val AppColors = lightColorScheme(
    primary = SosRed,
    onPrimary = Color.White,
)

@Composable
fun SosMeshTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, content = content)
}
