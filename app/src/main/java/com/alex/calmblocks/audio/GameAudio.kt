package com.alex.calmblocks.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.alex.calmblocks.data.Settings
import com.alex.calmblocks.data.SkinId
import com.alex.calmblocks.data.SoundStyle
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** App-scoped audio facade (create once, main thread): music, effects and focus behind one object. */
class GameAudio(context: Context) {
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())

    private val sfx = SfxPlayer(app)
    private val music = MusicPlayer(app) { if (track == MusicTrack.GAME_OVER_STING) setMusic(MusicTrack.MENU) }
    private val focus = AudioFocusPolicy(app, ::refresh)

    private var settings = Settings()
    private var pack = SfxPack.SOFT
    private var track = MusicTrack.NONE
    private var paused = false
    private var started = false
    private var noisyPaused = false
    private var perfectDuck = false
    private var settingsKnown = false

    private val _noisy = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits when headphones are unplugged; music is already paused, the game should auto-pause. */
    val noisy: SharedFlow<Unit> = _noisy.asSharedFlow()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            noisyPaused = true
            refresh()
            _noisy.tryEmit(Unit)
        }
    }
    private var receiverRegistered = false

    private val endPerfectDuck = Runnable {
        perfectDuck = false
        refresh()
    }

    fun applySettings(s: Settings) {
        val old = settings
        settings = s
        if (!settingsKnown) {
            // First stored settings: the other-music check at start-up was deferred until keepMyMusic is known.
            settingsKnown = true
            if (started) focus.onStart(s.keepMyMusic, s.music)
        } else if ((old.music != s.music || old.keepMyMusic != s.keepMyMusic) && started) {
            // Music or Keep-my-music switched: redo the focus check now (take focus, give it back, or yield to other music).
            focus.onStart(s.keepMyMusic, s.music)
        }
        music.setTrack(effectiveTrack())
        pack = packFor(s.soundStyle, s.skin)
        sfx.preload(pack)
        refresh()
    }

    private fun packFor(style: SoundStyle, skin: SkinId) = when (style) {
        SoundStyle.SOFT -> SfxPack.SOFT
        SoundStyle.RETRO -> SfxPack.RETRO
        SoundStyle.AUTO -> if (skin == SkinId.LCD) SfxPack.RETRO else SfxPack.SOFT
    }

    /** Loads both packs ahead of [preview] (Settings → Sound). */
    fun preparePreview() {
        sfx.preload(SfxPack.SOFT)
        sfx.preload(SfxPack.RETRO)
    }

    /** Plays a short sample (a double-line clear) of [style]'s pack at the current effects volume; AUTO = what the active skin uses. */
    fun preview(style: SoundStyle) {
        if (!started || settings.sfxVolume <= 0f || !focus.sfxAllowed()) return
        val gain = settings.sfxVolume * if (focus.ducked) DB_MINUS_12 else 1f
        sfx.play(SfxId.CLEAR_2, packFor(style, settings.skin), gain)
    }

    /** 1 s volume fade on change; the game-over sting plays once and then returns to the menu track. */
    fun setMusic(track: MusicTrack) {
        if (track == this.track) return
        this.track = track
        // Unplugged headphones keep game music paused across game track switches, but leaving the game for the
        // menu ends the pause.
        if (track == MusicTrack.MENU) noisyPaused = false
        music.setTrack(effectiveTrack())
        refresh()
    }

    /** The track actually loaded: nothing at all while music is off (that includes the game-over sting). */
    private fun effectiveTrack() = if (settings.music) track else MusicTrack.NONE

    /** Any touch or key: menu music paused by unplugged headphones resumes on the next interaction. */
    fun onUserInteraction() {
        if (noisyPaused && (track == MusicTrack.MENU || track == MusicTrack.NONE)) {
            noisyPaused = false
            refresh()
        }
    }

    /** Music −12 dB while paused (not stopped). */
    fun setPaused(paused: Boolean) {
        this.paused = paused
        if (!paused) noisyPaused = false
        refresh()
    }

    fun play(id: SfxId, rate: Float = 1f, volume: Float = 1f) {
        if (!started || settings.sfxVolume <= 0f || !focus.sfxAllowed()) return
        val gain = settings.sfxVolume * volume * if (focus.ducked) DB_MINUS_12 else 1f
        sfx.play(id, pack, gain, rate)
        if (id == SfxId.PERFECT_CLEAR) {
            perfectDuck = true
            handler.removeCallbacks(endPerfectDuck)
            handler.postDelayed(endPerfectDuck, PERFECT_DUCK_MS)
            refresh()
        }
    }

    fun playUi(id: SfxId) = play(id)

    /** Foreground entry: registers the noisy receiver and runs the focus check (other music playing?). */
    fun onStart() {
        started = true
        noisyPaused = false
        if (!receiverRegistered) {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                app.registerReceiver(noisyReceiver, filter)
            }
            receiverRegistered = true
        }
        sfx.resumeAll()
        if (settingsKnown) focus.onStart(settings.keepMyMusic, settings.music)
    }

    /** Background: music pauses, focus is abandoned, effects stop. */
    fun onStop() {
        started = false
        if (receiverRegistered) {
            app.unregisterReceiver(noisyReceiver)
            receiverRegistered = false
        }
        handler.removeCallbacks(endPerfectDuck)
        perfectDuck = false
        sfx.pauseAll()
        refresh()
        focus.onStop()
    }

    private fun refresh() {
        var v = settings.musicVolume
        if (paused) v *= DB_MINUS_12
        if (focus.ducked) v *= DB_MINUS_12
        if (perfectDuck) v *= DB_MINUS_6
        music.setVolume(v)
        music.setPlaying(
            started && settings.music && focus.musicAllowed && !focus.transientLoss && !noisyPaused &&
                track != MusicTrack.NONE && settings.musicVolume > 0f,
        )
    }

    private companion object {
        const val DB_MINUS_12 = 0.251f
        const val DB_MINUS_6 = 0.501f
        const val PERFECT_DUCK_MS = 1200L
    }
}
