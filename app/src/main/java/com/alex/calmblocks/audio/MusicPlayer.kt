package com.alex.calmblocks.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

enum class MusicTrack(val asset: String?) {
    MENU("mus_menu"),
    PLAY_A("mus_play_a"),
    PLAY_B("mus_play_b"),
    GAME_OVER_STING("mus_gameover"),
    NONE(null),
}

/**
 * Media3 ExoPlayer wrapper, main thread only. Loops with REPEAT_MODE_ONE (the sting plays once and
 * reports [onSting]). Track changes ramp the volume down 1 s, swap, and ramp back up 1 s.
 * Audio focus is handled by [AudioFocusPolicy], not by ExoPlayer.
 */
class MusicPlayer(private val context: Context, private val onSting: () -> Unit) {
    private val handler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null

    private var requested = MusicTrack.NONE
    private var loaded = MusicTrack.NONE
    private var wantPlay = false
    private var target = 1f
    private var fade = 1f
    private var phase = Phase.IDLE

    private enum class Phase { IDLE, OUT, IN }

    private val ticker = object : Runnable {
        override fun run() {
            when (phase) {
                Phase.OUT -> {
                    fade -= STEP
                    if (fade <= 0f) {
                        fade = 0f
                        swap()
                        phase = Phase.IN
                    }
                }
                Phase.IN -> {
                    fade += STEP
                    if (fade >= 1f) {
                        fade = 1f
                        phase = Phase.IDLE
                    }
                }
                Phase.IDLE -> Unit
            }
            applyVolume()
            if (phase != Phase.IDLE) handler.postDelayed(this, TICK_MS)
        }
    }

    private fun player(): ExoPlayer = player ?: ExoPlayer.Builder(context).build().also { p ->
        p.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_GAME)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus = */ false,
        )
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED && loaded == MusicTrack.GAME_OVER_STING) onSting()
            }
        })
        player = p
    }

    fun setTrack(track: MusicTrack) {
        requested = track
        if (track == loaded) {
            // Changed our mind mid fade-out: fade back in on the same track.
            if (phase == Phase.OUT) phase = Phase.IN
            return
        }
        when (phase) {
            Phase.OUT -> Unit // the running fade-out will pick up the latest request
            Phase.IN -> phase = Phase.OUT
            Phase.IDLE -> {
                if (player?.isPlaying == true) {
                    phase = Phase.OUT
                    handler.post(ticker)
                } else {
                    fade = 1f
                    swap()
                    applyVolume()
                }
            }
        }
        if (phase != Phase.IDLE) {
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        }
    }

    private fun swap() {
        loaded = requested
        val asset = loaded.asset
        if (asset == null) {
            // Nothing to play (or music disabled): free the player; it is rebuilt on the next real track.
            player?.release()
            player = null
            return
        }
        player().apply {
            setMediaItem(MediaItem.fromUri("asset:///audio/music/$asset.ogg"))
            repeatMode = if (loaded == MusicTrack.GAME_OVER_STING) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = wantPlay
        }
    }

    /** Final linear gain 0..1 before the track-change fade. */
    fun setVolume(volume: Float) {
        target = volume.coerceIn(0f, 1f)
        applyVolume()
    }

    fun setPlaying(play: Boolean) {
        wantPlay = play
        player?.playWhenReady = play && loaded != MusicTrack.NONE
    }

    private fun applyVolume() {
        player?.volume = (target * fade).coerceIn(0f, 1f)
    }

    private companion object {
        const val TICK_MS = 50L
        const val STEP = 0.05f // 20 ticks × 50 ms = 1 s
    }
}
