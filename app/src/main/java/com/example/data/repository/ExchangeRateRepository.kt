package com.example.data.repository

import com.example.data.local.AppSettingsDao
import com.example.data.local.AppSettingsEntity
import com.example.data.remote.ExchangeRateRemoteSource
import com.example.data.remote.RateFetchResult
import com.example.util.MoneyFormatter.toStorageString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal

data class RateSyncState(
    val isLoading: Boolean = false,
    val isStale: Boolean = false,
    val errorMessage: String? = null,
    val lastSampleCount: Int? = null
)

interface ExchangeRateRepository {
    val syncState: StateFlow<RateSyncState>
    suspend fun refreshAutomaticRate(): RateFetchResult
    suspend fun setManualRate(rate: BigDecimal)
    suspend fun switchToAutomaticRate(): RateFetchResult
}

class DefaultExchangeRateRepository(
    private val remoteSource: ExchangeRateRemoteSource,
    private val settingsDao: AppSettingsDao,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ExchangeRateRepository {

    private val _syncState = MutableStateFlow(RateSyncState())
    override val syncState: StateFlow<RateSyncState> = _syncState.asStateFlow()

    override suspend fun refreshAutomaticRate(): RateFetchResult {
        _syncState.value = _syncState.value.copy(isLoading = true)
        return when (val result = remoteSource.fetchUsdtToVesRate()) {
            is RateFetchResult.Success -> {
                val now = clock()
                val current = settingsDao.getSettings() ?: AppSettingsEntity()
                settingsDao.upsert(
                    current.copy(
                        autoRate = result.medianRate.toStorageString(),
                        autoRateUpdatedAtMillis = now
                    )
                )
                _syncState.value = RateSyncState(
                    isLoading = false,
                    isStale = false,
                    errorMessage = null,
                    lastSampleCount = result.sampleCount
                )
                result
            }
            is RateFetchResult.Failure -> {
                _syncState.value = _syncState.value.copy(
                    isLoading = false,
                    isStale = true,
                    errorMessage = result.reason
                )
                result
            }
        }
    }

    override suspend fun setManualRate(rate: BigDecimal) {
        require(rate > BigDecimal.ZERO) { "La tasa debe ser mayor que cero" }
        val now = clock()
        val current = settingsDao.getSettings() ?: AppSettingsEntity()
        settingsDao.upsert(
            current.copy(
                manualRate = rate.toStorageString(),
                manualRateUpdatedAtMillis = now,
                isManualRate = true
            )
        )
        _syncState.value = _syncState.value.copy(isStale = false, errorMessage = null)
    }

    override suspend fun switchToAutomaticRate(): RateFetchResult {
        val current = settingsDao.getSettings() ?: AppSettingsEntity()
        settingsDao.upsert(current.copy(isManualRate = false))
        return refreshAutomaticRate()
    }
}
