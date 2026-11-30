package com.alex.calmblocks.input

import android.view.InputDevice
import android.view.KeyEvent
import com.alex.calmblocks.data.ControllerProfile
import com.alex.calmblocks.data.OkButton
import com.alex.calmblocks.data.PadAction
import com.alex.calmblocks.data.Settings

/** Default controller table (bound by button position), keyboard table, and OK-button resolution. */
object KeyBindings {

    // Synthetic codes for stick directions (real key codes are positive), bindable like keys.
    const val LS_LEFT = -1001
    const val LS_RIGHT = -1002
    const val LS_UP = -1003
    const val LS_DOWN = -1004
    const val RS_LEFT = -1011
    const val RS_RIGHT = -1012
    const val RS_UP = -1013
    const val RS_DOWN = -1014

    /** In the order of [AxisInput.stick]. */
    val STICK_CODES = intArrayOf(LS_LEFT, LS_RIGHT, LS_UP, LS_DOWN, RS_LEFT, RS_RIGHT, RS_UP, RS_DOWN)

    /** Human label of a bindable code: stick directions, L3/R3, pad buttons, keyboard keys. */
    fun codeLabel(code: Int): String = when (code) {
        LS_LEFT -> "Left stick ←"
        LS_RIGHT -> "Left stick →"
        LS_UP -> "Left stick ↑"
        LS_DOWN -> "Left stick ↓"
        RS_LEFT -> "Right stick ←"
        RS_RIGHT -> "Right stick →"
        RS_UP -> "Right stick ↑"
        RS_DOWN -> "Right stick ↓"
        KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
        KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
        KeyEvent.KEYCODE_DPAD_LEFT -> "D-pad ←"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "D-pad →"
        KeyEvent.KEYCODE_DPAD_UP -> "D-pad ↑"
        KeyEvent.KEYCODE_DPAD_DOWN -> "D-pad ↓"
        else -> {
            val name = KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").removePrefix("BUTTON_")
            if (name.length <= 3) name else name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    /** Position-based defaults. Android reports South/East/West/North as A/B/X/Y. */
    fun defaultPadAction(code: Int): PadAction? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> PadAction.MOVE_LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> PadAction.MOVE_RIGHT
        KeyEvent.KEYCODE_DPAD_DOWN -> PadAction.SOFT_DROP
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_Y -> PadAction.HARD_DROP
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_R2 -> PadAction.ROTATE_CW
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_L2 -> PadAction.ROTATE_CCW
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> PadAction.HOLD
        KeyEvent.KEYCODE_BUTTON_START -> PadAction.PAUSE
        KeyEvent.KEYCODE_BUTTON_SELECT -> PadAction.RESTART
        LS_LEFT -> PadAction.MOVE_LEFT
        LS_RIGHT -> PadAction.MOVE_RIGHT
        LS_DOWN -> PadAction.SOFT_DROP
        else -> null // L3/R3, left stick up and the whole right stick are unbound by default
    }

    private fun defaultSet(action: PadAction, keyboard: Boolean): Set<Int> =
        defaultBinding(action, keyboard).filter { !(keyboard && it == KeyEvent.KEYCODE_ESCAPE) }.toSet()

    /**
     * Drops the entries of every action whose keys are exactly its default keys (they would change nothing). An action
     * bound to only some of its defaults keeps its entries: they are what suppresses the other defaults.
     */
    private fun strip(m: Map<Int, PadAction>, keyboard: Boolean): Map<Int, PadAction> {
        if (m.isEmpty()) return m
        val keysOf = HashMap<PadAction, MutableSet<Int>>()
        for ((c, a) in m) keysOf.getOrPut(a) { HashSet() }.add(c)
        val redundant = keysOf.filter { (a, codes) -> codes == defaultSet(a, keyboard) }.keys
        return if (redundant.isEmpty()) m else m.filterValues { it !in redundant }
    }

    /** The profile's overrides only (older saves stored whole tables). Apply once when settings arrive. */
    fun normalized(profile: ControllerProfile, keyboard: Boolean): ControllerProfile {
        val portrait = strip(profile.remap, keyboard)
        val landscape = profile.remapLandscape?.let { strip(it, keyboard) }
        return if (portrait === profile.remap && landscape === profile.remapLandscape) profile
        else profile.copy(remap = portrait, remapLandscape = landscape)
    }

    /** The overrides in force: the landscape map when landscape and the player set one, else the portrait map. */
    fun activeMap(profile: ControllerProfile?, landscape: Boolean, keyboard: Boolean): Map<Int, PadAction> {
        if (profile == null) return emptyMap()
        return if (landscape) profile.remapLandscape ?: profile.remap else profile.remap
    }

    /**
     * Gameplay action for a controller key: an explicit override first, then the default (D-pad up → hard drop only
     * when the setting is on). Overriding an action replaces its default buttons.
     */
    fun padAction(code: Int, profile: ControllerProfile?, landscape: Boolean, hardDropOnDpadUp: Boolean): PadAction? {
        val map = activeMap(profile, landscape, false)
        map[code]?.let { return it }
        val a = defaultPadAction(code) ?: return null
        if (code == KeyEvent.KEYCODE_DPAD_UP && !hardDropOnDpadUp) return null
        if (a in map.values) return null
        return a
    }

    /** Keyboard counterpart of [padAction]; Esc is always Pause and cannot be remapped away. */
    fun keyboardAction(code: Int, profile: ControllerProfile?, landscape: Boolean): PadAction? {
        if (code == KeyEvent.KEYCODE_ESCAPE) return PadAction.PAUSE
        val map = activeMap(profile, landscape, true)
        map[code]?.let { return it }
        val a = defaultKeyboardAction(code) ?: return null
        return if (a in map.values) null else a
    }

    /**
     * The profile's overrides after giving [action] exactly [code] (taken from any other action; [action]'s own old
     * overrides go). Only entries that change something are stored, so settings like "Hard drop on D-pad up" keep working.
     */
    fun withBinding(profile: ControllerProfile?, landscape: Boolean, keyboard: Boolean, action: PadAction, code: Int): ControllerProfile {
        val table = HashMap(activeMap(profile?.let { normalized(it, keyboard) }, landscape, keyboard))
        table.values.removeAll { it == action }
        table[code] = action
        val stripped = strip(table, keyboard)
        table.clear()
        table.putAll(stripped)
        val base = profile ?: ControllerProfile()
        return if (landscape) base.copy(remapLandscape = table) else base.copy(remap = table)
    }

    private val PadKeys = listOf(
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT,
        LS_LEFT, LS_RIGHT, LS_DOWN,
    )

    private val BoardKeys = listOf(
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_CTRL_LEFT,
        KeyEvent.KEYCODE_CTRL_RIGHT, KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_P,
    )

    /** Default key codes of [action] on a keyboard or a controller. */
    fun defaultBinding(action: PadAction, keyboard: Boolean): List<Int> =
        if (keyboard) BoardKeys.filter { defaultKeyboardAction(it) == action }
        else PadKeys.filter { defaultPadAction(it) == action }

    /** Key codes per action after the profile's remap (active map for the orientation). Esc always shows under Pause. */
    fun activeBindings(
        profile: ControllerProfile?, landscape: Boolean, keyboard: Boolean, hardDropOnDpadUp: Boolean = true,
    ): Map<PadAction, List<Int>> {
        val map = activeMap(profile, landscape, keyboard)
        return PadAction.entries.associateWith { a ->
            val keys = if (a in map.values) map.filterValues { it == a }.keys.toList()
            else defaultBinding(a, keyboard).filter {
                it !in map.keys && (keyboard || hardDropOnDpadUp || it != KeyEvent.KEYCODE_DPAD_UP)
            }
            if (keyboard && a == PadAction.PAUSE && KeyEvent.KEYCODE_ESCAPE !in keys) keys + KeyEvent.KEYCODE_ESCAPE else keys
        }
    }

    private fun defaultKeyboardAction(code: Int): PadAction? = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> PadAction.MOVE_LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> PadAction.MOVE_RIGHT
        KeyEvent.KEYCODE_DPAD_DOWN -> PadAction.SOFT_DROP
        KeyEvent.KEYCODE_SPACE -> PadAction.HARD_DROP
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_X -> PadAction.ROTATE_CW
        KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> PadAction.ROTATE_CCW
        KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> PadAction.HOLD
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_P -> PadAction.PAUSE
        else -> null
    }

