package com.alex.calmblocks.core.model

enum class PieceKind { I, O, T, S, Z, J, L }

/** SRS rotation states 0, R, 2, L. */
enum class Rotation {
    SPAWN, RIGHT, REVERSE, LEFT;

    fun turned(dir: Int): Rotation = entries[(ordinal + dir + 4) % 4]
}
