package com.example.admin.mfs

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class CachedTrustedSender(
    val id: String,
    val provider: String, // "BKASH" or "NAGAD"
    val senderId: String,
    val label: String,
    val enabled: Boolean,
)

/**
 * Local preference cache for the Admin SMS Monitoring engine.
 * Trusted Sender List starts EMPTY — never seeded with guessed Sender IDs.
 */
object MfsSmsPreferences {
    private const val PREFS_NAME = "mfs_sms_monitor_prefs"
    private const val KEY_ENABLED = "sms_monitoring_enabled"
    private const val KEY_SENDERS_JSON = "cached_trusted_senders_json"
    private const val KEY_WORKER_URL = "cached_worker_url"
    private const val KEY_FCM_TOKEN = "cached_fcm_token"
    private const val KEY_LAST_SYNC_MS = "last_sync_ms"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isMonitoringEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ENABLED, false)

    fun setMonitoringEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun saveWorkerUrl(ctx: Context, url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.startsWith("http")) {
            prefs(ctx).edit().putString(KEY_WORKER_URL, clean).apply()
        }
    }

    fun getWorkerUrl(ctx: Context): String = prefs(ctx).getString(KEY_WORKER_URL, "").orEmpty().trim().trimEnd('/')

    fun saveFcmToken(ctx: Context, token: String) {
        if (token.isNotBlank()) {
            prefs(ctx).edit().putString(KEY_FCM_TOKEN, token.trim()).apply()
        }
    }

    fun getFcmToken(ctx: Context): String = prefs(ctx).getString(KEY_FCM_TOKEN, "").orEmpty().trim()

    fun setLastSyncMs(ctx: Context, ms: Long) {
        prefs(ctx).edit().putLong(KEY_LAST_SYNC_MS, ms).apply()
    }

    fun getLastSyncMs(ctx: Context): Long = prefs(ctx).getLong(KEY_LAST_SYNC_MS, 0L)

    fun saveTrustedSenders(ctx: Context, senders: List<CachedTrustedSender>) {
        val arr = JSONArray()
        senders.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("provider", s.provider.uppercase())
                    .put("senderId", s.senderId.trim())
                    .put("label", s.label)
                    .put("enabled", s.enabled),
            )
        }
        prefs(ctx).edit().putString(KEY_SENDERS_JSON, arr.toString()).apply()
    }

    fun getTrustedSenders(ctx: Context): List<CachedTrustedSender> {
        val raw = prefs(ctx).getString(KEY_SENDERS_JSON, "[]").orEmpty()
        val out = mutableListOf<CachedTrustedSender>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val sid = o.optString("senderId").trim()
                val prov = o.optString("provider").trim().uppercase()
                if (sid.isNotBlank() && (prov == "BKASH" || prov == "NAGAD")) {
                    out += CachedTrustedSender(
                        id = o.optString("id"),
                        provider = prov,
                        senderId = sid,
                        label = o.optString("label"),
                        enabled = o.optBoolean("enabled", true),
                    )
                }
            }
        }
        return out
    }

    /**
     * Strict match against active trusted senders ONLY.
     * Case-insensitive trimmed match; for numeric shortcodes/numbers only, also ignores spaces/hyphens.
     * Returns matched CachedTrustedSender or null if untrusted / empty list.
     */
    fun matchTrustedSender(
        senders: List<CachedTrustedSender>,
        senderAddress: String,
    ): CachedTrustedSender? {
        val cleanSender = senderAddress.trim()
        if (cleanSender.isBlank() || senders.isEmpty()) return null
        val compactSender = cleanSender.replace(Regex("""[\s\-]"""), "")
        val isNumericSender = compactSender.isNotEmpty() && compactSender.all { it.isDigit() || it == '+' }
        return senders.firstOrNull { s ->
            if (!s.enabled) return@firstOrNull false
            val target = s.senderId.trim()
            if (target.equals(cleanSender, ignoreCase = true)) return@firstOrNull true
            if (isNumericSender) {
                val compactTarget = target.replace(Regex("""[\s\-]"""), "")
                if (compactTarget.isNotEmpty() && compactTarget.all { it.isDigit() || it == '+' } && compactTarget == compactSender) {
                    return@firstOrNull true
                }
            }
            false
        }
    }

    fun matchTrustedSenderProvider(ctx: Context, senderAddress: String): String? =
        matchTrustedSender(getTrustedSenders(ctx), senderAddress)?.provider
}
