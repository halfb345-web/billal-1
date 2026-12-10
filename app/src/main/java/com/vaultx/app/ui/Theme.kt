package com.vaultx.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gold = Color(0xFFD4AF37)
val GoldSoft = Color(0xFFF1D98A)
val Violet = Color(0xFF7B5CFF)
val Ink = Color(0xFF0B0B0F)
val Panel = Color(0xFF16161D)
val PanelHigh = Color(0xFF20202A)
val ErrorRed = Color(0xFFFF6B6B)

private val Colors = darkColorScheme(
    primary = Gold,
    onPrimary = Ink,
    secondary = Violet,
    onSecondary = Color.White,
    background = Ink,
    onBackground = Color(0xFFEDEDF2),
    surface = Panel,
    onSurface = Color(0xFFEDEDF2),
    surfaceVariant = PanelHigh,
    onSurfaceVariant = Color(0xFFB4B4C2),
    outline = Color(0xFF3A3A48),
    error = ErrorRed,
)

@Composable
fun VaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
