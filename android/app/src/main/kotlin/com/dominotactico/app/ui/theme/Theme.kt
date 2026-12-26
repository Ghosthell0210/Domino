package com.dominotactico.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object DominoColors {
    val FeltDeep = Color(0xFF062A18)
    val FeltMid = Color(0xFF0A4328)
    val FeltCenter = Color(0xFF12633C)

    val WoodDeep = Color(0xFF160C07)
    val WoodDark = Color(0xFF1E1109)
    val WoodMid = Color(0xFF2D1A0E)
    val WoodBorder = Color(0xFF5A3720)
    val WoodHighlight = Color(0xFF7B4D2E)

    val IvoryTop = Color(0xFFFFFDF8)
    val IvoryBottom = Color(0xFFE7DAC0)
    val IvoryBackTop = Color(0xFFF3E7CE)
    val IvoryBackBottom = Color(0xFFC8B288)
    val TileRim = Color(0xFF8C7450)
    val TileDivider = Color(0xFF2E261D)
    val BrassPin = Color(0xFFEAB308)

    val AmberAccent = Color(0xFFF59E0B)
    val AmberSoft = Color(0xFFFDE68A)
    val EmeraldPlayable = Color(0xFF4ADE80)
    val EmeraldStrong = Color(0xFF10B981)
    val SkyRival = Color(0xFF38BDF8)
    val CrimsonPip = Color(0xFFDC2626)

    val TextPrimary = Color(0xFFF7F3EB)
    val TextMuted = Color(0xFFD6CBB5)
    val TextDark = Color(0xFF1C130C)

    fun pipColor(pip: Int, colored: Boolean): Color {
        if (!colored) return Color(0xFF18181B)
        return when (pip) {
            1 -> Color(0xFF0284C7)
            2 -> Color(0xFF16A34A)
            3 -> Color(0xFFDC2626)
            4 -> Color(0xFFD97706)
            5 -> Color(0xFF7C3AED)
            6 -> Color(0xFF111827)
            else -> Color(0xFF1C1917)
        }
    }
}

private val DarkColorPalette = darkColorScheme(
    primary = DominoColors.AmberAccent,
    onPrimary = DominoColors.TextDark,
    secondary = DominoColors.EmeraldStrong,
    onSecondary = DominoColors.TextDark,
    background = DominoColors.FeltDeep,
    onBackground = DominoColors.TextPrimary,
    surface = DominoColors.WoodDark,
    onSurface = DominoColors.TextPrimary,
    surfaceVariant = DominoColors.WoodMid,
    onSurfaceVariant = DominoColors.TextMuted,
    outline = DominoColors.WoodBorder
)

@Composable
fun DominoTacticoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorPalette,
        content = content
    )
}
