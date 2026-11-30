package com.alex.calmblocks.core.game

import java.security.MessageDigest

/** Canonical serialization (fixed field order) and its SHA-256. runId is metadata and not hashed. */
object StateHash {
    fun canonical(s: GameState): String {
        val sb = StringBuilder(512)
        sb.append("calmblocks-state/1")
        sb.append(";seed=").append(s.seed)
        val c = s.config
        sb.append(";cfg=").append(c.startLevel).append(',').append(c.endless).append(',')
            .append(c.autoRepeatDelayTicks).append(',').append(c.autoRepeatRateTicks).append(',').append(c.softDropFactor)
        sb.append(";board=").append(s.board)
        val a = s.active
        sb.append(";active=")
        if (a == null) sb.append('-') else {
            sb.append(a.kind.name).append(',').append(a.rotation.name).append(',').append(a.x).append(',').append(a.y)
                .append(',').append(a.lockTimer).append(',').append(a.resetsUsed).append(',').append(a.lowestY)
                .append(',').append(a.fallAcc).append(',').append(a.rotated).append(',').append(a.lastKick)
        }
        sb.append(";hold=").append(s.hold?.name ?: "-").append(";holdUsed=").append(s.holdUsed)
        sb.append(";queue=").append(s.queue.joinToString(",") { it.name })
        sb.append(";bag=").append(s.bag.joinToString(",") { it.name })
        sb.append(";rng=").append(s.rng.s0).append(',').append(s.rng.s1).append(',').append(s.rng.s2).append(',').append(s.rng.s3)
        sb.append(";score=").append(s.score).append(";level=").append(s.level).append(";lines=").append(s.lines)
        sb.append(";combo=").append(s.combo).append(";b2b=").append(s.backToBack)
        sb.append(";ticks=").append(s.ticks).append(";status=").append(s.status.name)
        sb.append(";das=").append(s.dasDir).append(',').append(s.dasCounter)
        return sb.toString()
    }

    fun sha256Hex(s: GameState): String {
        val d = MessageDigest.getInstance("SHA-256").digest(canonical(s).toByteArray(Charsets.UTF_8))
        val hex = "0123456789abcdef"
        val sb = StringBuilder(64)
        for (b in d) sb.append(hex[(b.toInt() shr 4) and 15]).append(hex[b.toInt() and 15])
        return sb.toString()
    }
}
