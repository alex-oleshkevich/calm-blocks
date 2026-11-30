package com.alex.calmblocks.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import com.alex.calmblocks.audio.HapticKind
import com.alex.calmblocks.data.Vibration

/**
 * Gameplay haptics (PLAN.md Section 8). API 30+: composition primitives, each swapped for the nearest primitive this
 * vibrator really plays (see [prim]).
 * API 26+ with amplitude control: amplitude waveforms. API 29+ otherwise: predefined effects.
 * Below that, or without a vibrator: nothing.
 * At most one haptic per 60 ms.
 */
class Haptics(context: Context) {
    private val app = context.applicationContext

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else app.getSystemService(Vibrator::class.java)

    // Binder calls: resolved on first use (in game), not during app start.
    private val usable by lazy { vibrator?.hasVibrator() == true }

    /**
     * Primitives this vibrator really plays: supported and with a non-zero duration (a primitive reported at 0 ms is
     * accepted by the API but ignored by the hardware). API 30 only has the supported flag.
     */
    private val supportedPrimitives: Set<Int> by lazy { if (!usable || Build.VERSION.SDK_INT < 30) emptySet() else {
        val v = vibrator!!
        val all = intArrayOf(
            VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK, VibrationEffect.Composition.PRIMITIVE_THUD,
            VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
        )
        val ok = v.arePrimitivesSupported(*all)
        val durations = if (Build.VERSION.SDK_INT >= 31) v.getPrimitiveDurations(*all) else null
        all.indices.filter { ok[it] && (durations == null || durations[it] > 0) }.map { all[it] }.toSet()
    } }

    /** Compositions are worth trying once at least one primitive works; steps without one are substituted or dropped. */
    private val primitives: Boolean by lazy { supportedPrimitives.isNotEmpty() }

    /** [p] or its nearest supported substitute, with the scale adjusted; null when nothing in its chain works. */
    private fun prim(p: Int, scale: Float): Pair<Int, Float>? {
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val low = VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        val thud = VibrationEffect.Composition.PRIMITIVE_THUD
        val chain: List<Pair<Int, Float>> = when (p) {
            tick -> listOf(tick to 1f, low to 1f, click to 0.6f)
            low -> listOf(low to 1f, tick to 1f, click to 0.5f)
            thud -> listOf(thud to 1f, click to 1f)
            click -> listOf(click to 1f, thud to 0.8f)
            else -> listOf(p to 1f, click to 1f)
        }
        for ((q, f) in chain) if (q in supportedPrimitives) return q to scale * f
        return null
    }

    /** A composition of [steps] at [scale] using only working primitives; null if no step survives. */
    private fun compose(steps: List<Step>, scale: Float): VibrationEffect? {
        val c = VibrationEffect.startComposition()
        var n = 0
        var carried = 0
        for (st in steps) {
            val r = prim(st.primitive, st.scale)
            if (r == null) { carried += st.delayMs; continue }
            c.addPrimitive(r.first, (r.second * scale).coerceIn(0.05f, 1f), st.delayMs + carried)
            carried = 0
            n++
        }
        return if (n == 0) null else c.compose()
    }

    private var lastPlayMs = Long.MIN_VALUE / 2

    fun play(kind: HapticKind, level: Vibration) {
        if (level == Vibration.OFF || !usable) return
        val now = SystemClock.uptimeMillis()
        if (now - lastPlayMs < MIN_INTERVAL_MS) return
        val scale = if (level == Vibration.LIGHT) 0.5f else 1f
        val steps = kindSteps(kind)
        val effect = (if (primitives) compose(steps, scale) else null)
            ?: (if (Build.VERSION.SDK_INT >= 26 && vibrator?.hasAmplitudeControl() == true) waveform(steps, scale) else null)
            ?: if (Build.VERSION.SDK_INT >= 29) predefined(kind, level == Vibration.LIGHT) else null
        effect ?: return
        lastPlayMs = now
        val v = vibrator ?: return
        vibrateGame(v, effect)
    }

    /**
     * Haptic for a placement that removed [lines] ≥ 1 rows: heavier with more lines. [streak] (≥ 0, 0 = none) adds
     * ~15 % intensity per step and, from 2, one short tick at the end (from 4, two). Total ≤ 250 ms.
     * Patterns (scale before boost): 1 line TICK .45; 2 CLICK .6; 3 CLICK .8 + TICK .5; 4 THUD .9 + CLICK .5 +
     * TICK .35; perfect clear THUD 1.0 + CLICK .7 + TICK .5. Light = ×0.6.
     */
    fun playClear(lines: Int, perfect: Boolean, streak: Int, level: Vibration) {
        if (level == Vibration.OFF || !usable) return
        val now = SystemClock.uptimeMillis()
        if (now - lastPlayMs < MIN_INTERVAL_MS) return
        val v = vibrator ?: return
        val scale = (if (level == Vibration.LIGHT) 0.6f else 1f) * boost(streak)
        val steps = clearSteps(lines, perfect, streak)
        val effect: VibrationEffect = (if (primitives) compose(steps, scale) else null) ?: when {
            Build.VERSION.SDK_INT >= 26 && v.hasAmplitudeControl() -> waveform(steps, scale)
            Build.VERSION.SDK_INT >= 29 -> {
                var strength = if (perfect || lines >= 3) 2 else if (lines == 2) 1 else 0
                if (streak >= 2) strength++
                if (level == Vibration.LIGHT) strength--
                VibrationEffect.createPredefined(
                    when (strength.coerceIn(0, 2)) {
                        0 -> VibrationEffect.EFFECT_TICK
                        1 -> VibrationEffect.EFFECT_CLICK
                        else -> VibrationEffect.EFFECT_HEAVY_CLICK
                    },
                )
            }
            else -> return
        }
        lastPlayMs = now
        vibrateGame(v, effect)
    }

