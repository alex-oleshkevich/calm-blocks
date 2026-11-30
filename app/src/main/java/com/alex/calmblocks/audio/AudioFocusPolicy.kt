package com.alex.calmblocks.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/**
 * The audio focus table from PLAN.md Section 9 in one place. Owns the focus request and exposes
 * what music and effects may do; [onChange] fires on every state change (main thread).
 */
class AudioFocusPolicy(context: Context, private val onChange: () -> Unit) {
    private val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    /** Music may play: we hold focus. False when other music is kept, focus was denied, or focus was lost for good. */
    var musicAllowed = false
        private set

    /** Transient loss while holding focus (call, assistant): music paused, effects muted. */
    var transientLoss = false
        private set

    /** Transient loss with ducking allowed: music and effects −12 dB. */
    var ducked = false
        private set

    private var request: AudioFocusRequest? = null

    private val listener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                transientLoss = false
                ducked = false
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> transientLoss = true
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> ducked = true
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Another app took over: stay off for this session; re-checked on the next foreground entry.
                musicAllowed = false
                transientLoss = false
                ducked = false
                abandon()
            }
        }
        onChange()
    }

    /** Foreground entry (ON_START): runs the other-music check every time. */
    fun onStart(keepMyMusic: Boolean, music: Boolean) {
        transientLoss = false
        ducked = false
        musicAllowed = false
        abandon()
        // Music off: never take focus, effects mix in with whatever else is playing.
        if (music && !(keepMyMusic && audioManager.isMusicActive)) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener(listener, handler)
                .build()
            if (audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                request = req
                musicAllowed = true
            }
        }
        onChange()
    }

    /** Background (ON_STOP): abandon focus. */
    fun onStop() {
        musicAllowed = false
        transientLoss = false
        ducked = false
        abandon()
        onChange()
    }

    /** Effects are muted during calls (checked before each play) and while a transient loss lasts. */
    fun sfxAllowed(): Boolean = !transientLoss && audioManager.mode == AudioManager.MODE_NORMAL

    private fun abandon() {
        request?.let { audioManager.abandonAudioFocusRequest(it) }
        request = null
    }
}
