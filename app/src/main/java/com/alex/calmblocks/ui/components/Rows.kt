package com.alex.calmblocks.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.alex.calmblocks.data.Animations
import com.alex.calmblocks.ui.theme.LocalSettings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.audio.SfxId
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalSkin

/** Section label above a group: a small cell bullet and the title (12 sp). */
@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    Row(
        modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp).semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(8.dp)) { drawMenuCell(t, Offset.Zero, size, lit = true, radius = 2.dp.toPx()) }
        Text(text, style = CalmText.Label, color = t.textSecondary)
    }
}

/** An optional [GroupTitle] over a [FramedPanel] holding the rows. Groups sit 24 dp apart (the scaffold's spacing). */
@Composable
fun MenuGroup(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (title != null) GroupTitle(title)
        FramedPanel(content = content)
    }
}

/**
 * Full-bleed list row, 58 dp (64 dp when [prominent]). [onClick] null = static row (not focusable).
 * [divider] draws a hairline across the top, inset 12 dp on both sides, like the focus ring: set it on every row of a group except the first.
 */
@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    divider: Boolean = false,
    prominent: Boolean = false,
    enabled: Boolean = true,
    role: Role = Role.Button,
    /** Non-null makes the row a toggleable (switch semantics, no hand-written On/Off). */
    checked: Boolean? = null,
    /** The one click sound (and haptic) a tap plays. */
    sound: SfxId = SfxId.UI_SELECT,
) {
    val t = LocalSkin.current
    val click = rememberUiClick(sound, onClick = onClick ?: {})
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f)
            .then(if (onClick != null) Modifier.calmFocus() else Modifier)
            .drawBehind {
                if (divider) drawRect(t.divider, Offset(12.dp.toPx(), 0f), Size(size.width - 24.dp.toPx(), 1.dp.toPx()))
                // Pressed state: same shape and inset as the focus ring, never a full-width rectangle.
                if (pressed) {
                    val inset = 12.dp.toPx()
                    drawRoundRect(t.tonal, Offset(inset, 2.dp.toPx()), Size(size.width - 2f * inset, size.height - 4.dp.toPx()), CornerRadius(t.radius(14.dp).toPx()))
                }
            }
            .then(
                when {
                    onClick == null -> Modifier
                    checked != null -> Modifier.toggleable(
                        value = checked, interactionSource = source, indication = null, enabled = enabled, role = role,
                        onValueChange = { click() },
                    )
                    else -> Modifier.clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = click)
                },
            )
            .heightIn(min = if (prominent) 64.dp else 58.dp)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = if (prominent) CalmText.RowCategory else CalmText.Row,
                color = t.textPrimary,
            )
            if (subtitle != null) Text(subtitle, style = CalmText.Sub, color = t.textSecondary)
        }
        if (trailing != null) {
            CompositionLocalProvider(LocalContentColor provides t.textSecondary) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    trailing()
                }
            }
        }
    }
}

/** 40 dp tonal rounded tile holding an icon (scales with the font size): the leading element of category rows. */
@Composable
fun IconTile(icon: UiIcon, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    val tile = with(LocalDensity.current) { 40.sp.toDp() }
    val glyph = with(LocalDensity.current) { 20.sp.toDp() }
    Box(
        modifier.size(tile).clip(RoundedCornerShape(tile * 0.3f)).background(t.tonal),
        contentAlignment = Alignment.Center,
    ) { Icon24(icon, size = glyph) }
}

