package com.example.gamezhukii

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface RoundRepository {
    suspend fun saveResult(player: PlayerEntity, stats: GameStats)
}

class RoomRoundRepository(private val dao: GameDao) : RoundRepository {
    override suspend fun saveResult(player: PlayerEntity, stats: GameStats) = withContext(Dispatchers.IO) {
        val playedAt = System.currentTimeMillis()
        val score = ScoreEntity(0, player.id, stats.score, player.difficulty, playedAt)
        if (dao.insertScore(score) == -1L) {
            dao.updateBestScore(player.id, stats.score, player.difficulty, playedAt)
        }
        Unit
    }
}
