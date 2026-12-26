package com.deep.dive.domain.repository

import com.deep.dive.domain.model.CommandHistoryItem
import kotlinx.coroutines.flow.Flow

/**
 * Abstraction for persisting and querying voice command history.
 */
interface HistoryRepository {
    fun observeHistory(): Flow<List<CommandHistoryItem>>
    suspend fun record(item: CommandHistoryItem): Long
    suspend fun clearAll()
}
