package com.deep.dive.data.repository

import com.deep.dive.data.local.CommandHistoryDao
import com.deep.dive.data.local.CommandHistoryEntity
import com.deep.dive.domain.model.CommandHistoryItem
import com.deep.dive.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed implementation of [HistoryRepository].
 */
class RoomHistoryRepository(
    private val dao: CommandHistoryDao
) : HistoryRepository {

    override fun observeHistory(): Flow<List<CommandHistoryItem>> {
        return dao.observeAll().map { entities -> entities.map { it.toDomain() } }
    }

    override suspend fun record(item: CommandHistoryItem): Long {
        return dao.insert(CommandHistoryEntity.fromDomain(item))
    }

    override suspend fun clearAll() {
        dao.deleteAll()
    }
}
