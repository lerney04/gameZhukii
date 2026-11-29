package com.example.gamezhukii

import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val gameModule = module {
    single { AppDatabase.getInstance(androidContext()) }
    single { get<AppDatabase>().gameDao() }
    single<RoundRepository> { RoomRoundRepository(get()) }
    single<GoldQuoteSource> { CbrGoldQuoteSource(androidContext()) }
    single<AchievementRepository> { RoomAchievementRepository(get()) }
    viewModel { GameViewModel(get(), get(), get()) }
}
