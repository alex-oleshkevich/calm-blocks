package com.alex.calmblocks.input

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.alex.calmblocks.core.game.TickInput
import com.alex.calmblocks.data.ControllerProfile
import com.alex.calmblocks.data.KEYBOARD_PROFILE
import com.alex.calmblocks.data.Settings
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface RouterEvent {
    data object PauseRequested : RouterEvent
    data object RestartRequested : RouterEvent
    data object ControllerDisconnected : RouterEvent
    data class MenuKeyPressed(val key: MenuKey) : RouterEvent
}

/**
 * Merges keys, hat/stick/trigger axes and touch gestures into one [TickInput] per tick.
 * Main-thread only. Every source sets a level per action; an action is "held" while any source holds it,
 * and edge actions fire on the aggregate's rising edge, so key + axis reports of one press count once.
 */
class InputRouter {
    enum class Mode { MENU, GAME }

    /** Controller and keyboard remaps are normalised to non-default entries when settings arrive. */
    var settings: Settings = Settings()
        set(value) {
            field = value
            profiles = value.controllerProfiles.mapValues { (k, p) -> KeyBindings.normalized(p, k == KEYBOARD_PROFILE) }
        }

    private var profiles: Map<String, ControllerProfile> = emptyMap()

    /**
     * Temporary first-chance key hook (controller remapping): return true to consume the event before menu/game routing.
     * System Back never reaches it. Set to null when done.
     */
    var keyCapture: ((KeyEvent) -> Boolean)? = null

    /**
     * Temporary capture of bindable codes: stick directions ([KeyBindings.LS_LEFT] …) crossing 0.5, and real key
     * codes (key-down, no repeat) while [keyCapture] is not set. Return true to consume. Set to null when done.
     */
    var codeCapture: ((Int) -> Boolean)? = null

