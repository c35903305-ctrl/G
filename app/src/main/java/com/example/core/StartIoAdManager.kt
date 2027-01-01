package com.example.core

import android.app.Activity
import android.content.Context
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
 * Manages Start.io (App ID: 211422730) strictly for Rewarded Video ads
 * used in Daily Check-In and Watch & Earn tasks. Return & Splash ads are disabled.
 */
object StartIoAdManager {
    const val DEFAULT_APP_ID = "211422730"
    private const val TAG = "StartIoAdManager"

    private val mainHandler = Handler(Looper.getMainLooper())
    private var initializedAppId: String = ""

    fun ensureInitialized(context: Context, appIdOverride: String = "") {
        val targetId = appIdOverride.trim().ifBlank { DEFAULT_APP_ID }
        if (initializedAppId == targetId) return
        runCatching {
            StartAppSDK.initParams(context.applicationContext, targetId)
                .init()
            StartAppAd.disableAutoInterstitial()
            initializedAppId = targetId
            Log.d(TAG, "Start.io initialized for rewarded video (appId=$targetId)")
        }.onFailure { err ->
            Log.e(TAG, "Failed to initialize Start.io SDK", err)
        }
    }

    fun showRewardedVideo(
        activity: Activity,
        appIdOverride: String = "",
        onCompleted: () -> Unit,
        onCancelled: (reason: String?) -> Unit,
    ) {
        ensureInitialized(activity, appIdOverride)

        var delivered = false
        var rewardEarned = false
        var finishedLoadingOrTimeout = false

        fun deliverCompleted() {
            if (delivered) return
            delivered = true
            mainHandler.post { onCompleted() }
        }

        fun deliverCancelled(reason: String? = null) {
            if (delivered) return
            delivered = true
            mainHandler.post { onCancelled(reason) }
        }

        val ad = StartAppAd(activity)
        ad.setVideoListener(VideoListener {
            rewardEarned = true
        })

        val timeoutRunnable = Runnable {
            if (!finishedLoadingOrTimeout && !delivered) {
                finishedLoadingOrTimeout = true
                deliverCancelled("Ad timed out while loading. Please try again.")
            }
        }
        mainHandler.postDelayed(timeoutRunnable, 18_000L)

        runCatching {
            ad.loadAd(
                StartAppAd.AdMode.REWARDED_VIDEO,
                object : AdEventListener {
                    override fun onReceiveAd(receivedAd: Ad) {
                        mainHandler.removeCallbacks(timeoutRunnable)
                        if (delivered) return
                        finishedLoadingOrTimeout = true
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
                                        deliverCancelled(failedAd.errorMessage?.takeIf { it.isNotBlank() } ?: "Video could not be displayed.")
                                    }
                                },
                            )
                        }.getOrDefault(false)
                        if (!shown) {
                            deliverCancelled("Video ad is not ready right now. Please try again.")
                        }
                    }

                    override fun onFailedToReceiveAd(failedAd: Ad?) {
                        mainHandler.removeCallbacks(timeoutRunnable)
                        finishedLoadingOrTimeout = true
                        val msg = failedAd?.errorMessage?.takeIf { it.isNotBlank() }
                            ?: "No video ad available right now. Please try again in a moment."
                        deliverCancelled(msg)
                    }
                },
            )
        }.onFailure { err ->
            mainHandler.removeCallbacks(timeoutRunnable)
            finishedLoadingOrTimeout = true
            deliverCancelled(err.message ?: "Could not load video ad.")
        }
    }
}
