package com.alex.calmblocks.core.rules

import com.alex.calmblocks.core.model.ActivePiece
import com.alex.calmblocks.core.model.Board
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.core.model.Rotation
import com.alex.calmblocks.core.model.TSpin

object TSpinDetector {
    /** Call at lock time, before the piece is written to the board. */
    fun detect(board: String, p: ActivePiece): TSpin {
        if (p.kind != PieceKind.T || !p.rotated) return TSpin.NONE
        val bl = Board.isBlocked(board, p.x, p.y)
        val br = Board.isBlocked(board, p.x + 2, p.y)
        val tl = Board.isBlocked(board, p.x, p.y + 2)
        val tr = Board.isBlocked(board, p.x + 2, p.y + 2)
        val count = (if (bl) 1 else 0) + (if (br) 1 else 0) + (if (tl) 1 else 0) + (if (tr) 1 else 0)
        if (count < 3) return TSpin.NONE
        val front = when (p.rotation) {
            Rotation.SPAWN -> tl && tr
            Rotation.RIGHT -> tr && br
            Rotation.REVERSE -> bl && br
            Rotation.LEFT -> tl && bl
        }
        return if (front || p.lastKick == 4) TSpin.FULL else TSpin.MINI
    }
}
