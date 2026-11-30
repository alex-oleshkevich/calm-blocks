package com.alex.calmblocks.core.rules

import com.alex.calmblocks.core.model.TSpin

object Scoring {
    private val clear = intArrayOf(0, 100, 300, 500, 800)
    private val miniTSpin = intArrayOf(100, 200, 400)
    private val fullTSpin = intArrayOf(400, 800, 1200, 1600)
    private val perfect = intArrayOf(0, 800, 1200, 1800, 2000)

    const val PERFECT_QUAD_B2B = 3200
    const val SOFT_DROP_PER_ROW = 1
    const val HARD_DROP_PER_ROW = 2

    fun base(lines: Int, tSpin: TSpin): Int = when (tSpin) {
        TSpin.NONE -> clear[lines.coerceIn(0, 4)]
        TSpin.MINI -> miniTSpin[lines.coerceIn(0, 2)]
        TSpin.FULL -> fullTSpin[lines.coerceIn(0, 3)]
    }

    /** Back-to-back-eligible clear: a quad or any T-spin with >= 1 line. */
    fun isDifficult(lines: Int, tSpin: TSpin): Boolean = lines >= 1 && (lines == 4 || tSpin != TSpin.NONE)

    /** Points of one placement (excluding drop points). [combo] is the counter after this placement. */
    fun placement(lines: Int, tSpin: TSpin, level: Int, combo: Int, backToBack: Boolean, perfectClear: Boolean): Long {
        var pts = base(lines, tSpin).toLong() * level
        if (backToBack) pts = pts * 3 / 2
        if (lines >= 1 && combo >= 1) pts += 50L * combo * level
        if (perfectClear && lines >= 1) {
            val bonus = if (backToBack && lines == 4) PERFECT_QUAD_B2B else perfect[lines.coerceIn(1, 4)]
            pts += bonus.toLong() * level
        }
        return pts
    }
}
