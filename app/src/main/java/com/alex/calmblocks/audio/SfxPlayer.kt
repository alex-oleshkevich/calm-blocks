package com.alex.calmblocks.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.util.Random

enum class SfxPack(val dir: String) { SOFT("soft"), RETRO("retro") }

/** SoundPool wrapper: max 8 streams, samples of a pack are loaded lazily on first use of that pack. */
class SfxPlayer(context: Context) {
    private val assets = context.applicationContext.assets
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val packSamples = HashMap<SfxPack, Map<SfxId, IntArray>>()
    private var uiSamples: Map<SfxId, IntArray>? = null

    /** Separate from the game's RNG: variant choice must never touch determinism. */
    private val random = Random()

    /** Loads the pack's gameplay samples (and the shared UI samples) if not done yet. */
    fun preload(pack: SfxPack) {
        if (uiSamples == null) {
            uiSamples = load("audio/sfx/ui", SfxId.entries.filter { it.ui })
        }
        if (pack !in packSamples) {
            packSamples[pack] = load("audio/sfx/${pack.dir}", SfxId.entries.filter { !it.ui })
        }
    }

    private fun load(dir: String, ids: List<SfxId>): Map<SfxId, IntArray> {
        val out = HashMap<SfxId, IntArray>()
        for (id in ids) {
            val names = id.fileNames()
            val loaded = ArrayList<Int>(names.size)
            for (name in names) {
                try {
                    assets.openFd("$dir/$name").use { loaded += pool.load(it, 1) }
                } catch (_: java.io.IOException) {
                    // Missing optional asset (e.g. a variant): that sample is simply silent.
                }
            }
            if (loaded.isNotEmpty()) out[id] = loaded.toIntArray()
        }
        return out
    }

    /** [volume] is the final linear gain 0..1; [rate] is clamped to SoundPool's 0.5..2.0. */
    fun play(id: SfxId, pack: SfxPack, volume: Float, rate: Float = 1f) {
        if (volume <= 0f) return
        preload(pack)
        val samples = (if (id.ui) uiSamples else packSamples[pack])?.get(id) ?: return
        val sample = if (samples.size == 1) samples[0] else samples[random.nextInt(samples.size)]
        val v = volume.coerceIn(0f, 1f)
        // Returns 0 while the sample is still decoding; skipping that one play is fine.
        pool.play(sample, v, v, id.priority, 0, rate.coerceIn(0.5f, 2f))
    }

    /** Background: silence any ringing stream. */
    fun pauseAll() = pool.autoPause()

    fun resumeAll() = pool.autoResume()
}
