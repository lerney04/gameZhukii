package com.example.gamezhukii

/** Test double for game integration; production always uses Room. */
class MemoryAchievementRepository : AchievementRepository {
    private val collections = mutableMapOf<Long, AchievementCollection>()
    override suspend fun load(playerId: Long) = collections.getOrPut(playerId) {
        AchievementCollection(playerId)
    }
    override suspend fun record(playerId: Long, event: AchievementEvent): AchievementUpdate {
        val old = load(playerId)
        val next = AchievementRules.apply(old.progress, event)
        val earned = AchievementRules.earned(next, old.unlockedAt.keys)
        val collection = old.copy(progress = next,
            unlockedAt = old.unlockedAt + earned.associateWith { 1L })
        collections[playerId] = collection
        return AchievementUpdate(collection, earned)
    }
}
