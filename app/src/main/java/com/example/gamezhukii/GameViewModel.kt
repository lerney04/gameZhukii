package com.example.gamezhukii

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** Owns a round independently of the Activity and its drawing/sensor/audio resources. */
class GameViewModel(
    private val rounds: RoundRepository,
    private val quotes: GoldQuoteSource,
    private val achievements: AchievementRepository
) : ViewModel() {
    var engine: GameEngine? = null
        private set
    var activePlayer: PlayerEntity? = null
        set(value) {
            val changed = field?.id != value?.id
            field = value
            if (changed) {
                mutableAchievements.value = null
                reloadAchievements()
            }
        }
    var roundPlayer: PlayerEntity? = null
        private set
    var running = false
        private set

    private val mutableQuote = MutableLiveData<GoldQuote?>(quotes.cached())
    val quote: LiveData<GoldQuote?> = mutableQuote
    private val mutableRecordsVersion = MutableLiveData(0)
    val recordsVersion: LiveData<Int> = mutableRecordsVersion
    private val mutableSaveError = MutableLiveData<Throwable?>()
    val saveError: LiveData<Throwable?> = mutableSaveError
    private var savingRound: GameEngine? = null
    private val mutableAchievements = MutableLiveData<AchievementCollection?>()
    val achievementCollection: LiveData<AchievementCollection?> = mutableAchievements
    private val mutableAchievementError = MutableLiveData(false)
    val achievementError: LiveData<Boolean> = mutableAchievementError
    private val mutableNotices = MutableLiveData<List<AchievementNotice>>(emptyList())
    val achievementNotices: LiveData<List<AchievementNotice>> = mutableNotices

    fun reloadAchievements() {
        mutableAchievementError.value = false
        val player = activePlayer ?: return
        viewModelScope.launch {
            try {
                val collection = achievements.load(player.id)
                publishAchievements(collection)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (activePlayer?.id == player.id) mutableAchievementError.value = true
            }
        }
    }

    private fun recordAchievement(event: AchievementEvent) {
        val player = roundPlayer ?: return
        viewModelScope.launch {
            try {
                val update = achievements.record(player.id, event)
                publishAchievements(update.collection)
                if (update.earned.isNotEmpty()) {
                    mutableNotices.value = mutableNotices.value.orEmpty() +
                        AchievementNotice(player.fullName, update.earned)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (activePlayer?.id == player.id) mutableAchievementError.value = true
            }
        }
    }

    fun consumeAchievementNotices() { mutableNotices.value = emptyList() }

    private fun publishAchievements(collection: AchievementCollection) {
        if (activePlayer?.id != collection.playerId) return
        val shown = mutableAchievements.value
        // A slow load must not replace progress from a newer gameplay event.
        if (shown == null || collection.progress.eventCount >= shown.progress.eventCount) {
            mutableAchievements.value = collection
            mutableAchievementError.value = false
        }
    }

    init {
        viewModelScope.launch {
            mutableQuote.value = quotes.refresh() ?: mutableQuote.value
            engine?.goldReward = mutableQuote.value?.reward ?: 0
        }
    }

    fun start(config: GameConfig) {
        val player = activePlayer ?: return
        roundPlayer = player
        engine = GameEngine(config.copy(goldReward = mutableQuote.value?.reward ?: config.goldReward))
            .also { it.reset() }
        running = true
    }

    fun update(deltaSeconds: Float) {
        val current = engine ?: return
        if (!running) return
        current.update(deltaSeconds)
        if (current.isFinished) {
            running = false
            recordAchievement(AchievementEvent.RoundFinished(current.score))
            saveResult(current)
        }
    }

    private fun saveResult(current: GameEngine) {
        val player = roundPlayer ?: return
        if (savingRound === current) return
        savingRound = current
        val stats = current.stats()
        viewModelScope.launch {
            try {
                rounds.saveResult(player, stats)
                mutableRecordsVersion.value = (mutableRecordsVersion.value ?: 0) + 1
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mutableSaveError.value = error
            }
        }
    }

    fun tap(x: Float, y: Float) {
        if (!running) return
        val current = engine ?: return
        val type = current.tap(x, y) ?: return
        recordAchievement(AchievementEvent.Hit(current.score, type == BugType.GOLD))
    }

    fun collectBonus(): Boolean {
        if (!running || engine?.collectBonus() != true) return false
        recordAchievement(AchievementEvent.BonusCollected)
        return true
    }

    fun setTilt(x: Float, y: Float) {
        engine?.apply {
            tiltX += (x - tiltX) * 0.2f
            tiltY += (y - tiltY) * 0.2f
        }
    }
}
