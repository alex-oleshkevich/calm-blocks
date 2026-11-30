package com.alex.calmblocks.data

import android.content.Context
import android.util.AtomicFile
import com.alex.calmblocks.core.game.GameState
import com.alex.calmblocks.core.game.RunStatus
import com.alex.calmblocks.core.replay.RULES_VERSION
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

const val SAVED_RUN_SCHEMA_VERSION = 1

@Serializable
data class SavedRun(
    val runId: String,
    val state: GameState,
    val rulesVersion: Int = RULES_VERSION,
    val schemaVersion: Int = SAVED_RUN_SCHEMA_VERSION,
)

/** What Home shows under Continue: "Level 7 · 12,480". */
data class SavedRunSummary(val runId: String, val level: Int, val score: Long)

/**
 * The one saved run (`saved_run.json`, excluded from backup).
 *
 * Single writer: [checkpoint] only records the newest state; one background writer drains it, so writes happen in order and
 * a burst of checkpoints collapses to the latest. States of the run in [ProfileStore] `endedRunId` are never written.
 * Files are replaced atomically; a crash mid-write leaves the previous checkpoint.
 */
class SavedRunStore(
    context: Context,
    private val profileStore: ProfileStore,
    scope: CoroutineScope,
) {
    private val file = AtomicFile(storeFile(context, "saved_run.json"))
    private val mutex = Mutex()
    private val pending = AtomicReference<GameState?>(null)
    private val signal = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var lastWriteOk = true

    private val _hasRun = MutableStateFlow<SavedRunSummary?>(null)

    /** The resumable run, or null. Updates after every written checkpoint and after [clear]. */
    val hasRun: StateFlow<SavedRunSummary?> = _hasRun.asStateFlow()

    private val _ready = MutableStateFlow(false)

    /** True once the file on disk has been validated, so [hasRun] is final for the first frame of Home. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { for (ignored in signal) drain() }
        scope.launch(Dispatchers.IO) { load() }
    }

    /** Queue [state] for saving. Never blocks; call after every lock and on pause. */
    fun checkpoint(state: GameState) {
        pending.set(state)
        signal.trySend(Unit)
    }

    /** Waits until everything queued so far is on disk. False when a write failed. */
    suspend fun flush(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            drainLocked()
            lastWriteOk
        }
    }

    /**
     * The saved run, or null. Unreadable files, other schema or rules versions, and finished runs are discarded
     * (file deleted, Home shows Play); best score and settings stay untouched.
     */
    suspend fun load(): GameState? = withContext(Dispatchers.IO) {
        val state = mutex.withLock {
            drainLocked()
            readValid()
        }
        _ready.value = true
        state
    }

    /** Deletes the saved run and anything still queued. */
    suspend fun clear() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                pending.set(null)
                file.delete()
                _hasRun.value = null
            }
        }
    }

    private suspend fun drain() = mutex.withLock { drainLocked() }

    private suspend fun drainLocked() {
        val state = pending.getAndSet(null) ?: return
        write(state)
    }

    private suspend fun write(state: GameState) {
        if (profileStore.current().endedRunId == state.runId) return
        val bytes = StoreJson.encodeToString(SavedRun.serializer(), SavedRun(state.runId, state)).encodeToByteArray()
        val out = try {
            file.startWrite()
        } catch (e: IOException) {
            lastWriteOk = false
            return
        }
        try {
            out.write(bytes)
            file.finishWrite(out)
            lastWriteOk = true
            _hasRun.value = SavedRunSummary(state.runId, state.level, state.score)
        } catch (e: IOException) {
            file.failWrite(out)
            lastWriteOk = false
        }
    }

    private suspend fun readValid(): GameState? {
        val run = try {
            StoreJson.decodeFromString(SavedRun.serializer(), file.readFully().decodeToString())
        } catch (e: FileNotFoundException) {
            _hasRun.value = null
            return null
        } catch (e: Exception) {
            return discard()
        }
        val state = run.state
        val ended = profileStore.current().endedRunId
        val valid = run.schemaVersion == SAVED_RUN_SCHEMA_VERSION &&
            run.rulesVersion == RULES_VERSION &&
            run.runId == state.runId &&
            state.runId != ended &&
            state.status == RunStatus.PLAYING
        if (!valid) return discard()
        _hasRun.value = SavedRunSummary(state.runId, state.level, state.score)
        return state
    }

    private fun discard(): GameState? {
        file.delete()
        _hasRun.value = null
        return null
    }
}
