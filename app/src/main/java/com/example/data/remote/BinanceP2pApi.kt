package com.example.data.remote

import com.squareup.moshi.JsonClass
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class BinanceP2pRequest(
    val asset: String = "USDT",
    val fiat: String = "VES",
    val tradeType: String = "SELL",
    val page: Int = 1,
    val rows: Int = 10,
    val payTypes: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BinanceP2pResponse(
    val code: String? = null,
    val success: Boolean? = null,
    val data: List<BinanceP2pAdItem>? = null
)

@JsonClass(generateAdapter = true)
data class BinanceP2pAdItem(
    val adv: BinanceP2pAdv? = null
)

@JsonClass(generateAdapter = true)
data class BinanceP2pAdv(
    val price: String? = null
)

interface BinanceP2pApi {
    @Headers(
        "Content-Type: application/json",
        "Accept: application/json"
    )
    @POST("bapi/c2c/v2/friendly/c2c/adv/search")
    suspend fun searchAds(@Body request: BinanceP2pRequest): Response<BinanceP2pResponse>
}
