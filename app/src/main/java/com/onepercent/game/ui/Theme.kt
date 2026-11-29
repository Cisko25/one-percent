package com.onepercent.game.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object OnePercentColors {
    val Background = Color(0xFF09090B)
    val Surface = Color(0xFF141418)
    val SurfaceElevated = Color(0xFF1E1E24)
    val BorderSubtle = Color(0xFF27272F)
    val DangerRed = Color(0xFFFF3B30)
    val DangerGlow = Color(0x44FF3B30)
    val WarningAmber = Color(0xFFF59E0B)
    val SafeGreen = Color(0xFF22C55E)
    val ToggleActive = Color(0xFF3B82F6)
    val FlashlightActive = Color(0xFFFACC15)
    val TextPrimary = Color(0xFFFAFAFA)
    val TextSecondary = Color(0xFFA1A1AA)
}

private val DarkPalette = darkColorScheme(
    primary = OnePercentColors.DangerRed,
    secondary = OnePercentColors.SafeGreen,
    background = OnePercentColors.Background,
    surface = OnePercentColors.Surface,
    onPrimary = Color.White,
    onBackground = OnePercentColors.TextPrimary,
    onSurface = OnePercentColors.TextPrimary
)

@Composable
fun OnePercentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content
    )
}
