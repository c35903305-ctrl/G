package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class PrSocialHealthResponse(
    val status: String? = null,
    val ok: Boolean? = null,
    val redis: String? = null,
    val error: String? = null,
)

@JsonClass(generateAdapter = true)
data class PrSocialOrderPayload(
    @Json(name = "id") val id: String? = null,
    @Json(name = "order_id") val orderId: String? = null,
    val type: String? = null,
    val action: String? = null,
    val network: String? = null,
    val platform: String? = null,
    val link: String? = null,
    val url: String? = null,
    val target: String? = null,
    val title: String? = null,
    val price: Double? = null,
    val reward: Double? = null,
    val cost: Double? = null,
    val amount: Double? = null,
    val error: String? = null,
    val order: PrSocialNestedOrder? = null,
) {
    fun resolvedOrderId(): String? = id ?: orderId ?: order?.id ?: order?.orderId
    fun resolvedLink(): String? = link ?: url ?: target ?: order?.link ?: order?.url
    fun resolvedAction(): String = action ?: type ?: order?.action ?: order?.type ?: "engage"
    fun resolvedNetwork(): String = network ?: platform ?: order?.network ?: order?.platform ?: "Social"
    fun resolvedPriceUsd(): Double? = price ?: reward ?: cost ?: amount ?: order?.price ?: order?.reward
}

@JsonClass(generateAdapter = true)
data class PrSocialNestedOrder(
    val id: String? = null,
    @Json(name = "order_id") val orderId: String? = null,
    val type: String? = null,
    val action: String? = null,
    val network: String? = null,
    val platform: String? = null,
    val link: String? = null,
    val url: String? = null,
    val price: Double? = null,
    val reward: Double? = null,
)

@JsonClass(generateAdapter = true)
data class PrSocialActionResponse(
    val status: String? = null,
    val ok: Boolean? = null,
    val success: Boolean? = null,
    val confirmed: Boolean? = null,
    val paid: Boolean? = null,
    val reward: Double? = null,
    val balance: Double? = null,
    val earned: Double? = null,
    val message: String? = null,
    val error: String? = null,
)

interface PrSocialApi {
    @GET("health")
    suspend fun health(): PrSocialHealthResponse

    @GET("getOrder")
    suspend fun getOrder(
        @Query("api_token") apiToken: String,
        @Query("username") username: String? = null,
        @Query("network") network: String? = null,
    ): PrSocialOrderPayload

    @GET("check")
    suspend fun checkOrder(
        @Query("api_token") apiToken: String,
        @Query("order_id") orderId: String,
        @Query("username") username: String? = null,
    ): PrSocialActionResponse

    @GET("ignore")
    suspend fun ignoreOrder(
        @Query("api_token") apiToken: String,
        @Query("order_id") orderId: String,
    ): PrSocialActionResponse

    @GET("cancel")
    suspend fun cancelOrder(
        @Query("api_token") apiToken: String,
        @Query("order_id") orderId: String,
    ): PrSocialActionResponse
}
