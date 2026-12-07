package com.example.minimallauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LauncherColorScheme = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF0F172A),
    secondary = Color(0xFF6EE7B7),
    onSecondary = Color(0xFF064E3B),
    surface = Color(0xEB111827),
    onSurface = Color(0xFFF9FAFB),
    surfaceVariant = Color(0xCC1F2937),
    onSurfaceVariant = Color(0xFFD1D5DB),
    background = Color.Transparent,
    onBackground = Color(0xFFF9FAFB),
    outline = Color(0x4DFFFFFF)
)

@Composable
fun MinimalLauncherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LauncherColorScheme,
        content = content
    )
}
