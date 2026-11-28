package com.example.gamezhukii

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.Callable

interface AchievementRepository {
    suspend fun load(playerId: Long): AchievementCollection
    suspend fun record(playerId: Long, event: AchievementEvent): AchievementUpdate
}

class RoomAchievementRepository(private val database: AppDatabase) : AchievementRepository {
    private val mutex = Mutex()
    private val dao get() = database.achievementDao()

    override suspend fun load(playerId: Long): AchievementCollection = withContext(Dispatchers.IO) {
        mutex.withLock { read(playerId) }
    }

    override suspend fun record(playerId: Long, event: AchievementEvent): AchievementUpdate =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                database.runInTransaction(Callable {
                    val old = read(playerId)
                    val next = AchievementRules.apply(old.progress, event)
                    dao.saveProgress(PlayerProgressEntity(
                        playerId, next.hits, next.rounds, next.bestScore, next.bonuses, next.goldHits
                    ))
                    val now = System.currentTimeMillis()
                    val earned = AchievementRules.earned(next, old.unlockedAt.keys).filter {
                        dao.unlock(AchievementUnlockEntity(playerId, it.key, now)) != -1L
                    }
                    AchievementUpdate(read(playerId), earned)
                })
            }
        }

    private fun read(playerId: Long): AchievementCollection {
        val row = dao.getProgress(playerId)
        val progress = row?.let {
            AchievementProgress(it.hits, it.rounds, it.bestScore, it.bonuses, it.goldHits)
        } ?: AchievementProgress()
        val byKey = Achievement.entries.associateBy { it.key }
        val unlocked = dao.getUnlocks(playerId).mapNotNull {
            byKey[it.achievementId]?.let { achievement -> achievement to it.unlockedAt }
        }.toMap()
        return AchievementCollection(playerId, progress, unlocked)
    }
}
