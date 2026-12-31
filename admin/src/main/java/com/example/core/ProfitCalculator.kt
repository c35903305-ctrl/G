package com.example.core

import kotlin.math.floor
import kotlin.math.roundToLong

data class ProfitSplit(
    val grossCoins: Long,
    val ownerMarginPercent: Long,
    val ownerProfitCoins: Long,
    val userCoins: Long,
)

object ProfitCalculator {
    /**
     * Manual reward mode: credits 100% of the configured leaf amount to the user (0% margin).
     */
    fun calculate(grossCoins: Long, @Suppress("UNUSED_PARAMETER") ownerMarginPercent: Long = 0L): ProfitSplit {
        val safeGross = grossCoins.coerceAtLeast(1L)
        return ProfitSplit(
            grossCoins = safeGross,
            ownerMarginPercent = 0L,
            ownerProfitCoins = 0L,
            userCoins = safeGross,
        )
    }

    fun coinsToUsd(coins: Long, coinsPerUsd: Long): Double {
        if (coinsPerUsd <= 0L) return 0.0
        return coins.toDouble() / coinsPerUsd.toDouble()
    }

    fun coinsToUsd(coins: Double, coinsPerUsd: Long): Double {
        if (coinsPerUsd <= 0L) return 0.0
        return coins / coinsPerUsd.toDouble()
    }

    fun coinsToBdt(coins: Long, coinsPerUsd: Long, usdtToBdtRate: Double): Double {
        val safeRate = if (usdtToBdtRate > 1.0) usdtToBdtRate else 120.0
        return coinsToUsd(coins, coinsPerUsd) * safeRate
    }

    fun coinsToBdt(coins: Double, coinsPerUsd: Long, usdtToBdtRate: Double): Double {
        val safeRate = if (usdtToBdtRate > 1.0) usdtToBdtRate else 120.0
        return coinsToUsd(coins, coinsPerUsd) * safeRate
    }

    fun round2(value: Double): Double {
        return (value * 100.0).roundToLong() / 100.0
    }

    fun round3(value: Double): Double {
        return (value * 1000.0).roundToLong() / 1000.0
    }

    fun round4(value: Double): Double {
        return (value * 10000.0).roundToLong() / 10000.0
    }

    fun round6(value: Double): Double {
        return kotlin.math.round(value * 1_000_000.0) / 1_000_000.0
    }
}
