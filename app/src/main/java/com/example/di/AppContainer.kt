package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.remote.BinanceP2pApi
import com.example.data.remote.BinanceP2pRateSource
import com.example.data.repository.BackupRepository
import com.example.data.repository.DefaultExchangeRateRepository
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.FinanceRepository
import com.example.data.repository.RoomFinanceRepository
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    val database: AppDatabase = AppDatabase.create(context)

    val moshi: Moshi = Moshi.Builder().build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val binanceApi: BinanceP2pApi = Retrofit.Builder()
        .baseUrl("https://p2p.binance.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(BinanceP2pApi::class.java)

    val exchangeRateRepository: ExchangeRateRepository = DefaultExchangeRateRepository(
        remoteSource = BinanceP2pRateSource(binanceApi),
        settingsDao = database.appSettingsDao()
    )

    val financeRepository: FinanceRepository = RoomFinanceRepository(database)

    val backupRepository: BackupRepository = BackupRepository(database, moshi)
}
