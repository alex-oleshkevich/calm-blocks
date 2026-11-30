package com.alex.calmblocks.core.random

import com.alex.calmblocks.core.model.PieceKind

/** 7-bag over [rng]; [remaining] holds the undealt pieces of the current (already shuffled) bag. */
class SevenBag(private val rng: Xoshiro128, remaining: List<PieceKind>) {
    private val bag = ArrayList(remaining)

    fun next(): PieceKind {
        if (bag.isEmpty()) {
            bag.addAll(PieceKind.entries)
            for (i in bag.size - 1 downTo 1) {
                val j = rng.nextInt(i + 1)
                val t = bag[i]; bag[i] = bag[j]; bag[j] = t
            }
        }
        return bag.removeAt(0)
    }

    fun remaining(): List<PieceKind> = bag.toList()
}