/** Two-cell toggle, 52 x 28 dp: the right cell lit = on; off lights the left cell softly. */
@Composable
fun CalmSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    val still = LocalSettings.current.animations == Animations.REDUCED
    val f by animateFloatAsState(if (checked) 1f else 0f, tween(if (still) 0 else 140), label = "switch")
    Canvas(modifier.size(52.dp, 28.dp)) {
        val cell = Size(24.dp.toPx(), size.height)
        val r = 8.dp.toPx()
        drawMenuCell(t, Offset.Zero, cell, lit = false, radius = r)
        drawMenuCell(t, Offset(28.dp.toPx(), 0f), cell, lit = false, radius = r)
        if (t.isLcd) {
            // LCD cells are pixels: the lit one is redrawn solid, no cross-fade.
            drawMenuCell(t, Offset(if (checked) 28.dp.toPx() else 0f, 0f), cell, lit = true, radius = r)
        } else {
            drawRoundRect(t.accent, Offset(28.dp.toPx(), 0f), cell, CornerRadius(r), alpha = f)
            drawRoundRect(t.textSecondary, Offset.Zero, cell, CornerRadius(r), alpha = 0.45f * (1f - f))
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    ListRow(
        title = title,
        subtitle = subtitle,
        leading = leading,
        trailing = { CalmSwitch(checked) },
        onClick = { onCheckedChange(!checked) },
        sound = SfxId.UI_TOGGLE,
        modifier = modifier,
        divider = divider,
        enabled = enabled,
        role = Role.Switch,
        checked = checked,
    )
}

/** Cell segments (2-4 options) with an optional [title] above and [subtitle] below. */
@Composable
fun SegmentedRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    title: String? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val t = LocalSkin.current
    val shape = RoundedCornerShape(t.radius(12.dp))
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (title != null) Text(title, style = CalmText.Row, color = t.textPrimary)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { i, label ->
                val selected = i == selectedIndex
                val click = rememberUiClick(SfxId.UI_TOGGLE) { onSelect(i) }
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .calmFocus(shape, FocusStyle.RING)
                        .clip(shape)
                        .background(if (selected) t.accent else t.tonal)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = click)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FitText(label, style = CalmText.Segment, color = if (selected) t.onAccent else t.textSecondary)
                }
            }
        }
        if (subtitle != null) Text(subtitle, style = CalmText.Sub, color = t.textSecondary)
    }
}

/**
 * Title + value text over a bar of 10 cells; filled cells = value. Tap or drag the bar to set it, arrow keys step it,
 * TalkBack gets a range with set-progress. [valueText] is what the value reads as ("70%", "Medium").
 */
@Composable
fun SliderRow(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueText: String,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    subtitle: String? = null,
    icon: UiIcon? = null,
    divider: Boolean = false,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val t = LocalSkin.current
    val span = valueRange.endInclusive - valueRange.start
    val frac = if (span <= 0f) 0f else ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val lit = (frac * 10f).roundToInt().coerceIn(0, 10)
    val keyStep = if (steps > 0) 1f / (steps + 1) else 0.1f
    val change by rememberUpdatedState { f: Float ->
        val c = f.coerceIn(0f, 1f)
        val snapped = if (steps > 0) (c / (1f / (steps + 1))).roundToInt() * (1f / (steps + 1)) else c
        onValueChange(valueRange.start + snapped * span)
    }
    val finished by rememberUpdatedState { onValueChangeFinished?.invoke(); Unit }
    Column(
        modifier
            .fillMaxWidth()
            .calmFocus()
            .drawBehind {
                if (divider) drawRect(t.divider, Offset(12.dp.toPx(), 0f), Size(size.width - 24.dp.toPx(), 1.dp.toPx()))
            }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (e.key) {
                    Key.DirectionLeft -> { change(frac - keyStep); finished(); true }
                    Key.DirectionRight -> { change(frac + keyStep); finished(); true }
                    else -> false
                }
            }
            .focusable()
            .semantics(mergeDescendants = true) {
                contentDescription = title
                stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(valueRange), valueRange, steps)
                setProgress { v ->
                    change(if (span <= 0f) 0f else (v - valueRange.start) / span)
                    finished()
                    true
                }
            }
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon24(icon, size = with(LocalDensity.current) { 18.sp.toDp() }, tint = t.textSecondary)
                Spacer(Modifier.width(10.dp))
            }
            Text(title, style = CalmText.Row, color = t.textPrimary, modifier = Modifier.weight(1f))
            Text(valueText, style = CalmText.Value, color = t.textSecondary)
        }
        if (subtitle != null) Text(subtitle, style = CalmText.Sub, color = t.textSecondary, modifier = Modifier.padding(top = 2.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(Unit) { detectTapGestures { o -> change(o.x / size.width); finished() } }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> change(o.x / size.width) },
                        onDragEnd = { finished() },
                        onDragCancel = { finished() },
                    ) { c, _ -> change(c.position.x / size.width) }
                },
        ) {
            val gap = 4.dp.toPx()
            val w = (size.width - 9 * gap) / 10f
            val h = 24.dp.toPx()
            val y = (size.height - h) / 2f
            for (i in 0 until 10) drawMenuCell(t, Offset(i * (w + gap), y), Size(w, h), lit = i < lit, radius = 6.dp.toPx())
        }
    }
}

