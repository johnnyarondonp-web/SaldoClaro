package com.example.data.remote

import com.example.util.MoneyFormatter
import java.math.BigDecimal

sealed class RateFetchResult {
    data class Success(val medianRate: BigDecimal, val sampleCount: Int) : RateFetchResult()
    data class Failure(val reason: String) : RateFetchResult()
}

/**
 * Isolated exchange rate provider contract so Binance P2P can be replaced cleanly if needed.
 */
interface ExchangeRateRemoteSource {
    suspend fun fetchUsdtToVesRate(): RateFetchResult
}

class BinanceP2pRateSource(
    private val api: BinanceP2pApi
) : ExchangeRateRemoteSource {

    override suspend fun fetchUsdtToVesRate(): RateFetchResult {
        return try {
            val response = api.searchAds(BinanceP2pRequest())
            if (!response.isSuccessful) {
                return RateFetchResult.Failure("El proveedor respondió con código ${response.code()}.")
            }
            val body = response.body()
                ?: return RateFetchResult.Failure("La respuesta del proveedor llegó vacía.")

            val rawItems = body.data.orEmpty()
            val validPrices = rawItems.mapNotNull { item ->
                MoneyFormatter.parseStrictDecimal(item.adv?.price)
                    ?.takeIf { it > BigDecimal.ZERO }
            }

            if (validPrices.isEmpty()) {
                return RateFetchResult.Failure("No se recibieron precios válidos de Binance P2P.")
            }

            val median = MoneyFormatter.calculateMedian(validPrices)
                ?: return RateFetchResult.Failure("No se pudo calcular la mediana de precios.")

            RateFetchResult.Success(medianRate = median, sampleCount = validPrices.size)
        } catch (e: Exception) {
            RateFetchResult.Failure("Sin conexión o error al consultar Binance P2P.")
        }
    }
}
