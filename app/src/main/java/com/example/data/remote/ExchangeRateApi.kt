package com.example.data.remote

import com.example.core.AppConstants
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class CoinGeckoTetherPrice(
    val bdt: Double? = null,
)

@JsonClass(generateAdapter = true)
data class CoinGeckoSimpleResponse(
    val tether: CoinGeckoTetherPrice? = null,
)

@JsonClass(generateAdapter = true)
data class OpenErResponse(
    val result: String? = null,
    val rates: Map<String, Double>? = null,
)

interface CoinGeckoApi {
    @GET("api/v3/simple/price")
    suspend fun getTetherPrice(
        @Query("ids") ids: String = "tether",
        @Query("vs_currencies") vsCurrencies: String = "bdt",
    ): CoinGeckoSimpleResponse
}

interface OpenErApi {
    @GET("v6/latest/USD")
    suspend fun getUsdRates(): OpenErResponse
}

data class LiveRateResult(
    val usdtToBdt: Double,
    val source: String,
    val fetchedAtMs: Long,
)

class ExchangeRateRepository {
    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val coinGecko: CoinGeckoApi = Retrofit.Builder()
        .baseUrl(AppConstants.COINGECKO_BASE_URL)
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(CoinGeckoApi::class.java)

    private val openEr: OpenErApi = Retrofit.Builder()
        .baseUrl(AppConstants.OPEN_ER_BASE_URL)
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenErApi::class.java)

    suspend fun fetchUsdtToBdt(fallbackRate: Double = 120.0): LiveRateResult = withContext(Dispatchers.IO) {
        try {
            val res = coinGecko.getTetherPrice()
            val bdt = res.tether?.bdt
            if (bdt != null && bdt > 10.0 && bdt < 500.0) {
                return@withContext LiveRateResult(bdt, "CoinGecko", System.currentTimeMillis())
            }
        } catch (_: Exception) {
        }
        try {
            val res = openEr.getUsdRates()
            val bdt = res.rates?.get("BDT")
            if (bdt != null && bdt > 10.0 && bdt < 500.0) {
                return@withContext LiveRateResult(bdt, "ExchangeRate", System.currentTimeMillis())
            }
        } catch (_: Exception) {
        }
        LiveRateResult(fallbackRate.coerceAtLeast(10.0), "Fallback", System.currentTimeMillis())
    }
}
