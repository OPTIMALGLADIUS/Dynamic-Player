package com.optimalgladius.dynamicplayer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5CE1C2),
    onPrimary = Color(0xFF04241D),
    secondary = Color(0xFF8FB4FF),
    background = Color(0xFF0A0E13),
    onBackground = Color(0xFFE6F0F5),
    surface = Color(0xFF111A24),
    onSurface = Color(0xFFE6F0F5),
    surfaceVariant = Color(0xFF1A2632),
    onSurfaceVariant = Color(0xFFB8C7D3),
    error = Color(0xFFFF8A80),
    errorContainer = Color(0xFF3A1513),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun DynamicPlayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content,
    )
}
