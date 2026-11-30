package com.alex.calmblocks.core.rules

/** Gravity in Q16.16 rows per tick. */
object Gravity {
    const val ONE = 1 shl 16
    const val CAP = 20 * ONE

    private const val CAP_LEVEL = 19

    // Computed once at class init; never touched at runtime. StrictMath keeps it identical everywhere.
    private val table: IntArray = IntArray(CAP_LEVEL + 1) { level ->
        if (level == 0) 0 else {
            val base = 0.8 - (level - 1) * 0.007
            val g = 1.0 / (60.0 * StrictMath.pow(base, (level - 1).toDouble()))
            minOf(CAP.toLong(), StrictMath.round(g * ONE)).toInt()
        }
    }

    fun perTick(level: Int): Int = table[level.coerceIn(1, CAP_LEVEL)]

    fun softDrop(level: Int, factor: Int): Int =
        minOf(CAP.toLong(), perTick(level).toLong() * factor).toInt()
}
