package com.alex.calmblocks.core.mode

/** Marathon rules: 150-line goal, optionally endless. */
object Marathon {
    const val GOAL_LINES = 150

    fun level(startLevel: Int, lines: Int): Int = maxOf(startLevel, 1 + lines / 10)

    fun goalReached(lines: Int, endless: Boolean): Boolean = !endless && lines >= GOAL_LINES
}
