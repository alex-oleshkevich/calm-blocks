package com.alex.calmblocks.core.rules

import com.alex.calmblocks.core.model.Board
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.core.model.Rotation

object Collision {
    fun fits(board: String, kind: PieceKind, rotation: Rotation, x: Int, y: Int): Boolean {
        val o = Srs.offsets(kind, rotation)
        var i = 0
        while (i < 8) {
            if (Board.isBlocked(board, x + o[i], y + o[i + 1])) return false
            i += 2
        }
        return true
    }
}
