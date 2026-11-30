package com.alex.calmblocks.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import com.alex.calmblocks.ui.components.MenuGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.alex.calmblocks.ui.theme.LocalAppGraph
import com.alex.calmblocks.input.KeyBindings
import com.alex.calmblocks.data.PadAction
import com.alex.calmblocks.data.KEYBOARD_PROFILE
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alex.calmblocks.input.InputKind
import com.alex.calmblocks.input.PadButton
import com.alex.calmblocks.input.PadGlyph
import com.alex.calmblocks.ui.components.BoardPreview
import com.alex.calmblocks.ui.components.Icon24
import com.alex.calmblocks.ui.components.ListRow
import com.alex.calmblocks.ui.components.PrimaryButton
import com.alex.calmblocks.ui.components.ScreenScaffold
import com.alex.calmblocks.ui.components.UiIcon
import com.alex.calmblocks.ui.components.autoFocus
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.game.rememberSideLayout
import com.alex.calmblocks.ui.theme.LocalInputKind
import com.alex.calmblocks.ui.theme.LocalSettings
import com.alex.calmblocks.ui.theme.LocalSkin

/** Width of the landscape header column (back button + title) that content must stay clear of. */
private val LandscapeGutter = 160.dp

private class HowToStep(val title: String, val text: String)

private val Steps = listOf(
    HowToStep("Move", "Swipe left or right to move the piece."),
    HowToStep("Rotate", "Tap anywhere to rotate the piece."),
    HowToStep("Drop", "Swipe down fast or double-tap the lower part of the screen to drop. Drag down slowly to push. Flick up or tap Hold to keep a piece."),
)

/** Reachable only from Settings. Touch: three illustrated steps; controller: the button chart. */
@Composable
fun HowToPlay(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    when (LocalInputKind.current) {
        InputKind.CONTROLLER -> ControllerHowTo(onBack)
        InputKind.KEYBOARD -> KeyboardHowTo(onBack)
        InputKind.TOUCH -> TouchHowTo(onBack)
    }
}

