package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppConstants {
    // Sole verified owner email (enforced both in UI and strictly inside firestore.rules)
    const val OWNER_EMAIL = "animeordinary98@gmail.com"
    const val CONFIG_COLLECTION = "appConfig"
    const val CONFIG_DOC_ID = "public"
    const val USERS_COLLECTION = "users"
    const val TASK_LOGS_SUBCOLLECTION = "taskLogs"
    const val WITHDRAW_COLLECTION = "withdrawRequests"
    const val AUDIT_COLLECTION = "auditLogs"

    // Public non-secret API base URL (secret key comes from BuildConfig.PR_SOCIAL_API_KEY via AI Studio Secrets)
    const val PR_SOCIAL_BASE_URL = "https://api.pr.social/api/v1/"

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun sanitizeId(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(100).ifBlank { "task_${System.currentTimeMillis()}" }
    }

    fun formatDateTime(date: Date?): String {
        if (date == null) return "এখনই"
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return sdf.format(date)
    }

    fun isValidBdPhone(phone: String): Boolean {
        return phone.trim().matches(Regex("^01[3-9]\\d{8}$"))
    }

    fun isValidUsdtAddress(address: String): Boolean {
        val trimmed = address.trim()
        // Supports TRC20 (T...) or BEP20/ERC20 (0x...)
        val isTrc20 = trimmed.matches(Regex("^T[a-zA-Z0-9]{33}$"))
        val isEvm = trimmed.matches(Regex("^0x[a-fA-F0-9]{40}$"))
        return isTrc20 || isEvm
    }
}
