package com.alex.calmblocks.ui.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.data.Animations
import com.alex.calmblocks.input.InputKind
import com.alex.calmblocks.input.PadButton
import com.alex.calmblocks.input.PadGlyph
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalInputKind
import com.alex.calmblocks.ui.theme.LocalSettings
import com.alex.calmblocks.ui.theme.LocalSkin

private sealed interface HintItem {
    data class Text(val text: String) : HintItem
    data class Pad(val button: PadButton, val label: String) : HintItem
}

/**
 * The first-game hint, matching the active controls: controller glyphs, keyboard keys, gesture sentence. It only fades; the caller keeps its space reserved so the board never resizes.
 * [landscape] stacks the items in a column (right side column); portrait lays them in one centred row.
 */
@Composable
fun FirstGameHint(visible: Boolean, landscape: Boolean, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    val s = LocalSettings.current
    val input = LocalInputKind.current
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(if (s.animations == Animations.REDUCED) 0 else 150),
        label = "hint",
    )
    if (alpha <= 0f) return

    val items: List<HintItem> = when {
        input == InputKind.CONTROLLER -> listOf(
            HintItem.Pad(PadButton.DPAD_LR, "Move"),
            HintItem.Pad(PadButton.EAST, "Rotate"),
            HintItem.Pad(if (s.hardDropOnDpadUp) PadButton.DPAD_UP else PadButton.NORTH, "Drop"),
        )
        input == InputKind.KEYBOARD -> listOf(HintItem.Text("\u2190 \u2192 Move \u00B7 \u2191 Rotate \u00B7 Space Drop"))
        landscape -> listOf(HintItem.Text("Swipe to move"), HintItem.Text("Tap to rotate"), HintItem.Text("Swipe down to drop"))
        else -> listOf(HintItem.Text("Swipe to move \u00B7 Tap to rotate \u00B7 Swipe down to drop"))
    }
    val ink = if (t.isLcd) t.textPrimary else t.textSecondary
    val style = CalmText.Label.copy(fontWeight = FontWeight.SemiBold).hudCapped()
    val description = items.joinToString(", ") {
        when (it) {
            is HintItem.Text -> it.text
            is HintItem.Pad -> it.label
        }
    }

    @Composable
    fun Item(item: HintItem) {
        when (item) {
            is HintItem.Text -> Text(item.text, style = style, color = ink)
            is HintItem.Pad -> Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                PadGlyph(item.button, 16.dp, ink, t.accent)
                Text(item.label, style = style, color = ink)
            }
        }
    }

    // Flat: plain text / glyphs in the secondary ink, no card.
    val flat = modifier
        .alpha(alpha)
        .padding(horizontal = 4.dp, vertical = 2.dp)
        .semantics(mergeDescendants = true) { contentDescription = description }
    if (landscape) {
        Column(flat, verticalArrangement = Arrangement.spacedBy(6.dp)) { items.forEach { Item(it) } }
    } else {
        Row(flat, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { Item(it) }
        }
    }
}
