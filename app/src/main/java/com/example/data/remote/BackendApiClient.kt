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
 * Uses the live `workerUrl` stored in Firestore appConfig/public so the owner can activate
 * or change the backend URL from Admin Settings without rebuilding APKs.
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

    suspend fun awaitConfigured(timeoutMs: Long = 8000L): Boolean {
        val start = System.currentTimeMillis()
        while (!isConfigured() && (System.currentTimeMillis() - start) < timeoutMs) {
            kotlinx.coroutines.delay(150L)
        }
        return isConfigured()
    }

    private fun normalizedBaseUrl(): String = workerUrl.trim().trimEnd('/')

    private suspend fun idToken(): String? = runCatching {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
    }.getOrNull()

    suspend fun post(path: String, body: JSONObject): Result<JSONObject> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            awaitConfigured(5000L)
        }
        val base = normalizedBaseUrl()
        if (!base.startsWith("https://") && !base.startsWith("http://")) {
            return@withContext Result.failure(IllegalStateException("Unable to connect right now. Please try again shortly."))
        }
        val token = idToken()
            ?: return@withContext Result.failure(IllegalStateException("Please sign in to continue."))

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
                    val rawMsg = json?.optString("error").orEmpty()
                    val safeMsg = when {
                        rawMsg.isBlank() -> "Service temporarily unavailable. Please try again."
                        rawMsg.contains("worker", true) ||
                            rawMsg.contains("cloudflare", true) ||
                            rawMsg.contains("secret", true) ||
                            rawMsg.contains("api key", true) ||
                            rawMsg.contains("api_key", true) ||
                            rawMsg.contains("token not configured", true) ||
                            rawMsg.contains("not configured", true) ||
                            rawMsg.contains("imgbb", true) -> "Service temporarily unavailable. Please try again later."
                        else -> rawMsg
                    }
                    error(safeMsg)
                }
                json ?: JSONObject().put("ok", true)
            }
        }
    }

    suspend fun notifyAdmin(
        title: String,
        body: String,
        category: String,
        notifId: String = "",
        targetScreen: String = "",
        targetId: String = "",
    ) {
        if (!isConfigured() || category.equals("SECURITY", ignoreCase = true)) return
        runCatching {
            post(
                "/api/push/admin",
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
