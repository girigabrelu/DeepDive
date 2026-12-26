package com.deep.dive.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.deep.dive.core.CommandStatus
import com.deep.dive.domain.model.CommandHistoryItem

@Entity(tableName = "command_history")
data class CommandHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val command: String,
    val response: String,
    val timestamp: Long,
    val status: String
) {
    fun toDomain(): CommandHistoryItem = CommandHistoryItem(
        id = id,
        command = command,
        response = response,
        timestamp = timestamp,
        status = runCatching { CommandStatus.valueOf(status) }.getOrDefault(CommandStatus.FAILED)
    )

    companion object {
        fun fromDomain(item: CommandHistoryItem): CommandHistoryEntity = CommandHistoryEntity(
            id = item.id,
            command = item.command,
            response = item.response,
            timestamp = item.timestamp,
            status = item.status.name
        )
    }
}
