package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object AppConstants {
    // Sole verified owner email (enforced both in UI and strictly inside firestore.rules)
    const val OWNER_EMAIL = "animeordinary98@gmail.com"

    // Firestore collection & subcollection names
    const val CONFIG_COLLECTION = "appConfig"
    const val CONFIG_DOC_ID = "public"
    const val USERS_COLLECTION = "users"
    const val TASK_LOGS_SUBCOLLECTION = "taskLogs"
    const val BALANCE_LOGS_SUBCOLLECTION = "balanceLogs"
    const val NOTIFICATIONS_SUBCOLLECTION = "notifications"
    const val GLOBAL_NOTIF_COLLECTION = "globalNotifications"
    const val OWNER_NOTIF_COLLECTION = "ownerNotifications"
    const val WITHDRAW_COLLECTION = "withdrawRequests"
    const val TICKETS_COLLECTION = "supportTickets"
    const val MESSAGES_SUBCOLLECTION = "messages"
    const val LEADERBOARD_COLLECTION = "leaderboard"
    const val ENTRIES_SUBCOLLECTION = "entries"
    const val REFERRAL_CODES_COLLECTION = "referralCodes"
    const val REFERRAL_REWARDS_COLLECTION = "referralRewards"
    const val RECENT_PAYOUTS_COLLECTION = "recentPayouts"
    const val ACTIVE_REFERRALS_COLLECTION = "activeReferrals"
    const val REFERRAL_CONTEST_COLLECTION = "referralContest"
    const val CONTENT_SUBMISSIONS_COLLECTION = "contentSubmissions"
    const val NEWS_COLLECTION = "news"
    const val AUDIT_COLLECTION = "auditLogs"
    const val FCM_TOPIC_GLOBAL = "coinmint_global"

    // Live exchange rate endpoints (keyless public APIs)
    const val COINGECKO_BASE_URL = "https://api.coingecko.com/"
    const val OPEN_ER_BASE_URL = "https://open.er-api.com/"

    fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(100).ifBlank { "id_${System.currentTimeMillis()}" }
    }

    fun formatDateTime(date: Date?): String {
        if (date == null) return "Now"
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return sdf.format(date)
    }

    fun formatDateFull(date: Date?): String {
        if (date == null) return "—"
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        return sdf.format(date)
    }

    const val DEFAULT_COINS_PER_USD = 1000L

    fun formatCount(value: Long): String {
        return String.format(Locale.US, "%,d", value)
    }

    fun leavesToUsd(value: Number, coinsPerUsd: Long = DEFAULT_COINS_PER_USD): Double {
        val rate = coinsPerUsd.coerceAtLeast(10L).toDouble()
        val raw = value.toDouble()
        if (!raw.isFinite()) return 0.0
        return raw / rate
    }

    fun formatUsd(usd: Double): String {
        val safe = if (usd.isFinite()) usd else 0.0
        return String.format(Locale.US, "$%.3f", safe)
    }

    fun formatUsdFromLeaves(leaves: Number, coinsPerUsd: Long = DEFAULT_COINS_PER_USD): String {
        return formatUsd(leavesToUsd(leaves, coinsPerUsd))
    }

    fun formatLeaves(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = kotlin.math.round(value * 1_000_000.0) / 1_000_000.0
        if (rounded == 0.0) return "0"
        val bd = java.math.BigDecimal.valueOf(rounded).stripTrailingZeros()
        val symbols = java.text.DecimalFormatSymbols(Locale.US)
        val df = java.text.DecimalFormat("#,##0.######", symbols)
        return df.format(bd)
    }

    fun formatCoins(value: Long, coinsPerUsd: Long = DEFAULT_COINS_PER_USD): String {
        return String.format(Locale.US, "%,d", value)
    }

    fun formatCoins(value: Double, coinsPerUsd: Long = DEFAULT_COINS_PER_USD): String {
        return formatLeaves(value)
    }

    fun formatUtcIso(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMs))
    }

    fun formatUtcMonthIso(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMs))
    }

    fun formatMonthLabel(monthIso: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val date = parser.parse(monthIso) ?: return monthIso
            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date)
        } catch (_: Exception) {
            monthIso
        }
    }

    /** Masks the middle of a user's display name for privacy on the public leaderboard. */
    fun maskName(rawName: String): String {
        val clean = rawName.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return "Pl***r"
        val len = clean.length
        return when {
            len <= 2 -> clean.first() + "*"
            len <= 4 -> clean.first() + "*".repeat(len - 2) + clean.last()
            else -> {
                val head = clean.take(2)
                val tail = clean.takeLast(2)
                "$head***$tail"
            }
        }
    }

    fun isValidBdPhone(phone: String): Boolean {
        return phone.trim().matches(Regex("^01[3-9]\\d{8}$"))
    }

    fun isValidWithdrawAddress(currency: String, network: String, address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.length < 6 || trimmed.length > 140) return false
        val upperCurrency = currency.uppercase(Locale.US)
        val upperNetwork = network.uppercase(Locale.US)
        return when {
            upperCurrency == "BDT" && (upperNetwork.contains("BKASH") || upperNetwork.contains("NAGAD") || upperNetwork.contains("ROCKET") || upperNetwork.contains("UPAY") || upperNetwork.contains("MOBILE")) ->
                isValidBdPhone(trimmed)
            upperNetwork.contains("TRC20") || upperNetwork.contains("TRON") || upperCurrency == "TRX" ->
                trimmed.matches(Regex("^T[a-zA-Z0-9]{33}$"))
            upperNetwork.contains("BEP20") || upperNetwork.contains("ERC20") || upperNetwork.contains("POLYGON") || upperNetwork.contains("BSC") || upperNetwork.contains("ETH") ->
                trimmed.matches(Regex("^0x[a-fA-F0-9]{40}$"))
            else -> trimmed.length >= 6
        }
    }

    fun formatCountdown(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }
}
