package com.example.gamezhukii

import android.content.Context
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

interface GoldQuoteSource {
    fun cached(): GoldQuote?
    suspend fun refresh(): GoldQuote?
}

/** Application context only: an outstanding request must not retain an Activity. */
class CbrGoldQuoteSource(context: Context) : GoldQuoteSource {
    private val app = context.applicationContext

    override fun cached(): GoldQuote? = GoldPriceRepository.cached(app)

    override suspend fun refresh(): GoldQuote? = suspendCancellableCoroutine { continuation ->
        GoldPriceRepository.refresh(app) { quote ->
            if (continuation.isActive) continuation.resume(quote)
        }
    }
}
