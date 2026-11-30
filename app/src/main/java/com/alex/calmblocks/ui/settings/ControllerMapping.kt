package com.alex.calmblocks.ui.settings

import android.view.KeyEvent
import com.alex.calmblocks.ui.game.rememberSideLayout
import com.alex.calmblocks.ui.components.SwitchRow
import com.alex.calmblocks.ui.components.SegmentedRow
import com.alex.calmblocks.data.KEYBOARD_PROFILE
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alex.calmblocks.data.ControllerProfile
import com.alex.calmblocks.data.OkButton
import com.alex.calmblocks.data.PadAction
import com.alex.calmblocks.data.Settings
import com.alex.calmblocks.input.KeyBindings
import com.alex.calmblocks.input.PadButton
import com.alex.calmblocks.input.PadGlyph
import com.alex.calmblocks.input.menuBackButton
import com.alex.calmblocks.ui.components.ChoiceTile
import com.alex.calmblocks.ui.components.ChoiceTiles
import com.alex.calmblocks.ui.components.ListRow
import com.alex.calmblocks.ui.components.MenuGroup
import com.alex.calmblocks.ui.components.QuietTextButton
import com.alex.calmblocks.ui.components.ScreenScaffold
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalAppGraph
import com.alex.calmblocks.ui.theme.LocalSettings
import com.alex.calmblocks.ui.theme.LocalSkin

/** Buttons a remap may capture: D-pad, face buttons, shoulders, triggers, Start and Select (stick presses and stick directions included). */
private val Capturable: Set<Int> = setOf(
    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
    KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT,
    KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR,
) + KeyBindings.STICK_CODES.toSet()

private fun padButtonOf(code: Int): PadButton? = when (code) {
    KeyEvent.KEYCODE_DPAD_UP -> PadButton.DPAD_UP
    KeyEvent.KEYCODE_DPAD_DOWN -> PadButton.DPAD_DOWN
    KeyEvent.KEYCODE_DPAD_LEFT -> PadButton.DPAD_LEFT
    KeyEvent.KEYCODE_DPAD_RIGHT -> PadButton.DPAD_RIGHT
    KeyEvent.KEYCODE_BUTTON_A -> PadButton.SOUTH
    KeyEvent.KEYCODE_BUTTON_B -> PadButton.EAST
    KeyEvent.KEYCODE_BUTTON_X -> PadButton.WEST
    KeyEvent.KEYCODE_BUTTON_Y -> PadButton.NORTH
    KeyEvent.KEYCODE_BUTTON_L1 -> PadButton.L1
    KeyEvent.KEYCODE_BUTTON_R1 -> PadButton.R1
    KeyEvent.KEYCODE_BUTTON_START -> PadButton.START
    KeyEvent.KEYCODE_BUTTON_SELECT -> PadButton.SELECT
    else -> null
}

private fun triggerLabel(code: Int): String? = when (code) {
    KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
    KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
    else -> null
}


private fun keyLabel(code: Int): String = when (code) {
    KeyEvent.KEYCODE_DPAD_LEFT -> "\u2190"
    KeyEvent.KEYCODE_DPAD_RIGHT -> "\u2192"
    KeyEvent.KEYCODE_DPAD_UP -> "\u2191"
    KeyEvent.KEYCODE_DPAD_DOWN -> "\u2193"
    KeyEvent.KEYCODE_SPACE -> "Space"
    KeyEvent.KEYCODE_ESCAPE -> "Esc"
    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "Enter"
    KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "Shift"
    KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> "Ctrl"
    KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> "Alt"
    else -> KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
}

/** Keys the keyboard capture never takes: they leave the app or cancel the capture. */
private val KeyboardReserved: Set<Int> = setOf(KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_APP_SWITCH)

/** Stores the new override for [profileKey]; only non-default entries are kept (see [KeyBindings.withBinding]). */
private fun Settings.withBinding(profileKey: String, landscape: Boolean, keyboard: Boolean, action: PadAction, code: Int): Settings {
    val next = KeyBindings.withBinding(controllerProfiles[profileKey], landscape, keyboard, action, code)
    return copy(controllerProfiles = controllerProfiles + (profileKey to next))
}

private class MapRow(val label: String, val action: PadAction, val note: String? = null)

