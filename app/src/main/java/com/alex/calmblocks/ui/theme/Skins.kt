package com.alex.calmblocks.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.data.SkinId

private fun c(rgb: Long) = Color(0xFF000000L or rgb)

private fun pieces(i: Long, o: Long, t: Long, s: Long, z: Long, j: Long, l: Long) = mapOf(
    PieceKind.I to c(i), PieceKind.O to c(o), PieceKind.T to c(t), PieceKind.S to c(s),
    PieceKind.Z to c(z), PieceKind.J to c(j), PieceKind.L to c(l),
)

private val DARK_PIECES = pieces(0x4aabbc, 0xc6be6c, 0xc6b5dc, 0x97bba6, 0xd17d7b, 0x92bcfc, 0xddb08f)
private val LIGHT_PIECES = pieces(0x007e86, 0x746b0d, 0x735b95, 0x488058, 0xa4747d, 0x5280b6, 0xae703b)
/** Neon Minimal light: strokes need >= 4.5:1 on the light board, so the light hues are darkened. */
private val NEON_LIGHT_PIECES = pieces(0x006f76, 0x6d650c, 0x715992, 0x3e6e4c, 0x805a62, 0x426692, 0x89582f)
private val HC_DARK_PIECES = pieces(0x6fd0e2, 0xe8e08a, 0xdccdf0, 0xb3d9c2, 0xf29d9b, 0xb3d2ff, 0xf2c8a8)
private val HC_LIGHT_PIECES = pieces(0x00505a, 0x5e5600, 0x573b82, 0x245c37, 0x8a3f4a, 0x244f92, 0x8a4a17)

/** Pocket LCD: one ink tone for every piece, as on the real device. */
private fun lcdPieces(ink: Long) = pieces(ink, ink, ink, ink, ink, ink, ink)

private fun monoPieces(c: Long) = pieces(c, c, c, c, c, c, c)

private val Scrim = Color.Black.copy(alpha = 0.55f)

