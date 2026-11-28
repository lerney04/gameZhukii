package com.example.gamezhukii

enum class Achievement(val key: String, val target: Long, val title: Int, val description: Int) {
    FIRST_HIT("first_hit", 1, R.string.achievement_first_hit, R.string.achievement_first_hit_description),
    HUNTER("hunter", 50, R.string.achievement_hunter, R.string.achievement_hunter_description),
    THREE_ROUNDS("three_rounds", 3, R.string.achievement_rounds, R.string.achievement_rounds_description),
    CENTURY("century", 100, R.string.achievement_score, R.string.achievement_score_description),
    BONUS_COLLECTOR("bonus_collector", 3, R.string.achievement_bonus, R.string.achievement_bonus_description),
    GOLD_HUNTER("gold_hunter", 1, R.string.achievement_gold, R.string.achievement_gold_description);

    fun progress(value: AchievementProgress): Long = when (this) {
        FIRST_HIT, HUNTER -> value.hits
        THREE_ROUNDS -> value.rounds
        CENTURY -> value.bestScore
        BONUS_COLLECTOR -> value.bonuses
        GOLD_HUNTER -> value.goldHits
    }.coerceIn(0, target)
}

data class AchievementProgress(
    val hits: Long = 0, val rounds: Long = 0, val bestScore: Long = 0,
    val bonuses: Long = 0, val goldHits: Long = 0
) {
    val eventCount: Long get() = hits + rounds + bonuses
}

sealed interface AchievementEvent {
    data class Hit(val score: Int, val gold: Boolean) : AchievementEvent
    data class RoundFinished(val score: Int) : AchievementEvent
    data object BonusCollected : AchievementEvent
}

/** Pure rules: progress counts gameplay events, never redraws or screen recreation. */
object AchievementRules {
    fun apply(old: AchievementProgress, event: AchievementEvent): AchievementProgress = when (event) {
        is AchievementEvent.Hit -> old.copy(
            hits = old.hits + 1,
            bestScore = maxOf(old.bestScore, event.score.toLong()),
            goldHits = old.goldHits + if (event.gold) 1 else 0
        )
        is AchievementEvent.RoundFinished -> old.copy(
            rounds = old.rounds + 1, bestScore = maxOf(old.bestScore, event.score.toLong())
        )
        AchievementEvent.BonusCollected -> old.copy(bonuses = old.bonuses + 1)
    }

    fun earned(progress: AchievementProgress, unlocked: Set<Achievement>): List<Achievement> =
        Achievement.entries.filter { it !in unlocked && it.progress(progress) >= it.target }
}

data class AchievementCollection(
    val playerId: Long,
    val progress: AchievementProgress = AchievementProgress(),
    val unlockedAt: Map<Achievement, Long> = emptyMap()
)

data class AchievementUpdate(val collection: AchievementCollection, val earned: List<Achievement>)
data class AchievementNotice(val playerName: String, val achievements: List<Achievement>)
