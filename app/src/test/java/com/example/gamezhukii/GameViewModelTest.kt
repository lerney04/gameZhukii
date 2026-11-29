package com.example.gamezhukii

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    @get:Rule val liveData = InstantTaskExecutorRule()
    private val rounds = FakeRounds()
    private val quotes = object : GoldQuoteSource {
        override fun cached() = GoldQuote(10000.0, "23.11.2026")
        override suspend fun refresh() = cached()
    }
    private val player = PlayerEntity(7, "Player", "", 1, 2, "", "")
    private val config = GameConfig(1f, 3, 15, 90)

    @Before fun setup() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun cleanup() { Dispatchers.resetMain() }

    @Test fun recreatedOwnerRetainsRoundScoreTimerBonusAndGold() {
        val store = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GameViewModel(rounds, quotes, MemoryAchievementRepository()) as T
        }
        fun owner() = object : ViewModelStoreOwner { override val viewModelStore = store }
        val first = ViewModelProvider(owner(), factory)[GameViewModel::class.java]
        first.activePlayer = player
        first.start(config)
        first.update(20f)
        val engine = first.engine!!
        val gold = engine.bugs.first { it.type == BugType.GOLD }
        first.tap(gold.x, gold.y)
        assertTrue(first.collectBonus())
        first.update(2f)
        val before = engine.stats()
        val bugs = engine.bugs.toList()

        val recreated = ViewModelProvider(owner(), factory)[GameViewModel::class.java]
        assertSame(first, recreated)
        assertSame(engine, recreated.engine)
        assertEquals(before, recreated.engine!!.stats())
        assertEquals(bugs, recreated.engine!!.bugs)
        assertSame(player, recreated.roundPlayer)
        assertTrue(recreated.running)
        assertTrue(recreated.engine!!.tiltEnabled)
        assertTrue(recreated.engine!!.score >= 100)
        recreated.update(3.01f)
        assertFalse(recreated.engine!!.tiltEnabled)
        assertEquals(0, rounds.saved.size)
        store.clear()
    }

    @Test fun finishedRoundIsSavedOnceForPlayerWhoStartedIt() {
        val model = GameViewModel(rounds, quotes, MemoryAchievementRepository())
        model.activePlayer = player
        model.start(config.copy(roundDurationSeconds = 1))
        model.activePlayer = PlayerEntity(8, "Other", "", 1, 1, "", "")
        model.tap(0f, 0f)
        model.update(1f)
        model.update(1f)
        assertFalse(model.running)
        assertEquals(1, rounds.saved.size)
        assertSame(player, rounds.saved.single().first)
        assertEquals(-5, rounds.saved.single().second.score)
        assertEquals(1, model.recordsVersion.value)
    }

    @Test fun onlyExplicitRestartClearsScoreAndResetsTimer() {
        val model = GameViewModel(rounds, quotes, MemoryAchievementRepository())
        model.activePlayer = player
        model.start(config)
        model.tap(0f, 0f)
        model.update(8f)
        assertEquals(-5, model.engine!!.score)
        model.start(config)
        assertEquals(0, model.engine!!.score)
        assertEquals(90, model.engine!!.stats().remainingSeconds)
        assertFalse(model.engine!!.tiltEnabled)
    }

    private class FakeRounds : RoundRepository {
        val saved = mutableListOf<Pair<PlayerEntity, GameStats>>()
        override suspend fun saveResult(player: PlayerEntity, stats: GameStats) {
            saved += player to stats
        }
    }
}