private val MapRows = listOf(
    MapRow("Move left", PadAction.MOVE_LEFT),
    MapRow("Move right", PadAction.MOVE_RIGHT),
    MapRow("Soft drop", PadAction.SOFT_DROP),
    MapRow("Hard drop", PadAction.HARD_DROP),
    MapRow("Rotate right", PadAction.ROTATE_CW),
    MapRow("Rotate left", PadAction.ROTATE_CCW),
    MapRow("Hold", PadAction.HOLD),
    MapRow("Pause", PadAction.PAUSE),
    MapRow("Restart", PadAction.RESTART, "hold"),
)

/** Keys in a stable order (defaults first, then the rest ascending), one per displayed label (Ctrl left/right show once). */
private fun displayCodes(action: PadAction, codes: List<Int>, keyboard: Boolean): List<Int> {
    val defaults = KeyBindings.defaultBinding(action, keyboard)
    val ordered = defaults.filter { it in codes } + (codes - defaults.toSet()).sorted()
    return ordered.distinctBy { if (keyboard) keyLabel(it) else KeyBindings.codeLabel(it) }
}

/** The keys bound to [action] as glyphs (controller) or key-caps, in stable order. */
@Composable
internal fun BindingChips(action: PadAction, bindings: Map<PadAction, List<Int>>, keyboard: Boolean) {
    val t = LocalSkin.current
    val codes = displayCodes(action, bindings[action].orEmpty(), keyboard)
    if (codes.isEmpty()) Text("Not set", style = CalmText.Sub, color = t.textSecondary)
    codes.forEach { code ->
        if (keyboard) {
            KeyCap(keyLabel(code))
        } else {
            val b = padButtonOf(code)
            if (b != null) PadGlyph(b, 24.dp, t.textPrimary, t.accent)
            else KeyCap(triggerLabel(code) ?: KeyBindings.codeLabel(code))
        }
    }
}

/** A small key-cap label for a keyboard key. */
@Composable
private fun KeyCap(label: String) {
    val t = LocalSkin.current
    Box(
        Modifier.heightIn(min = 28.dp).widthIn(min = 28.dp).clip(RoundedCornerShape(8.dp)).background(t.tonal).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = CalmText.Segment, color = t.textPrimary, maxLines = 1) }
}