@Composable
private fun TouchHowTo(onBack: () -> Unit) {
    val land = rememberSideLayout()
    val t = LocalSkin.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val steps = Steps
    val last = step == steps.lastIndex

    val demo: @Composable () -> Unit = {
        val cell = if (land) 11.dp else 14.dp
        Box(Modifier.padding(8.dp).size(cell * 10, cell * 20)) {
            BoardPreview(t, cell, ghost = false)
            GestureOverlay(step, cell * 10, cell * 20)
        }
    }
    val text: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                Modifier.semantics { contentDescription = "Step ${step + 1} of ${steps.size}" },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                steps.indices.forEach { i ->
                    Box(
                        Modifier
                            .height(8.dp)
                            .width(if (i == step) 22.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (i == step) t.accent else t.textPrimary.copy(alpha = 0.2f)),
                    )
                }
            }
            // All steps are laid out in one box (only the current one is visible) so the slot never changes height.
            Box(Modifier.fillMaxWidth()) {
                steps.forEachIndexed { i, st ->
                    Column(
                        Modifier.fillMaxWidth().then(if (i == step) Modifier else Modifier.alpha(0f).clearAndSetSemantics { }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(st.title, style = CalmText.Dialog, color = t.textPrimary, textAlign = TextAlign.Center)
                        Text(st.text, style = CalmText.Row.copy(fontWeight = FontWeight.Normal, lineHeight = 22.sp), color = t.textSecondary, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
    val button: @Composable (Modifier) -> Unit = { modifier ->
        PrimaryButton(
            if (last) "Done" else "Next",
            { if (last) onBack() else step += 1 },
            modifier.fillMaxWidth(),
        )
    }

    ScreenScaffold("How to play", onBack, scroll = false) {
        if (land) {
            Row(
                Modifier.weight(1f).fillMaxWidth().padding(end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                demo()
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    text(Modifier.fillMaxWidth())
                    button(Modifier)
                }
            }
        } else {
            // Content is centred in the free space; the button stays at the bottom, above the insets.
            Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    demo()
                    text(Modifier.fillMaxWidth())
                }
            }
            button(Modifier.padding(horizontal = 20.dp))
        }
    }
}

/** Gesture hints drawn over the preview board (prototype HOWTO_TOUCH). */
@Composable
private fun GestureOverlay(step: Int, w: Dp, h: Dp) {
    val t = LocalSkin.current
    @Composable
    fun Glyph(icon: UiIcon, size: Dp, fx: Float, fy: Float, tint: Color, strokeWidth: Float = 2.4f) {
        Box(Modifier.offset(w * fx - size / 2, h * fy - size / 2)) { Icon24(icon, size = size, tint = tint, strokeWidth = strokeWidth) }
    }

    @Composable
    fun Ring(icon: UiIcon, fx: Float, fy: Float, soft: Boolean = false) {
        val d = 46.dp
        val tint = if (soft) t.textSecondary else t.accent
        Box(
            Modifier.offset(w * fx - d / 2, h * fy - d / 2).size(d).clip(CircleShape).background(tint.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) { Icon24(icon, size = 26.dp, tint = tint, strokeWidth = 2.4f) }
    }

    when (step) {
        0 -> {
            Glyph(UiIcon.LEFT_RIGHT, 64.dp, 0.5f, 0.52f, t.accent)
            Ring(UiIcon.HAND, 0.5f, 0.78f)
        }
        1 -> {
            Ring(UiIcon.CW, 0.5f, 0.5f)
        }
        else -> {
            Glyph(UiIcon.DOWN_ARROW, 56.dp, 0.4f, 0.55f, t.accent, 2.6f)
            Ring(UiIcon.HAND, 0.4f, 0.86f, soft = true)
            Glyph(UiIcon.UP, 40.dp, 0.8f, 0.2f, t.textSecondary)
        }
    }
}

private class ChartEntry(val title: String, val actions: List<PadAction>)

private val Chart = listOf(
    ChartEntry("Move", listOf(PadAction.MOVE_LEFT, PadAction.MOVE_RIGHT)),
    ChartEntry("Soft drop", listOf(PadAction.SOFT_DROP)),
    ChartEntry("Hard drop", listOf(PadAction.HARD_DROP)),
    ChartEntry("Rotate", listOf(PadAction.ROTATE_CW, PadAction.ROTATE_CCW)),
    ChartEntry("Hold", listOf(PadAction.HOLD)),
    ChartEntry("Pause", listOf(PadAction.PAUSE)),
)

/** The player's own bindings for the current device and orientation, one row per gameplay action. */
@Composable
private fun BindingChart(keyboard: Boolean) {
    val graph = LocalAppGraph.current
    val s = LocalSettings.current
    val pad by graph.controllers.connected.collectAsStateWithLifecycle()
    val key = if (keyboard) KEYBOARD_PROFILE else pad?.descriptor
    val bindings = KeyBindings.activeBindings(key?.let { s.controllerProfiles[it] }, rememberSideLayout(), keyboard, s.hardDropOnDpadUp)
    MenuGroup {
        Chart.forEachIndexed { i, entry ->
            ListRow(
                entry.title,
                trailing = { entry.actions.forEach { BindingChips(it, bindings, keyboard) } },
                divider = i > 0,
            )
        }
    }
}

@Composable
private fun ControllerHowTo(onBack: () -> Unit) {
    ScreenScaffold("How to play", onBack) {
        MenuGroup { Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { PadDiagram(emptySet()) } }
        BindingChart(keyboard = false)
        PrimaryButton("Done", onBack, Modifier.fillMaxWidth().padding(horizontal = 20.dp).autoFocus())
    }
}

@Composable
private fun KeyboardHowTo(onBack: () -> Unit) {
    ScreenScaffold("How to play", onBack) {
        BindingChart(keyboard = true)
        PrimaryButton("Done", onBack, Modifier.fillMaxWidth().padding(horizontal = 20.dp).autoFocus())
    }
}
