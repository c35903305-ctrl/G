package com.example.core

import com.example.data.model.AppConfig
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

data class ProfitSplit(
    val grossCoins: Int,
    val ownerMarginPercent: Int,
    val ownerProfitCoins: Int,
    val userCoins: Int,
)

object ProfitCalculator {
    /**
     * Always calculates owner profit FIRST before crediting user coins.
     * Example: grossCoins = 25, ownerMarginPercent = 40%
     *  -> userCoins = floor(25 * 60 / 100) = 15
     *  -> ownerProfitCoins = 25 - 15 = 10
     */
    fun computeSplit(grossCoins: Int, ownerMarginPercent: Int): ProfitSplit {
        val safeGross = max(1, grossCoins)
        val safeMargin = ownerMarginPercent.coerceIn(0, 90)
        val rawUser = floor(safeGross * (100 - safeMargin) / 100.0).toInt()
        val userCoins = max(1, rawUser)
        val ownerProfit = max(0, safeGross - userCoins)
        return ProfitSplit(
            grossCoins = safeGross,
            ownerMarginPercent = safeMargin,
            ownerProfitCoins = ownerProfit,
            userCoins = userCoins,
        )
    }

    /**
     * Converts a PR.SOCIAL order's reported payout amount (e.g. USD/RUB/unit price if provided)
     * into gross coins using owner-configured coinsPerUsd, falling back to prSocialBaseCoins.
     */
    fun grossCoinsFromPrSocialPrice(priceUsd: Double?, config: AppConfig): Int {
        if (priceUsd == null || priceUsd <= 0.0) {
            return config.prSocialBaseCoins.coerceIn(1, 5000)
        }
        val converted = (priceUsd * config.coinsPerUsd).roundToInt()
        return converted.coerceIn(1, 5000)
    }

    fun coinsToUsd(coins: Long, config: AppConfig): Double {
        if (config.coinsPerUsd <= 0) return 0.0
        return coins.toDouble() / config.coinsPerUsd.toDouble()
    }

    fun coinsToBdt(coins: Long, config: AppConfig): Double {
        return coinsToUsd(coins, config) * config.usdToBdtRate.toDouble()
    }
}
