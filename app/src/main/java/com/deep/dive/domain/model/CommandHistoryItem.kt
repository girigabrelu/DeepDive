package com.deep.dive.domain.model

import com.deep.dive.core.CommandStatus

/**
 * Domain model representing a single recorded voice command interaction.
 */
data class CommandHistoryItem(
    val id: Long = 0L,
    val command: String,
    val response: String,
    val timestamp: Long,
    val status: CommandStatus
)