/** Row with a cell-shaped − value + stepper at the right. */
@Composable
fun StepperRow(
    title: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    divider: Boolean = false,
    valueLabel: (Int) -> String = { it.toString() },
) {
    val t = LocalSkin.current
    ListRow(
        title = title,
        subtitle = subtitle,
        modifier = modifier.semantics(mergeDescendants = true) {
            // One node: title + subtitle, the value as its state, and Increase / Decrease actions. The buttons stay for touch and D-pad.
            stateDescription = valueLabel(value)
            customActions = listOf(
                CustomAccessibilityAction("Increase") { if (value < range.last) { onValueChange(value + 1); true } else false },
                CustomAccessibilityAction("Decrease") { if (value > range.first) { onValueChange(value - 1); true } else false },
            )
        },
        divider = divider,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("\u2212", enabled = value > range.first) { onValueChange(value - 1) }
                Text(
                    valueLabel(value),
                    style = CalmText.Button,
                    color = t.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 32.dp),
                )
                StepButton("+", enabled = value < range.last) { onValueChange(value + 1) }
            }
        },
    )
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val t = LocalSkin.current
    val shape = RoundedCornerShape(t.radius(12.dp))
    val click = rememberUiClick(SfxId.UI_TOGGLE, onClick)
    Box(
        Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .calmFocus(shape, FocusStyle.RING)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = click)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(40.dp).background(t.tonal, shape), contentAlignment = Alignment.Center) {
            Text(label, style = CalmText.Button.copy(fontSize = 20.sp), color = t.textPrimary)
        }
    }
}

/** One tile of [ChoiceTiles]: [art] is drawn in the top area, then [label] and an optional smaller [sublabel]. */
class ChoiceTile(
    val label: String,
    val sublabel: String? = null,
    val art: @Composable () -> Unit,
    /** Optional quiet text action under the label (e.g. "Listen"); it is a separate focus target inside the tile. */
    val action: (@Composable () -> Unit)? = null,
)

/**
 * Selectable tiles in a grid (skin picker, appearance, touch scheme, sound style). Selected = accent tint + check badge.
 * [columns] defaults to a single row.
 */
@Composable
fun ChoiceTiles(
    tiles: List<ChoiceTile>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = tiles.size,
    artHeight: androidx.compose.ui.unit.Dp = 76.dp,
) {
    val t = LocalSkin.current
    val shape = RoundedCornerShape(t.radius(14.dp))
    Column(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        tiles.withIndex().chunked(columns).forEach { chunk ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((i, tile) in chunk) {
                    val selected = i == selectedIndex
                    val click = rememberUiClick(SfxId.UI_TOGGLE) { onSelect(i) }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .calmFocus(shape, FocusStyle.RING)
                            .clip(shape)
                            .background(if (selected) t.accent.copy(alpha = 0.2f) else t.tonal)
                            .frame(t, 14.dp)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = click),
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.fillMaxWidth().heightIn(min = artHeight), contentAlignment = Alignment.Center) { tile.art() }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                FitText(tile.label, style = CalmText.Segment, color = t.textPrimary)
                                if (tile.sublabel != null) {
                                    FitText(tile.sublabel, style = CalmText.Sub, color = t.textSecondary)
                                }
                            }
                            tile.action?.invoke()
                        }
                        if (selected) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).background(t.accent, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon24(UiIcon.CHECK, size = 13.dp, tint = t.onAccent, strokeWidth = 3f) }
                        }
                    }
                }
                repeat(columns - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Centred label that never breaks mid-word and never ellipsizes: multi-word text wraps at spaces (up to 2 lines);
 * a single word stays on one line at the largest size (down to about half) that fits, measured once before the first draw.
 */
@Composable
internal fun FitText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val wraps = text.contains(' ')
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val maxPx = constraints.maxWidth
        val fitted = remember(text, style, maxPx) {
            var scale = 1f
            if (!wraps && maxPx != Constraints.Infinity) {
                while (scale > 0.55f && measurer.measure(text, style.copy(fontSize = style.fontSize * scale), softWrap = false, maxLines = 1).size.width > maxPx) {
                    scale *= 0.92f
                }
            }
            style.copy(fontSize = style.fontSize * scale)
        }
        Text(text, style = fitted, color = color, textAlign = TextAlign.Center, softWrap = wraps, maxLines = if (wraps) 2 else 1)
    }
}