/** Resolves the tokens of one skin for light or dark. Tokens: design/COLOR_RESEARCH.md + prototype SKINS table. */
fun skinTokens(id: SkinId, dark: Boolean): SkinTokens = when (id) {
    SkinId.SLATE -> if (dark) {
        flat(
            bg = 0x16191c, board = 0x0d1013, panel = 0x1f2225, panel2 = 0x282c2f, sheet = 0x282c2f,
            text = 0xd4d8dd, muted = 0xa0a5ab, tert = 0x8f9499, accent = 0x80c5cd, onAccent = 0x0d1013,
            pieces = DARK_PIECES, dark = true, style = PieceStyle.FLAT,
        )
    } else {
        flat(
            bg = 0xeceff2, board = 0xe2e5e8, panel = 0xf6f9fb, panel2 = 0xe2e6ea, sheet = 0xf6f9fb,
            text = 0x1e2226, muted = 0x51565b, tert = 0x60656b, accent = 0x006f83, onAccent = 0xf6f9fb,
            pieces = LIGHT_PIECES, dark = false, style = PieceStyle.FLAT,
        )
    }

    SkinId.NEON -> if (dark) {
        flat(
            bg = 0x0f1117, board = 0x090b10, panel = 0x181b23, panel2 = 0x20232c, sheet = 0x20232c,
            text = 0xdbdee5, muted = 0x9b9ea6, tert = 0x888b93, accent = 0x86cbd3, onAccent = 0x090b10,
            pieces = DARK_PIECES, dark = true, style = PieceStyle.OUTLINE,
        ).copy(ghostAlpha = 0.5f)
    } else {
        flat(
            bg = 0xeceef2, board = 0xe1e3e9, panel = 0xf6f7fa, panel2 = 0xe0e3e8, sheet = 0xf6f7fa,
            text = 0x21242c, muted = 0x50535c, tert = 0x61646d, accent = 0x006f83, onAccent = 0xf6f7fa,
            pieces = NEON_LIGHT_PIECES, dark = false, style = PieceStyle.OUTLINE,
        ).copy(ghostAlpha = 0.7f)
    }

    SkinId.LCD -> if (dark) {
        val tones = listOf(c(0x191b19), c(0x262825), c(0x6b6e68), c(0xb9bcb4))
        flat(
            bg = 0x191b19, board = 0x1f211e, panel = 0x262825, panel2 = 0x30322e, sheet = 0x262825,
            text = 0xb9bcb4, muted = 0xa6a9a1, tert = 0xa6a9a1, accent = 0xb9bcb4, onAccent = 0x191b19,
            pieces = lcdPieces(0xb9bcb4), dark = true, style = PieceStyle.LCD,
        ).copy(lcdTones = tones, cornerRadius = 12.dp, tonal = c(0xb9bcb4).copy(alpha = 0.14f), frame = c(0x6b6e68))
    } else {
        val tones = listOf(c(0xb5b8af), c(0xa6a99f), c(0x6c6f68), c(0x2a2c29))
        flat(
            bg = 0xb5b8af, board = 0xaeb1a8, panel = 0xa6a99f, panel2 = 0x9c9f95, sheet = 0xa6a99f,
            text = 0x2a2c29, muted = 0x2f312e, tert = 0x2f312e, accent = 0x2a2c29, onAccent = 0xb5b8af,
            pieces = lcdPieces(0x2a2c29), dark = false, style = PieceStyle.LCD,
        ).copy(lcdTones = tones, cornerRadius = 12.dp, tonal = c(0x2a2c29).copy(alpha = 0.12f), frame = c(0x6c6f68))
    }

    SkinId.AURORA -> if (dark) {
        flat(
            bg = 0x11202b, board = 0x0b141c, panel = 0x11202b, panel2 = 0x11202b, sheet = 0x222f3a,
            text = 0xe0e5ea, muted = 0xa8adb4, tert = 0x91979f, accent = 0x9dbfe6, onAccent = 0x0b141c,
            pieces = DARK_PIECES, dark = true, style = PieceStyle.FLAT,
        ).copy(
            bgGradient = c(0x201f34) to c(0x021f22),
            surface1 = Color.White.copy(alpha = 0.07f),
            surface2 = Color.White.copy(alpha = 0.12f),
            panelFill = Color.White.copy(alpha = 0.06f),
        )
    } else {
        flat(
            bg = 0xe8eef1, board = 0xdfe4e9, panel = 0xe8eef1, panel2 = 0xe8eef1, sheet = 0xf3f5f8,
            text = 0x1f2430, muted = 0x535a66, tert = 0x5e6470, accent = 0x3d6b9f, onAccent = 0xf3f5f8,
            pieces = LIGHT_PIECES, dark = false, style = PieceStyle.FLAT,
        ).copy(
            bgGradient = c(0xeee6f8) to c(0xd9f0ee),
            surface1 = Color.White.copy(alpha = 0.55f),
            surface2 = Color.White.copy(alpha = 0.8f),
            panelFill = Color.White.copy(alpha = 0.5f),
            frame = Color.White.copy(alpha = 0.9f),
        )
    }

    SkinId.MONO -> if (dark) {
        flat(
            bg = 0x16191c, board = 0x0d1013, panel = 0x1f2225, panel2 = 0x282c2f, sheet = 0x282c2f,
            text = 0xd4d8dd, muted = 0xa0a5ab, tert = 0x8f9499, accent = 0x9aa5b1, onAccent = 0x0d1013,
            pieces = monoPieces(0xb4bac2), dark = true, style = PieceStyle.FLAT,
        )
    } else {
        flat(
            bg = 0xeceff2, board = 0xe2e5e8, panel = 0xf6f9fb, panel2 = 0xe2e6ea, sheet = 0xf6f9fb,
            text = 0x1e2226, muted = 0x51565b, tert = 0x60656b, accent = 0x4a5560, onAccent = 0xf6f9fb,
            pieces = monoPieces(0x4a4f55), dark = false, style = PieceStyle.FLAT,
        )
    }

    SkinId.HIGH_CONTRAST -> if (dark) {
        flat(
            bg = 0x141517, board = 0x0a0b0d, panel = 0x202225, panel2 = 0x2b2d31, sheet = 0x2b2d31,
            text = 0xf1f2f3, muted = 0xc5c7ca, tert = 0x9a9da1, accent = 0x9ed6e4, onAccent = 0x0a0b0d,
            pieces = HC_DARK_PIECES, dark = true, style = PieceStyle.FLAT,
        ).let { it.copy(frame = it.textPrimary) }
    } else {
        flat(
            bg = 0xefefef, board = 0xe4e4e5, panel = 0xf7f7f7, panel2 = 0xdcdcde, sheet = 0xf7f7f7,
            text = 0x0c0c0d, muted = 0x3a3b3d, tert = 0x5a5b5e, accent = 0x00596b, onAccent = 0xf7f7f7,
            pieces = HC_LIGHT_PIECES, dark = false, style = PieceStyle.FLAT,
        ).let { it.copy(frame = it.textPrimary) }
    }
}

private fun flat(
    bg: Long, board: Long, panel: Long, panel2: Long, sheet: Long,
    text: Long, muted: Long, tert: Long, accent: Long, onAccent: Long,
    pieces: Map<PieceKind, Color>, dark: Boolean, style: PieceStyle,
) = SkinTokens(
    bg = c(bg),
    bgGradient = null,
    surface1 = c(panel),
    surface2 = c(panel2),
    board = c(board),
    textPrimary = c(text),
    textSecondary = c(muted),
    textTertiary = c(tert),
    accent = c(accent),
    onAccent = c(onAccent),
    scrim = Scrim,
    divider = c(text).copy(alpha = 0.09f),
    pieceStyle = style,
    pieces = pieces,
    ghostAlpha = if (dark) 0.35f else 0.45f,
    lcdTones = null,
    isDark = dark,
    sheet = c(sheet),
)
