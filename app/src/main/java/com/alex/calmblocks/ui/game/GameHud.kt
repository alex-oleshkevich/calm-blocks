package com.alex.calmblocks.ui.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.data.Animations
import com.alex.calmblocks.loop.ClearLabel
import com.alex.calmblocks.ui.components.Icon24
import com.alex.calmblocks.ui.components.UiIcon
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalSettings
import com.alex.calmblocks.ui.theme.LocalSkin
import com.alex.calmblocks.ui.theme.PieceMini
import java.text.NumberFormat

/** Thousands separators for the active locale. */
internal val Numbers: NumberFormat = NumberFormat.getIntegerInstance()

/** A small label over a big number (Score, Level, Lines). [highlight] flashes the number in the accent colour for 600 ms when it changes. */
@Composable
fun StatStack(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    announce: Boolean = false,
    highlight: Boolean = false,
) {
    val t = LocalSkin.current
    val reduced = LocalSettings.current.animations == Animations.REDUCED
    // 0 = normal ink, 1 = accent; eases to the accent and back (level-up).
    val accent = remember { Animatable(0f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(value) {
        if (first) {
            first = false
        } else if (highlight && !reduced) {
            accent.animateTo(1f, tween(150))
            accent.animateTo(0f, tween(450))
        }
    }
    Column(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "$label $value"
            if (announce) liveRegion = LiveRegionMode.Polite
        },
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = CalmText.Label.hudCapped(), color = t.textTertiary)
        // Same line height for every value so the labels and numbers of neighbouring stacks line up.
        Text(
            value,
            style = CalmText.Hud
                .copy(
                    lineHeight = 28.sp,
                    // Fixed 28 sp line box with the slack on top: the number's baseline sits the same distance from the box bottom.
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.None),
                )
                .hudCapped(),
            color = lerp(t.textPrimary, t.accentInk, accent.value),
            maxLines = 1,
        )
    }
}

/** 48 dp round pause button (tonal fill, icon only). */
@Composable
fun PauseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(t.tonal)
            .clickable(role = Role.Button, onClickLabel = "Pause", onClick = onClick)
            .semantics { contentDescription = "Pause" },
        contentAlignment = Alignment.Center,
    ) { Icon24(UiIcon.PAUSE) }
}

/** The tonal tile behind Hold and Next. */
@Composable
private fun Tile(modifier: Modifier, onClick: (() -> Unit)?, description: String, content: @Composable () -> Unit) {
    val m = if (onClick != null) {
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null, // flat: no press highlight on the tile
            role = Role.Button,
            onClickLabel = "Hold piece",
            onClick = onClick,
        )
    } else {
        modifier
    }
    Box(m.semantics(mergeDescendants = true) { contentDescription = description }) { content() }
}

private fun pieceName(k: PieceKind?) = if (k == null) "empty" else "${k.name} piece"

/** Hold tile. Tapping it holds the falling piece; dimmed after the hold was used for this piece; a new piece fades in (150 ms). */
@Composable
fun HoldTile(kind: PieceKind?, used: Boolean, onHold: () -> Unit, modifier: Modifier = Modifier, alignEnd: Boolean = false) {
    val t = LocalSkin.current
    val reduced = LocalSettings.current.animations == Animations.REDUCED
    // Cross-fade on a swap: the old piece fades out while the new one fades in (150 ms).
    val swap = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(kind) }
    var old by remember { mutableStateOf<PieceKind?>(null) }
    LaunchedEffect(kind) {
        if (kind != shown) {
            old = shown
            shown = kind
            if (reduced) {
                swap.snapTo(1f)
            } else {
                swap.snapTo(0f)
                swap.animateTo(1f, tween(150))
            }
            old = null
        }
    }
    Tile(modifier, onHold, "Hold, ${pieceName(kind)}${if (used) ", already used" else ""}") {
        Column(Modifier.padding(vertical = 4.dp), horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
            Text("Hold", style = CalmText.Label.hudCapped(), color = t.textSecondary)
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                val dim = if (used) 0.4f else 1f
                old?.let { PieceMini(it, 12.dp, Modifier.alpha((1f - swap.value) * dim)) }
                shown?.let { PieceMini(it, 12.dp, Modifier.alpha((if (old != null) swap.value else 1f) * dim)) }
            }
        }
    }
}

