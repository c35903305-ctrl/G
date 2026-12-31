package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.AppConstants
import com.example.core.OperationType
import com.example.core.ProfitCalculator
import com.example.core.ServerTimeProvider
import com.example.core.handleFirestoreError
import com.example.data.model.AppConfig
import com.example.data.model.BalanceLog
import com.example.data.model.ContentPlatform
import com.example.data.model.ContentSubmission
import com.example.data.model.ContentSubmissionStatus
import com.example.data.model.LeaderboardEntry
import com.example.data.model.NewsItem
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationItem
import com.example.data.model.RecentPayout
import com.example.data.model.ReferralContestEntry
import com.example.data.model.ReferralReward
import com.example.data.model.SupportTicket
import com.example.data.model.TaskLog
import com.example.data.model.TaskType
import com.example.data.model.TicketCategory
import com.example.data.model.TicketMessage
import com.example.data.model.TicketStatus
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawOption
import com.example.data.model.WithdrawRequest
import com.example.data.model.WithdrawStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db: FirebaseFirestore by lazy {
        val dbId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private val auth get() = Firebase.auth

    fun currentUid(): String? = auth.currentUser?.uid
    fun currentEmail(): String? = auth.currentUser?.email

    fun isCurrentUserOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(AppConstants.OWNER_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun configRef() = db.collection(AppConstants.CONFIG_COLLECTION).document(AppConstants.CONFIG_DOC_ID)
    private fun userRef(uid: String) = db.collection(AppConstants.USERS_COLLECTION).document(uid)

    fun observeAppConfig(): Flow<AppConfig> = callbackFlow {
        val registration = configRef().addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "${AppConstants.CONFIG_COLLECTION}/${AppConstants.CONFIG_DOC_ID}")
                trySend(AppConfig())
                return@addSnapshotListener
            }
            val raw = snapshot?.data
            val config = if (raw != null) AppConfig.fromRawMap(snapshot.id, raw) else AppConfig()
            trySend(config)
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveAppConfig(config: AppConfig): Result<Unit> = runCatchingFirestore {
        configRef().set(config.toMap()).await()
    }

    suspend fun ensureUserProfile(): Result<UserProfile> = runCatchingFirestore {
        val user = auth.currentUser ?: error("Not signed in")
        val uid = user.uid
        val ref = userRef(uid)
        val snap = ref.get().await()
        if (snap.exists()) {
            val raw = snap.data.orEmpty()
            val legacyKeys = listOf("socialUsername", "todayTasks", "lastCheckInDate")
            val migrate = hashMapOf<String, Any>()
            if (raw["captchaToday"] == null) migrate["captchaToday"] = 0L
            if (raw["quizToday"] == null) migrate["quizToday"] = 0L
            if (raw["scratchToday"] == null) migrate["scratchToday"] = 0L
            if (raw["spinToday"] == null) migrate["spinToday"] = 0L
            if (raw["savedAccounts"] == null) migrate["savedAccounts"] = emptyMap<String, String>()
            if (raw["todayDate"] == null) migrate["todayDate"] = ServerTimeProvider.todayUtcIso()
            legacyKeys.forEach { key ->
                if (raw.containsKey(key)) migrate[key] = FieldValue.delete()
            }
            if (migrate.isNotEmpty()) {
                migrate["updatedAt"] = FieldValue.serverTimestamp()
                ref.update(migrate).await()
                val refreshed = ref.get().await()
                val profile = refreshed.toObject(UserProfile::class.java) ?: error("Profile parse failed")
                ensureReferralCodePublished(uid, profile.referralCode)
                return@runCatchingFirestore profile
            }
            val existing = snap.toObject(UserProfile::class.java) ?: error("Profile parse failed")
            ensureReferralCodePublished(uid, existing.referralCode)
            return@runCatchingFirestore existing
        }
        val safeName = (user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Player").take(80)
        val code = "CM" + uid.take(6).uppercase()
        val data = hashMapOf<String, Any>(
            "userId" to uid,
            "displayName" to safeName,
            "email" to (user.email ?: "").take(200),
            "referralCode" to code,
            "coins" to 0.0,
            "totalEarned" to 0.0,
            "captchaToday" to 0L,
            "quizToday" to 0L,
            "scratchToday" to 0L,
            "spinToday" to 0L,
            "todayDate" to ServerTimeProvider.todayUtcIso(),
            "streakDays" to 0L,
            "referralCount" to 0L,
            "referralIncome" to 0.0,
            "savedAccounts" to emptyMap<String, String>(),
            "banned" to false,
            "riskFlag" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        ref.set(data).await()
        ensureReferralCodePublished(uid, code)
        ref.get().await().toObject(UserProfile::class.java) ?: UserProfile(id = uid, userId = uid, displayName = safeName, email = user.email.orEmpty(), referralCode = code)
    }

    private suspend fun ensureReferralCodePublished(uid: String, rawCode: String) {
        val code = rawCode.trim().uppercase()
        if (code.length < 4) return
        try {
            val codeRef = db.collection(AppConstants.REFERRAL_CODES_COLLECTION).document(code)
            val snap = codeRef.get().await()
            if (!snap.exists()) {
                codeRef.set(
                    hashMapOf<String, Any>(
                        "ownerUid" to uid,
                        "code" to code,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        } catch (_: Exception) {
            // Never block sign-in if directory backfill transiently fails
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        val reg = userRef(uid).addSnapshotListener { snap, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, "${AppConstants.USERS_COLLECTION}/$uid")
                trySend(null)
                return@addSnapshotListener
            }
            val profile = snap?.toObject(UserProfile::class.java)
            trySend(profile)
        }
        awaitClose { reg.remove() }
    }

    fun observeUserTaskLogs(uid: String, limitCount: Long = 250L): Flow<List<TaskLog>> = callbackFlow {
        val reg = userRef(uid).collection(AppConstants.TASK_LOGS_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "${AppConstants.USERS_COLLECTION}/$uid/taskLogs")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(TaskLog::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeBalanceLogs(uid: String, limitCount: Long = 60L): Flow<List<BalanceLog>> = callbackFlow {
        val reg = userRef(uid).collection(AppConstants.BALANCE_LOGS_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "${AppConstants.USERS_COLLECTION}/$uid/balanceLogs")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(BalanceLog::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMyReferralRewards(uid: String, limitCount: Long = 60L): Flow<List<ReferralReward>> = callbackFlow {
        val reg = db.collection(AppConstants.REFERRAL_REWARDS_COLLECTION)
            .whereEqualTo("referrerUid", uid)
            .limit(limitCount)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.REFERRAL_REWARDS_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(ReferralReward::class.java) }
                    .orEmpty()
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMyWithdrawRequests(uid: String): Flow<List<WithdrawRequest>> = callbackFlow {
        val reg = db.collection(AppConstants.WITHDRAW_COLLECTION)
            .whereEqualTo("userId", uid)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.WITHDRAW_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val items = snap?.documents?.mapNotNull { it.toObject(WithdrawRequest::class.java) }
                    .orEmpty()
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeGlobalNotifications(): Flow<List<NotificationItem>> = callbackFlow {
        val reg = db.collection(AppConstants.GLOBAL_NOTIF_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.GLOBAL_NOTIF_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.map { doc ->
                    doc.toNotificationItem(globalSource = true)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeUserNotifications(uid: String): Flow<List<NotificationItem>> = callbackFlow {
        val reg = userRef(uid).collection(AppConstants.NOTIFICATIONS_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "${AppConstants.USERS_COLLECTION}/$uid/notifications")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.map { doc ->
                    doc.toNotificationItem(globalSource = false)
                }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeOwnerNotifications(): Flow<List<NotificationItem>> = callbackFlow {
        val reg = db.collection(AppConstants.OWNER_NOTIF_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.OWNER_NOTIF_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.map { it.toNotificationItem(globalSource = false) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    private fun DocumentSnapshot.toNotificationItem(globalSource: Boolean): NotificationItem {
        return NotificationItem(
            id = id,
            title = getString("title").orEmpty(),
            body = getString("body").orEmpty(),
            category = getString("category") ?: NotificationCategory.GENERAL.name,
            read = getBoolean("read") ?: false,
            targetScreen = getString("targetScreen").orEmpty(),
            targetId = getString("targetId").orEmpty(),
            createdAt = getTimestamp("createdAt"),
            globalSource = globalSource,
        )
    }

    suspend fun markUserNotifRead(uid: String, notifId: String): Result<Unit> = runCatchingFirestore {
        userRef(uid).collection(AppConstants.NOTIFICATIONS_SUBCOLLECTION)
            .document(notifId)
            .update("read", true)
            .await()
    }

    suspend fun markOwnerNotifRead(notifId: String): Result<Unit> = runCatchingFirestore {
        db.collection(AppConstants.OWNER_NOTIF_COLLECTION)
            .document(notifId)
            .update("read", true)
            .await()
    }

    suspend fun sendGlobalNotification(
        title: String,
        body: String,
        category: NotificationCategory,
        targetScreen: String = "",
        targetId: String = "",
    ): Result<Unit> = runCatchingFirestore {
        val id = "g_${System.currentTimeMillis()}"
        val payload = hashMapOf<String, Any>(
            "title" to title.trim().take(100),
            "body" to body.trim().take(600),
            "category" to category.name,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (targetScreen.isNotBlank()) payload["targetScreen"] = targetScreen.trim().take(40)
        if (targetId.isNotBlank()) payload["targetId"] = targetId.trim().take(128)
        db.collection(AppConstants.GLOBAL_NOTIF_COLLECTION).document(id).set(payload).await()
    }

    suspend fun sendUserNotification(
        targetUid: String,
        title: String,
        body: String,
        category: NotificationCategory,
        targetScreen: String = "",
        targetId: String = "",
    ): Result<Unit> = runCatchingFirestore {
        val id = "n_${System.currentTimeMillis()}"
        val payload = hashMapOf<String, Any>(
            "title" to title.trim().take(100),
            "body" to body.trim().take(600),
            "category" to category.name,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (targetScreen.isNotBlank()) payload["targetScreen"] = targetScreen.trim().take(40)
        if (targetId.isNotBlank()) payload["targetId"] = targetId.trim().take(128)
        userRef(targetUid).collection(AppConstants.NOTIFICATIONS_SUBCOLLECTION).document(id).set(payload).await()
    }

    private suspend fun createOwnerAlert(title: String, body: String, category: NotificationCategory) {
        try {
            val id = "oa_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
            val payload = hashMapOf<String, Any>(
                "title" to title.trim().take(100),
                "body" to body.trim().take(600),
                "category" to category.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection(AppConstants.OWNER_NOTIF_COLLECTION).document(id).set(payload).await()
            com.example.data.remote.BackendApiClient.notifyAdmin(
                title = title.trim().take(100),
                body = body.trim().take(600),
                category = category.name,
                notifId = id,
            )
        } catch (_: Exception) {
            // Never fail primary user mutation if owner alert fails
        }
    }

    suspend fun updateDisplayName(uid: String, newName: String): Result<Unit> = runCatchingFirestore {
        userRef(uid).update(
            mapOf(
                "displayName" to newName.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun applyReferralCode(uid: String, code: String, config: AppConfig): Result<Unit> = runCatchingFirestore {
        val clean = code.trim().uppercase().take(24)
        require(clean.length >= 4) { "Invalid referral code" }

        if (com.example.data.remote.BackendApiClient.isConfigured()) {
            com.example.data.remote.BackendApiClient.post(
                "/api/actions/apply-referral",
                org.json.JSONObject().put("code", clean),
            ).getOrThrow()
            return@runCatchingFirestore
        }

        val snap = userRef(uid).get().await()
        val ownCode = snap.getString("referralCode").orEmpty().trim().uppercase()
        val existingRef = snap.getString("referredBy").orEmpty().trim()
        val displayName = snap.getString("displayName").orEmpty().ifBlank { "Player" }

        if (existingRef.isNotEmpty()) {
            error("Referral code already applied")
        }
        if (ownCode.isNotEmpty() && clean == ownCode) {
            error("You cannot use your own referral code")
        }

        // Look up referrer in public-to-signed-in /referralCodes directory
        val codeSnap = db.collection(AppConstants.REFERRAL_CODES_COLLECTION).document(clean).get().await()
        if (!codeSnap.exists()) {
            error("Referral code not found. Please check and try again.")
        }
        val referrerUid = codeSnap.getString("ownerUid").orEmpty().trim()
        if (referrerUid.isEmpty() || referrerUid == uid) {
            error("You cannot use your own referral code")
        }

        val bonusCoins = config.referralBonusCoins.coerceIn(1L, 5000L)
        val rewardId = AppConstants.sanitizeId("ref_signup_$uid")
        val rewardRef = db.collection(AppConstants.REFERRAL_REWARDS_COLLECTION).document(rewardId)

        val batch = db.batch()
        batch.update(
            userRef(uid),
            mapOf(
                "referredBy" to clean,
                "referrerUid" to referrerUid,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.set(
            rewardRef,
            hashMapOf<String, Any>(
                "referrerUid" to referrerUid,
                "fromUid" to uid,
                "fromMaskedName" to AppConstants.maskName(displayName),
                "type" to "SIGNUP",
                "sourceTask" to "SIGNUP",
                "earnedCoins" to 0L,
                "commissionPercent" to config.referralCommissionPercent.coerceIn(0L, 50L),
                "rewardCoins" to bonusCoins,
                "claimed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
    }

    /** Automatically claims pending signup bonuses & commission payouts owed to the signed-in referrer. */
    suspend fun claimPendingReferralRewards(uid: String): Result<Double> = runCatchingFirestore {
        val pendingSnap = db.collection(AppConstants.REFERRAL_REWARDS_COLLECTION)
            .whereEqualTo("referrerUid", uid)
            .whereEqualTo("claimed", false)
            .limit(20)
            .get()
            .await()
        if (pendingSnap.isEmpty) return@runCatchingFirestore 0.0

        val docs = pendingSnap.documents
        var totalCoins = 0.0
        var signupCount = 0L
        val validDocs = docs.filter { doc ->
            val reward = doc.getDouble("rewardCoins") ?: (doc.getLong("rewardCoins")?.toDouble() ?: 0.0)
            reward > 0.0 && reward <= 5000.0
        }
        if (validDocs.isEmpty()) return@runCatchingFirestore 0.0

        val batchDocs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
        validDocs.forEach { doc ->
            val coins = doc.getDouble("rewardCoins") ?: (doc.getLong("rewardCoins")?.toDouble() ?: 0.0)
            if (totalCoins + coins <= 5000.0) {
                totalCoins += coins
                if (doc.getString("type") == "SIGNUP") signupCount += 1L
                batchDocs.add(doc.reference)
            }
        }
        if (totalCoins <= 0.0 || batchDocs.isEmpty()) return@runCatchingFirestore 0.0

        val uRef = userRef(uid)
        val currentMonth = ServerTimeProvider.currentMonthIso()
        val lbRef = db.collection(AppConstants.LEADERBOARD_COLLECTION)
            .document(currentMonth)
            .collection(AppConstants.ENTRIES_SUBCOLLECTION)
            .document(uid)
        db.runTransaction { tx ->
            val uSnap = tx.get(uRef)
            val user = uSnap.toObject(UserProfile::class.java) ?: error("Profile not found")
            if (user.banned) return@runTransaction
            val nextTotalEarned = user.totalEarned + totalCoins
            val nextMonthly = if (user.earnedMonth == currentMonth) user.monthlyEarned + totalCoins else totalCoins
            tx.update(
                uRef,
                mapOf(
                    "coins" to (user.coins + totalCoins),
                    "totalEarned" to nextTotalEarned,
                    "monthlyEarned" to nextMonthly,
                    "earnedMonth" to currentMonth,
                    "referralIncome" to (user.referralIncome + totalCoins),
                    "referralCount" to (user.referralCount + signupCount),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            tx.set(
                lbRef,
                hashMapOf<String, Any>(
                    "userId" to uid,
                    "maskedName" to AppConstants.maskName(user.displayName),
                    "monthlyCoins" to nextMonthly,
                    "totalEarned" to nextTotalEarned,
                    "month" to currentMonth,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batchDocs.forEach { rRef ->
                tx.update(rRef, mapOf("claimed" to true))
            }
        }.await()

        runCatching {
            val formatted = AppConstants.formatCoins(totalCoins)
            val label = if (signupCount > 0L) "Referral bonus & commission" else "Referral commission"
            sendUserNotification(
                targetUid = uid,
                title = "+$formatted from Referrals!",
                body = "$label of $formatted has been credited to your balance.",
                category = NotificationCategory.GENERAL,
                targetScreen = "ACTIVITIES",
            )
        }
        totalCoins
    }

    fun observeUnclaimedReferralRewards(uid: String): Flow<Int> = callbackFlow {
        val reg = db.collection(AppConstants.REFERRAL_REWARDS_COLLECTION)
            .whereEqualTo("referrerUid", uid)
            .whereEqualTo("claimed", false)
            .limit(20)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    trySend(0)
                    return@addSnapshotListener
                }
                trySend(snap?.size() ?: 0)
            }
        awaitClose { reg.remove() }
    }

    private suspend fun emitReferralCommissionIfApplicable(
        fromUid: String,
        fromName: String,
        referrerUid: String,
        sourceTask: String,
        earnedCoins: Long,
        commissionPercent: Long,
    ) {
        val safePct = commissionPercent.coerceIn(0L, 50L)
        if (referrerUid.isBlank() || referrerUid == fromUid || safePct <= 0L || earnedCoins <= 0L) return
        val commCoins = (earnedCoins * safePct) / 100L
        if (commCoins < 1L) return
        try {
            val id = AppConstants.sanitizeId("ref_comm_${fromUid.take(6)}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}")
            db.collection(AppConstants.REFERRAL_REWARDS_COLLECTION).document(id).set(
                hashMapOf<String, Any>(
                    "referrerUid" to referrerUid,
                    "fromUid" to fromUid,
                    "fromMaskedName" to AppConstants.maskName(fromName),
                    "type" to "COMMISSION",
                    "sourceTask" to sourceTask,
                    "earnedCoins" to earnedCoins,
                    "commissionPercent" to safePct,
                    "rewardCoins" to commCoins.coerceAtMost(5000L),
                    "claimed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {
            // Never fail primary user earning if commission record transiently fails
        }
    }

    suspend fun reportSecurityRisk(uid: String, issuesSummary: String): Result<Unit> = runCatchingFirestore {
        userRef(uid).update(
            mapOf(
                "riskFlag" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        // Intentionally do NOT send SECURITY/risk push notifications to Admin
    }

    /**
     * Server-time protected Daily Check-In:
     * firestore.rules strictly checks `existing().lastCheckInAt.date() < request.time.date()`.
     * Editing the phone's clock CANNOT bypass this check.
     */
    suspend fun claimDailyCheckIn(config: AppConfig): Result<Long> = runCatchingFirestore {
        if (com.example.data.remote.BackendApiClient.isConfigured()) {
            val res = com.example.data.remote.BackendApiClient.post(
                "/api/actions/checkin",
                org.json.JSONObject(),
            ).getOrThrow()
            return@runCatchingFirestore res.optLong("earnedCoins", 1L).coerceAtLeast(1L)
        }
        val uid = currentUid() ?: error("Not signed in")
        val split = ProfitCalculator.calculate(config.dailyCheckInCoins, config.ownerMarginPercent)
        val uRef = userRef(uid)
        val currentMonth = ServerTimeProvider.currentMonthIso()
        val lbRef = db.collection(AppConstants.LEADERBOARD_COLLECTION)
            .document(currentMonth)
            .collection(AppConstants.ENTRIES_SUBCOLLECTION)
            .document(uid)
        val logId = "checkin_${ServerTimeProvider.todayUtcIso()}_${UUID.randomUUID().toString().take(4)}"
        val logRef = uRef.collection(AppConstants.TASK_LOGS_SUBCOLLECTION).document(logId)

        var referrerUidForComm = ""
        var displayNameForComm = ""
        db.runTransaction { tx ->
            val snap = tx.get(uRef)
            val user = snap.toObject(UserProfile::class.java) ?: error("Profile not found")
            if (user.banned) error("Account is suspended")
            referrerUidForComm = user.referrerUid
            displayNameForComm = user.displayName
            val lastCheckInMs = user.lastCheckInAt?.toDate()?.time
            if (lastCheckInMs != null && ServerTimeProvider.sameUtcDay(lastCheckInMs, ServerTimeProvider.nowUtcMs())) {
                error("Already claimed today")
            }
            val nextCoins = user.coins + split.userCoins.toDouble()
            val nextEarned = user.totalEarned + split.userCoins.toDouble()
            val nextMonthly = if (user.earnedMonth == currentMonth) user.monthlyEarned + split.userCoins.toDouble() else split.userCoins.toDouble()
            val isConsecutive = lastCheckInMs != null &&
                (ServerTimeProvider.nowUtcMs() - lastCheckInMs) in 12 * 3600_000L..48 * 3600_000L
            val nextStreak = if (isConsecutive) user.streakDays + 1L else 1L

            tx.update(
                uRef,
                mapOf(
                    "coins" to nextCoins,
                    "totalEarned" to nextEarned,
                    "monthlyEarned" to nextMonthly,
                    "earnedMonth" to currentMonth,
                    "streakDays" to nextStreak,
                    "lastCheckInAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            tx.set(
                logRef,
                hashMapOf<String, Any>(
                    "userId" to uid,
                    "taskType" to TaskType.CHECK_IN.name,
                    "referenceId" to logId,
                    "grossCoins" to split.grossCoins,
                    "ownerMarginPercent" to split.ownerMarginPercent,
                    "ownerProfitCoins" to split.ownerProfitCoins,
                    "userCoins" to split.userCoins,
                    "adVerified" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            tx.set(
                lbRef,
                hashMapOf<String, Any>(
                    "userId" to uid,
                    "maskedName" to AppConstants.maskName(user.displayName),
                    "monthlyCoins" to nextMonthly,
                    "totalEarned" to nextEarned,
                    "month" to currentMonth,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }.await()

        emitReferralCommissionIfApplicable(
            fromUid = uid,
            fromName = displayNameForComm,
            referrerUid = referrerUidForComm,
            sourceTask = TaskType.CHECK_IN.name,
            earnedCoins = split.userCoins,
            commissionPercent = config.referralCommissionPercent,
        )
        split.userCoins
    }

    suspend fun claimGameReward(
        taskType: TaskType,
        grossCoins: Long,
        config: AppConfig,
        adVerified: Boolean,
        referenceTag: String = UUID.randomUUID().toString().take(8),
    ): Result<Long> = runCatchingFirestore {
        require(taskType != TaskType.CHECK_IN)
        if (com.example.data.remote.BackendApiClient.isConfigured() &&
            (taskType == TaskType.CAPTCHA || taskType == TaskType.QUIZ || taskType == TaskType.SCRATCH)
        ) {
            val payload = org.json.JSONObject().put("taskType", taskType.name)
            if (taskType == TaskType.SCRATCH) {
                payload.put("requestedCoins", grossCoins)
            }
            val res = com.example.data.remote.BackendApiClient.post(
                "/api/actions/game-reward",
                payload,
            ).getOrThrow()
            return@runCatchingFirestore res.optLong("earnedCoins", 1L).coerceAtLeast(1L)
        }
        val uid = currentUid() ?: error("Not signed in")
        val split = ProfitCalculator.calculate(grossCoins, config.ownerMarginPercent)
        val uRef = userRef(uid)
        val today = ServerTimeProvider.todayUtcIso()
        val currentMonth = ServerTimeProvider.currentMonthIso()
        val lbRef = db.collection(AppConstants.LEADERBOARD_COLLECTION)
            .document(currentMonth)
            .collection(AppConstants.ENTRIES_SUBCOLLECTION)
            .document(uid)
        val logId = AppConstants.sanitizeId("${taskType.name.lowercase()}_${today}_$referenceTag")
        val logRef = uRef.collection(AppConstants.TASK_LOGS_SUBCOLLECTION).document(logId)

        val limit = when (taskType) {
            TaskType.CAPTCHA -> config.captchaDailyLimit
            TaskType.QUIZ -> config.quizDailyLimit
            TaskType.SCRATCH -> config.scratchDailyLimit
            TaskType.SPIN -> config.spinDailyLimit
            TaskType.CHECK_IN -> 1L
        }

        var referrerUidForComm = ""
        var displayNameForComm = ""
        var nextNonCheckInEarned = 0.0
        var nextTotalEarned = 0.0
        db.runTransaction { tx ->
            val snap = tx.get(uRef)
            val user = snap.toObject(UserProfile::class.java) ?: error("Profile not found")
            if (user.banned) error("Account is suspended")
            referrerUidForComm = user.referrerUid
            displayNameForComm = user.displayName

            val sameDay = user.todayDate == today
            val cToday = if (sameDay) user.captchaToday else 0L
            val qToday = if (sameDay) user.quizToday else 0L
            val scToday = if (sameDay) user.scratchToday else 0L
            val spToday = if (sameDay) user.spinToday else 0L

            val currentCount = when (taskType) {
                TaskType.CAPTCHA -> cToday
                TaskType.QUIZ -> qToday
                TaskType.SCRATCH -> scToday
                TaskType.SPIN -> spToday
                TaskType.CHECK_IN -> 0L
            }
            if (currentCount >= limit) {
                error("Daily limit reached ($limit/$limit)")
            }

            val nextCaptcha = if (taskType == TaskType.CAPTCHA) cToday + 1L else cToday
            val nextQuiz = if (taskType == TaskType.QUIZ) qToday + 1L else qToday
            val nextScratch = if (taskType == TaskType.SCRATCH) scToday + 1L else scToday
            val nextSpin = if (taskType == TaskType.SPIN) spToday + 1L else spToday
            val nextMonthly = if (user.earnedMonth == currentMonth) user.monthlyEarned + split.userCoins.toDouble() else split.userCoins.toDouble()
            nextTotalEarned = user.totalEarned + split.userCoins.toDouble()
            nextNonCheckInEarned = user.nonCheckInEarned + split.userCoins.toDouble()

            tx.update(
                uRef,
                mapOf(
                    "coins" to (user.coins + split.userCoins),
                    "totalEarned" to nextTotalEarned,
                    "nonCheckInEarned" to nextNonCheckInEarned,
                    "monthlyEarned" to nextMonthly,
                    "earnedMonth" to currentMonth,
                    "captchaToday" to nextCaptcha,
                    "quizToday" to nextQuiz,
                    "scratchToday" to nextScratch,
                    "spinToday" to nextSpin,
                    "todayDate" to today,
                    "lastTaskAt" to FieldValue.serverTimestamp(),
                    "riskFlag" to user.riskFlag,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            tx.set(
                logRef,
                hashMapOf<String, Any>(
                    "userId" to uid,
                    "taskType" to taskType.name,
                    "referenceId" to logId,
                    "grossCoins" to split.grossCoins,
                    "ownerMarginPercent" to split.ownerMarginPercent,
                    "ownerProfitCoins" to split.ownerProfitCoins,
                    "userCoins" to split.userCoins,
                    "adVerified" to adVerified,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            tx.set(
                lbRef,
                hashMapOf<String, Any>(
                    "userId" to uid,
                    "maskedName" to AppConstants.maskName(user.displayName),
                    "monthlyCoins" to nextMonthly,
                    "totalEarned" to nextTotalEarned,
                    "month" to currentMonth,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }.await()

        emitReferralCommissionIfApplicable(
            fromUid = uid,
            fromName = displayNameForComm,
            referrerUid = referrerUidForComm,
            sourceTask = taskType.name,
            earnedCoins = split.userCoins,
            commissionPercent = config.referralCommissionPercent,
        )
        tryMarkActiveReferralIfQualified(
            fromUid = uid,
            fromName = displayNameForComm,
            referrerUid = referrerUidForComm,
            nonCheckInEarned = nextNonCheckInEarned,
            config = config,
        )
        split.userCoins
    }

    suspend fun tryMarkActiveReferralIfQualified(
        fromUid: String,
        fromName: String,
        referrerUid: String,
        nonCheckInEarned: Double,
        config: AppConfig,
    ) {
        val threshold = config.contestActiveRefMinEarned.coerceAtLeast(1L).toDouble()
        if (referrerUid.isBlank() || referrerUid == fromUid || nonCheckInEarned < threshold) return
        try {
            val docRef = db.collection(AppConstants.ACTIVE_REFERRALS_COLLECTION).document(fromUid)
            val existing = docRef.get().await()
            if (existing.exists()) return
            docRef.set(
                hashMapOf<String, Any>(
                    "referrerUid" to referrerUid,
                    "fromUid" to fromUid,
                    "fromMaskedName" to AppConstants.maskName(fromName),
                    "nonCheckInEarned" to nonCheckInEarned,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking: will retry on next sync
        }
    }

    fun observeMonthlyLeaderboard(monthIso: String, limitCount: Long = 100L): Flow<List<LeaderboardEntry>> = callbackFlow {
        val reg = db.collection(AppConstants.LEADERBOARD_COLLECTION)
            .document(monthIso)
            .collection(AppConstants.ENTRIES_SUBCOLLECTION)
            .orderBy("monthlyCoins", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, "${AppConstants.LEADERBOARD_COLLECTION}/$monthIso/entries")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(LeaderboardEntry::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchLeaderboardPercentile(monthIso: String, userMonthlyCoins: Double): Int? {
        return try {
            val col = db.collection(AppConstants.LEADERBOARD_COLLECTION)
                .document(monthIso)
                .collection(AppConstants.ENTRIES_SUBCOLLECTION)
            val total = col.count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count
            if (total <= 0L) return null
            val higher = col.whereGreaterThan("monthlyCoins", userMonthlyCoins)
                .count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count
            val pct = (((higher + 1).toDouble() / total.toDouble()) * 100.0).toInt()
            pct.coerceIn(1, 99)
        } catch (_: Exception) {
            null
        }
    }

    fun observeReferralContest(limitCount: Long = 100L): Flow<List<ReferralContestEntry>> = callbackFlow {
        val reg = db.collection(AppConstants.REFERRAL_CONTEST_COLLECTION)
            .orderBy("activeReferrals", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.REFERRAL_CONTEST_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(ReferralContestEntry::class.java) }
                    .orEmpty()
                    .sortedWith(compareByDescending<ReferralContestEntry> { it.activeReferrals }.thenByDescending { it.referralIncome })
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun syncActiveReferralAndContestEntry(user: UserProfile, config: AppConfig): Long {
        val uid = user.id.ifBlank { user.userId }
        if (uid.isBlank()) return 0L
        return try {
            // 1) If this user was referred and qualified with non-check-in leaves, record activeReferrals/{uid}
            tryMarkActiveReferralIfQualified(
                fromUid = uid,
                fromName = user.displayName,
                referrerUid = user.referrerUid,
                nonCheckInEarned = user.nonCheckInEarned,
                config = config,
            )
            // 2) Count verified active referrals belonging to this user
            val activeSnap = db.collection(AppConstants.ACTIVE_REFERRALS_COLLECTION)
                .whereEqualTo("referrerUid", uid)
                .limit(500)
                .get()
                .await()
            val activeCount = activeSnap.size().toLong()
            if (activeCount != user.activeReferralCount) {
                runCatching {
                    userRef(uid).update(
                        mapOf(
                            "activeReferralCount" to activeCount,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            // 3) Publish privacy-safe entry to referralContest if user has any referrals or active count
            if (activeCount > 0L || user.referralIncome > 0.0) {
                db.collection(AppConstants.REFERRAL_CONTEST_COLLECTION).document(uid).set(
                    hashMapOf<String, Any>(
                        "userId" to uid,
                        "maskedName" to AppConstants.maskName(user.displayName),
                        "activeReferrals" to activeCount,
                        "referralIncome" to user.referralIncome.coerceAtLeast(0.0),
                        "totalEarned" to user.totalEarned.coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            activeCount
        } catch (_: Exception) {
            user.activeReferralCount
        }
    }

    /** Backfills totalEarned & monthly score onto the current user's Leafboard row so their Leaf level stays accurate. */
    suspend fun syncMyLeaderboardEntry(user: UserProfile, monthIso: String) {
        val uid = user.id.ifBlank { user.userId }
        if (uid.isBlank() || user.totalEarned <= 0.0) return
        val monthlyForMonth = if (user.earnedMonth == monthIso) user.monthlyEarned.coerceAtLeast(0.0) else 0.0
        if (monthlyForMonth <= 0.0 && user.totalEarned <= 0.0) return
        runCatching {
            db.collection(AppConstants.LEADERBOARD_COLLECTION)
                .document(monthIso)
                .collection(AppConstants.ENTRIES_SUBCOLLECTION)
                .document(uid)
                .set(
                    hashMapOf<String, Any>(
                        "userId" to uid,
                        "maskedName" to AppConstants.maskName(user.displayName),
                        "monthlyCoins" to monthlyForMonth,
                        "totalEarned" to user.totalEarned.coerceAtLeast(0.0),
                        "month" to monthIso,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
        }
    }

    fun observeMyContentSubmissions(uid: String): Flow<List<ContentSubmission>> = callbackFlow {
        val reg = db.collection(AppConstants.CONTENT_SUBMISSIONS_COLLECTION)
            .whereEqualTo("userId", uid)
            .limit(20)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.CONTENT_SUBMISSIONS_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(ContentSubmission::class.java) }
                    .orEmpty()
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun submitContentCreation(
        user: UserProfile,
        platform: ContentPlatform,
        profileUrl: String,
        videoUrl: String,
        note: String,
        maxSubmissions: Long,
    ): Result<Unit> = runCatchingFirestore {
        val uid = currentUid() ?: error("Not signed in")
        val cleanProfile = profileUrl.trim().take(300)
        val cleanVideo = videoUrl.trim().take(300)
        val cleanNote = note.trim().take(500)
        require(cleanProfile.length >= 6 && (cleanProfile.startsWith("http://") || cleanProfile.startsWith("https://"))) {
            "Enter a valid profile URL starting with https://"
        }
        require(cleanVideo.length >= 6 && (cleanVideo.startsWith("http://") || cleanVideo.startsWith("https://"))) {
            "Enter a valid video URL starting with https://"
        }
        val existing = db.collection(AppConstants.CONTENT_SUBMISSIONS_COLLECTION)
            .whereEqualTo("userId", uid)
            .limit(20)
            .get()
            .await()
        val maxAllowed = maxSubmissions.coerceIn(1L, 20L)
        if (existing.size() >= maxAllowed) {
            error("Maximum $maxAllowed submissions reached.")
        }
        val id = "cs_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        db.collection(AppConstants.CONTENT_SUBMISSIONS_COLLECTION).document(id).set(
            hashMapOf<String, Any>(
                "userId" to uid,
                "userName" to user.displayName.take(80).ifBlank { "Creator" },
                "userEmail" to user.email.take(200),
                "userTotalEarned" to user.totalEarned.coerceAtLeast(0.0),
                "platform" to platform.name,
                "profileUrl" to cleanProfile,
                "videoUrl" to cleanVideo,
                "note" to cleanNote,
                "status" to ContentSubmissionStatus.OBSERVING.name,
                "adminNote" to "",
                "observeDays" to 7L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        createOwnerAlert(
            title = "New Contest Video (${platform.label})",
            body = "${user.displayName.ifBlank { "Creator" }} submitted a video link for review.",
            category = NotificationCategory.UPDATE,
        )
    }

    fun observeNews(limitCount: Long = 50L): Flow<List<NewsItem>> = callbackFlow {
        val reg = db.collection(AppConstants.NEWS_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.NEWS_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(NewsItem::class.java) }
                    .orEmpty()
                    .sortedWith(compareByDescending<NewsItem> { it.pinned }.thenByDescending { it.createdAt?.toDate()?.time ?: 0L })
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeRecentPayouts(limitCount: Long = 15L): Flow<List<RecentPayout>> = callbackFlow {
        val reg = db.collection(AppConstants.RECENT_PAYOUTS_COLLECTION)
            .orderBy("paidAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.RECENT_PAYOUTS_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(RecentPayout::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveFcmToken(uid: String, token: String) {
        val clean = token.trim().take(512)
        if (uid.isBlank() || clean.isBlank()) return
        try {
            userRef(uid).update(
                mapOf(
                    "fcmToken" to clean,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking: token will sync on next app launch
        }
    }

    suspend fun submitWithdrawRequest(
        option: WithdrawOption,
        accountDetails: String,
        coins: Long,
        config: AppConfig,
        usdtToBdtRate: Double,
    ): Result<Unit> = runCatchingFirestore {
        val uid = currentUid() ?: error("Not signed in")
        val cleanAccount = accountDetails.trim().take(140)
        require(AppConstants.isValidWithdrawAddress(option.currency, option.network, cleanAccount)) {
            "Invalid account/wallet address for ${option.label} (${option.network})"
        }
        require(coins >= 10L) { "Minimum withdraw is ${AppConstants.formatCoins(10L, config.coinsPerUsd)} Leaves" }

        if (com.example.data.remote.BackendApiClient.isConfigured()) {
            com.example.data.remote.BackendApiClient.post(
                "/api/actions/withdraw",
                org.json.JSONObject()
                    .put("optionId", option.id)
                    .put("accountDetails", cleanAccount)
                    .put("coins", coins)
                    .put("usdtToBdtRate", usdtToBdtRate),
            ).getOrThrow()
            return@runCatchingFirestore
        }

        val fiatAmount = if (option.currency.equals("BDT", ignoreCase = true)) {
            ProfitCalculator.floor2(ProfitCalculator.coinsToBdt(coins, config.coinsPerUsd, usdtToBdtRate))
        } else {
            ProfitCalculator.floor4(ProfitCalculator.coinsToUsd(coins, config.coinsPerUsd))
        }.coerceAtLeast(0.01)

        val uRef = userRef(uid)
        val today = ServerTimeProvider.todayUtcIso()
        val maxPerDay = config.maxWithdrawPerDay.coerceIn(1L, 20L)
        val reqId = "wd_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val reqRef = db.collection(AppConstants.WITHDRAW_COLLECTION).document(reqId)

        var userNameForAlert = ""
        db.runTransaction { tx ->
            val snap = tx.get(uRef)
            val user = snap.toObject(UserProfile::class.java) ?: error("Profile not found")
            if (user.banned) error("Account is suspended")
            val effectiveMin = (if (user.withdrawCount == 0L) config.firstWithdrawMinCoins else config.subsequentWithdrawMinCoins)
                .coerceAtLeast(10L)
            if (coins < effectiveMin) {
                error("Minimum withdraw is ${AppConstants.formatCoins(effectiveMin, config.coinsPerUsd)} Leaves")
            }
            if (user.coins + 1e-9 < coins.toDouble()) error("Insufficient balance")
            val usedToday = user.withdrawsUsedToday(today)
            if (usedToday >= maxPerDay) {
                error("Daily withdraw limit reached ($usedToday/$maxPerDay). Try again tomorrow.")
            }
            val nextWithdrawToday = if (user.withdrawTodayDate == today) usedToday + 1L else 1L
            val nextWithdrawCount = (user.withdrawCount + 1L).coerceAtLeast(1L)
            userNameForAlert = user.displayName

            val nextSaved = user.savedAccounts.toMutableMap().apply {
                put(option.id, cleanAccount)
            }.entries.take(30).associate { it.key to it.value }

            tx.update(
                uRef,
                mapOf(
                    "coins" to (user.coins - coins.toDouble()).coerceAtLeast(0.0),
                    "savedAccounts" to nextSaved,
                    "withdrawToday" to nextWithdrawToday,
                    "withdrawTodayDate" to today,
                    "withdrawCount" to nextWithdrawCount,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            tx.set(
                reqRef,
                hashMapOf<String, Any>(
                    "userId" to uid,
                    "userName" to user.displayName.take(80).ifBlank { "Player" },
                    "userEmail" to user.email.take(200),
                    "optionId" to option.id.take(40),
                    "method" to option.label.take(40),
                    "network" to option.network.take(40),
                    "accountDetails" to cleanAccount,
                    "coins" to coins,
                    "fiatAmount" to fiatAmount,
                    "currency" to option.currency.take(12),
                    "status" to WithdrawStatus.PENDING.name,
                    "riskFlag" to user.riskFlag,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }.await()

        createOwnerAlert(
            title = "New Withdraw: ${option.label} (${AppConstants.formatCoins(coins, config.coinsPerUsd)} Leaves)",
            body = "$userNameForAlert requested $fiatAmount ${option.currency} via ${option.network}.",
            category = NotificationCategory.WITHDRAW,
        )
    }

    // --- NON-LIVE Support Ticket System ---

    suspend fun fetchMyTickets(uid: String): Result<List<SupportTicket>> = runCatchingFirestore {
        val snap = db.collection(AppConstants.TICKETS_COLLECTION)
            .whereEqualTo("userId", uid)
            .limit(40)
            .get()
            .await()
        snap.documents.mapNotNull { it.toObject(SupportTicket::class.java) }
            .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
    }

    suspend fun fetchAllTickets(): Result<List<SupportTicket>> = runCatchingFirestore {
        val snap = db.collection(AppConstants.TICKETS_COLLECTION)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(80)
            .get()
            .await()
        snap.documents.mapNotNull { it.toObject(SupportTicket::class.java) }
    }

    suspend fun fetchTicketMessages(ticketId: String): Result<List<TicketMessage>> = runCatchingFirestore {
        val uid = currentUid() ?: error("Not signed in")
        val base = db.collection(AppConstants.TICKETS_COLLECTION)
            .document(ticketId)
            .collection(AppConstants.MESSAGES_SUBCOLLECTION)
        val snap = if (isCurrentUserOwner()) {
            base.orderBy("createdAt", Query.Direction.ASCENDING).limit(100).get().await()
        } else {
            // Query filtered by userId satisfies Firestore rules securely (including admin replies stamped with ticket owner's userId)
            base.whereEqualTo("userId", uid).limit(100).get().await()
        }
        snap.documents.mapNotNull { it.toObject(TicketMessage::class.java) }
            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
    }

    suspend fun createTicket(
        user: UserProfile,
        category: TicketCategory,
        subject: String,
        message: String,
    ): Result<SupportTicket> = runCatchingFirestore {
        val uid = currentUid() ?: error("Not signed in")
        // Enforce strictly ONE active (OPEN / REPLIED) ticket at a time per user
        val existingSnap = db.collection(AppConstants.TICKETS_COLLECTION)
            .whereEqualTo("userId", uid)
            .limit(40)
            .get()
            .await()
        val hasActive = existingSnap.documents.any { doc ->
            val st = doc.getString("status").orEmpty()
            st == TicketStatus.OPEN.name || st == TicketStatus.REPLIED.name
        }
        if (hasActive) {
            error("You already have an open ticket. Please wait until it is closed before opening another.")
        }

        val ticketId = "tk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val msgId = "m_${System.currentTimeMillis()}"
        val cleanSubject = subject.trim().take(120)
        val cleanMsg = message.trim().take(800)
        require(cleanSubject.length >= 2) { "Subject is too short" }
        require(cleanMsg.isNotEmpty()) { "Message cannot be empty" }

        val tRef = db.collection(AppConstants.TICKETS_COLLECTION).document(ticketId)
        val mRef = tRef.collection(AppConstants.MESSAGES_SUBCOLLECTION).document(msgId)

        val batch = db.batch()
        batch.set(
            tRef,
            hashMapOf<String, Any>(
                "userId" to uid,
                "userName" to user.displayName.take(80).ifBlank { "Player" },
                "userEmail" to user.email.take(200),
                "category" to category.name,
                "subject" to cleanSubject,
                "lastMessage" to cleanMsg,
                "status" to TicketStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.set(
            mRef,
            hashMapOf<String, Any>(
                "userId" to uid,
                "senderRole" to "USER",
                "senderName" to user.displayName.take(80).ifBlank { "Player" },
                "body" to cleanMsg,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()

        createOwnerAlert(
            title = "New Ticket: $cleanSubject",
            body = "${user.displayName} (${category.labelEn}): ${cleanMsg.take(140)}",
            category = NotificationCategory.SUPPORT,
        )
        SupportTicket(
            id = ticketId,
            userId = uid,
            userName = user.displayName,
            userEmail = user.email,
            category = category.name,
            subject = cleanSubject,
            lastMessage = cleanMsg,
            status = TicketStatus.OPEN.name,
        )
    }

    suspend fun replyTicketAsUser(ticket: SupportTicket, senderName: String, body: String): Result<Unit> = runCatchingFirestore {
        val uid = currentUid() ?: error("Not signed in")
        val clean = body.trim().take(800)
        require(clean.isNotEmpty()) { "Message cannot be empty" }
        val tRef = db.collection(AppConstants.TICKETS_COLLECTION).document(ticket.id)
        val mRef = tRef.collection(AppConstants.MESSAGES_SUBCOLLECTION).document("m_${System.currentTimeMillis()}")
        val batch = db.batch()
        batch.set(
            mRef,
            hashMapOf<String, Any>(
                "userId" to uid,
                "senderRole" to "USER",
                "senderName" to senderName.take(80).ifBlank { "Player" },
                "body" to clean,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.update(
            tRef,
            mapOf(
                "status" to TicketStatus.OPEN.name,
                "lastMessage" to clean,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        createOwnerAlert(
            title = "Ticket Reply: ${ticket.subject}",
            body = "$senderName replied: ${clean.take(140)}",
            category = NotificationCategory.SUPPORT,
        )
    }

    suspend fun closeTicketAsUser(ticket: SupportTicket): Result<Unit> = runCatchingFirestore {
        db.collection(AppConstants.TICKETS_COLLECTION).document(ticket.id).update(
            mapOf(
                "status" to TicketStatus.CLOSED.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        createOwnerAlert(
            title = "Ticket Closed by User: ${ticket.subject}",
            body = "${ticket.userName.ifBlank { "Player" }} closed this support ticket.",
            category = NotificationCategory.SUPPORT,
        )
    }

    suspend fun replyTicketAsAdmin(ticket: SupportTicket, body: String, closeAfter: Boolean = false): Result<Unit> = runCatchingFirestore {
        val clean = body.trim().take(800)
        require(clean.isNotEmpty()) { "Reply cannot be empty" }
        val nextStatus = if (closeAfter) TicketStatus.CLOSED.name else TicketStatus.REPLIED.name
        val tRef = db.collection(AppConstants.TICKETS_COLLECTION).document(ticket.id)
        val mRef = tRef.collection(AppConstants.MESSAGES_SUBCOLLECTION).document("m_${System.currentTimeMillis()}")
        val batch = db.batch()
        batch.set(
            mRef,
            hashMapOf<String, Any>(
                "userId" to ticket.userId, // MUST match ticket owner so owner can read admin reply
                "senderRole" to "ADMIN",
                "senderName" to "Admin Support",
                "body" to clean,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.update(
            tRef,
            mapOf(
                "status" to nextStatus,
                "lastMessage" to clean,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()

        sendUserNotification(
            targetUid = ticket.userId,
            title = "Support Reply: ${ticket.subject}",
            body = clean.take(240),
            category = NotificationCategory.SUPPORT,
        )
    }

    suspend fun closeTicketAsAdmin(ticket: SupportTicket): Result<Unit> = runCatchingFirestore {
        db.collection(AppConstants.TICKETS_COLLECTION).document(ticket.id).update(
            mapOf(
                "status" to TicketStatus.CLOSED.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        sendUserNotification(
            targetUid = ticket.userId,
            title = "Ticket Closed: ${ticket.subject}",
            body = "Your support ticket has been marked as resolved and closed.",
            category = NotificationCategory.SUPPORT,
        )
    }

    // --- Owner Admin Observers & Moderation ---

    fun observeAllUsers(): Flow<List<UserProfile>> = callbackFlow {
        val reg = db.collection(AppConstants.USERS_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.USERS_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(UserProfile::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAllWithdrawRequests(): Flow<List<WithdrawRequest>> = callbackFlow {
        val reg = db.collection(AppConstants.WITHDRAW_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.WITHDRAW_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(WithdrawRequest::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchUserTaskLogsOnce(uid: String): Result<List<TaskLog>> = runCatchingFirestore {
        val snap = userRef(uid).collection(AppConstants.TASK_LOGS_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .await()
        snap.documents.mapNotNull { it.toObject(TaskLog::class.java) }
    }

    suspend fun processWithdrawRequest(
        request: WithdrawRequest,
        approve: Boolean,
        ownerNote: String,
        refundOnReject: Boolean = true,
    ): Result<Unit> = runCatchingFirestore {
        val reqRef = db.collection(AppConstants.WITHDRAW_COLLECTION).document(request.id)
        val uRef = userRef(request.userId)
        val nextStatus = if (approve) WithdrawStatus.APPROVED.name else WithdrawStatus.REJECTED.name
        val cleanNote = ownerNote.trim().take(260)
        val storedNote = if (!approve && !refundOnReject) {
            if (cleanNote.isNotBlank()) "No refund • $cleanNote" else "No refund"
        } else {
            cleanNote
        }.take(300)

        db.runTransaction { tx ->
            // STRICTLY execute ALL reads BEFORE any writes in Firestore transactions
            val reqSnap = tx.get(reqRef)
            val uSnap = if (!approve && refundOnReject) tx.get(uRef) else null

            val current = reqSnap.toObject(WithdrawRequest::class.java) ?: error("Request not found")
            if (current.status != WithdrawStatus.PENDING.name) error("Already processed")

            tx.update(
                reqRef,
                mapOf(
                    "status" to nextStatus,
                    "ownerNote" to storedNote,
                    "processedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (!approve && refundOnReject && uSnap != null) {
                val user = uSnap.toObject(UserProfile::class.java)
                if (user != null) {
                    tx.update(
                        uRef,
                        mapOf(
                            "coins" to (user.coins + current.coins),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }
        }.await()

        val formattedAmount = AppConstants.formatCoins(request.coins)
        val (notifTitle, notifBody) = when {
            approve -> "Withdraw Approved" to
                "Your ${request.method} (${request.network}) withdrawal of $formattedAmount was approved! $cleanNote".trim()
            refundOnReject -> "Withdraw Rejected & Refunded" to
                "Your ${request.method} withdrawal of $formattedAmount was rejected and refunded to your balance. $cleanNote".trim()
            else -> "Withdraw Rejected" to
                "Your ${request.method} withdrawal of $formattedAmount was rejected without refund. $cleanNote".trim()
        }
        sendUserNotification(
            targetUid = request.userId,
            title = notifTitle,
            body = notifBody,
            category = NotificationCategory.WITHDRAW,
        )
    }

    suspend fun toggleUserBan(user: UserProfile, ban: Boolean): Result<Unit> = runCatchingFirestore {
        userRef(user.id).update(
            mapOf(
                "banned" to ban,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun setUserRiskFlag(user: UserProfile, flagged: Boolean): Result<Unit> = runCatchingFirestore {
        userRef(user.id).update(
            mapOf(
                "riskFlag" to flagged,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    private suspend fun <T> runCatchingFirestore(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "repository")
            Result.failure(e)
        }
    }
}
