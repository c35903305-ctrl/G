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
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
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

    private fun sanitizeClientError(rawMsg: String): String {
        val lower = rawMsg.lowercase()
        return when {
            rawMsg.isBlank() -> "Service temporarily unavailable. Please try again."
            lower.contains("unable to resolve host") ||
                lower.contains("unknownhost") ||
                lower.contains("no address associated") ||
                lower.contains("failed to connect") ||
                lower.contains("econnrefused") ||
                lower.contains("workers.dev") ||
                lower.contains("hostname") -> "Could not connect. Please check your internet connection and try again."
            lower.contains("timeout") || lower.contains("timed out") -> "Request timed out. Please try again."
            lower.contains("worker") ||
                lower.contains("cloudflare") ||
                lower.contains("firestore") ||
                lower.contains("firebase") ||
                lower.contains("secret") ||
                lower.contains("api key") ||
                lower.contains("api_key") ||
                lower.contains("token") ||
                lower.contains("jwt") ||
                lower.contains("owner only") ||
                lower.contains("admin only") ||
                lower.contains("internal server error") ||
                lower.contains("status code") ||
                lower.contains("exception") ||
                lower.contains("not configured") ||
                lower.contains("imgbb") ||
                lower.contains("undefined") ||
                lower.contains("null pointer") ||
                lower.contains("http 5") ||
                lower.contains("http 4") ||
                lower.contains("permission_denied") ||
                lower.contains("permission denied") -> "Something went wrong. Please try again later."
            else -> rawMsg
        }
    }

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
                    error(sanitizeClientError(rawMsg))
                }
                json ?: JSONObject().put("ok", true)
            }
        }.recoverCatching { err ->
            val friendly = when (err) {
                is java.net.UnknownHostException -> "Could not reach server. Please check your internet connection and retry."
                is java.net.SocketTimeoutException -> "Connection timed out. Please try again."
                is java.net.ConnectException -> "Server is temporarily unreachable. Please try again shortly."
                is javax.net.ssl.SSLException -> "Secure connection interrupted. Please check your connection and retry."
                is java.io.IOException -> "Network error. Please check your internet connection and try again."
                else -> sanitizeClientError(err.message.orEmpty())
            }
            throw IllegalStateException(friendly)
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