    fun toGameAction(a: PadAction): GameAction = when (a) {
        PadAction.MOVE_LEFT -> GameAction.LEFT
        PadAction.MOVE_RIGHT -> GameAction.RIGHT
        PadAction.SOFT_DROP -> GameAction.SOFT_DROP
        PadAction.HARD_DROP -> GameAction.HARD_DROP
        PadAction.ROTATE_CW -> GameAction.ROTATE_CW
        PadAction.ROTATE_CCW -> GameAction.ROTATE_CCW
        PadAction.HOLD -> GameAction.HOLD
        PadAction.PAUSE -> GameAction.PAUSE
        PadAction.RESTART -> GameAction.RESTART
    }

    /** Effective OK button: the device profile's override, else the global setting. */
    fun okButton(settings: Settings, profile: ControllerProfile?): OkButton = profile?.okButton ?: settings.okButton

    fun confirmKeyCode(ok: OkButton): Int =
        if (ok == OkButton.BOTTOM) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B

    fun backKeyCode(ok: OkButton): Int =
        if (ok == OkButton.BOTTOM) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A

    /** Menu key for a controller key code; D-pad directions return null (Compose focus handles them). */
    fun padMenuKey(code: Int, ok: OkButton): MenuKey? = when (code) {
        confirmKeyCode(ok), KeyEvent.KEYCODE_DPAD_CENTER -> MenuKey.CONFIRM
        backKeyCode(ok) -> MenuKey.BACK
        else -> null
    }

    fun keyboardMenuKey(code: Int): MenuKey? = when (code) {
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_SPACE -> MenuKey.CONFIRM
        KeyEvent.KEYCODE_ESCAPE -> MenuKey.BACK
        else -> null
    }

    /**
     * True for a controller, false for a keyboard, null for anything else. Keys of unknown or no source (TV remotes,
     * `adb input keyevent`) are classified by their key code: gamepad buttons are a controller, keys the keyboard
     * tables know are a keyboard.
     */
    fun isControllerKey(e: KeyEvent): Boolean? {
        val code = e.keyCode
        val src = e.source
        if (KeyEvent.isGamepadButton(code)) return true
        if (src and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            src and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        ) return true
        val keyboard = src and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD
        if (keyboard) return false
        if (src and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD) return true
        return if (defaultKeyboardAction(code) != null || keyboardMenuKey(code) != null) false else null
    }
}
