package com.example.core

import android.content.Context
import android.content.SharedPreferences

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(raw: String?): ThemeMode = entries.firstOrNull { it.key == raw } ?: LIGHT
    }
}

enum class AppLanguage(val key: String) {
    AUTO("auto"),
    BN("bn"),
    EN("en");

    companion object {
        fun fromKey(raw: String?): AppLanguage = entries.firstOrNull { it.key == raw } ?: AUTO
    }
}

enum class DashboardMode(val key: String) {
    WORKER("worker"),
    ADVERTISER("advertiser");

    companion object {
        fun fromKey(raw: String?): DashboardMode = entries.firstOrNull { it.key == raw } ?: WORKER
    }
}

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("coinmint_prefs_v2", Context.MODE_PRIVATE)

    fun getThemeMode(): ThemeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.LIGHT.key))

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.key).apply()
    }

    fun getLanguage(): AppLanguage = AppLanguage.fromKey(prefs.getString(KEY_LANG, AppLanguage.AUTO.key))

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANG, language.key).apply()
    }

    fun getDashboardMode(): DashboardMode =
        DashboardMode.fromKey(prefs.getString(KEY_DASHBOARD_MODE, DashboardMode.WORKER.key))

    fun setDashboardMode(mode: DashboardMode) {
        prefs.edit().putString(KEY_DASHBOARD_MODE, mode.key).apply()
    }

    fun getReadGlobalNotifIds(): Set<String> {
        return prefs.getStringSet(KEY_READ_GLOBAL_NOTIFS, emptySet())?.toSet() ?: emptySet()
    }

    fun markGlobalNotifRead(id: String) {
        val next = getReadGlobalNotifIds().toMutableSet()
        next.add(id)
        prefs.edit().putStringSet(KEY_READ_GLOBAL_NOTIFS, next.take(150).toSet()).apply()
    }

    fun markAllGlobalNotifsRead(ids: Collection<String>) {
        val next = getReadGlobalNotifIds().toMutableSet()
        next.addAll(ids)
        prefs.edit().putStringSet(KEY_READ_GLOBAL_NOTIFS, next.take(200).toSet()).apply()
    }

    fun getReadNewsIds(): Set<String> {
        return prefs.getStringSet(KEY_READ_NEWS_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun markNewsRead(id: String) {
        if (id.isBlank()) return
        val next = getReadNewsIds().toMutableSet()
        next.add(id)
        prefs.edit().putStringSet(KEY_READ_NEWS_IDS, next.take(200).toSet()).apply()
    }

    /**
     * Stores monotonic timestamp (SystemClock.elapsedRealtime) of the last completed Rewarded Ad,
     * plus wall-clock fallback across process restart, preventing phone clock rollback from clearing cooldown.
     */
    fun saveLastAdFinished(elapsedRealtimeMs: Long, serverUtcMs: Long) {
        prefs.edit()
            .putLong(KEY_LAST_AD_ELAPSED_MS, elapsedRealtimeMs)
            .putLong(KEY_LAST_AD_UTC_MS, serverUtcMs)
            .apply()
    }

    fun getLastAdElapsedMs(): Long = prefs.getLong(KEY_LAST_AD_ELAPSED_MS, 0L)
    fun getLastAdUtcMs(): Long = prefs.getLong(KEY_LAST_AD_UTC_MS, 0L)

    fun saveGameAdFinished(gameKey: String, elapsedRealtimeMs: Long, serverUtcMs: Long) {
        prefs.edit()
            .putLong("${KEY_GAME_AD_ELAPSED_PREFIX}$gameKey", elapsedRealtimeMs)
            .putLong("${KEY_GAME_AD_UTC_PREFIX}$gameKey", serverUtcMs)
            .apply()
    }

    fun getGameLastAdElapsedMs(gameKey: String): Long =
        prefs.getLong("${KEY_GAME_AD_ELAPSED_PREFIX}$gameKey", 0L)

    fun getGameLastAdUtcMs(gameKey: String): Long =
        prefs.getLong("${KEY_GAME_AD_UTC_PREFIX}$gameKey", 0L)

    fun saveAccountCache(optionId: String, account: String) {
        if (optionId.isBlank() || account.isBlank()) return
        prefs.edit().putString("$KEY_SAVED_ACC_PREFIX$optionId", account.trim()).apply()
    }

    fun getSavedAccountCache(optionId: String): String {
        return prefs.getString("$KEY_SAVED_ACC_PREFIX$optionId", "").orEmpty()
    }

    fun isPushEnabled(): Boolean = prefs.getBoolean(KEY_PUSH_ENABLED, true)

    fun setPushEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PUSH_ENABLED, enabled).apply()
    }

    fun getShownPushIds(): Set<String> {
        val raw = prefs.getStringSet(KEY_SHOWN_PUSH_IDS, emptySet()).orEmpty()
        return raw.map { NotificationHelper.normalizeKey(it) }.toSet()
    }

    fun hasShownPushId(rawId: String): Boolean {
        val key = NotificationHelper.normalizeKey(rawId)
        return getShownPushIds().contains(key)
    }

    /**
     * Atomically marks [rawId] as shown and returns true if this caller is the FIRST
     * to claim it (false if already shown by FCM, realtime listener, or WorkManager).
     */
    fun tryMarkPushShown(rawId: String): Boolean = synchronized(pushLock) {
        val key = NotificationHelper.normalizeKey(rawId)
        val existing = getShownPushIds().toMutableSet()
        if (existing.contains(key)) return false
        existing.add(key)
        prefs.edit().putStringSet(KEY_SHOWN_PUSH_IDS, existing.toList().takeLast(250).toSet()).commit()
        true
    }

    fun addShownPushIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        synchronized(pushLock) {
            val next = getShownPushIds().toMutableSet()
            ids.forEach { next.add(NotificationHelper.normalizeKey(it)) }
            prefs.edit().putStringSet(KEY_SHOWN_PUSH_IDS, next.toList().takeLast(250).toSet()).apply()
        }
    }

    fun isPushBaselineSeeded(scope: String): Boolean =
        prefs.getBoolean("${KEY_PUSH_SEEDED_PREFIX}$scope", false)

    fun setPushBaselineSeeded(scope: String, seeded: Boolean = true) {
        prefs.edit().putBoolean("${KEY_PUSH_SEEDED_PREFIX}$scope", seeded).apply()
    }

    fun getSocialCooldownUntilMs(): Long = prefs.getLong(KEY_SOCIAL_COOLDOWN_UNTIL_MS, 0L)

    fun setSocialCooldownUntilMs(untilMs: Long) {
        prefs.edit().putLong(KEY_SOCIAL_COOLDOWN_UNTIL_MS, untilMs).apply()
    }

    companion object {
        private val pushLock = Any()
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LANG = "app_language"
        private const val KEY_DASHBOARD_MODE = "dashboard_mode"
        private const val KEY_READ_GLOBAL_NOTIFS = "read_global_notifs"
        private const val KEY_READ_NEWS_IDS = "read_news_ids"
        private const val KEY_LAST_AD_ELAPSED_MS = "last_ad_elapsed_ms"
        private const val KEY_LAST_AD_UTC_MS = "last_ad_utc_ms"
        private const val KEY_GAME_AD_ELAPSED_PREFIX = "game_ad_elapsed_"
        private const val KEY_GAME_AD_UTC_PREFIX = "game_ad_utc_"
        private const val KEY_SAVED_ACC_PREFIX = "saved_acc_"
        private const val KEY_PUSH_ENABLED = "push_enabled"
        private const val KEY_SHOWN_PUSH_IDS = "shown_push_ids"
        private const val KEY_PUSH_SEEDED_PREFIX = "push_seeded_"
        private const val KEY_SOCIAL_COOLDOWN_UNTIL_MS = "social_cooldown_until_ms"
    }
}
