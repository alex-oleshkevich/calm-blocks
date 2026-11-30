package com.alex.calmblocks.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

const val PROFILE_SCHEMA_VERSION = 1

/** What the player has achieved (PLAN.md Section 10). Phase 2 adds stats, unlocks and streaks here with a migration. */
@Serializable
data class Profile(
    val best: Long = 0L,
    /** The first-game contextual hints were shown. */
    val hintsDone: Boolean = false,
    /** The last run that ended (top out or goal). A saved run with this id is treated as gone. */
    val endedRunId: String? = null,
    val schemaVersion: Int = PROFILE_SCHEMA_VERSION,
)

/** Best score, first-game hints flag and the ended-run marker (`profile.json`). */
class ProfileStore(context: Context, scope: CoroutineScope) {
    private val store = jsonDataStore(context, "profile.json", Profile.serializer(), Profile())

    private val _profile = MutableStateFlow(Profile())

    /** Current profile; defaults until [ready]. */
    val profile: StateFlow<Profile> = _profile.asStateFlow()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    init {
        scope.launch {
            store.data.catch { emit(Profile()) }.collect {
                _profile.value = it
                _ready.value = true
            }
        }
    }

    /** Atomic read-modify-write. */
    suspend fun update(f: (Profile) -> Profile) {
        _profile.value = store.updateData { f(it) }
    }

    /** The freshest value from the store itself (never stale after [update]). */
    suspend fun current(): Profile = store.data.first()

    /**
     * Game end: one atomic write of the best score and [Profile.endedRunId].
     * Returns true when [score] is a new best.
     */
    suspend fun finishRun(runId: String, score: Long): Boolean {
        var isBest = false
        update {
            isBest = score > it.best
            it.copy(best = maxOf(it.best, score), endedRunId = runId)
        }
        return isBest
    }

    suspend fun markHintsDone() = update { it.copy(hintsDone = true) }
}
