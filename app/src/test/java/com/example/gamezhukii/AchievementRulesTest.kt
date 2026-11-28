package com.example.gamezhukii

import org.junit.Assert.*
import org.junit.Test

class AchievementRulesTest {
    @Test fun hunterUnlocksAtFiftyHitsAndCannotBeAwardedTwice() {
        var progress = AchievementProgress()
        repeat(49) { progress = AchievementRules.apply(progress, AchievementEvent.Hit(10, false)) }
        assertFalse(Achievement.HUNTER in AchievementRules.earned(progress, emptySet()))
        progress = AchievementRules.apply(progress, AchievementEvent.Hit(10, false))
        val earned = AchievementRules.earned(progress, emptySet())
        assertTrue(Achievement.HUNTER in earned)
        assertTrue(Achievement.FIRST_HIT in earned)
        assertTrue(AchievementRules.earned(progress, earned.toSet()).isEmpty())
    }

    @Test fun scoreThresholdIsPerRoundAndNeverAddsScoresOfDifferentRounds() {
        var progress = AchievementRules.apply(AchievementProgress(), AchievementEvent.RoundFinished(60))
        progress = AchievementRules.apply(progress, AchievementEvent.RoundFinished(60))
        assertEquals(60L, progress.bestScore)
        assertFalse(Achievement.CENTURY in AchievementRules.earned(progress, emptySet()))
        progress = AchievementRules.apply(progress, AchievementEvent.Hit(100, false))
        progress = AchievementRules.apply(progress, AchievementEvent.RoundFinished(80))
        assertEquals(100L, progress.bestScore)
        assertTrue(Achievement.CENTURY in AchievementRules.earned(progress, emptySet()))
    }

    @Test fun roundBonusAndGoldConditionsAreIndependent() {
        var progress = AchievementProgress()
        repeat(2) {
            progress = AchievementRules.apply(progress, AchievementEvent.RoundFinished(-5))
            progress = AchievementRules.apply(progress, AchievementEvent.BonusCollected)
        }
        assertTrue(AchievementRules.earned(progress, emptySet()).isEmpty())
        progress = AchievementRules.apply(progress, AchievementEvent.RoundFinished(0))
        progress = AchievementRules.apply(progress, AchievementEvent.BonusCollected)
        progress = AchievementRules.apply(progress, AchievementEvent.Hit(100, true))
        assertEquals(setOf(Achievement.THREE_ROUNDS, Achievement.BONUS_COLLECTOR,
            Achievement.GOLD_HUNTER, Achievement.FIRST_HIT, Achievement.CENTURY),
            AchievementRules.earned(progress, emptySet()).toSet())
    }
}