    /** Settings preview: the clear haptic as gameplay would play it; [streak] true = a streak of 3 (if boost is on). */
    fun previewClear(lines: Int, streak: Boolean, settings: com.alex.calmblocks.data.Settings) {
        if (!settings.clearVibration) return
        lastPlayMs = Long.MIN_VALUE / 2
        playClear(lines, false, if (streak && settings.streakBoost) 3 else 0, settings.vibration)
    }

    /**
     * Gameplay haptics are interactive media, not touch feedback: USAGE_TOUCH follows the system "Touch feedback"
     * intensity, which handhelds (Retroid) ship OFF, silently dropping every game vibration.
     */
    @androidx.annotation.RequiresApi(33)
    private fun gameAttrs(): VibrationAttributes = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA)

    /**
     * Game vibrations are interactive media: API 33+ USAGE_MEDIA attributes, so the system "Touch feedback"
     * intensity (OFF on handhelds) does not drop them. API 26–32 pass an AudioAttributes with USAGE_GAME, which the
     * framework may still treat as touch feedback; nothing more is available there.
     */
    @Suppress("DEPRECATION")
    private fun vibrateGame(v: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, gameAttrs())
        } else {
            v.vibrate(effect, android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_GAME).build())
        }
    }

    /** Danger heartbeat: TICK 0.35, 120 ms gap, TICK 0.25 (Light ×0.6); a two-pulse waveform without primitives or amplitude control (API 26+). */
    fun playHeartbeat(level: Vibration) {
        if (level == Vibration.OFF || !usable) return
        val v = vibrator ?: return
        val scale = if (level == Vibration.LIGHT) 0.6f else 1f
        val now = SystemClock.uptimeMillis()
        if (now - lastPlayMs < HEARTBEAT_MIN_GAP_MS) return
        fun fire(e: VibrationEffect) = vibrateGame(v, e)
        lastPlayMs = now
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val beat = if (primitives) compose(listOf(Step(tick, 0.35f), Step(tick, 0.25f, 120)), scale) else null
        when {
            beat != null -> fire(beat)
            Build.VERSION.SDK_INT >= 26 && v.hasAmplitudeControl() -> fire(
                VibrationEffect.createWaveform(
                    longArrayOf(10, 120, 10),
                    intArrayOf((255 * 0.35f * scale).toInt().coerceAtLeast(1), 0, (255 * 0.25f * scale).toInt().coerceAtLeast(1)),
                    -1,
                ),
            )
            // One two-pulse effect (full strength: no amplitude control here), so nothing is left pending.
            Build.VERSION.SDK_INT >= 26 -> fire(VibrationEffect.createWaveform(longArrayOf(0, 10, 120, 10), -1))
        }
    }

    /** Settings preview of the heartbeat. */
    fun previewHeartbeat(settings: com.alex.calmblocks.data.Settings) = playHeartbeat(settings.vibration)

    private fun boost(streak: Int) = 1f + 0.15f * streak.coerceAtLeast(0)

    private fun clearSteps(lines: Int, perfect: Boolean, streak: Int): List<Step> {
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        val thud = VibrationEffect.Composition.PRIMITIVE_THUD
        val out = ArrayList<Step>(5)
        when {
            perfect -> { out += Step(thud, 1f); out += Step(click, 0.7f, 40); out += Step(tick, 0.5f, 40) }
            lines >= 4 -> { out += Step(thud, 0.9f); out += Step(click, 0.5f, 40); out += Step(tick, 0.35f, 40) }
            lines == 3 -> { out += Step(click, 0.8f); out += Step(tick, 0.5f, 40) }
            lines == 2 -> out += Step(click, 0.6f)
            else -> out += Step(tick, 0.45f)
        }
        val extras = if (streak >= 4) 2 else if (streak >= 2) 1 else 0
        repeat(extras) { out += Step(tick, 0.4f, 30) }
        return out
    }

    /** Amplitude waveform for API 26–30 with amplitude control: primitives become short pulses of 10/20/35 ms. */
    private fun waveform(steps: List<Step>, scale: Float): VibrationEffect {
        val timings = ArrayList<Long>()
        val amps = ArrayList<Int>()
        for (st in steps) {
            if (st.delayMs > 0) { timings += st.delayMs.toLong(); amps += 0 }
            timings += when (st.primitive) {
                VibrationEffect.Composition.PRIMITIVE_THUD -> 35L
                VibrationEffect.Composition.PRIMITIVE_CLICK -> 20L
                else -> 10L
            }
            amps += (255 * (st.scale * scale).coerceIn(0.05f, 1f)).toInt().coerceIn(1, 255)
        }
        return VibrationEffect.createWaveform(timings.toLongArray(), amps.toIntArray(), -1)
    }

    /** Controller rumble mirroring a clear of 3+ lines (or a perfect clear), scaled by the streak; ≤ 50 % amplitude. */
    fun rumbleClear(deviceId: Int, lines: Int, perfect: Boolean, streak: Int) {
        if (Build.VERSION.SDK_INT < 31) return
        val (ms, amp) = when {
            perfect -> 120L to 100
            lines >= 4 -> 100L to 90
            lines == 3 -> 70L to 70
            else -> return
        }
        val pad = padVibrator(deviceId) ?: return
        if (!pad.hasAmplitudeControl()) return
        pad.vibrate(VibrationEffect.createOneShot(ms, (amp * boost(streak)).toInt().coerceIn(1, 127)))
    }

    private class Step(val primitive: Int, val scale: Float, val delayMs: Int = 0)

    private fun kindSteps(kind: HapticKind): List<Step> {
        val tick = VibrationEffect.Composition.PRIMITIVE_TICK
        val click = VibrationEffect.Composition.PRIMITIVE_CLICK
        val low = VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        val thud = VibrationEffect.Composition.PRIMITIVE_THUD
        val fall = VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
        val rise = VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
        return when (kind) {
            HapticKind.LOCK -> listOf(Step(low, 0.4f))
            HapticKind.HARD_DROP -> listOf(Step(click, 0.5f))
            HapticKind.CLEAR_1 -> listOf(Step(click, 0.4f))
            HapticKind.CLEAR_2 -> listOf(Step(click, 0.55f))
            HapticKind.CLEAR_3 -> listOf(Step(click, 0.7f))
            HapticKind.QUAD -> listOf(Step(thud, 0.8f))
            HapticKind.TSPIN -> listOf(Step(tick, 0.6f), Step(tick, 0.6f, 60))
            HapticKind.PERFECT -> listOf(Step(rise, 0.6f), Step(click, 0.6f, 40))
            HapticKind.GAME_OVER -> listOf(Step(fall, 0.6f))
            HapticKind.NEW_BEST -> listOf(Step(rise, 0.5f))
            HapticKind.DANGER -> listOf(Step(low, 0.3f), Step(low, 0.3f, 80))
            HapticKind.HOLD_DENIED -> listOf(Step(low, 0.3f))
            HapticKind.UI_TICK -> listOf(Step(tick, 0.3f))
        }
    }

    /** 0 = tick, 1 = click, 2 = heavy click; Light drops one step. */
    private fun predefined(kind: HapticKind, light: Boolean): VibrationEffect? {
        var strength = when (kind) {
            HapticKind.QUAD, HapticKind.PERFECT, HapticKind.GAME_OVER -> 2
            HapticKind.HARD_DROP, HapticKind.CLEAR_1, HapticKind.CLEAR_2, HapticKind.CLEAR_3,
            HapticKind.TSPIN, HapticKind.NEW_BEST -> 1
            HapticKind.LOCK, HapticKind.DANGER, HapticKind.HOLD_DENIED,
            HapticKind.UI_TICK -> 0
        }
        if (light) strength = (strength - 1).coerceAtLeast(0)
        return VibrationEffect.createPredefined(
            when (strength) {
                0 -> VibrationEffect.EFFECT_TICK
                1 -> VibrationEffect.EFFECT_CLICK
                else -> VibrationEffect.EFFECT_HEAVY_CLICK
            },
        )
    }

    /** Controller rumble for PERFECT, QUAD and GAME_OVER (clears of 3+ lines use [rumbleClear]); ≤ 120 ms, ≤ 50 % amplitude; only pads with amplitude control. */
    fun rumble(deviceId: Int, kind: HapticKind) {
        if (Build.VERSION.SDK_INT < 31) return
        val (ms, amp) = when (kind) {
            HapticKind.QUAD -> 100L to 110
            HapticKind.PERFECT -> 120L to 90
            HapticKind.GAME_OVER -> 120L to 70
            else -> return
        }
        val pad = padVibrator(deviceId) ?: return
        if (!pad.hasAmplitudeControl()) return
        pad.vibrate(VibrationEffect.createOneShot(ms, amp.coerceAtMost(127)))
    }

    companion object {
        private const val MIN_INTERVAL_MS = 60L
        private const val HEARTBEAT_MIN_GAP_MS = 150L

        private fun padVibrator(deviceId: Int): Vibrator? {
            if (Build.VERSION.SDK_INT < 31) return null
            return InputDevice.getDevice(deviceId)?.vibratorManager?.defaultVibrator
        }

        /** True when the pad can rumble with amplitude control; settings only offer the toggle then. */
        fun padSupportsRumble(deviceId: Int): Boolean {
            val v = padVibrator(deviceId) ?: return false
            return v.hasVibrator() && v.hasAmplitudeControl()
        }
    }
}
