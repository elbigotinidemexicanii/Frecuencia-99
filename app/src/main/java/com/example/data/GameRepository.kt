package com.example.data

import kotlinx.coroutines.flow.Flow

class GameRepository(private val dao: GameSaveDao) {
    val saveFlow: Flow<GameSaveEntity?> = dao.observeSave()

    suspend fun loadSave(): GameSaveEntity? = dao.getSaveOnce()

    suspend fun save(entity: GameSaveEntity) {
        dao.upsertSave(entity.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun clear() {
        dao.clearSave()
    }
}
