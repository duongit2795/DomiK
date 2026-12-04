package com.domik.karaoke.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

object Palette {
    val background = Color(0xFF0E0B1A)
    val rail = Color(0xFF15112A)
    val surface = Color(0xFF221C3D)
    val surfaceFocused = Color(0xFF3A2F66)
    val primary = Color(0xFFFF3D7F)
    val accent = Color(0xFFFFC740)
    val textPrimary = Color(0xFFF5F3FF)
    val textSecondary = Color(0xFFB3ACD1)
}

@Composable
fun DomiKTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.primary,
            secondary = Palette.accent,
            background = Palette.background,
            surface = Palette.surface,
            onBackground = Palette.textPrimary,
            onSurface = Palette.textPrimary,
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides Palette.textPrimary, content = content)
    }
}
