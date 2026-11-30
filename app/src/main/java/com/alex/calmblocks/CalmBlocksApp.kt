package com.alex.calmblocks

import android.app.Application
import android.content.Context
import com.alex.calmblocks.audio.GameAudio
import com.alex.calmblocks.data.ProfileStore
import com.alex.calmblocks.data.SavedRunStore
import com.alex.calmblocks.data.SettingsStore
import com.alex.calmblocks.feedback.GameFeedback
import com.alex.calmblocks.haptics.Haptics
import com.alex.calmblocks.input.ControllerMonitor
import com.alex.calmblocks.input.InputRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** App-wide singletons, created once with the process. */
class AppGraph(app: Application) {
    /** Outlives every Activity; for stores and anything that must finish after a screen is gone. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settingsStore = SettingsStore(app, appScope)
    val profileStore = ProfileStore(app, appScope)
    val savedRunStore = SavedRunStore(app, profileStore, appScope)

    val audio = GameAudio(app)
    val haptics = Haptics(app)
    val feedback = GameFeedback(audio, haptics)

    val router = InputRouter()
    val controllers = ControllerMonitor(app)
}

class CalmBlocksApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}

val Context.graph: AppGraph
    get() = (applicationContext as CalmBlocksApp).graph
