package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AdNetworkType(val label: String) {
    STARTIO("Start.io"),
    TEST("Test Mode"),
}

enum class TaskType {
    CAPTCHA,
    QUIZ,
    SCRATCH,
    SPIN,
    CHECK_IN,
}

enum class WithdrawStatus {
    PENDING,
    APPROVED,
    REJECTED,
}

enum class NotificationCategory(val labelEn: String, val labelBn: String) {
    UPDATE("Update", "আপডেট"),
    WITHDRAW("Withdraw", "উইথড্র"),
    SUPPORT("Support", "সাপোর্ট"),
    SECURITY("Security", "নিরাপত্তা"),
    GENERAL("General", "সাধারণ"),
}

enum class TicketCategory(val labelEn: String, val labelBn: String) {
    WITHDRAW("Withdraw", "উইথড্র"),
    TASK("Games / Leaves", "গেম / পাতা"),
    ADVERTISER("Advertiser / Tasks", "অ্যাডভার্টাইজার / টাস্ক"),
    ACCOUNT("Account", "অ্যাকাউন্ট"),
    BUG("Bug Report", "বাগ রিপোর্ট"),
    OTHER("Other", "অন্যান্য"),
}

enum class TicketStatus {
    OPEN,
    REPLIED,
    CLOSED,
}

