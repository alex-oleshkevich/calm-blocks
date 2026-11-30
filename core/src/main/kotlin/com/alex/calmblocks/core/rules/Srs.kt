package com.alex.calmblocks.core.rules

import com.alex.calmblocks.core.model.ActivePiece
import com.alex.calmblocks.core.model.Cell
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.core.model.Rotation

/** SRS shapes and kick tables (tetris.wiki/SRS, y-up). */
object Srs {
    // Spawn shapes as (dx, dy) pairs in the bounding box, y up. Order = PieceKind order.
    private val spawn = arrayOf(
        intArrayOf(0, 2, 1, 2, 2, 2, 3, 2), // I
        intArrayOf(1, 1, 2, 1, 1, 2, 2, 2), // O
        intArrayOf(0, 1, 1, 1, 2, 1, 1, 2), // T
        intArrayOf(0, 1, 1, 1, 1, 2, 2, 2), // S
        intArrayOf(0, 2, 1, 2, 1, 1, 2, 1), // Z
        intArrayOf(0, 2, 0, 1, 1, 1, 2, 1), // J
        intArrayOf(2, 2, 0, 1, 1, 1, 2, 1), // L
    )

    private fun boxSize(kind: PieceKind) = if (kind == PieceKind.I) 4 else 3

    private val shapes: Array<Array<IntArray>> = Array(PieceKind.entries.size) { k ->
        val kind = PieceKind.entries[k]
        val n = boxSize(kind)
        val out = Array(4) { spawn[k] }
        if (kind != PieceKind.O) {
            for (r in 1..3) {
                val prev = out[r - 1]
                out[r] = IntArray(8) { i -> if (i % 2 == 0) prev[i + 1] else n - 1 - prev[i - 1] }
            }
        }
        out
    }

    /** Eight ints: dx0, dy0, ..., dx3, dy3. */
    fun offsets(kind: PieceKind, rotation: Rotation): IntArray = shapes[kind.ordinal][rotation.ordinal]

    fun cells(kind: PieceKind, rotation: Rotation, x: Int, y: Int): List<Cell> {
        val o = offsets(kind, rotation)
        return List(4) { Cell(x + o[it * 2], y + o[it * 2 + 1]) }
    }

    fun cells(p: ActivePiece): List<Cell> = cells(p.kind, p.rotation, p.x, p.y)

    /** Spawn box origin: pieces start in rows 20-21 (I flat on row 20), columns 3-5/3-6/4-5. */
    const val SPAWN_X = 3
    fun spawnY(kind: PieceKind): Int = if (kind == PieceKind.I) 18 else 19

    private fun k(vararg v: Int) = v

    private fun table(vararg entries: Pair<Int, IntArray>): Array<IntArray?> {
        val t = arrayOfNulls<IntArray>(16)
        for ((i, v) in entries) t[i] = v
        return t
    }

    // index = from * 4 + to; states 0=0, 1=R, 2=2, 3=L
    private val jlstz = table(
        1 to k(0, 0, -1, 0, -1, 1, 0, -2, -1, -2),
        4 to k(0, 0, 1, 0, 1, -1, 0, 2, 1, 2),
        6 to k(0, 0, 1, 0, 1, -1, 0, 2, 1, 2),
        9 to k(0, 0, -1, 0, -1, 1, 0, -2, -1, -2),
        11 to k(0, 0, 1, 0, 1, 1, 0, -2, 1, -2),
        14 to k(0, 0, -1, 0, -1, -1, 0, 2, -1, 2),
        12 to k(0, 0, -1, 0, -1, -1, 0, 2, -1, 2),
        3 to k(0, 0, 1, 0, 1, 1, 0, -2, 1, -2),
    )
    private val iTable = table(
        1 to k(0, 0, -2, 0, 1, 0, -2, -1, 1, 2),
        4 to k(0, 0, 2, 0, -1, 0, 2, 1, -1, -2),
        6 to k(0, 0, -1, 0, 2, 0, -1, 2, 2, -1),
        9 to k(0, 0, 1, 0, -2, 0, 1, -2, -2, 1),
        11 to k(0, 0, 2, 0, -1, 0, 2, 1, -1, -2),
        14 to k(0, 0, -2, 0, 1, 0, -2, -1, 1, 2),
        12 to k(0, 0, 1, 0, -2, 0, 1, -2, -2, 1),
        3 to k(0, 0, -1, 0, 2, 0, -1, 2, 2, -1),
    )

    /** Five (dx, dy) kick offsets for a rotation, as 10 ints; null for O. */
    fun kicks(kind: PieceKind, from: Rotation, to: Rotation): IntArray? = when (kind) {
        PieceKind.O -> null
        PieceKind.I -> iTable[from.ordinal * 4 + to.ordinal]
        else -> jlstz[from.ordinal * 4 + to.ordinal]
    }
}
