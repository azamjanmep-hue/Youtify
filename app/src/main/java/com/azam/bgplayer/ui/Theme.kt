package com.azam.bgplayer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFF0143C)   // Youtify red (from the logo)
val Accent2 = Color(0xFF9B1BE0)  // Youtify purple
val Bg = Color(0xFF0E0B12)
val Card = Color(0xFF1E1E1E)
val Card2 = Color(0xFF2A2A2A)
val Dim = Color(0xFFB3B3B3)

@Composable
fun YoutifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color.White,
            background = Bg,
            onBackground = Color.White,
            surface = Bg,
            onSurface = Color.White,
            surfaceVariant = Card,
            onSurfaceVariant = Dim,
            surfaceContainer = Card2,
            secondaryContainer = Card2
        ),
        content = content
    )
}
