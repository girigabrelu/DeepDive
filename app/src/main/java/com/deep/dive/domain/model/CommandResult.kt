package com.deep.dive.domain.model

import com.deep.dive.core.CommandStatus

/**
 * Result produced by a [com.deep.dive.domain.agent.CommandProcessor] for a user utterance.
 */
data class CommandResult(
    val responseText: String,
    val status: CommandStatus
)
