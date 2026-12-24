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
        return prefs.getStringSet(KEY_SHOWN_PUSH_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun addShownPushIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val next = getShownPushIds().toMutableSet()
        next.addAll(ids)
        prefs.edit().putStringSet(KEY_SHOWN_PUSH_IDS, next.take(250).toSet()).apply()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_LANG = "app_language"
        private const val KEY_READ_GLOBAL_NOTIFS = "read_global_notifs"
        private const val KEY_LAST_AD_ELAPSED_MS = "last_ad_elapsed_ms"
        private const val KEY_LAST_AD_UTC_MS = "last_ad_utc_ms"
        private const val KEY_GAME_AD_ELAPSED_PREFIX = "game_ad_elapsed_"
        private const val KEY_GAME_AD_UTC_PREFIX = "game_ad_utc_"
        private const val KEY_SAVED_ACC_PREFIX = "saved_acc_"
        private const val KEY_PUSH_ENABLED = "push_enabled"
        private const val KEY_SHOWN_PUSH_IDS = "shown_push_ids"
    }
}
