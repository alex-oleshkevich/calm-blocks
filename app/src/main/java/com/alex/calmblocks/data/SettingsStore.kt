package com.alex.calmblocks.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Every user setting as one JSON document (`settings.json`). Unknown keys are ignored, missing ones take the defaults. */
class SettingsStore(context: Context, scope: CoroutineScope) {
    private val store = jsonDataStore(context, "settings.json", Settings.serializer(), Settings())

    private val _settings = MutableStateFlow(Settings())

    /** Current settings; defaults until [ready]. */
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _ready = MutableStateFlow(false)

    /** True once the file has been read (the splash screen waits for this, so the right skin shows first). */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    init {
        scope.launch {
            store.data.catch { emit(Settings()) }.collect {
                _settings.value = it
                _ready.value = true
            }
        }
    }

    /** Atomic read-modify-write; [settings] reflects the result immediately. */
    suspend fun update(f: (Settings) -> Settings) {
        _settings.value = store.updateData { f(it) }
    }
}
