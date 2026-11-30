package com.alex.calmblocks.core.replay

import com.alex.calmblocks.core.game.Game
import com.alex.calmblocks.core.game.TickInput
import com.alex.calmblocks.core.model.RunConfig
import kotlinx.serialization.Serializable

const val RULES_VERSION = 1

@Serializable
data class ReplayHeader(
    val formatVersion: Int = 1,
    val rulesVersion: Int = RULES_VERSION,
    val seed: Long,
    val config: RunConfig,
)

/** [ticks] consecutive ticks that all received [input]. */
@Serializable
data class InputRun(val ticks: Int, val input: TickInput)

@Serializable
data class Replay(val header: ReplayHeader, val runs: List<InputRun>) {
    val totalTicks: Long get() = runs.sumOf { it.ticks.toLong() }

    /** Re-simulates the whole replay and returns the final game. */
    fun play(): Game {
        val game = Game.newRun(header.seed, header.config)
        for (run in runs) repeat(run.ticks) { game.tick(run.input) }
        return game
    }
}

class ReplayRecorder(private val header: ReplayHeader) {
    private val runs = ArrayList<InputRun>()

    fun record(input: TickInput) {
        val last = runs.lastOrNull()
        if (last != null && last.input == input) runs[runs.size - 1] = last.copy(ticks = last.ticks + 1)
        else runs += InputRun(1, input)
    }

    fun build(): Replay = Replay(header, runs.toList())
}
