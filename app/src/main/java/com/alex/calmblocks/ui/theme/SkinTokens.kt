package com.alex.calmblocks.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.core.model.PieceKind

/** How a cell is drawn (design/COLOR_RESEARCH.md Section B). */
enum class PieceStyle {
    /** Flat fill, 7% gap, 15% radius, no outline (Matte Slate, Mono, Aurora Glass, High Contrast). */
    FLAT,

    /** 1.5 dp outline + 16% fill (Neon Minimal). */
    OUTLINE,

    /** Brick-game LCD pixel: square frame + solid inner square, one ink tone (Pocket LCD). */
    LCD,
}

/**
 * Every colour a screen or the board needs, resolved for one skin and one light/dark mode.
 * Values are the prototype's (design/prototype/index.html SKINS) and never change at runtime.
 */
@Immutable
data class SkinTokens(
    val bg: Color,
    /** Static two-stop background (Aurora Glass), drawn at 160 deg; null = flat [bg]. */
    val bgGradient: Pair<Color, Color>?,
    /** Cards, hold/next tiles. May be translucent (Aurora). */
    val surface1: Color,
    /** Pressed / focused / selected row. May be translucent (Aurora). */
    val surface2: Color,
    /** Board well. Always opaque. */
    val board: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    /** Flat overlay scrim for pause / game over. */
    val scrim: Color,
    /** List hairline. */
    val divider: Color,
    val pieceStyle: PieceStyle,
    val pieces: Map<PieceKind, Color>,
    val ghostAlpha: Float,
    /** Pocket LCD only: T0 (background) .. T3 (ink). */
    val lcdTones: List<Color>?,
    val isDark: Boolean,
    /** Opaque overlay sheet (dialogs). Equals [surface2] except in Aurora Glass. */
    val sheet: Color = surface2,
    val cornerRadius: Dp = 16.dp,
    /** Accent tinted towards text; for text-only buttons and small labels on the background. */
    val accentInk: Color = lerp(textPrimary, accent, 0.55f),
    /** Fill for tonal buttons, round icon buttons and segmented tracks. */
    val tonal: Color = textPrimary.copy(alpha = 0.09f),
    /** Tinted frame line of panels, tiles and slots (same rule as the board border; LCD mid tone, High Contrast solid). */
    /** Frosted fill behind panels and tiles (Aurora Glass); transparent elsewhere. */
    val panelFill: Color = Color.Transparent,
    val frame: Color = accent.copy(alpha = 0.32f),
) {
    val isLcd: Boolean get() = pieceStyle == PieceStyle.LCD
}
