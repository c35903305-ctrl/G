package com.example.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdDisplayListener
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import com.startapp.sdk.adsbase.adlisteners.VideoListener

/**
 * Unwraps nested ContextWrappers (e.g., Compose/Dialog themes) to find the hosting Activity.
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext?.findActivity()
    else -> null
}

/**
 * Manages Start.io (App ID: 211422730) strictly for Rewarded Video ads
 * used in Daily Check-In and Watch & Earn tasks. Auto-interstitial ads are disabled.
 */
object StartIoAdManager {
    const val DEFAULT_APP_ID = "211422730"
    private const val TAG = "StartIoAdManager"
    private const val INIT_FALLBACK_TIMEOUT_MS = 4_000L
    private const val LOAD_TIMEOUT_MS = 20_000L

    private enum class InitState { NOT_STARTED, INITIALIZING, READY }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var initializedAppId: String = ""
    private var initState: InitState = InitState.NOT_STARTED
    private val pendingInitCallbacks = mutableListOf<() -> Unit>()
    private var preloadedAd: StartAppAd? = null
    private var preloading = false

    fun ensureInitialized(
        context: Context,
        appIdOverride: String = "",
        onReady: (() -> Unit)? = null,
    ) {
        val targetId = appIdOverride.trim().ifBlank { DEFAULT_APP_ID }
        val appCtx = context.applicationContext

        mainHandler.post {
            if (initState == InitState.READY && initializedAppId == targetId) {
                onReady?.invoke()
                return@post
            }
            if (onReady != null) {
                pendingInitCallbacks.add(onReady)
            }
            if (initState == InitState.INITIALIZING && initializedAppId == targetId) {
                return@post
            }

            initializedAppId = targetId
            initState = InitState.INITIALIZING

            val finishInit = Runnable {
                if (initState == InitState.READY) return@Runnable
                initState = InitState.READY
                runCatching { StartAppAd.disableAutoInterstitial() }
                Log.d(TAG, "Start.io SDK ready for rewarded video (appId=$targetId)")
                val callbacks = ArrayList(pendingInitCallbacks)
                pendingInitCallbacks.clear()
                callbacks.forEach { cb -> runCatching { cb() } }
            }

            // Safety fallback in case the SDK callback is delayed by network conditions
            mainHandler.postDelayed(finishInit, INIT_FALLBACK_TIMEOUT_MS)

            runCatching {
                StartAppSDK.initParams(appCtx, targetId)
                    .setCallback {
                        mainHandler.post {
                            mainHandler.removeCallbacks(finishInit)
                            finishInit.run()
                        }
                    }
                    .init()
                StartAppAd.disableAutoInterstitial()
            }.onFailure { err ->
                Log.e(TAG, "Failed to initialize Start.io SDK", err)
                mainHandler.removeCallbacks(finishInit)
                finishInit.run()
            }
        }
    }

    /**
     * Warms up one Rewarded Video ad in the background so Check-In / Watch Video plays faster.
     */
    fun preload(context: Context, appIdOverride: String = "") {
        val appCtx = context.applicationContext
        ensureInitialized(appCtx, appIdOverride) {
            if (preloading) return@ensureInitialized
            val existing = preloadedAd
            if (existing != null && runCatching { existing.isReady }.getOrDefault(false)) {
                return@ensureInitialized
            }
            preloading = true
            val ad = StartAppAd(appCtx)
            runCatching {
                ad.loadAd(
                    StartAppAd.AdMode.REWARDED_VIDEO,
                    object : AdEventListener {
                        override fun onReceiveAd(receivedAd: Ad) {
                            preloading = false
                            preloadedAd = ad
                            Log.d(TAG, "Rewarded video preloaded")
                        }

                        override fun onFailedToReceiveAd(failedAd: Ad?) {
                            preloading = false
                            preloadedAd = null
                            Log.w(TAG, "Preload failed: ${failedAd?.errorMessage ?: "unknown"}")
                        }
                    },
                )
            }.onFailure { err ->
                preloading = false
                preloadedAd = null
                Log.w(TAG, "Preload error", err)
            }
        }
    }

    private fun friendlyNoAdMessage(isBn: Boolean): String = if (isBn) {
        "এই মুহূর্তে কোনো ভিডিও অ্যাড পাওয়া যায়নি। কিছুক্ষণ পর আবার চেষ্টা করুন।"
    } else {
        "No video ad is available right now. Please try again in a moment."
    }