    /** Window is wider than tall: the landscape keymap applies. Changing it clears held input. */
    var landscape: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                clearHeld()
            }
        }

    var mode: Mode = Mode.MENU
        set(value) {
            if (field != value) {
                field = value
                clearHeld()
            }
        }

    private val _lastInput = MutableStateFlow(InputKind.TOUCH)
    val lastInput: StateFlow<InputKind> = _lastInput.asStateFlow()

    private val _events = MutableSharedFlow<RouterEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<RouterEvent> = _events.asSharedFlow()

    private val axis = AxisInput()
    private val prevStick = BooleanArray(8)
    private val prevHat = BooleanArray(4)
    private val prevTrigger = BooleanArray(2)
    private val keyAction = HashMap<Int, GameAction>()
    private val levels = Array(SOURCES) { BooleanArray(ACTIONS.size) }
    private val agg = BooleanArray(ACTIONS.size)

    private var lastDir = 0
    private var dirLatch = 0
    private var softLatch = false
    private var hardPending = false
    private var holdPending = false
    private var shiftPending = 0
    private var softStepsPending = 0
    private val rotations = ArrayDeque<Int>()
    private var restartTicks = 0

    /** Records the kind of input just used (also callable by the Activity for touches outside the game view). */
    fun noteInput(kind: InputKind) {
        if (_lastInput.value != kind) _lastInput.value = kind
    }

    /** Clears everything and tells listeners the active controller went away (auto-pause). */
    fun onControllerDisconnected() {
        clearHeld()
        _events.tryEmit(RouterEvent.ControllerDisconnected)
    }

    fun clearHeld() {
        axis.clear()
        keyAction.clear()
        for (s in levels) s.fill(false)
        agg.fill(false)
        lastDir = 0
        dirLatch = 0
        softLatch = false
        hardPending = false
        holdPending = false
        shiftPending = 0
        softStepsPending = 0
        rotations.clear()
        restartTicks = 0
    }

    // ---- Keys -------------------------------------------------------------------------------------------

    fun onKeyEvent(e: KeyEvent): Boolean {
        val code = e.keyCode
        // System Back arrives through OnBackPressedDispatcher, never here.
        if (code == KeyEvent.KEYCODE_BACK) return false
        keyCapture?.let { if (it(e)) return true }
        if (keyCapture == null) codeCapture?.let { cap ->
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) cap(code)
            return true
        }
        val controller = KeyBindings.isControllerKey(e) ?: return false
        noteInput(if (controller) InputKind.CONTROLLER else InputKind.KEYBOARD)
        val down = e.action == KeyEvent.ACTION_DOWN
        if (e.action != KeyEvent.ACTION_DOWN && e.action != KeyEvent.ACTION_UP) return false
        val profile = if (controller) profileOf(e.device) else profiles[KEYBOARD_PROFILE]

        if (mode == Mode.MENU) {
            val key = if (controller) {
                KeyBindings.padMenuKey(code, KeyBindings.okButton(settings, profile))
            } else {
                KeyBindings.keyboardMenuKey(code)
            } ?: return false
            if (down && e.repeatCount == 0) _events.tryEmit(RouterEvent.MenuKeyPressed(key))
            return true
        }

        val pad = if (controller) {
            KeyBindings.padAction(code, profile, landscape, settings.hardDropOnDpadUp)
        } else {
            KeyBindings.keyboardAction(code, profile, landscape)
        }
        if (down) {
            val action = pad?.let(KeyBindings::toGameAction) ?: return false
            if (e.repeatCount > 0) return true
            if (keyAction.remove(code) != null) {
                // A fresh press of a key still marked held: its key-up was lost (focus change, dialog window).
                // Release first so the action's rising edge fires for this press.
                refreshKeyLevels()
                recompute()
            }
            keyAction[code] = action
        } else {
            if (keyAction.remove(code) == null) return pad != null
        }
        refreshKeyLevels()
        recompute()
        return true
    }

    private fun refreshKeyLevels() {
        val keys = levels[KEY]
        keys.fill(false)
        for (a in keyAction.values) keys[a.ordinal] = true
    }

    // ---- Analog axes ------------------------------------------------------------------------------------

    fun onMotionEvent(e: MotionEvent): Boolean {
        if (e.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK) return false
        if (e.actionMasked != MotionEvent.ACTION_MOVE) return false
        val cap = codeCapture
        if (cap != null) {
            axis.stick.copyInto(prevStick)
            prevHat[0] = axis.hatLeft; prevHat[1] = axis.hatRight; prevHat[2] = axis.hatUp; prevHat[3] = axis.hatDown
            prevTrigger[0] = axis.leftTrigger; prevTrigger[1] = axis.rightTrigger
        }
        axis.update(e)
        if (cap != null) {
            // Rising edges only: sticks as synthetic codes, the hat as D-pad keys, analog triggers as L2/R2.
            for (i in prevStick.indices) if (axis.stick[i] && !prevStick[i]) cap(KeyBindings.STICK_CODES[i])
            if (axis.hatLeft && !prevHat[0]) cap(KeyEvent.KEYCODE_DPAD_LEFT)
            if (axis.hatRight && !prevHat[1]) cap(KeyEvent.KEYCODE_DPAD_RIGHT)
            if (axis.hatUp && !prevHat[2]) cap(KeyEvent.KEYCODE_DPAD_UP)
            if (axis.hatDown && !prevHat[3]) cap(KeyEvent.KEYCODE_DPAD_DOWN)
            if (axis.leftTrigger && !prevTrigger[0]) cap(KeyEvent.KEYCODE_BUTTON_L2)
            if (axis.rightTrigger && !prevTrigger[1]) cap(KeyEvent.KEYCODE_BUTTON_R2)
            return true
        }
        if (axis.anyActive) noteInput(InputKind.CONTROLLER)
        if (mode != Mode.GAME) return false

        val profile = profileOf(e.device)
        val hat = levels[HAT]
        hat.fill(false)
        applyPad(hat, axis.hatLeft, KeyEvent.KEYCODE_DPAD_LEFT, profile)
        applyPad(hat, axis.hatRight, KeyEvent.KEYCODE_DPAD_RIGHT, profile)
        applyPad(hat, axis.hatUp, KeyEvent.KEYCODE_DPAD_UP, profile)
        applyPad(hat, axis.hatDown, KeyEvent.KEYCODE_DPAD_DOWN, profile)

        val stick = levels[STICK]
        stick.fill(false)
        for (i in axis.stick.indices) applyPad(stick, axis.stick[i], KeyBindings.STICK_CODES[i], profile)

        val trig = levels[TRIGGER]
        trig.fill(false)
        applyPad(trig, axis.leftTrigger, KeyEvent.KEYCODE_BUTTON_L2, profile)
        applyPad(trig, axis.rightTrigger, KeyEvent.KEYCODE_BUTTON_R2, profile)
        recompute()
        return true
    }

    private fun applyPad(into: BooleanArray, held: Boolean, code: Int, profile: ControllerProfile?) {
        if (!held) return
        val a = KeyBindings.padAction(code, profile, landscape, settings.hardDropOnDpadUp) ?: return
        into[KeyBindings.toGameAction(a).ordinal] = true
    }

    private fun profileOf(device: InputDevice?): ControllerProfile? =
        device?.descriptor?.let { profiles[it] }

    // ---- Touch ------------------------------------------------------------------------------------------

    fun onGestureShift(cells: Int) {
        noteInput(InputKind.TOUCH)
        if (mode == Mode.GAME) shiftPending += cells
    }

    /** [strokeSpawnGeneration]: the spawn generation of the tap's piece; a delayed rotation of an older piece is dropped. */
    fun onGestureRotate(dir: Int, strokeSpawnGeneration: Int = spawnGeneration) {
        noteInput(InputKind.TOUCH)
        if (mode == Mode.GAME && strokeSpawnGeneration == spawnGeneration) queueRotation(dir)
    }

    /** Rows the finger pushed the piece down (one per swipe step); applied at once, never locks. */
    fun onGestureSoftSteps(rows: Int) {
        noteInput(InputKind.TOUCH)
        if (mode == Mode.GAME) softStepsPending += rows
    }

    /**
     * Fast downward swipe. [strokeSpawnGeneration] is [spawnGeneration] when the stroke began: a stroke that started
     * on an earlier piece never drops the current one.
     */
    fun onGestureHardDrop(strokeSpawnGeneration: Int) {
        noteInput(InputKind.TOUCH)
        if (mode == Mode.GAME && strokeSpawnGeneration == spawnGeneration) hardPending = true
    }

    /** Incremented by every piece spawn (call from the game loop on `PieceSpawned`). */
    var spawnGeneration = 0
        private set

    fun onPieceSpawned() {
        spawnGeneration++
    }

    fun onGestureHold() {
        noteInput(InputKind.TOUCH)
        if (mode == Mode.GAME) holdPending = true
    }

    // ---- Tick -------------------------------------------------------------------------------------------

    /** Held state plus edges since the last call. Call once per game tick. */
    fun drainTick(): TickInput {
        if (mode != Mode.GAME) return TickInput()
        val l = agg[GameAction.LEFT.ordinal]
        val r = agg[GameAction.RIGHT.ordinal]
        var dir = if (l && r) lastDir else if (l) -1 else if (r) 1 else 0
        if (dir == 0) dir = dirLatch
        val soft = agg[GameAction.SOFT_DROP.ordinal] || softLatch

        if (agg[GameAction.RESTART.ordinal]) {
            restartTicks++
            if (restartTicks == RESTART_HOLD_TICKS) {
                _events.tryEmit(RouterEvent.RestartRequested)
                // The new run starts from a clean slate: no held key, latch or queued edge survives the restart.
                clearHeld()
                return TickInput()
            }
        }

        val out = TickInput(
            dir = dir,
            shift = shiftPending,
            softSteps = softStepsPending,
            softDrop = soft,
            rotate = rotations.removeFirstOrNull() ?: 0,
            hold = holdPending,
            hardDrop = hardPending,
        )
        dirLatch = 0
        softLatch = false
        hardPending = false
        holdPending = false
        shiftPending = 0
        softStepsPending = 0
        return out
    }

    // ---- Aggregation ------------------------------------------------------------------------------------

    private fun recompute() {
        for (a in ACTIONS) {
            val i = a.ordinal
            var now = false
            for (s in levels) if (s[i]) { now = true; break }
            if (now == agg[i]) continue
            agg[i] = now
            if (now) rise(a) else if (a == GameAction.RESTART) restartTicks = 0
        }
    }

    private fun rise(a: GameAction) {
        when (a) {
            GameAction.LEFT -> { lastDir = -1; dirLatch = -1 }
            GameAction.RIGHT -> { lastDir = 1; dirLatch = 1 }
            GameAction.SOFT_DROP -> softLatch = true
            GameAction.HARD_DROP -> hardPending = true
            GameAction.ROTATE_CW -> queueRotation(1)
            GameAction.ROTATE_CCW -> queueRotation(-1)
            GameAction.HOLD -> holdPending = true
            GameAction.PAUSE -> _events.tryEmit(RouterEvent.PauseRequested)
            GameAction.RESTART -> restartTicks = 0
        }
    }

    private fun queueRotation(dir: Int) {
        if (dir != 0 && rotations.size < MAX_QUEUED_ROTATIONS) rotations.addLast(if (dir > 0) 1 else -1)
    }

    private companion object {
        val ACTIONS = GameAction.values()
        const val KEY = 0
        const val HAT = 1
        const val STICK = 2
        const val TRIGGER = 3
        const val SOURCES = 4
        const val RESTART_HOLD_TICKS = 60
        const val MAX_QUEUED_ROTATIONS = 4
    }
}
