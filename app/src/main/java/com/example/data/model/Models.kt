package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AdNetworkType(val label: String, val helper: String) {
    TEST("Demo / Test Mode", "কোনো অ্যাড নেটওয়ার্ক ছাড়াই সেফ ডেমো রিওয়ার্ড ফ্লো"),
    ADMOB("Google AdMob", "বড় অ্যাপের জন্য জনপ্রিয় (নতুন অ্যাপে লিমিট থাকতে পারে)"),
    UNITY("Unity Ads", "গেমিং ও নতুন অ্যাপে সহজে অনুমোদনযোগ্য"),
    APPLOVIN("AppLovin MAX", "উচ্চ eCPM ও একাধিক নেটওয়ার্ক মিডিয়েশন"),
    STARTIO("Start.io", "নতুন অ্যাপের জন্য দ্রুত চালু করার বিকল্প"),
}

enum class TaskType(val label: String) {
    PR_SOCIAL("PR.SOCIAL টাস্ক"),
    CAPTCHA("ক্যাপচা"),
    QUIZ("ম্যাথ কুইজ"),
    SCRATCH("স্ক্র্যাচ কার্ড"),
    SPIN("স্পিন হুইল"),
    CHECK_IN("ডেইলি চেক-ইন"),
}

// PayPal explicitly excluded per owner decision — bKash, Nagad, and USDT only.
enum class WithdrawMethod(val label: String, val currency: String, val hint: String) {
    BKASH("বিকাশ (bKash)", "BDT", "01XXXXXXXXX (১১ ডিজিট পার্সোনাল নম্বর)"),
    NAGAD("নগদ (Nagad)", "BDT", "01XXXXXXXXX (১১ ডিজিট পার্সোনাল নম্বর)"),
    USDT("USDT (TRC20 / BEP20)", "USDT", "T... অথবা 0x... ওয়ালেট অ্যাড্রেস"),
}

enum class WithdrawStatus(val label: String) {
    PENDING("পেন্ডিং"),
    APPROVED("অ্যাপ্রুভড"),
    REJECTED("রিজেক্টেড"),
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    val appName: String = "CoinMint",
    val notice: String = "সোশ্যাল টাস্কে কোনো অ্যাড নেই! সঠিকভাবে কাজ শেষ করে Verify করলেই কয়েন যোগ হবে।",
    val maintenance: Boolean = false,
    val ownerMarginPercent: Int = 40,
    val coinsPerUsd: Int = 1000,
    val usdToBdtRate: Int = 120,
    val prSocialBaseCoins: Int = 25,
    val captchaCoins: Int = 5,
    val quizCoins: Int = 8,
    val scratchMinCoins: Int = 3,
    val scratchMaxCoins: Int = 20,
    val spinRewards: List<Long> = listOf(2L, 5L, 8L, 10L, 15L, 20L),
    val dailyCheckInCoins: Int = 15,
    val referralBonusCoins: Int = 50,
    val dailyTaskLimit: Int = 30,
    val cooldownSeconds: Int = 15,
    val minWithdrawCoins: Int = 500,
    val adNetwork: String = AdNetworkType.TEST.name,
    val adAppId: String = "",
    val adRewardedUnitId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedAdNetwork(): AdNetworkType =
        enumValues<AdNetworkType>().firstOrNull { it.name == adNetwork } ?: AdNetworkType.TEST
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
    val socialUsername: String = "",
    val coins: Long = 0L,
    val totalEarned: Long = 0L,
    val todayTasks: Int = 0,
    val todayDate: String = "",
    val streakDays: Int = 0,
    val lastCheckInDate: String = "",
    val referralCount: Int = 0,
    val banned: Boolean = false,
    val riskFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val lastTaskAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TaskLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskType: String = TaskType.CAPTCHA.name,
    val referenceId: String = "",
    val grossCoins: Int = 0,
    val ownerMarginPercent: Int = 0,
    val ownerProfitCoins: Int = 0,
    val userCoins: Int = 0,
    val adVerified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun resolvedTaskType(): TaskType =
        enumValues<TaskType>().firstOrNull { it.name == taskType } ?: TaskType.CAPTCHA
}

@Keep
@IgnoreExtraProperties
data class WithdrawRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val method: String = WithdrawMethod.BKASH.name,
    val accountDetails: String = "",
    val coins: Long = 0L,
    val fiatAmount: Double = 0.0,
    val currency: String = "BDT",
    val status: String = WithdrawStatus.PENDING.name,
    val ownerNote: String = "",
    val riskFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val processedAt: Timestamp? = null,
) {
    fun resolvedMethod(): WithdrawMethod =
        enumValues<WithdrawMethod>().firstOrNull { it.name == method } ?: WithdrawMethod.BKASH

    fun resolvedStatus(): WithdrawStatus =
        enumValues<WithdrawStatus>().firstOrNull { it.name == status } ?: WithdrawStatus.PENDING
}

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
