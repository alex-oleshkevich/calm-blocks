package com.alex.calmblocks.audio

import com.alex.calmblocks.core.game.PlacementOutcome
import com.alex.calmblocks.core.model.TSpin

enum class HapticKind {
    LOCK, HARD_DROP, CLEAR_1, CLEAR_2, CLEAR_3, QUAD, TSPIN, PERFECT,
    GAME_OVER, NEW_BEST, DANGER, HOLD_DENIED, UI_TICK,
}

/** The whole response to one placement: exactly one haptic, one main sound, at most one accent and one label. */
data class PlacementFeedback(
    val haptic: HapticKind,
    val main: SfxId,
    val accent: SfxId?,
    val label: String?,
)

/** Pure priority tables from PLAN.md Section 8 → "One placement, one response". */
object FeedbackSelector {

    fun select(o: PlacementOutcome, clearLabels: Boolean): PlacementFeedback {
        val tSpin = o.tSpin != TSpin.NONE
        val lines = o.lines

        val haptic = when {
            o.perfectClear -> HapticKind.PERFECT
            lines >= 4 -> HapticKind.QUAD
            tSpin && lines > 0 -> HapticKind.TSPIN
            lines == 3 -> HapticKind.CLEAR_3
            lines == 2 -> HapticKind.CLEAR_2
            lines == 1 -> HapticKind.CLEAR_1
            o.hardDropRows > 0 -> HapticKind.HARD_DROP
            else -> HapticKind.LOCK
        }

        val main = when {
            o.perfectClear -> SfxId.PERFECT_CLEAR
            lines >= 4 -> SfxId.CLEAR_4
            lines == 3 -> SfxId.CLEAR_3
            lines == 2 -> SfxId.CLEAR_2
            lines == 1 -> SfxId.CLEAR_1
            tSpin -> SfxId.TWIST
            o.hardDropRows > 0 -> SfxId.HARD_DROP
            else -> SfxId.LOCK
        }

        val accent = when {
            o.levelAfter > o.levelBefore -> SfxId.LEVEL_UP
            o.backToBack -> SfxId.B2B
            tSpin && lines > 0 -> SfxId.TWIST
            else -> null
        }

        // One label. A back-to-back clear says so: the base name plus "B2B ×n", n = difficult clears in the chain
        // (so the first bonus reads "×2"). "All clear" wins outright.
        val b2b = if (o.backToBack) " · B2B ×${o.b2bChain + 1}" else ""
        val label = if (!clearLabels) null else when {
            o.perfectClear -> "All clear"
            tSpin -> "Twist$b2b"
            lines >= 4 -> "Quad$b2b"
            o.backToBack -> "B2B ×${o.b2bChain + 1}"
            o.combo >= 1 -> "${o.combo} combo"
            else -> null
        }

        return PlacementFeedback(haptic, main, accent, label)
    }
}
