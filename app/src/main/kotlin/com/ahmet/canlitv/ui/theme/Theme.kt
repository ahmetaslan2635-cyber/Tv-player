package com.ahmet.canlitv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val Colors = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF00202E),
    background = Color(0xFF0B0F15),
    onBackground = Color(0xFFE8EDF3),
    surface = Color(0xFF161D28),
    onSurface = Color(0xFFE8EDF3),
    surfaceVariant = Color(0xFF222C3A),
    onSurfaceVariant = Color(0xFFB6C2D1),
)

@Composable
fun CanliTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
