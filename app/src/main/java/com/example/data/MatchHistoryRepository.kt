package com.example.data

import kotlinx.coroutines.flow.Flow

class MatchHistoryRepository(private val dao: MatchHistoryDao) {
    val allMatches: Flow<List<MatchHistoryEntity>> = dao.getAllMatches()

    suspend fun saveMatch(entity: MatchHistoryEntity): Long = dao.insertMatch(entity)

    suspend fun deleteMatch(id: Long) = dao.deleteMatchById(id)

    suspend fun clearAll() = dao.clearAll()
}
