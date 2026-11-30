package com.example.di

import android.content.Context
import com.example.R
import com.example.data.firebase.CloudBackupManager
import com.example.data.firebase.FirestoreCloudBackupStorage
import com.example.data.local.AppDatabase
import com.example.data.remote.BinanceP2pApi
import com.example.data.remote.BinanceP2pRateSource
import com.example.data.remote.ExchangeRateRemoteSource
import com.example.data.repository.BackupRepository
import com.example.data.repository.DefaultExchangeRateRepository
import com.example.data.repository.ExchangeRateRepository
import com.example.data.repository.FinanceRepository
import com.example.data.repository.RoomFinanceRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    // Room remains the primary offline-first source of truth (never changes tables or version)
    val database: AppDatabase = AppDatabase.create(appContext)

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

    private val rateRemoteSource: ExchangeRateRemoteSource = BinanceP2pRateSource(binanceApi)

    val financeRepository: FinanceRepository = RoomFinanceRepository(database)

    val exchangeRateRepository: ExchangeRateRepository = DefaultExchangeRateRepository(
        remoteSource = rateRemoteSource,
        settingsDao = database.appSettingsDao()
    )

    val backupRepository: BackupRepository = BackupRepository(database, moshi)

    // Lazy named Firestore instance with memory-only cache (no persistent offline write queue)
    private val backupFirestore: FirebaseFirestore by lazy {
        val db = FirebaseFirestore.getInstance(
            appContext.getString(R.string.firestore_database_id)
        )
        runCatching {
            db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
        db
    }

    val cloudBackupManager: CloudBackupManager by lazy {
        CloudBackupManager(
            backupService = backupRepository,
            storage = FirestoreCloudBackupStorage(appContext, backupFirestore)
        )
    }
}
