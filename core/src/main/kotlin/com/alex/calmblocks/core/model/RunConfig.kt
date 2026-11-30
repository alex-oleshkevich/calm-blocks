package com.alex.calmblocks.core.model

import kotlinx.serialization.Serializable

/** Fixed when a run starts. */
@Serializable
data class RunConfig(
    val startLevel: Int = 1,
    val endless: Boolean = false,
    val autoRepeatDelayTicks: Int = 10,
    val autoRepeatRateTicks: Int = 2,
    val softDropFactor: Int = 20,
)
