package com.example.gamezhukii

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** Owns a round independently of the Activity and its drawing/sensor/audio resources. */
class GameViewModel(
    private val rounds: RoundRepository,
    private val quotes: GoldQuoteSource
) : ViewModel() {
    var engine: GameEngine? = null
        private set
    var activePlayer: PlayerEntity? = null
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

    fun tap(x: Float, y: Float) { engine?.tap(x, y) }
    fun collectBonus(): Boolean = engine?.collectBonus() == true

    fun setTilt(x: Float, y: Float) {
        engine?.apply {
            tiltX += (x - tiltX) * 0.2f
            tiltY += (y - tiltY) * 0.2f
        }
    }
}
