package com.example.data.repository

import com.example.BuildConfig
import com.example.core.AppConstants
import com.example.data.remote.PrSocialApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

data class SocialOrder(
    val orderId: String,
    val network: String,
    val action: String,
    val link: String,
    val reportedPriceUsd: Double?,
)

sealed interface PrSocialResult<out T> {
    data class Success<T>(val data: T) : PrSocialResult<T>
    data class Failure(val code: String, val messageBn: String) : PrSocialResult<Nothing>
}

class PrSocialRepository(
    private val api: PrSocialApi = createDefaultApi()
) {
    private fun apiToken(): String = BuildConfig.PR_SOCIAL_API_KEY.trim()

    fun isApiKeyConfigured(): Boolean {
        val key = apiToken()
        return key.isNotBlank() && key != "YOUR_PR_SOCIAL_API_KEY"
    }

    suspend fun checkHealth(): PrSocialResult<String> {
        return try {
            val res = api.health()
            if (!res.error.isNullOrBlank()) {
                PrSocialResult.Failure(res.error, mapErrorToBn(res.error))
            } else {
                val label = res.status ?: if (res.ok == true) "ok" else "online"
                PrSocialResult.Success(label)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            PrSocialResult.Failure("http_${e.code()}", mapHttpCodeToBn(e.code()))
        } catch (e: Exception) {
            PrSocialResult.Failure("network", "PR.SOCIAL সার্ভারে সংযোগ করা যায়নি।")
        }
    }

    suspend fun fetchOrder(username: String, network: String? = null): PrSocialResult<SocialOrder> {
        if (!isApiKeyConfigured()) {
            return PrSocialResult.Failure(
                "missing_key",
                "PR_SOCIAL_API_KEY এখনো সেট করা হয়নি। AI Studio Secrets প্যানেলে API Key বসান।"
            )
        }
        val cleanUser = username.trim().removePrefix("@")
        if (cleanUser.length < 2) {
            return PrSocialResult.Failure("usernames_required", "সঠিক সোশ্যাল ইউজারনেম দিন।")
        }
        return try {
            val res = api.getOrder(
                apiToken = apiToken(),
                username = cleanUser,
                network = network?.lowercase()?.takeIf { it.isNotBlank() && it != "all" }
            )
            // PR.SOCIAL returns business errors inside HTTP 200 JSON {"error": "..."}
            if (!res.error.isNullOrBlank()) {
                return PrSocialResult.Failure(res.error, mapErrorToBn(res.error))
            }
            val orderId = res.resolvedOrderId()
            val link = res.resolvedLink()
            if (orderId.isNullOrBlank() || link.isNullOrBlank()) {
                return PrSocialResult.Failure("no_orders", "এই মুহূর্তে কোনো নতুন সোশ্যাল টাস্ক নেই। একটু পরে চেষ্টা করুন।")
            }
            PrSocialResult.Success(
                SocialOrder(
                    orderId = orderId,
                    network = res.resolvedNetwork(),
                    action = res.resolvedAction(),
                    link = link,
                    reportedPriceUsd = res.resolvedPriceUsd(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            PrSocialResult.Failure("http_${e.code()}", mapHttpCodeToBn(e.code()))
        } catch (e: Exception) {
            PrSocialResult.Failure("network", "টাস্ক আনতে সমস্যা হয়েছে। ইন্টারনেট চেক করুন।")
        }
    }

    suspend fun verifyOrder(orderId: String, username: String): PrSocialResult<Double?> {
        if (!isApiKeyConfigured()) {
            return PrSocialResult.Failure(
                "missing_key",
                "PR_SOCIAL_API_KEY এখনো সেট করা হয়নি।"
            )
        }
        return try {
            val res = api.checkOrder(
                apiToken = apiToken(),
                orderId = orderId,
                username = username.trim().removePrefix("@").ifBlank { null }
            )
            if (!res.error.isNullOrBlank()) {
                return PrSocialResult.Failure(res.error, mapErrorToBn(res.error))
            }
            val explicitlyFailed = res.ok == false || res.success == false || res.confirmed == false
            if (explicitlyFailed) {
                return PrSocialResult.Failure(
                    "not_confirmed",
                    res.message ?: "কাজটি এখনো PR.SOCIAL-এ কনফার্ম হয়নি। সঠিকভাবে কাজ করে আবার Verify করুন।"
                )
            }
            PrSocialResult.Success(res.reward ?: res.earned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            PrSocialResult.Failure("http_${e.code()}", mapHttpCodeToBn(e.code()))
        } catch (e: Exception) {
            PrSocialResult.Failure("network", "ভেরিফাই করতে সমস্যা হয়েছে। আবার চেষ্টা করুন।")
        }
    }

    suspend fun ignoreOrder(orderId: String): PrSocialResult<Unit> {
        if (!isApiKeyConfigured()) return PrSocialResult.Success(Unit)
        return try {
            val res = api.ignoreOrder(apiToken = apiToken(), orderId = orderId)
            if (!res.error.isNullOrBlank()) {
                PrSocialResult.Failure(res.error, mapErrorToBn(res.error))
            } else {
                PrSocialResult.Success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PrSocialResult.Success(Unit)
        }
    }

    private fun mapHttpCodeToBn(code: Int): String = when (code) {
        400 -> "অনুরোধ ফরম্যাটে সমস্যা (400)। আবার চেষ্টা করুন।"
        401, 403 -> "API Key সঠিক নয় বা মেয়াদ শেষ (HTTP $code)।"
        404 -> "এই টাস্ক বা এন্ডপয়েন্ট পাওয়া যায়নি (404)।"
        429 -> "অনেক দ্রুত রিকোয়েস্ট যাচ্ছে (Rate limit)। কিছুক্ষণ অপেক্ষা করুন।"
        in 500..599 -> "PR.SOCIAL সার্ভার সাময়িকভাবে ব্যস্ত ($code)। একটু পরে চেষ্টা করুন।"
        else -> "PR.SOCIAL এরর (HTTP $code)।"
    }

    private fun mapErrorToBn(code: String): String = when (code.lowercase()) {
        "not_confirmed" -> "কাজটি এখনো কনফার্ম হয়নি। লিঙ্কে গিয়ে কাজ শেষ করে আবার Verify করুন।"
        "usernames_required" -> "প্রথমে আপনার সঠিক সোশ্যাল ইউজারনেম সেভ করুন।"
        "too_many_accounts" -> "একসাথে অনেক অ্যাকাউন্ট পাঠানো হয়েছে।"
        "no_orders", "empty" -> "এই মুহূর্তে কোনো কাজ নেই। একটু পরে আবার দেখুন।"
        "invalid_token", "unauthorized" -> "PR.SOCIAL API Key সঠিক নয়। Secrets প্যানেল চেক করুন।"
        "flood" -> "অনেক দ্রুত রিকোয়েস্ট হচ্ছে। কিছুক্ষণ পর চেষ্টা করুন।"
        "already_done", "already_paid" -> "এই টাস্কটি আগেই সম্পন্ন হয়েছে।"
        else -> "PR.SOCIAL বার্তা: $code"
    }

    companion object {
        private fun createDefaultApi(): PrSocialApi {
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
            val logging = HttpLoggingInterceptor().apply {
                // BASIC only — never log full query string containing api_token!
                level = HttpLoggingInterceptor.Level.NONE
            }
            val client = OkHttpClient.Builder()
                .addInterceptor(logging)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl(AppConstants.PR_SOCIAL_BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(PrSocialApi::class.java)
        }
    }
}
