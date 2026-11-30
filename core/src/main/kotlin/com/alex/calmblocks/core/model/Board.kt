package com.alex.calmblocks.core.model

/**
 * The board is an immutable String of 400 chars, index y*10+x; '.' = empty, otherwise the
 * PieceKind letter. 10 columns x 40 rows; rows 0-19 visible, 20-39 hidden.
 */
object Board {
    const val WIDTH = 10
    const val HEIGHT = 40
    const val VISIBLE = 20
    const val SIZE = WIDTH * HEIGHT
    const val EMPTY_CELL = '.'
    /** Locked cells at or above this row count as danger. */
    const val DANGER_ROW = 16

    private const val LETTERS = "IOTSZJL"

    val EMPTY: String = EMPTY_CELL.toString().repeat(SIZE)

    fun letter(kind: PieceKind): Char = LETTERS[kind.ordinal]

    fun kindAt(board: String, x: Int, y: Int): PieceKind? {
        val c = board[y * WIDTH + x]
        return if (c == EMPTY_CELL) null else PieceKind.entries[LETTERS.indexOf(c)]
    }

    /** Out of bounds (walls, floor, ceiling) counts as blocked. */
    fun isBlocked(board: String, x: Int, y: Int): Boolean =
        x < 0 || x >= WIDTH || y < 0 || y >= HEIGHT || board[y * WIDTH + x] != EMPTY_CELL

    fun place(board: String, kind: PieceKind, offsets: IntArray, x: Int, y: Int): String {
        val a = board.toCharArray()
        val c = letter(kind)
        var i = 0
        while (i < 8) {
            a[(y + offsets[i + 1]) * WIDTH + x + offsets[i]] = c
            i += 2
        }
        return String(a)
    }

    fun fullRows(board: String): List<Int> {
        var out: ArrayList<Int>? = null
        for (y in 0 until HEIGHT) {
            var full = true
            for (x in 0 until WIDTH) if (board[y * WIDTH + x] == EMPTY_CELL) { full = false; break }
            if (full) (out ?: ArrayList<Int>(4).also { out = it }).add(y)
        }
        return out ?: emptyList()
    }

    /** Removes the given ascending rows; rows above fall. */
    fun removeRows(board: String, rows: List<Int>): String {
        val a = CharArray(SIZE) { EMPTY_CELL }
        var dst = 0
        for (y in 0 until HEIGHT) {
            if (y in rows) continue
            board.toCharArray(a, dst * WIDTH, y * WIDTH, y * WIDTH + WIDTH)
            dst++
        }
        return String(a)
    }

    fun inDanger(board: String): Boolean {
        for (i in DANGER_ROW * WIDTH until SIZE) if (board[i] != EMPTY_CELL) return true
        return false
    }
}
