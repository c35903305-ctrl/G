package com.example.data.remote

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Lightweight client for the free CoinMint Cloudflare Worker backend (NO Blaze required).
 * Triggers instant high-priority FCM push notifications to users when Admin acts.
 */
object BackendApiClient {
    @Volatile
    var workerUrl: String = ""

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun isConfigured(): Boolean {
        val url = normalizedBaseUrl()
        return url.startsWith("https://") || url.startsWith("http://")
    }

    private fun normalizedBaseUrl(): String = workerUrl.trim().trimEnd('/')

    private suspend fun idToken(): String? = runCatching {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
    }.getOrNull()

    suspend fun post(path: String, body: JSONObject): Result<JSONObject> = withContext(Dispatchers.IO) {
        val base = normalizedBaseUrl()
        if (!base.startsWith("https://") && !base.startsWith("http://")) {
            return@withContext Result.failure(IllegalStateException("Server URL not ready yet. Please open Settings."))
        }
        val token = idToken()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in again."))

        val req = Request.Builder()
            .url("$base$path")
            .header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = if (raw.isNotBlank()) runCatching { JSONObject(raw) }.getOrNull() else null
                if (!resp.isSuccessful) {
                    val msg = json?.optString("error").orEmpty().ifBlank { "Server error (${resp.code})" }
                    error(msg)
                }
                json ?: JSONObject().put("ok", true)
            }
        }.recoverCatching { err ->
            val friendly = when (err) {
                is java.net.UnknownHostException -> "Could not reach server. Please check your internet connection."
                is java.net.SocketTimeoutException -> "Connection timed out. Please try again."
                is java.net.ConnectException -> "Server is temporarily unreachable."
                is javax.net.ssl.SSLException -> "Secure connection interrupted. Retry."
                is java.io.IOException -> "Network error. Check internet connection."
                else -> err.message ?: "Request failed."
            }
            throw IllegalStateException(friendly)
        }
    }

    suspend fun notifyUser(
        targetUid: String,
        title: String,
        body: String,
        category: String,
        notifId: String = "",
        targetScreen: String = "",
        targetId: String = "",
    ) {
        if (!isConfigured() || targetUid.isBlank()) return
        runCatching {
            post(
                "/api/push/user",
                JSONObject()
                    .put("targetUid", targetUid)
                    .put("title", title.take(100))
                    .put("body", body.take(600))
                    .put("category", category.uppercase())
                    .put("notifId", notifId)
                    .put("targetScreen", targetScreen.take(40))
                    .put("targetId", targetId.take(128)),
            )
        }
    }

    suspend fun notifyGlobal(
        title: String,
        body: String,
        category: String,
        notifId: String = "",
        targetScreen: String = "",
        targetId: String = "",
    ) {
        if (!isConfigured()) return
        runCatching {
            post(
                "/api/push/global",
                JSONObject()
                    .put("title", title.take(100))
                    .put("body", body.take(600))
                    .put("category", category.uppercase())
                    .put("notifId", notifId)
                    .put("targetScreen", targetScreen.take(40))
                    .put("targetId", targetId.take(128)),
            )
        }
    }
}