    private fun friendlyTimeoutMessage(isBn: Boolean): String = if (isBn) {
        "ভিডিও অ্যাড লোড হতে বেশি সময় নিচ্ছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
    } else {
        "Video ad took too long to load. Please try again."
    }

    private fun friendlyDisplayErrorMessage(isBn: Boolean): String = if (isBn) {
        "ভিডিও অ্যাড দেখানো সম্ভব হয়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
    } else {
        "Could not display the video ad. Please try again."
    }

    fun showRewardedVideo(
        activity: Activity,
        appIdOverride: String = "",
        isBengali: Boolean = false,
        onCompleted: () -> Unit,
        onCancelled: (reason: String?) -> Unit,
    ) {
        var delivered = false
        var rewardEarned = false
        var finishedLoadingOrTimeout = false

        fun deliverCompleted() {
            if (delivered) return
            delivered = true
            mainHandler.post {
                onCompleted()
                preload(activity.applicationContext, appIdOverride)
            }
        }

        fun deliverCancelled(reason: String? = null) {
            if (delivered) return
            delivered = true
            mainHandler.post {
                onCancelled(reason)
                preload(activity.applicationContext, appIdOverride)
            }
        }

        fun displayAd(ad: StartAppAd) {
            if (activity.isFinishing || activity.isDestroyed) {
                deliverCancelled(friendlyDisplayErrorMessage(isBengali))
                return
            }
            ad.setVideoListener(VideoListener {
                rewardEarned = true
            })
            val shown = runCatching {
                ad.showAd(
                    object : AdDisplayListener {
                        override fun adDisplayed(displayedAd: Ad) {}
                        override fun adClicked(clickedAd: Ad) {}
                        override fun adHidden(hiddenAd: Ad) {
                            if (rewardEarned) {
                                deliverCompleted()
                            } else {
                                deliverCancelled(null)
                            }
                        }

                        override fun adNotDisplayed(failedAd: Ad) {
                            Log.w(TAG, "Ad not displayed: ${failedAd.errorMessage ?: "unknown"}")
                            deliverCancelled(friendlyDisplayErrorMessage(isBengali))
                        }
                    },
                )
            }.onFailure { err ->
                Log.e(TAG, "showAd threw exception", err)
            }.getOrDefault(false)

            if (!shown) {
                deliverCancelled(friendlyNoAdMessage(isBengali))
            }
        }

        ensureInitialized(activity, appIdOverride) {
            if (delivered) return@ensureInitialized
            if (activity.isFinishing || activity.isDestroyed) {
                deliverCancelled(friendlyDisplayErrorMessage(isBengali))
                return@ensureInitialized
            }

            // Use preloaded ad immediately when ready
            val cached = preloadedAd
            if (cached != null && runCatching { cached.isReady }.getOrDefault(false)) {
                preloadedAd = null
                displayAd(cached)
                return@ensureInitialized
            }

            val ad = StartAppAd(activity)
            val timeoutRunnable = Runnable {
                if (!finishedLoadingOrTimeout && !delivered) {
                    finishedLoadingOrTimeout = true
                    deliverCancelled(friendlyTimeoutMessage(isBengali))
                }
            }
            mainHandler.postDelayed(timeoutRunnable, LOAD_TIMEOUT_MS)

            runCatching {
                ad.loadAd(
                    StartAppAd.AdMode.REWARDED_VIDEO,
                    object : AdEventListener {
                        override fun onReceiveAd(receivedAd: Ad) {
                            mainHandler.removeCallbacks(timeoutRunnable)
                            if (delivered) return
                            finishedLoadingOrTimeout = true
                            displayAd(ad)
                        }

                        override fun onFailedToReceiveAd(failedAd: Ad?) {
                            mainHandler.removeCallbacks(timeoutRunnable)
                            finishedLoadingOrTimeout = true
                            Log.w(TAG, "Failed to receive rewarded ad: ${failedAd?.errorMessage ?: "no fill"}")
                            deliverCancelled(friendlyNoAdMessage(isBengali))
                        }
                    },
                )
            }.onFailure { err ->
                mainHandler.removeCallbacks(timeoutRunnable)
                finishedLoadingOrTimeout = true
                Log.e(TAG, "loadAd threw exception", err)
                deliverCancelled(friendlyNoAdMessage(isBengali))
            }
        }
    }
}
