package com.cinevault.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Same colours as Vyrel Movie Store on the PC. */
object Theme {
    val bg = Color(7, 7, 8)
    val bar = Color(16, 16, 20)
    val card = Color(28, 28, 34)
    val line = Color(50, 50, 58)
    val muted = Color(150, 152, 162)
    val accent = Color(240, 33, 91)
    val gold = Color(255, 193, 7)
    val soft = Color(217, 217, 217)
    val danger = Color(255, 105, 130)

    private fun hash(text: String): Int {
        var h = 0
        for (ch in text) {
            h = (h * 31 + ch.code) % 100003
        }
        return h
    }

    /** Same VJ = same badge colour everywhere (matches the PC program). */
    fun vjColor(name: String): Color {
        val n = name.lowercase()
        if (n.contains("ice")) return Color(0, 105, 170)
        if (n.contains("soul")) return Color(130, 60, 150)
        if (n.contains("junior")) return Color(205, 35, 60)
        if (n.contains("emmy")) return Color(194, 24, 91)
        if (n.contains("jingo")) return Color(21, 128, 61)
        if (n.contains("mark")) return Color(146, 72, 18)
        if (n.contains("ivo")) return Color(22, 185, 60)
        val palette = listOf(Color(0, 128, 96), Color(200, 120, 0), Color(60, 90, 200), Color(160, 50, 110))
        return palette[hash(n) % palette.size]
    }

    /** Colour of the cover that is drawn for a movie with no picture. */
    fun coverColor(title: String): Color {
        val palette = listOf(Color(120, 30, 60), Color(30, 70, 120), Color(20, 100, 80), Color(110, 70, 20), Color(80, 40, 120))
        return palette[hash(title.lowercase()) % palette.size]
    }
}

@Composable
fun CineTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Theme.accent,
        onPrimary = Color.White,
        background = Theme.bg,
        onBackground = Color.White,
        surface = Theme.bar,
        onSurface = Color.White,
        surfaceVariant = Theme.card,
        onSurfaceVariant = Theme.muted,
        secondaryContainer = Theme.card,
        onSecondaryContainer = Color.White,
        outline = Theme.line
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Theme.card,
    unfocusedContainerColor = Theme.card,
    focusedBorderColor = Theme.accent,
    unfocusedBorderColor = Theme.line,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = Theme.accent,
    focusedLabelColor = Theme.muted,
    unfocusedLabelColor = Theme.muted,
    focusedPlaceholderColor = Theme.muted,
    unfocusedPlaceholderColor = Theme.muted
)
