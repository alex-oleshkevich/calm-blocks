package com.alex.calmblocks.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.data.Settings
import com.alex.calmblocks.data.SkinId
import com.alex.calmblocks.input.PadButton
import com.alex.calmblocks.ui.components.Icon24
import com.alex.calmblocks.ui.components.SliderRow
import com.alex.calmblocks.ui.components.UiIcon
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalAppGraph
import com.alex.calmblocks.ui.theme.LocalSkin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Applies a change to the stored settings. Calls are ordered; the store (and so [com.alex.calmblocks.ui.theme.LocalSettings]) updates right away. */
@Composable
internal fun rememberSettingsUpdater(): ((Settings) -> Settings) -> Unit {
    val graph = LocalAppGraph.current
    return remember(graph) {
        val update: ((Settings) -> Settings) -> Unit = { f ->
            graph.appScope.launch(Dispatchers.Main.immediate) { graph.settingsStore.update(f) }
        }
        update
    }
}

internal fun SkinId.label(): String = when (this) {
    SkinId.SLATE -> "Matte Slate"
    SkinId.NEON -> "Neon Minimal"
    SkinId.LCD -> "Pocket LCD"
    SkinId.AURORA -> "Aurora Glass"
    SkinId.MONO -> "Mono"
    SkinId.HIGH_CONTRAST -> "High Contrast"
}

/** Small secondary note between groups (12 sp, 20 dp inset). */
@Composable
internal fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = CalmText.Sub,
        color = LocalSkin.current.textSecondary,
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
    )
}

@Composable
internal fun Chevron() = Icon24(UiIcon.CHEVRON, size = 18.dp)

/**
 * [SliderRow] that follows the finger with local state and writes the stored value once, when the drag ends
 * (keyboard / TalkBack adjustments end the same way). The committed value is shown until the store catches up, then the stored value rules again.
 */
@Composable
internal fun SettingSlider(
    title: String,
    value: Float,
    onChange: (Float) -> Unit,
    valueText: (Float) -> String,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    subtitle: String? = null,
    icon: UiIcon? = null,
    divider: Boolean = false,
) {
    var local by remember { mutableStateOf<Float?>(null) }
    var committed by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(value) {
        val c = committed
        if (c != null && abs(value - c) < 1e-3f) committed = null
    }
    val shown = local ?: committed ?: value
    SliderRow(
        title = title,
        value = shown,
        onValueChange = { local = it },
        valueText = valueText(shown),
        modifier = modifier,
        valueRange = range,
        steps = steps,
        subtitle = subtitle,
        icon = icon,
        divider = divider,
        onValueChangeFinished = {
            local?.let {
                committed = it
                onChange(it)
            }
            local = null
        },
    )
}

/** Controller outline (prototype `padDiagram`, 300 x 132 grid). Buttons in [highlight] are drawn in the accent colour. */
@Composable
internal fun PadDiagram(highlight: Set<PadButton>, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    val measurer = rememberTextMeasurer()
    Canvas(modifier.fillMaxWidth().aspectRatio(300f / 132f)) {
        val k = size.width / 300f
        val c1 = t.textPrimary.copy(alpha = 0.18f)
        val c2 = t.textPrimary.copy(alpha = 0.10f)
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float, color: androidx.compose.ui.graphics.Color) =
            drawRoundRect(color, Offset(x * k, y * k), Size(w * k, h * k), CornerRadius(r * k))
        fun dot(x: Float, y: Float, r: Float, color: androidx.compose.ui.graphics.Color) = drawCircle(color, r * k, Offset(x * k, y * k))
        fun hot(b: PadButton, base: androidx.compose.ui.graphics.Color) = if (b in highlight) t.accent else base

        box(36f, 5f, 46f, 13f, 6.5f, hot(PadButton.L1, c1))
        box(218f, 5f, 46f, 13f, 6.5f, hot(PadButton.R1, c1))
        val letter = TextStyle(color = t.textPrimary, fontSize = (8f * k).toSp(), fontWeight = FontWeight.SemiBold)
        for ((label, cx) in listOf("L" to 59f, "R" to 241f)) {
            val m = measurer.measure(label, letter)
            drawText(m, topLeft = Offset(cx * k - m.size.width / 2f, 11.5f * k - m.size.height / 2f))
        }
        box(8f, 16f, 284f, 110f, 50f, c2)
        box(98f, 28f, 104f, 66f, 7f, c2)
        val dpad = highlight.any {
            it == PadButton.DPAD_UP || it == PadButton.DPAD_DOWN || it == PadButton.DPAD_LEFT ||
                it == PadButton.DPAD_RIGHT || it == PadButton.DPAD_LR
        }
        val cross = Path().apply {
            val p = listOf(
                47f to 47f, 57f to 47f, 57f to 57f, 67f to 57f, 67f to 67f, 57f to 67f,
                57f to 77f, 47f to 77f, 47f to 67f, 37f to 67f, 37f to 57f, 47f to 57f,
            )
            moveTo(p[0].first * k, p[0].second * k)
            for (i in 1 until p.size) lineTo(p[i].first * k, p[i].second * k)
            close()
        }
        drawPath(cross, if (dpad) t.accent else c1)
        dot(246f, 47f, 7f, hot(PadButton.NORTH, c1))
        dot(261f, 62f, 7f, hot(PadButton.EAST, c1))
        dot(246f, 77f, 7f, hot(PadButton.SOUTH, c1))
        dot(231f, 62f, 7f, hot(PadButton.WEST, c1))
        dot(82f, 100f, 10f, c1)
        dot(218f, 100f, 10f, c1)
        box(128f, 103f, 18f, 7f, 3.5f, hot(PadButton.SELECT, c1))
        box(154f, 103f, 18f, 7f, 3.5f, hot(PadButton.START, c1))
    }
}
