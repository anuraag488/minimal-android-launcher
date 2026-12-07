package com.example.minimallauncher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LauncherColorScheme = darkColorScheme(
    primary = Color(0xFFE5E7EB),
    onPrimary = Color(0xFF111827),
    surface = Color(0xCC111827),
    onSurface = Color(0xFFF9FAFB),
    surfaceVariant = Color(0x991F2937),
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