@Composable
fun ControllerMappingSettings(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val graph = LocalAppGraph.current
    val s = LocalSettings.current
    val t = LocalSkin.current
    val up = rememberSettingsUpdater()
    val pad by graph.controllers.connected.collectAsStateWithLifecycle()
    val side = rememberSideLayout()

    var keyboard by rememberSaveable { mutableStateOf(pad == null) }
    var landscape by rememberSaveable { mutableStateOf(side) }
    var listening by remember { mutableStateOf<PadAction?>(null) }

    val descriptor = pad?.descriptor
    val profileKey: String? = if (keyboard) KEYBOARD_PROFILE else descriptor
    val profile = profileKey?.let { s.controllerProfiles[it]?.let { p -> KeyBindings.normalized(p, keyboard) } }
    val same = landscape && profile?.remapLandscape == null
    val editable = profileKey != null && !same
    val bindings = KeyBindings.activeBindings(profile, landscape, keyboard, s.hardDropOnDpadUp)

    val ok = KeyBindings.okButton(s, if (keyboard) null else profile)
    val cancelCode = if (menuBackButton(ok) == PadButton.EAST) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A

    LaunchedEffect(profileKey, landscape, keyboard) { listening = null }
    BackHandler(enabled = listening != null) { listening = null }
    DisposableEffect(listening, profileKey, landscape, keyboard, cancelCode) {
        val action = listening
        val key = profileKey
        if (action != null && key != null) {
            if (keyboard) {
                graph.router.keyCapture = capture@{ e ->
                    val code = e.keyCode
                    if (KeyBindings.isControllerKey(e) == true) return@capture false
                    if (code == KeyEvent.KEYCODE_HOME || code == KeyEvent.KEYCODE_APP_SWITCH) return@capture false
                    if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
                        if (code in KeyboardReserved) {
                            listening = null
                        } else {
                            up { it.withBinding(key, landscape, true, action, code) }
                            listening = null
                        }
                    }
                    true
                }
            } else {
                // Buttons and stick directions arrive as codes; anything else (touch-pad keys, volume) is ignored.
                graph.router.codeCapture = capture@{ code ->
                    if (code !in Capturable) return@capture true
                    if (code == cancelCode) {
                        listening = null
                    } else {
                        up { it.withBinding(key, landscape, false, action, code) }
                        listening = null
                    }
                    true
                }
            }
        }
        onDispose {
            graph.router.keyCapture = null
            graph.router.codeCapture = null
        }
    }

    val highlight: Set<PadButton> = listening
        ?.let { a -> bindings[a].orEmpty().mapNotNull(::padButtonOf).toSet() }
        ?: emptySet()

    ScreenScaffold("Button mapping", onBack) {
        MenuGroup {
            SegmentedRow(
                options = listOf("Controller", "Keyboard"),
                selectedIndex = if (keyboard) 1 else 0,
                onSelect = { keyboard = it == 1 },
                subtitle = if (!keyboard && pad == null) "No controller connected" else null,
            )
            SegmentedRow(
                options = listOf("Portrait", "Landscape"),
                selectedIndex = if (landscape) 1 else 0,
                onSelect = { landscape = it == 1 },
            )
            if (landscape && profileKey != null) {
                SwitchRow(
                    "Same as portrait", same,
                    { v ->
                        up { cur ->
                            val p = cur.controllerProfiles[profileKey] ?: ControllerProfile()
                            val next = if (v) p.copy(remapLandscape = null) else p.copy(remapLandscape = p.remap)
                            cur.copy(controllerProfiles = cur.controllerProfiles + (profileKey to next))
                        }
                    },
                    divider = true,
                )
            }
        }

        if (!keyboard) {
            MenuGroup {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PadDiagram(highlight, Modifier.alpha(if (pad == null) 0.5f else 1f))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(pad?.name ?: "No controller connected", style = CalmText.Segment, color = t.textPrimary, modifier = Modifier.weight(1f))
                        if (pad != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).background(t.accent, CircleShape))
                                Text("Connected", style = CalmText.Sub, color = t.textSecondary)
                            }
                        }
                    }
                }
            }
            MenuGroup("OK button") {
                ChoiceTiles(
                    tiles = listOf(
                        ChoiceTile("Bottom", "Xbox style", art = { PadGlyph(PadButton.SOUTH, 40.dp, t.textPrimary, t.accent) }),
                        ChoiceTile("Right", "Nintendo style", art = { PadGlyph(PadButton.EAST, 40.dp, t.textPrimary, t.accent) }),
                    ),
                    selectedIndex = ok.ordinal,
                    onSelect = { i ->
                        val value = OkButton.entries[i]
                        up { cur ->
                            val profiles = if (descriptor == null) cur.controllerProfiles else
                                cur.controllerProfiles + (descriptor to (cur.controllerProfiles[descriptor] ?: ControllerProfile()).copy(okButton = value))
                            cur.copy(okButton = value, controllerProfiles = profiles)
                        }
                    },
                    artHeight = 44.dp,
                )
            }
        }

        if (!keyboard) Caption("Sticks and stick presses can be bound too.")
        MenuGroup("Buttons") {
            MapRows.forEachIndexed { i, row ->
                val action = row.action
                ListRow(
                    title = row.label,
                    trailing = {
                        if (listening == action) {
                            Text(if (keyboard) "Press a key\u2026" else "Press a button or move a stick\u2026", style = CalmText.Segment, color = t.accentInk)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                BindingChips(action, bindings, keyboard)
                                row.note?.takeIf { bindings[action].orEmpty().isNotEmpty() }?.let { Text(it, style = CalmText.Sub, color = t.textSecondary) }
                            }
                        }
                    },
                    onClick = { listening = if (listening == action) null else action },
                    divider = i > 0,
                    enabled = editable,
                )
            }
        }
        if (profileKey == null) {
            Caption("Connect a controller to change its buttons.")
        } else if (same) {
            Caption("Landscape uses the portrait buttons. Turn off \u201cSame as portrait\u201d to change them.")
        }
        if (listening != null) {
            QuietTextButton("Cancel", { listening = null }, Modifier.fillMaxWidth().padding(horizontal = 20.dp))
            Caption(
                if (keyboard) "Press a key to assign it, or Esc to cancel."
                else "Press a button or move a stick to assign it, or ${if (cancelCode == KeyEvent.KEYCODE_BUTTON_B) "B" else "A"} to cancel.",
            )
        }

        QuietTextButton(
            "Reset to defaults",
            {
                listening = null
                val key = profileKey
                if (key != null) up { cur ->
                    val p = cur.controllerProfiles[key] ?: ControllerProfile()
                    val next = if (landscape) p.copy(remapLandscape = emptyMap()) else p.copy(remap = emptyMap())
                    cur.copy(
                        okButton = if (keyboard || landscape) cur.okButton else OkButton.BOTTOM,
                        controllerProfiles = cur.controllerProfiles + (key to next),
                    )
                }
            },
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            enabled = editable,
        )
        Spacer(Modifier.height(16.dp))
    }
}
