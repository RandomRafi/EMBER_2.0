package com.objectives.tracker

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Orange = Color(0xFFFF8A00)
val Ink = Color(0xFF000000)
val Panel = Color(0xFF141414)
val Dim = Color(0xFFB5B5B5)

@Composable
fun EmberTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Orange, onPrimary = Ink,
            background = Ink, onBackground = Color.White,
            surface = Panel, onSurface = Color.White,
            surfaceVariant = Color(0xFF222222), onSurfaceVariant = Dim,
            secondaryContainer = Color(0xFF4A2A00), onSecondaryContainer = Orange
        ),
        content = content
    )
}
