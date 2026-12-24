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
     * Computes owner profit share FIRST before crediting any coins to the user.
     * userCoins = floor(grossCoins * (100 - margin) / 100), clamped to at least 1 when gross >= 1.
     */
    fun calculate(grossCoins: Long, ownerMarginPercent: Long): ProfitSplit {
        val safeGross = grossCoins.coerceAtLeast(1L)
        val safeMargin = ownerMarginPercent.coerceIn(0L, 90L)
        val rawUser = floor(safeGross * ((100L - safeMargin) / 100.0)).toLong()
        val userCoins = rawUser.coerceIn(1L, safeGross)
        val ownerProfit = (safeGross - userCoins).coerceAtLeast(0L)
        return ProfitSplit(
            grossCoins = safeGross,
            ownerMarginPercent = safeMargin,
            ownerProfitCoins = ownerProfit,
            userCoins = userCoins,
        )
    }

    fun coinsToUsd(coins: Long, coinsPerUsd: Long): Double {
        if (coinsPerUsd <= 0L) return 0.0
        return coins.toDouble() / coinsPerUsd.toDouble()
    }

    fun coinsToBdt(coins: Long, coinsPerUsd: Long, usdtToBdtRate: Double): Double {
        val safeRate = if (usdtToBdtRate > 1.0) usdtToBdtRate else 120.0
        return coinsToUsd(coins, coinsPerUsd) * safeRate
    }

    fun round2(value: Double): Double {
        return (value * 100.0).roundToLong() / 100.0
    }

    fun round4(value: Double): Double {
        return (value * 10000.0).roundToLong() / 10000.0
    }
}
