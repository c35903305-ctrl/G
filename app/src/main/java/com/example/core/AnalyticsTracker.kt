package com.example.core

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

/**
 * Safe wrapper around Google Analytics for Firebase (GA4).
 * Never passes PII (email, phone, account numbers) — only Firebase Auth UID & anonymous event params.
 */
object AnalyticsTracker {
    @Volatile
    private var analytics: FirebaseAnalytics? = null

    fun init(context: Context) {
        if (analytics != null) return
        runCatching {
            analytics = FirebaseAnalytics.getInstance(context.applicationContext).apply {
                setAnalyticsCollectionEnabled(true)
            }
        }
    }

    private fun ga(): FirebaseAnalytics? = analytics

    fun setUserId(uid: String?) {
        runCatching { ga()?.setUserId(uid?.takeIf { it.isNotBlank() }) }
    }

    fun setUserProperty(name: String, value: String?) {
        runCatching { ga()?.setUserProperty(name.take(24), value?.take(36)) }
    }

    fun logScreen(screenName: String, screenClass: String = "MainActivity") {
        val clean = screenName.trim().take(100)
        if (clean.isBlank()) return
        runCatching {
            val bundle = Bundle().apply {
                putString(FirebaseAnalytics.Param.SCREEN_NAME, clean)
                putString(FirebaseAnalytics.Param.SCREEN_CLASS, screenClass.take(100))
            }
            ga()?.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
        }
    }

    fun logLogin(method: String = "google") {
        runCatching {
            val bundle = Bundle().apply {
                putString(FirebaseAnalytics.Param.METHOD, method.take(40))
            }
            ga()?.logEvent(FirebaseAnalytics.Event.LOGIN, bundle)
        }
    }

    fun logDashboardSwitch(mode: String) {
        runCatching {
            val bundle = Bundle().apply {
                putString("dashboard_mode", mode.take(32))
            }
            ga()?.logEvent("dashboard_switched", bundle)
        }
    }

    fun logTaskEarned(taskType: String, leaves: Long) {
        runCatching {
            val bundle = Bundle().apply {
                putString("task_type", taskType.take(40))
                putDouble("usd_earned", leaves.toDouble() / AppConstants.DEFAULT_COINS_PER_USD.toDouble())
            }
            ga()?.logEvent("task_completed", bundle)
        }
    }

    fun logSocialEvent(action: String, pageType: String, leaves: Double = 0.0) {
        runCatching {
            val bundle = Bundle().apply {
                putString("action", action.take(32))
                putString("page_type", pageType.take(24))
                if (leaves > 0.0) putDouble("usd_earned", leaves / AppConstants.DEFAULT_COINS_PER_USD.toDouble())
            }
            ga()?.logEvent("social_task_event", bundle)
        }
    }

    fun logWithdrawRequest(methodName: String, leaves: Long) {
        runCatching {
            val bundle = Bundle().apply {
                putString("method", methodName.take(40))
                putDouble("usd_amount", leaves.toDouble() / AppConstants.DEFAULT_COINS_PER_USD.toDouble())
            }
            ga()?.logEvent("withdraw_requested", bundle)
        }
    }

    fun logEvent(name: String, params: Map<String, Any> = emptyMap()) {
        runCatching {
            val bundle = Bundle()
            params.forEach { (k, v) ->
                val key = k.take(40)
                when (v) {
                    is String -> bundle.putString(key, v.take(100))
                    is Long -> bundle.putLong(key, v)
                    is Int -> bundle.putLong(key, v.toLong())
                    is Double -> bundle.putDouble(key, v)
                    is Boolean -> bundle.putString(key, if (v) "true" else "false")
                }
            }
            ga()?.logEvent(name.take(40), if (params.isEmpty()) null else bundle)
        }
    }
}
