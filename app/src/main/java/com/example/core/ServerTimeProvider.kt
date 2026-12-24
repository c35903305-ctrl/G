package com.example.core

import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

/**
 * Provides tamper-resistant UTC time using HTTP Date headers paired with
 * SystemClock.elapsedRealtime() monotonic uptime. Changing the phone's clock
 * cannot bypass countdowns, cooldowns, or server-time checks.
 */
object ServerTimeProvider {
    @Volatile
    private var syncedServerUtcMs: Long = 0L

    @Volatile
    private var syncedElapsedMs: Long = 0L

    @Volatile
    private var clockDriftMs: Long = 0L

    @Volatile
    var isSynced: Boolean = false
        private set

    private val probeUrls = listOf(
        "https://www.google.com/generate_204",
        "https://api.coingecko.com/api/v3/ping",
        "https://open.er-api.com/v6/latest/USD",
    )

    suspend fun sync(): Boolean = withContext(Dispatchers.IO) {
        for (urlStr in probeUrls) {
            var conn: HttpURLConnection? = null
            try {
                val beforeElapsed = SystemClock.elapsedRealtime()
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 5000
                    readTimeout = 5000
                    useCaches = false
                }
                conn.connect()
                val headerDate = conn.getHeaderFieldDate("Date", 0L)
                val afterElapsed = SystemClock.elapsedRealtime()
                if (headerDate > 1_700_000_000_000L) {
                    val rttHalf = (afterElapsed - beforeElapsed) / 2L
                    syncedServerUtcMs = headerDate + rttHalf
                    syncedElapsedMs = afterElapsed
                    clockDriftMs = System.currentTimeMillis() - syncedServerUtcMs
                    isSynced = true
                    Log.d("ServerTime", "Synced via $urlStr drift=${clockDriftMs}ms")
                    return@withContext true
                }
            } catch (_: Exception) {
                // try next endpoint
            } finally {
                conn?.disconnect()
            }
        }
        false
    }

    fun nowUtcMs(): Long {
        return if (isSynced && syncedServerUtcMs > 0L) {
            val delta = (SystemClock.elapsedRealtime() - syncedElapsedMs).coerceAtLeast(0L)
            syncedServerUtcMs + delta
        } else {
            System.currentTimeMillis()
        }
    }

    /** True if device clock differs from server UTC time by more than 2 minutes. */
    fun isClockTampered(): Boolean {
        return isSynced && abs(clockDriftMs) > 120_000L
    }

    fun todayUtcIso(): String = AppConstants.formatUtcIso(nowUtcMs())

    fun currentMonthIso(): String = AppConstants.formatUtcMonthIso(nowUtcMs())

    fun msUntilNextUtcDay(): Long {
        val now = nowUtcMs()
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (cal.timeInMillis - now).coerceAtLeast(0L)
    }

    fun sameUtcDay(epochMsA: Long, epochMsB: Long): Boolean {
        return AppConstants.formatUtcIso(epochMsA) == AppConstants.formatUtcIso(epochMsB)
    }
}
