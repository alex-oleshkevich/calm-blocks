package com.alex.calmblocks.core.random

import kotlinx.serialization.Serializable

@Serializable
data class RngState(val s0: Int, val s1: Int, val s2: Int, val s3: Int)

/** xoshiro128** with unbiased bounded ints. Own implementation: identical output everywhere. */
class Xoshiro128(state: RngState) {
    private var s0 = state.s0
    private var s1 = state.s1
    private var s2 = state.s2
    private var s3 = state.s3

    fun state() = RngState(s0, s1, s2, s3)

    fun nextInt(): Int {
        val result = Integer.rotateLeft(s1 * 5, 7) * 9
        val t = s1 shl 9
        s2 = s2 xor s0
        s3 = s3 xor s1
        s1 = s1 xor s2
        s0 = s0 xor s3
        s2 = s2 xor t
        s3 = Integer.rotateLeft(s3, 11)
        return result
    }

    /** Uniform in [0, bound) by rejection sampling. */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        val limit = (1L shl 32) / bound * bound
        while (true) {
            val x = nextInt().toLong() and 0xFFFFFFFFL
            if (x < limit) return (x % bound).toInt()
        }
    }

    companion object {
        fun seeded(seed: Long): Xoshiro128 {
            val sm = SplitMix64(seed)
            val a = sm.next()
            val b = sm.next()
            return Xoshiro128(RngState(a.toInt(), (a ushr 32).toInt(), b.toInt(), (b ushr 32).toInt()))
        }
    }
}