@Keep
@IgnoreExtraProperties
data class WithdrawOption(
    val id: String = "",
    val label: String = "",
    val network: String = "",
    val currency: String = "BDT",
    val minCoins: Long = 1000L,
    val firstWithdrawMinCoins: Long = 0L,
    val subsequentWithdrawMinCoins: Long = 0L,
    val enabled: Boolean = true,
    val logoUrl: String = "",
    val description: String = "",
    val policy: String = "",
) {
    fun effectiveMinCoins(isFirstWithdraw: Boolean, globalFirst: Long, globalSubsequent: Long): Long {
        val candidate = if (isFirstWithdraw) {
            when {
                firstWithdrawMinCoins > 0L -> firstWithdrawMinCoins
                minCoins > 0L -> minCoins
                else -> globalFirst
            }
        } else {
            when {
                subsequentWithdrawMinCoins > 0L -> subsequentWithdrawMinCoins
                minCoins > 0L -> minCoins
                else -> globalSubsequent
            }
        }
        return candidate.coerceAtLeast(10L)
    }

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "label" to label,
        "network" to network,
        "currency" to currency,
        "minCoins" to minCoins,
        "firstWithdrawMinCoins" to firstWithdrawMinCoins.coerceAtLeast(0L),
        "subsequentWithdrawMinCoins" to subsequentWithdrawMinCoins.coerceAtLeast(0L),
        "enabled" to enabled,
        "logoUrl" to logoUrl.trim().take(600),
        "description" to description.trim().take(300),
        "policy" to policy.trim().take(2000),
    )

    companion object {
        fun defaults(): List<WithdrawOption> = listOf(
            WithdrawOption(id = "bkash_bdt", label = "bKash", network = "Mobile Banking", currency = "BDT", minCoins = 1000L, firstWithdrawMinCoins = 500L, subsequentWithdrawMinCoins = 1000L, enabled = true),
            WithdrawOption(id = "nagad_bdt", label = "Nagad", network = "Mobile Banking", currency = "BDT", minCoins = 1000L, firstWithdrawMinCoins = 500L, subsequentWithdrawMinCoins = 1000L, enabled = true),
            WithdrawOption(id = "usdt_trc20", label = "USDT", network = "TRC20", currency = "USDT", minCoins = 2000L, firstWithdrawMinCoins = 1000L, subsequentWithdrawMinCoins = 2000L, enabled = true),
            WithdrawOption(id = "usdt_bep20", label = "USDT", network = "BEP20", currency = "USDT", minCoins = 2000L, firstWithdrawMinCoins = 1000L, subsequentWithdrawMinCoins = 2000L, enabled = true),
            WithdrawOption(id = "trx_trc20", label = "TRX", network = "TRC20", currency = "USDT", minCoins = 1500L, firstWithdrawMinCoins = 1000L, subsequentWithdrawMinCoins = 1500L, enabled = true),
        )

        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<*, *>): WithdrawOption {
            return WithdrawOption(
                id = map["id"] as? String ?: "",
                label = map["label"] as? String ?: "",
                network = map["network"] as? String ?: "",
                currency = map["currency"] as? String ?: "BDT",
                minCoins = (map["minCoins"] as? Number)?.toLong() ?: 1000L,
                firstWithdrawMinCoins = (map["firstWithdrawMinCoins"] as? Number)?.toLong() ?: 0L,
                subsequentWithdrawMinCoins = (map["subsequentWithdrawMinCoins"] as? Number)?.toLong() ?: 0L,
                enabled = map["enabled"] as? Boolean ?: true,
                logoUrl = (map["logoUrl"] as? String).orEmpty().trim(),
                description = (map["description"] as? String).orEmpty().trim(),
                policy = (map["policy"] as? String).orEmpty().trim(),
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "public",
    val appName: String = "Leaf Rewards",
    val notice: String = "Play daily games fairly. Complete rewarded ads to earn leaves!",
    val maintenance: Boolean = false,
    val maintenanceMessage: String = "We are upgrading our servers. Please check back soon.",
    val minRequiredVersionCode: Long = 1L,
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "2.0",
    val updateUrl: String = "",
    val updateMessage: String = "A newer version of Leaf Rewards is available with fixes and improvements.",
    val ownerMarginPercent: Long = 0L,
    val coinsPerUsd: Long = 1000L,
    val usdToBdtRate: Long = 120L,
    val captchaCoins: Long = 10L,
    val quizCoins: Long = 12L,
    val scratchMinCoins: Long = 5L,
    val scratchMaxCoins: Long = 25L,
    val spinRewards: List<Long> = listOf(5L, 10L, 15L, 20L, 30L, 50L),
    val dailyCheckInCoins: Long = 20L,
    val referralBonusCoins: Long = 100L,
    val referralCommissionPercent: Long = 10L,
    val captchaDailyLimit: Long = 15L,
    val quizDailyLimit: Long = 15L,
    val scratchDailyLimit: Long = 10L,
    val spinDailyLimit: Long = 10L,
    val cooldownSeconds: Long = 25L,
    val minWithdrawCoins: Long = 1000L,
    val firstWithdrawMinCoins: Long = 500L,
    val subsequentWithdrawMinCoins: Long = 1000L,
    val maxWithdrawPerDay: Long = 3L,
    val withdrawOptions: List<WithdrawOption> = WithdrawOption.defaults(),
    val adNetwork: String = AdNetworkType.STARTIO.name,
    val adAppId: String = "211422730",
    val adRewardedUnitId: String = "",
    val securityEnforceVpn: Boolean = true,
    val securityEnforceAdBlock: Boolean = true,
    val securityEnforceRoot: Boolean = true,
    val securityEnforceMod: Boolean = true,
    val workerUrl: String = "",
    val contestLeaderboardMinLevel: Long = 10L,
    val contestLeaderboardMinParticipants: Long = 10L,
    val contestLbPrize1Usd: Long = 15L,
    val contestLbPrize2Usd: Long = 10L,
    val contestLbPrize3Usd: Long = 5L,
    val contestReferralMinActive: Long = 10L,
    val contestReferralMinIncome: Long = 1000L,
    val contestReferralMinParticipants: Long = 10L,
    val contestActiveRefMinEarned: Long = 100L,
    val contestRefPrize1Usd: Long = 15L,
    val contestRefPrize2Usd: Long = 10L,
    val contestRefPrize3Usd: Long = 5L,
    val contestContentPoolUsd: Long = 1000L,
    val contestContentMaxSubmissions: Long = 5L,
    val offerwallEnabled: Boolean = true,
    val offerwallCoinsMultiplier: Long = 1L,
    val socialEnabled: Boolean = true,
    val prSocialCoinsMultiplier: Long = 1000L,
    val socialAllowLikes: Boolean = true,
    val socialAllowFollows: Boolean = true,
    // Deposit method enable/disable toggles & per-method minimums (USD)
    val depositEpsEnabled: Boolean = false,
    val depositBinanceEnabled: Boolean = true,
    val depositCryptApiBep20Enabled: Boolean = true,
    val depositCryptApiPolygonEnabled: Boolean = true,
    val depositCryptApiErc20Enabled: Boolean = true,
    val depositCryptApiLtcEnabled: Boolean = true,
    val depositMinBep20Usd: Double = 1.0,
    val depositMinPolygonUsd: Double = 0.5,
    val depositMinErc20Usd: Double = 2.0,
    val depositMinLtcUsd: Double = 0.25,
    val depositMinBinanceUsd: Double = 0.10,
    val depositLogoBep20Url: String = "",
    val depositLogoPolygonUrl: String = "",
    val depositLogoErc20Url: String = "",
    val depositLogoLtcUrl: String = "",
    val depositLogoBinanceUrl: String = "",
    val depositPriorityBep20: Boolean = false,
    val depositPriorityPolygon: Boolean = false,
    val depositPriorityErc20: Boolean = false,
    val depositPriorityLtc: Boolean = false,
    val depositPriorityBinance: Boolean = true,
    // bKash & Nagad Mobile Banking deposit controls
    val depositBkashEnabled: Boolean = true,
    val depositNagadEnabled: Boolean = true,
    val depositBkashNumber: String = "",
    val depositNagadNumber: String = "",
    val depositMinBkashBdt: Double = 20.0,
    val depositMinNagadBdt: Double = 20.0,
    val depositLogoBkashUrl: String = "",
    val depositLogoNagadUrl: String = "",
    val depositPriorityBkash: Boolean = false,
    val depositPriorityNagad: Boolean = false,
    // Watch & Earn (Rewarded Video Ads) controls
    val watchAdDailyLimit: Long = 10L,
    val watchAdCooldownSeconds: Long = 30L,
    val watchAdResetHours: Long = 24L,
    val watchAdBaseCoins: Long = 15L,
    val watchAdRewardPercent: Long = 100L,
    // Contest schedules (epoch ms UTC; 0 = not scheduled)
    val contestLbStartMs: Long = 0L,
    val contestLbEndMs: Long = 0L,
    val contestRefStartMs: Long = 0L,
    val contestRefEndMs: Long = 0L,
    val contestContentStartMs: Long = 0L,
    val contestContentEndMs: Long = 0L,
    // Earn section admin-uploadable logos & optional policies
    val earnCheckInLogoUrl: String = "",
    val earnCheckInPolicy: String = "",
    val earnSocialLogoUrl: String = "",
    val earnSocialPolicy: String = "",
    val earnOfferwallLogoUrl: String = "",
    val earnOfferwallPolicy: String = "",
    val earnTasksLogoUrl: String = "",
    val earnTasksPolicy: String = "",
    val earnWatchAdsLogoUrl: String = "",
    val earnWatchAdsPolicy: String = "",
    val blockedWhatsAppNumber: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "appName" to appName.trim().take(30).ifBlank { "Leaf Rewards" },
        "notice" to notice.trim().take(400),
        "maintenance" to maintenance,
        "maintenanceMessage" to maintenanceMessage.trim().take(400),
        "minRequiredVersionCode" to minRequiredVersionCode.coerceIn(1L, 100000L),
        "latestVersionCode" to latestVersionCode.coerceIn(1L, 100000L),
        "latestVersionName" to latestVersionName.trim().take(30),
        "updateUrl" to updateUrl.trim().take(500),
        "updateMessage" to updateMessage.trim().take(400),
        "ownerMarginPercent" to 0L,
        "coinsPerUsd" to coinsPerUsd.coerceIn(10L, 100000L),
        "usdToBdtRate" to usdToBdtRate.coerceIn(10L, 500L),
        "captchaCoins" to captchaCoins.coerceIn(1L, 500L),
        "quizCoins" to quizCoins.coerceIn(1L, 500L),
        "scratchMinCoins" to scratchMinCoins.coerceIn(1L, 500L),
        "scratchMaxCoins" to scratchMaxCoins.coerceIn(scratchMinCoins.coerceAtLeast(1L), 2000L),
        "spinRewards" to spinRewards.ifEmpty { listOf(5L, 10L, 15L, 20L) }.take(12),
        "dailyCheckInCoins" to dailyCheckInCoins.coerceIn(1L, 500L),
        "referralBonusCoins" to referralBonusCoins.coerceIn(1L, 5000L),
        "referralCommissionPercent" to referralCommissionPercent.coerceIn(0L, 50L),
        "captchaDailyLimit" to captchaDailyLimit.coerceIn(1L, 500L),
        "quizDailyLimit" to quizDailyLimit.coerceIn(1L, 500L),
        "scratchDailyLimit" to scratchDailyLimit.coerceIn(1L, 500L),
        "spinDailyLimit" to spinDailyLimit.coerceIn(1L, 500L),
        "cooldownSeconds" to cooldownSeconds.coerceIn(0L, 3600L),
        "minWithdrawCoins" to minWithdrawCoins.coerceIn(10L, 1000000L),
        "firstWithdrawMinCoins" to firstWithdrawMinCoins.coerceIn(10L, 1000000L),
        "subsequentWithdrawMinCoins" to subsequentWithdrawMinCoins.coerceIn(10L, 1000000L),
        "maxWithdrawPerDay" to maxWithdrawPerDay.coerceIn(0L, 100L),
        "withdrawOptions" to withdrawOptions.ifEmpty { WithdrawOption.defaults() }.take(20).map { it.toMap() },
        "adNetwork" to (AdNetworkType.entries.firstOrNull { it.name == adNetwork }?.name ?: AdNetworkType.STARTIO.name),
        "adAppId" to adAppId.trim().take(200).ifBlank { "211422730" },
        "adRewardedUnitId" to adRewardedUnitId.trim().take(200),
        "securityEnforceVpn" to securityEnforceVpn,
        "securityEnforceAdBlock" to securityEnforceAdBlock,
        "securityEnforceRoot" to securityEnforceRoot,
        "securityEnforceMod" to securityEnforceMod,
        "workerUrl" to workerUrl.trim().take(200),
        "contestLeaderboardMinLevel" to contestLeaderboardMinLevel.coerceIn(1L, 10L),
        "contestLeaderboardMinParticipants" to contestLeaderboardMinParticipants.coerceIn(1L, 10000L),
        "contestLbPrize1Usd" to contestLbPrize1Usd.coerceIn(0L, 100000L),
        "contestLbPrize2Usd" to contestLbPrize2Usd.coerceIn(0L, 100000L),
        "contestLbPrize3Usd" to contestLbPrize3Usd.coerceIn(0L, 100000L),
        "contestReferralMinActive" to contestReferralMinActive.coerceIn(1L, 10000L),
        "contestReferralMinIncome" to contestReferralMinIncome.coerceIn(0L, 1000000L),
        "contestReferralMinParticipants" to contestReferralMinParticipants.coerceIn(1L, 10000L),
        "contestActiveRefMinEarned" to contestActiveRefMinEarned.coerceIn(1L, 100000L),
        "contestRefPrize1Usd" to contestRefPrize1Usd.coerceIn(0L, 100000L),
        "contestRefPrize2Usd" to contestRefPrize2Usd.coerceIn(0L, 100000L),
        "contestRefPrize3Usd" to contestRefPrize3Usd.coerceIn(0L, 100000L),
        "contestContentPoolUsd" to contestContentPoolUsd.coerceIn(0L, 1000000L),
        "contestContentMaxSubmissions" to contestContentMaxSubmissions.coerceIn(1L, 20L),
        "offerwallEnabled" to offerwallEnabled,
        "offerwallCoinsMultiplier" to 1L,
        "socialEnabled" to socialEnabled,
        "prSocialCoinsMultiplier" to prSocialCoinsMultiplier.coerceIn(1L, 100000L),
        "socialAllowLikes" to socialAllowLikes,
        "socialAllowFollows" to socialAllowFollows,
        "depositEpsEnabled" to false,
        "depositBinanceEnabled" to depositBinanceEnabled,
        "depositCryptApiBep20Enabled" to depositCryptApiBep20Enabled,
        "depositCryptApiPolygonEnabled" to depositCryptApiPolygonEnabled,
        "depositCryptApiErc20Enabled" to depositCryptApiErc20Enabled,
        "depositCryptApiLtcEnabled" to depositCryptApiLtcEnabled,
        "depositMinBep20Usd" to depositMinBep20Usd.coerceIn(0.10, 5000.0),
        "depositMinPolygonUsd" to depositMinPolygonUsd.coerceIn(0.10, 5000.0),
        "depositMinErc20Usd" to depositMinErc20Usd.coerceIn(0.10, 5000.0),
        "depositMinLtcUsd" to depositMinLtcUsd.coerceIn(0.10, 5000.0),
        "depositMinBinanceUsd" to depositMinBinanceUsd.coerceIn(0.10, 5000.0),
        "depositLogoBep20Url" to depositLogoBep20Url.trim().take(600),
        "depositLogoPolygonUrl" to depositLogoPolygonUrl.trim().take(600),
        "depositLogoErc20Url" to depositLogoErc20Url.trim().take(600),
        "depositLogoLtcUrl" to depositLogoLtcUrl.trim().take(600),
        "depositLogoBinanceUrl" to depositLogoBinanceUrl.trim().take(600),
        "depositPriorityBep20" to depositPriorityBep20,
        "depositPriorityPolygon" to depositPriorityPolygon,
        "depositPriorityErc20" to depositPriorityErc20,
        "depositPriorityLtc" to depositPriorityLtc,
        "depositPriorityBinance" to depositPriorityBinance,
        "depositBkashEnabled" to depositBkashEnabled,
        "depositNagadEnabled" to depositNagadEnabled,
        "depositBkashNumber" to depositBkashNumber.trim().take(24),
        "depositNagadNumber" to depositNagadNumber.trim().take(24),
        "depositMinBkashBdt" to depositMinBkashBdt.coerceIn(10.0, 200000.0),
        "depositMinNagadBdt" to depositMinNagadBdt.coerceIn(10.0, 200000.0),
        "depositLogoBkashUrl" to depositLogoBkashUrl.trim().take(600),
        "depositLogoNagadUrl" to depositLogoNagadUrl.trim().take(600),
        "depositPriorityBkash" to depositPriorityBkash,
        "depositPriorityNagad" to depositPriorityNagad,
        "watchAdDailyLimit" to watchAdDailyLimit.coerceIn(1L, 50L),
        "watchAdCooldownSeconds" to watchAdCooldownSeconds.coerceIn(0L, 600L),
        "watchAdResetHours" to watchAdResetHours.coerceIn(1L, 168L),
        "watchAdBaseCoins" to watchAdBaseCoins.coerceIn(1L, 1000L),
        "watchAdRewardPercent" to watchAdRewardPercent.coerceIn(1L, 200L),
        "contestLbStartMs" to contestLbStartMs.coerceAtLeast(0L),
        "contestLbEndMs" to contestLbEndMs.coerceAtLeast(0L),
        "contestRefStartMs" to contestRefStartMs.coerceAtLeast(0L),
        "contestRefEndMs" to contestRefEndMs.coerceAtLeast(0L),
        "contestContentStartMs" to contestContentStartMs.coerceAtLeast(0L),
        "contestContentEndMs" to contestContentEndMs.coerceAtLeast(0L),
        "earnCheckInLogoUrl" to earnCheckInLogoUrl.trim().take(600),
        "earnCheckInPolicy" to earnCheckInPolicy.trim().take(2000),
        "earnSocialLogoUrl" to earnSocialLogoUrl.trim().take(600),
        "earnSocialPolicy" to earnSocialPolicy.trim().take(2000),
        "earnOfferwallLogoUrl" to earnOfferwallLogoUrl.trim().take(600),
        "earnOfferwallPolicy" to earnOfferwallPolicy.trim().take(2000),
        "earnTasksLogoUrl" to earnTasksLogoUrl.trim().take(600),
        "earnTasksPolicy" to earnTasksPolicy.trim().take(2000),
        "earnWatchAdsLogoUrl" to earnWatchAdsLogoUrl.trim().take(600),
        "earnWatchAdsPolicy" to earnWatchAdsPolicy.trim().take(2000),
        "blockedWhatsAppNumber" to blockedWhatsAppNumber.trim().take(24),
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromRawMap(docId: String, raw: Map<String, Any?>): AppConfig {
            val rawOpts = raw["withdrawOptions"] as? List<*>
            val parsedOpts = rawOpts?.mapNotNull { (it as? Map<*, *>)?.let(WithdrawOption::fromMap) }
                ?.filter { it.id.isNotBlank() && it.label.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?: WithdrawOption.defaults()
            val rawSpin = raw["spinRewards"] as? List<*>
            val parsedSpin = rawSpin?.mapNotNull { (it as? Number)?.toLong() }
                ?.takeIf { it.size >= 2 }
                ?: listOf(5L, 10L, 15L, 20L, 30L, 50L)
            return AppConfig(
                id = docId,
                appName = raw["appName"] as? String ?: "Leaf Rewards",
                notice = raw["notice"] as? String ?: "",
                maintenance = raw["maintenance"] as? Boolean ?: false,
                maintenanceMessage = raw["maintenanceMessage"] as? String ?: "Under maintenance. Please try again later.",
                minRequiredVersionCode = (raw["minRequiredVersionCode"] as? Number)?.toLong() ?: 1L,
                latestVersionCode = (raw["latestVersionCode"] as? Number)?.toLong() ?: 1L,
                latestVersionName = raw["latestVersionName"] as? String ?: "2.0",
                updateUrl = raw["updateUrl"] as? String ?: "",
                updateMessage = raw["updateMessage"] as? String ?: "New update available.",
                ownerMarginPercent = 0L,
                coinsPerUsd = (raw["coinsPerUsd"] as? Number)?.toLong() ?: 1000L,
                usdToBdtRate = (raw["usdToBdtRate"] as? Number)?.toLong() ?: 120L,
                captchaCoins = (raw["captchaCoins"] as? Number)?.toLong() ?: 10L,
                quizCoins = (raw["quizCoins"] as? Number)?.toLong() ?: 12L,
                scratchMinCoins = (raw["scratchMinCoins"] as? Number)?.toLong() ?: 5L,
                scratchMaxCoins = (raw["scratchMaxCoins"] as? Number)?.toLong() ?: 25L,
                spinRewards = parsedSpin,
                dailyCheckInCoins = (raw["dailyCheckInCoins"] as? Number)?.toLong() ?: 20L,
                referralBonusCoins = (raw["referralBonusCoins"] as? Number)?.toLong() ?: 100L,
                referralCommissionPercent = (raw["referralCommissionPercent"] as? Number)?.toLong() ?: 10L,
                captchaDailyLimit = (raw["captchaDailyLimit"] as? Number)?.toLong() ?: 15L,
                quizDailyLimit = (raw["quizDailyLimit"] as? Number)?.toLong() ?: 15L,
                scratchDailyLimit = (raw["scratchDailyLimit"] as? Number)?.toLong() ?: 10L,
                spinDailyLimit = (raw["spinDailyLimit"] as? Number)?.toLong() ?: 10L,
                cooldownSeconds = (raw["cooldownSeconds"] as? Number)?.toLong() ?: 25L,
                minWithdrawCoins = (raw["minWithdrawCoins"] as? Number)?.toLong() ?: 1000L,
                firstWithdrawMinCoins = ((raw["firstWithdrawMinCoins"] as? Number)?.toLong() ?: 500L).coerceIn(10L, 1000000L),
                subsequentWithdrawMinCoins = ((raw["subsequentWithdrawMinCoins"] as? Number)?.toLong() ?: 1000L).coerceIn(10L, 1000000L),
                maxWithdrawPerDay = ((raw["maxWithdrawPerDay"] as? Number)?.toLong() ?: 0L).coerceIn(0L, 100L),
                withdrawOptions = parsedOpts,
                adNetwork = AdNetworkType.entries.firstOrNull { it.name == (raw["adNetwork"] as? String) }?.name ?: AdNetworkType.STARTIO.name,
                adAppId = (raw["adAppId"] as? String).orEmpty().trim().ifBlank { "211422730" },
                adRewardedUnitId = raw["adRewardedUnitId"] as? String ?: "",
                securityEnforceVpn = raw["securityEnforceVpn"] as? Boolean ?: true,
                securityEnforceAdBlock = raw["securityEnforceAdBlock"] as? Boolean ?: true,
                securityEnforceRoot = raw["securityEnforceRoot"] as? Boolean ?: true,
                securityEnforceMod = raw["securityEnforceMod"] as? Boolean ?: true,
                workerUrl = (raw["workerUrl"] as? String).orEmpty().trim(),
                contestLeaderboardMinLevel = ((raw["contestLeaderboardMinLevel"] as? Number)?.toLong() ?: 10L).coerceIn(1L, 10L),
                contestLeaderboardMinParticipants = ((raw["contestLeaderboardMinParticipants"] as? Number)?.toLong() ?: 10L).coerceIn(1L, 10000L),
                contestLbPrize1Usd = ((raw["contestLbPrize1Usd"] as? Number)?.toLong() ?: 15L).coerceAtLeast(0L),
                contestLbPrize2Usd = ((raw["contestLbPrize2Usd"] as? Number)?.toLong() ?: 10L).coerceAtLeast(0L),
                contestLbPrize3Usd = ((raw["contestLbPrize3Usd"] as? Number)?.toLong() ?: 5L).coerceAtLeast(0L),
                contestReferralMinActive = ((raw["contestReferralMinActive"] as? Number)?.toLong() ?: 10L).coerceAtLeast(1L),
                contestReferralMinIncome = ((raw["contestReferralMinIncome"] as? Number)?.toLong() ?: 1000L).coerceAtLeast(0L),
                contestReferralMinParticipants = ((raw["contestReferralMinParticipants"] as? Number)?.toLong() ?: 10L).coerceIn(1L, 10000L),
                contestActiveRefMinEarned = ((raw["contestActiveRefMinEarned"] as? Number)?.toLong() ?: 100L).coerceAtLeast(1L),
                contestRefPrize1Usd = ((raw["contestRefPrize1Usd"] as? Number)?.toLong() ?: 15L).coerceAtLeast(0L),
                contestRefPrize2Usd = ((raw["contestRefPrize2Usd"] as? Number)?.toLong() ?: 10L).coerceAtLeast(0L),
                contestRefPrize3Usd = ((raw["contestRefPrize3Usd"] as? Number)?.toLong() ?: 5L).coerceAtLeast(0L),
                contestContentPoolUsd = ((raw["contestContentPoolUsd"] as? Number)?.toLong() ?: 1000L).coerceAtLeast(0L),
                contestContentMaxSubmissions = ((raw["contestContentMaxSubmissions"] as? Number)?.toLong() ?: 5L).coerceIn(1L, 20L),
                offerwallEnabled = raw["offerwallEnabled"] as? Boolean ?: true,
                offerwallCoinsMultiplier = 1L,
                socialEnabled = raw["socialEnabled"] as? Boolean ?: true,
                prSocialCoinsMultiplier = ((raw["prSocialCoinsMultiplier"] as? Number)?.toLong() ?: 1000L).coerceIn(1L, 100000L),
                socialAllowLikes = raw["socialAllowLikes"] as? Boolean ?: true,
                socialAllowFollows = raw["socialAllowFollows"] as? Boolean ?: true,
                depositEpsEnabled = false,
                depositBinanceEnabled = raw["depositBinanceEnabled"] as? Boolean ?: true,
                depositCryptApiBep20Enabled = raw["depositCryptApiBep20Enabled"] as? Boolean ?: true,
                depositCryptApiPolygonEnabled = raw["depositCryptApiPolygonEnabled"] as? Boolean ?: true,
                depositCryptApiErc20Enabled = raw["depositCryptApiErc20Enabled"] as? Boolean ?: true,
                depositCryptApiLtcEnabled = raw["depositCryptApiLtcEnabled"] as? Boolean ?: true,
                depositMinBep20Usd = ((raw["depositMinBep20Usd"] as? Number)?.toDouble() ?: 1.0).coerceIn(0.10, 5000.0),
                depositMinPolygonUsd = ((raw["depositMinPolygonUsd"] as? Number)?.toDouble() ?: 0.5).coerceIn(0.10, 5000.0),
                depositMinErc20Usd = ((raw["depositMinErc20Usd"] as? Number)?.toDouble() ?: 2.0).coerceIn(0.10, 5000.0),
                depositMinLtcUsd = ((raw["depositMinLtcUsd"] as? Number)?.toDouble() ?: 0.25).coerceIn(0.10, 5000.0),
                depositMinBinanceUsd = ((raw["depositMinBinanceUsd"] as? Number)?.toDouble() ?: 0.10).coerceIn(0.10, 5000.0),
                depositLogoBep20Url = (raw["depositLogoBep20Url"] as? String).orEmpty().trim(),
                depositLogoPolygonUrl = (raw["depositLogoPolygonUrl"] as? String).orEmpty().trim(),
                depositLogoErc20Url = (raw["depositLogoErc20Url"] as? String).orEmpty().trim(),
                depositLogoLtcUrl = (raw["depositLogoLtcUrl"] as? String).orEmpty().trim(),
                depositLogoBinanceUrl = (raw["depositLogoBinanceUrl"] as? String).orEmpty().trim(),
                depositPriorityBep20 = raw["depositPriorityBep20"] as? Boolean ?: false,
                depositPriorityPolygon = raw["depositPriorityPolygon"] as? Boolean ?: false,
                depositPriorityErc20 = raw["depositPriorityErc20"] as? Boolean ?: false,
                depositPriorityLtc = raw["depositPriorityLtc"] as? Boolean ?: false,
                depositPriorityBinance = raw["depositPriorityBinance"] as? Boolean ?: true,
                depositBkashEnabled = raw["depositBkashEnabled"] as? Boolean ?: true,
                depositNagadEnabled = raw["depositNagadEnabled"] as? Boolean ?: true,
                depositBkashNumber = (raw["depositBkashNumber"] as? String).orEmpty().trim(),
                depositNagadNumber = (raw["depositNagadNumber"] as? String).orEmpty().trim(),
                depositMinBkashBdt = ((raw["depositMinBkashBdt"] as? Number)?.toDouble() ?: 20.0).coerceIn(10.0, 200000.0),
                depositMinNagadBdt = ((raw["depositMinNagadBdt"] as? Number)?.toDouble() ?: 20.0).coerceIn(10.0, 200000.0),
                depositLogoBkashUrl = (raw["depositLogoBkashUrl"] as? String).orEmpty().trim(),
                depositLogoNagadUrl = (raw["depositLogoNagadUrl"] as? String).orEmpty().trim(),
                depositPriorityBkash = raw["depositPriorityBkash"] as? Boolean ?: false,
                depositPriorityNagad = raw["depositPriorityNagad"] as? Boolean ?: false,
                watchAdDailyLimit = ((raw["watchAdDailyLimit"] as? Number)?.toLong() ?: 10L).coerceIn(1L, 50L),
                watchAdCooldownSeconds = ((raw["watchAdCooldownSeconds"] as? Number)?.toLong() ?: 30L).coerceIn(0L, 600L),
                watchAdResetHours = ((raw["watchAdResetHours"] as? Number)?.toLong() ?: 24L).coerceIn(1L, 168L),
                watchAdBaseCoins = ((raw["watchAdBaseCoins"] as? Number)?.toLong() ?: 15L).coerceIn(1L, 1000L),
                watchAdRewardPercent = ((raw["watchAdRewardPercent"] as? Number)?.toLong() ?: 100L).coerceIn(1L, 200L),
                contestLbStartMs = ((raw["contestLbStartMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                contestLbEndMs = ((raw["contestLbEndMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                contestRefStartMs = ((raw["contestRefStartMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                contestRefEndMs = ((raw["contestRefEndMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                contestContentStartMs = ((raw["contestContentStartMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                contestContentEndMs = ((raw["contestContentEndMs"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                earnCheckInLogoUrl = (raw["earnCheckInLogoUrl"] as? String).orEmpty().trim(),
                earnCheckInPolicy = (raw["earnCheckInPolicy"] as? String).orEmpty().trim(),
                earnSocialLogoUrl = (raw["earnSocialLogoUrl"] as? String).orEmpty().trim(),
                earnSocialPolicy = (raw["earnSocialPolicy"] as? String).orEmpty().trim(),
                earnOfferwallLogoUrl = (raw["earnOfferwallLogoUrl"] as? String).orEmpty().trim(),
                earnOfferwallPolicy = (raw["earnOfferwallPolicy"] as? String).orEmpty().trim(),
                earnTasksLogoUrl = (raw["earnTasksLogoUrl"] as? String).orEmpty().trim(),
                earnTasksPolicy = (raw["earnTasksPolicy"] as? String).orEmpty().trim(),
                earnWatchAdsLogoUrl = (raw["earnWatchAdsLogoUrl"] as? String).orEmpty().trim(),
                earnWatchAdsPolicy = (raw["earnWatchAdsPolicy"] as? String).orEmpty().trim(),
                blockedWhatsAppNumber = (raw["blockedWhatsAppNumber"] as? String).orEmpty().trim(),
                updatedAt = raw["updatedAt"] as? Timestamp,
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val referralCode: String = "",
    val referredBy: String = "",
    val referrerUid: String = "",
    val coins: Double = 0.0,
    val totalEarned: Double = 0.0,
    val nonCheckInEarned: Double = 0.0,
    val captchaToday: Long = 0L,
    val quizToday: Long = 0L,
    val scratchToday: Long = 0L,
    val spinToday: Long = 0L,
    val todayDate: String = "",
    val streakDays: Long = 0L,
    val lastCheckInAt: Timestamp? = null,
    val referralCount: Long = 0L,
    val activeReferralCount: Long = 0L,
    val referralIncome: Double = 0.0,
    val monthlyEarned: Double = 0.0,
    val earnedMonth: String = "",
    val withdrawToday: Long = 0L,
    val withdrawTodayDate: String = "",
    val withdrawCount: Long = 0L,
    val fcmToken: String = "",
    val savedAccounts: Map<String, String> = emptyMap(),
    val banned: Boolean = false,
    val riskFlag: Boolean = false,
    val referralSkipped: Boolean = false,
    val referralLocked: Boolean = false,
    val deviceBlocked: Boolean = false,
    val deviceBlockedReason: String = "",
    val deviceBlockedEmailMasked: String = "",
    val deviceBlockedName: String = "",
    val lastCountry: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val lastTaskAt: Timestamp? = null,
) {
    fun usedTodayFor(type: TaskType, utcToday: String): Long {
        if (todayDate != utcToday) return 0L
        return when (type) {
            TaskType.CAPTCHA -> captchaToday
            TaskType.QUIZ -> quizToday
            TaskType.SCRATCH -> scratchToday
            TaskType.SPIN -> spinToday
            TaskType.CHECK_IN -> 0L
        }
    }

    fun withdrawsUsedToday(utcToday: String): Long {
        return if (withdrawTodayDate == utcToday) withdrawToday.coerceAtLeast(0L) else 0L
    }
}

@Keep
@IgnoreExtraProperties
data class RecentPayout(
    @DocumentId val id: String = "",
    val maskedName: String = "",
    val coins: Double = 0.0,
    val fiatAmount: Double = 0.0,
    val currency: String = "BDT",
    val method: String = "",
    val network: String = "",
    val paidDate: String = "",
    @ServerTimestamp val paidAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val maskedName: String = "",
    val monthlyCoins: Double = 0.0,
    val totalEarned: Double = 0.0,
    val month: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReferralReward(
    @DocumentId val id: String = "",
    val referrerUid: String = "",
    val fromUid: String = "",
    val fromMaskedName: String = "",
    val type: String = "COMMISSION",
    val sourceTask: String = "",
    val earnedCoins: Double = 0.0,
    val commissionPercent: Long = 0L,
    val rewardCoins: Double = 0.0,
    val claimed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TaskLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskType: String = "",
    val referenceId: String = "",
    val grossCoins: Double = 0.0,
    val ownerMarginPercent: Long = 0L,
    val ownerProfitCoins: Double = 0.0,
    val userCoins: Double = 0.0,
    val adVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WithdrawRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val optionId: String = "",
    val method: String = "",
    val network: String = "",
    val accountDetails: String = "",
    val coins: Double = 0.0,
    val fiatAmount: Double = 0.0,
    val currency: String = "BDT",
    val status: String = WithdrawStatus.PENDING.name,
    val ownerNote: String = "",
    val riskFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val processedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BalanceLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "ADD",
    val amount: Double = 0.0,
    val balanceBefore: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = NotificationCategory.GENERAL.name,
    val read: Boolean = false,
    val targetScreen: String = "",
    val targetId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @get:com.google.firebase.firestore.Exclude val globalSource: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val category: String = TicketCategory.OTHER.name,
    val subject: String = "",
    val lastMessage: String = "",
    val status: String = TicketStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TicketMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderRole: String = "USER",
    val senderName: String = "",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class ContentPlatform(val label: String) {
    YOUTUBE("YouTube"),
    TIKTOK("TikTok"),
    INSTAGRAM("Instagram"),
    FACEBOOK("Facebook"),
    X("X / Twitter"),
    OTHERS("Others"),
}

enum class ContentSubmissionStatus(val labelEn: String, val labelBn: String) {
    OBSERVING("Observing", "পর্যবেক্ষণে"),
    APPROVED("Approved", "অনুমোদিত"),
    REJECTED("Rejected", "বাতিল"),
}

enum class NewsTag(val labelEn: String, val labelBn: String) {
    NEWS("News", "নিউজ"),
    ANNOUNCEMENT("Announcement", "ঘোষণা"),
    CONTEST("Contest", "কনটেস্ট"),
    UPDATE("Update", "আপডেট"),
    PAYOUT("Payout", "পেমেন্ট"),
}

@Keep
@IgnoreExtraProperties
data class ReferralContestEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val maskedName: String = "",
    val activeReferrals: Long = 0L,
    val referralIncome: Double = 0.0,
    val totalEarned: Double = 0.0,
    val qualified: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContentSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val userTotalEarned: Long = 0L,
    val platform: String = ContentPlatform.YOUTUBE.name,
    val profileUrl: String = "",
    val videoUrl: String = "",
    val note: String = "",
    val status: String = ContentSubmissionStatus.OBSERVING.name,
    val observeDays: Long = 7L,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NewsItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val tag: String = NewsTag.ANNOUNCEMENT.name,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

