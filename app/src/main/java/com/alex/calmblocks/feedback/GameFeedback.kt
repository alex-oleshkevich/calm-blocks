package com.alex.calmblocks.feedback

import android.os.SystemClock
import com.alex.calmblocks.audio.FeedbackSelector
import com.alex.calmblocks.audio.GameAudio
import com.alex.calmblocks.audio.HapticKind
import com.alex.calmblocks.audio.SfxId
import com.alex.calmblocks.core.game.GameEvent
import com.alex.calmblocks.data.Settings
import com.alex.calmblocks.data.Vibration
import com.alex.calmblocks.haptics.Haptics
import kotlin.math.pow

/** Turns one tick's core events into sound + haptics (PLAN.md Sections 8 and 9). Cosmetic only. */
class GameFeedback(private val audio: GameAudio, private val haptics: Haptics) {
    private var movedLastTick = false
    private var moveStreak = 0
    private var lastDangerMs = Long.MIN_VALUE / 2

    /** Returns the label to show beside the board for this tick, or null. */
    fun onEvents(events: List<GameEvent>, settings: Settings, controllerDeviceId: Int?): String? {
        var label: String? = null
        var placed = false
        var moved = false

        for (e in events) {
            when (e) {
                is GameEvent.Placed -> {
                    placed = true
                    val o = e.outcome
                    val fb = FeedbackSelector.select(o, settings.clearLabels)
                    // Hard drop volume scales slightly with distance (0.8 … 1.0 over 20 rows).
                    val mainVolume =
                        if (fb.main == SfxId.HARD_DROP) 0.8f + 0.2f * (o.hardDropRows.coerceAtMost(20) / 20f) else 1f
                    // Combo ladder: each combo step lifts the line-clear sound one semitone (cap 12 = an octave).
                    val clearSound = fb.main == SfxId.CLEAR_1 || fb.main == SfxId.CLEAR_2 ||
                        fb.main == SfxId.CLEAR_3 || fb.main == SfxId.CLEAR_4
                    val mainRate = if (clearSound && o.combo >= 1) 2f.pow(o.combo.coerceAtMost(12) / 12f) else 1f
                    audio.play(fb.main, mainRate, mainVolume)
                    fb.accent?.let { audio.play(it, mainRate) }
                    if (o.lines >= 1 && settings.clearVibration) {
                        // One haptic per placement: the clear haptic stands in for lock / hard-drop here.
                        val streak = if (settings.streakBoost) maxOf(o.combo, o.b2bChain - 1, 0) else 0
                        haptics.playClear(o.lines, o.perfectClear, streak, settings.vibration)
                        if (settings.controllerRumble && controllerDeviceId != null) {
                            haptics.rumbleClear(controllerDeviceId, o.lines, o.perfectClear, streak)
                        }
                    } else {
                        haptics.play(fb.haptic, settings.vibration)
                        rumble(fb.haptic, settings, controllerDeviceId)
                    }
                    label = fb.label
                }
                is GameEvent.Moved -> if (!e.byGravity && !e.soft && e.dx != 0) moved = true
                is GameEvent.Rotated ->
                    audio.play(if (e.kickIndex > 0) SfxId.ROTATE_KICK else SfxId.ROTATE, volume = QUIET_ROTATE)
                is GameEvent.Held -> {
                    audio.play(SfxId.HOLD)
                    haptics.play(HapticKind.UI_TICK, settings.vibration)
                }
                GameEvent.HoldDenied -> {
                    audio.play(SfxId.HOLD_DENIED)
                    haptics.play(HapticKind.HOLD_DENIED, settings.vibration)
                }
                is GameEvent.DangerChanged -> if (e.inDanger && settings.dangerWarning) {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastDangerMs >= DANGER_MIN_INTERVAL_MS) {
                        lastDangerMs = now
                        haptics.play(HapticKind.DANGER, settings.vibration)
                    }
                }
                // Silent on purpose: spawns, gravity moves, blocked moves/rotations, goal (result card covers it),
                // game over (see onGameOver), hard drop (the Placed outcome carries it).
                else -> Unit
            }
        }

        // Level-up only matters here when no placement carried it as its accent (never in practice).
        if (!placed) {
            for (e in events) if (e is GameEvent.LevelUp) audio.play(SfxId.LEVEL_UP)
        }

        // Auto-repeat throttle: first step of a streak plays, then every 3rd tick.
        if (moved) {
            moveStreak = if (movedLastTick) moveStreak + 1 else 0
            if (moveStreak % 3 == 0) audio.play(SfxId.MOVE, volume = QUIET_MOVE)
        }
        movedLastTick = moved
        return label
    }

    private var heartTicks = 0

    /**
     * Once per game tick: while the run is live and the stack is in danger, a soft double tick every 120 ticks
     * (2 s, first one 2 s after danger starts). Resets when danger ends, on pause and at game over.
     */
    fun onTick(live: Boolean, inDanger: Boolean, settings: Settings) {
        if (!live || !inDanger || !settings.dangerHeartbeat || settings.vibration == Vibration.OFF) {
            heartTicks = 0
            return
        }
        if (++heartTicks >= HEARTBEAT_TICKS) {
            heartTicks = 0
            haptics.playHeartbeat(settings.vibration)
        }
    }

    /** Game-over result: `new_best` replaces `game_over`; haptic is the matching one. */
    fun onGameOver(newBest: Boolean, settings: Settings, controllerDeviceId: Int? = null) {
        heartTicks = 0
        audio.play(if (newBest) SfxId.NEW_BEST else SfxId.GAME_OVER)
        val kind = if (newBest) HapticKind.NEW_BEST else HapticKind.GAME_OVER
        haptics.play(kind, settings.vibration)
        rumble(HapticKind.GAME_OVER, settings, controllerDeviceId)
    }

    private fun rumble(kind: HapticKind, settings: Settings, deviceId: Int?) {
        if (!settings.controllerRumble || deviceId == null) return
        if (kind == HapticKind.PERFECT || kind == HapticKind.QUAD || kind == HapticKind.GAME_OVER) {
            haptics.rumble(deviceId, kind)
        }
    }

    private companion object {
        const val HEARTBEAT_TICKS = 120
        const val QUIET_MOVE = 0.5f
        const val QUIET_ROTATE = 0.7f
        const val DANGER_MIN_INTERVAL_MS = 5_000L
    }
}