/** Next tile: the first [count] queued pieces in a row (portrait) or a column (landscape), each centred in an equal slot. */
@Composable
fun NextTile(next: List<PieceKind>, count: Int, modifier: Modifier = Modifier, landscape: Boolean = false) {
    val t = LocalSkin.current
    val shown = next.take(count.coerceAtLeast(1))
    // A new piece spawned: the pieces slide in from below / right (8 dp) with a 100 ms fade.
    val reduced = LocalSettings.current.animations == Animations.REDUCED
    val slide = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(next) {
        if (first) {
            first = false
        } else if (!reduced) {
            slide.snapTo(0f)
            slide.animateTo(1f, tween(100))
        }
    }
    val slideIn = Modifier.graphicsLayer {
        val p = slide.value
        alpha = p
        translationX = (1f - p) * 8.dp.toPx()
        translationY = (1f - p) * 8.dp.toPx()
    }
    Tile(modifier, null, "Next, ${shown.joinToString(", ") { pieceName(it) }}") {
        Column(
            Modifier.padding(vertical = 4.dp),
            horizontalAlignment = if (landscape) Alignment.Start else Alignment.End,
        ) {
            Text("Next", style = CalmText.Label.hudCapped(), color = t.textSecondary)
            if (landscape) {
                // Flush left under the label; the cells shrink with the room so even 5 pieces fit (a piece is 2 cells tall).
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp).then(slideIn)) {
                    val slot = maxHeight / shown.size.coerceAtLeast(1)
                    val cell = minOf(if (shown.size <= 2) 12.dp else 10.dp, (slot - 2.dp) / 2)
                    Column(Modifier.fillMaxSize()) {
                        shown.forEach {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) { PieceMini(it, cell) }
                        }
                    }
                }
            } else {
                // Flush right under the label, even gaps between pieces; the cells shrink until the row fits.
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().then(slideIn)) {
                    val n = shown.size.coerceAtLeast(1)
                    val gap = 10.dp
                    val cell = minOf(12.dp, (maxWidth - gap * (n - 1)) / (4 * n))
                    Row(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { shown.forEach { PieceMini(it, cell) } }
                }
            }
        }
    }
}

/** Short text over the board ("Quad", "Twist", "All clear"); 150 ms fades, instant when animations are reduced. */
@Composable
fun ClearLabelChip(label: ClearLabel?, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    val reduced = LocalSettings.current.animations == Animations.REDUCED
    var last by remember { mutableStateOf("") }
    if (label != null) last = label.text
    val alpha by animateFloatAsState(
        targetValue = if (label != null) 1f else 0f,
        animationSpec = if (reduced) tween(0) else tween(150),
        label = "clear-label",
    )
    if (alpha <= 0f) return
    // Flat text, no chip: it sits in the strip / side slot beside the board, never over the playfield.
    Box(modifier.alpha(alpha).clearAndSetSemantics { }) {
        Text(last, style = CalmText.Row, color = t.accentInk, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** Tile size used by the landscape side columns (before the HUD font scale is applied). */
internal val SideTileWidth: Dp = 100.dp
internal val SideTileHeight: Dp = 72.dp

private const val HUD_MAX_FONT_SCALE = 1.3f

/** The system font scale, capped so the HUD never outgrows its tiles and the board keeps priority. */
@Composable
internal fun hudScale(): Float = LocalDensity.current.fontScale.coerceIn(1f, HUD_MAX_FONT_SCALE)

/** This style with its size reduced so the on-screen size is at most [HUD_MAX_FONT_SCALE] times its nominal sp size. */
@Composable
internal fun TextStyle.hudCapped(): TextStyle {
    val fs = LocalDensity.current.fontScale
    if (fs <= HUD_MAX_FONT_SCALE) return this
    val k = HUD_MAX_FONT_SCALE / fs
    return copy(fontSize = fontSize * k, lineHeight = if (lineHeight.isSpecified) lineHeight * k else lineHeight)
}
