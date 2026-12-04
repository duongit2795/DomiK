package com.domik.karaoke.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/** Tông xám tối trung tính, một màu nhấn duy nhất (xanh dịu). */
object Palette {
    val background = Color(0xFF0E1013)
    val rail = Color(0xFF14171B)
    val surface = Color(0xFF1B1F25)
    val surfaceFocused = Color(0xFF2B313A)
    val primary = Color(0xFF4C8DFF)
    val accent = Color(0xFF9DBEFF)
    val focusBorder = Color(0xFFE8EAED)
    val textPrimary = Color(0xFFECEEF1)
    val textSecondary = Color(0xFF8B93A1)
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
