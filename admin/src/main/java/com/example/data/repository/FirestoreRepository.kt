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
import com.example.data.model.ContentSubmission
import com.example.data.model.ContentSubmissionStatus
import com.example.data.model.NewsItem
import com.example.data.model.NewsTag
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationItem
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
import com.example.data.remote.BackendApiClient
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
import org.json.JSONObject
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
            val migrate = buildLegacyUserMigrationFields(raw)
            if (migrate.isNotEmpty()) {
                migrate["updatedAt"] = FieldValue.serverTimestamp()
                ref.update(migrate).await()
                val refreshed = ref.get().await()
                return@runCatchingFirestore refreshed.toObject(UserProfile::class.java) ?: error("Profile parse failed")
            }
            val existing = snap.toObject(UserProfile::class.java) ?: error("Profile parse failed")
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
            "coins" to 0L,
            "totalEarned" to 0L,
            "captchaToday" to 0L,
            "quizToday" to 0L,
            "scratchToday" to 0L,
            "spinToday" to 0L,
            "todayDate" to ServerTimeProvider.todayUtcIso(),
            "streakDays" to 0L,
            "referralCount" to 0L,
            "savedAccounts" to emptyMap<String, String>(),
            "banned" to false,
            "riskFlag" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        ref.set(data).await()
        ref.get().await().toObject(UserProfile::class.java) ?: UserProfile(id = uid, userId = uid, displayName = safeName, email = user.email.orEmpty(), referralCode = code)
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

    fun observeUserTaskLogs(uid: String, limitCount: Long = 20L): Flow<List<TaskLog>> = callbackFlow {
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
        val cleanTitle = title.trim().take(100)
        val cleanBody = body.trim().take(600)
        val payload = hashMapOf<String, Any>(
            "title" to cleanTitle,
            "body" to cleanBody,
            "category" to category.name,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (targetScreen.isNotBlank()) payload["targetScreen"] = targetScreen.trim().take(40)
        if (targetId.isNotBlank()) payload["targetId"] = targetId.trim().take(128)
        db.collection(AppConstants.GLOBAL_NOTIF_COLLECTION).document(id).set(payload).await()
        com.example.data.remote.BackendApiClient.notifyGlobal(
            title = cleanTitle,
            body = cleanBody,
            category = category.name,
            notifId = id,
            targetScreen = targetScreen,
            targetId = targetId,
        )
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
        val cleanTitle = title.trim().take(100)
        val cleanBody = body.trim().take(600)
        val payload = hashMapOf<String, Any>(
            "title" to cleanTitle,
            "body" to cleanBody,
            "category" to category.name,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (targetScreen.isNotBlank()) payload["targetScreen"] = targetScreen.trim().take(40)
        if (targetId.isNotBlank()) payload["targetId"] = targetId.trim().take(128)
        userRef(targetUid).collection(AppConstants.NOTIFICATIONS_SUBCOLLECTION).document(id).set(payload).await()
        com.example.data.remote.BackendApiClient.notifyUser(
            targetUid = targetUid,
            title = cleanTitle,
            body = cleanBody,
            category = category.name,
            notifId = id,
            targetScreen = targetScreen,
            targetId = targetId,
        )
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

    suspend fun applyReferralCode(uid: String, code: String): Result<Unit> = runCatchingFirestore {
        val clean = code.trim().uppercase().take(24)
        require(clean.length >= 4) { "Invalid referral code" }
        userRef(uid).update(
            mapOf(
                "referredBy" to clean,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun reportSecurityRisk(uid: String, issuesSummary: String): Result<Unit> = runCatchingFirestore {
        userRef(uid).update(
            mapOf(
                "riskFlag" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        // Never send SECURITY/risk push notifications to Admin
    }

    /**
     * Server-time protected Daily Check-In:
     * firestore.rules strictly checks `existing().lastCheckInAt.date() < request.time.date()`.
     * Editing the phone's clock CANNOT bypass this check.
     */
    suspend fun claimDailyCheckIn(config: AppConfig): Result<Long> = runCatchingFirestore {
        val uid = currentUid() ?: error("Not signed in")
        val split = ProfitCalculator.calculate(config.dailyCheckInCoins, config.ownerMarginPercent)
        val uRef = userRef(uid)
        val logId = "checkin_${ServerTimeProvider.todayUtcIso()}_${UUID.randomUUID().toString().take(4)}"
        val logRef = uRef.collection(AppConstants.TASK_LOGS_SUBCOLLECTION).document(logId)

        db.runTransaction { tx ->
            val snap = tx.get(uRef)
            val user = snap.toObject(UserProfile::class.java) ?: error("Profile not found")
            if (user.banned) error("Account is suspended")
            val lastCheckInMs = user.lastCheckInAt?.toDate()?.time
            if (lastCheckInMs != null && ServerTimeProvider.sameUtcDay(lastCheckInMs, ServerTimeProvider.nowUtcMs())) {
                error("Already claimed today (server UTC)")
            }
            val nextCoins = user.coins + split.userCoins
            val nextEarned = user.totalEarned + split.userCoins
            val isConsecutive = lastCheckInMs != null &&
                (ServerTimeProvider.nowUtcMs() - lastCheckInMs) in 12 * 3600_000L..48 * 3600_000L
            val nextStreak = if (isConsecutive) user.streakDays + 1L else 1L

            tx.update(
                uRef,
                mapOf(
                    "coins" to nextCoins,
                    "totalEarned" to nextEarned,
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
        }.await()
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
        val uid = currentUid() ?: error("Not signed in")
        val split = ProfitCalculator.calculate(grossCoins, config.ownerMarginPercent)
        val uRef = userRef(uid)
        val today = ServerTimeProvider.todayUtcIso()
        val logId = AppConstants.sanitizeId("${taskType.name.lowercase()}_${today}_$referenceTag")
        val logRef = uRef.collection(AppConstants.TASK_LOGS_SUBCOLLECTION).document(logId)

        val limit = when (taskType) {
            TaskType.CAPTCHA -> config.captchaDailyLimit
            TaskType.QUIZ -> config.quizDailyLimit
            TaskType.SCRATCH -> config.scratchDailyLimit
            TaskType.SPIN -> config.spinDailyLimit
            TaskType.CHECK_IN -> 1L
        }

        db.runTransaction { tx ->
            val snap = tx.get(uRef)
            val user = snap.toObject(UserProfile::class.java) ?: error("Profile not found")
            if (user.banned) error("Account is suspended")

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
                error("Daily limit reached for ${taskType.name} ($limit/$limit)")
            }

            val nextCaptcha = if (taskType == TaskType.CAPTCHA) cToday + 1L else cToday
            val nextQuiz = if (taskType == TaskType.QUIZ) qToday + 1L else qToday
            val nextScratch = if (taskType == TaskType.SCRATCH) scToday + 1L else scToday
            val nextSpin = if (taskType == TaskType.SPIN) spToday + 1L else spToday

            tx.update(
                uRef,
                mapOf(
                    "coins" to (user.coins + split.userCoins),
                    "totalEarned" to (user.totalEarned + split.userCoins),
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
        }.await()
        split.userCoins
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
        val minAllowed = maxOf(option.minCoins, 10L)
        require(coins >= minAllowed) { "Minimum withdraw is ${AppConstants.formatCoins(minAllowed, config.coinsPerUsd)}" }

        val fiatAmount = if (option.currency.equals("BDT", ignoreCase = true)) {
            ProfitCalculator.round2(ProfitCalculator.coinsToBdt(coins, config.coinsPerUsd, usdtToBdtRate))
        } else {
            ProfitCalculator.round4(ProfitCalculator.coinsToUsd(coins, config.coinsPerUsd))
        }.coerceAtLeast(0.01)

        val uRef = userRef(uid)
        val reqId = "wd_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val reqRef = db.collection(AppConstants.WITHDRAW_COLLECTION).document(reqId)

        var userNameForAlert = ""
        db.runTransaction { tx ->
            val snap = tx.get(uRef)
            val user = snap.toObject(UserProfile::class.java) ?: error("Profile not found")
            if (user.banned) error("Account is suspended")
            if (user.coins + 1e-9 < coins.toDouble()) error("Insufficient balance")
            userNameForAlert = user.displayName

            val nextSaved = user.savedAccounts.toMutableMap().apply {
                put(option.id, cleanAccount)
            }.entries.take(30).associate { it.key to it.value }

            tx.update(
                uRef,
                mapOf(
                    "coins" to ProfitCalculator.round6((user.coins - coins.toDouble()).coerceAtLeast(0.0)),
                    "savedAccounts" to nextSaved,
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
                    "coins" to coins.toDouble(),
                    "fiatAmount" to fiatAmount,
                    "currency" to option.currency.take(12),
                    "status" to WithdrawStatus.PENDING.name,
                    "riskFlag" to user.riskFlag,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }.await()

        val wdUsd = AppConstants.formatCoins(coins, config.coinsPerUsd)
        createOwnerAlert(
            title = "New Withdraw: ${option.label} ($wdUsd)",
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
        val snap = db.collection(AppConstants.TICKETS_COLLECTION)
            .document(ticketId)
            .collection(AppConstants.MESSAGES_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(100)
            .get()
            .await()
        snap.documents.mapNotNull { it.toObject(TicketMessage::class.java) }
    }

    suspend fun createTicket(
        user: UserProfile,
        category: TicketCategory,
        subject: String,
        message: String,
    ): Result<SupportTicket> = runCatchingFirestore {
        val uid = currentUid() ?: error("Not signed in")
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
            targetScreen = "SUPPORT",
            targetId = ticket.id,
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
            targetScreen = "SUPPORT",
            targetId = ticket.id,
        )
    }

    suspend fun reopenTicketAsAdmin(ticket: SupportTicket): Result<Unit> = runCatchingFirestore {
        db.collection(AppConstants.TICKETS_COLLECTION).document(ticket.id).update(
            mapOf(
                "status" to TicketStatus.OPEN.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        sendUserNotification(
            targetUid = ticket.userId,
            title = "Ticket Reopened: ${ticket.subject}",
            body = "Admin has reopened your support ticket. You can continue the conversation.",
            category = NotificationCategory.SUPPORT,
            targetScreen = "SUPPORT",
            targetId = ticket.id,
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
            .limit(40)
            .get()
            .await()
        snap.documents.mapNotNull { it.toObject(TaskLog::class.java) }
    }

    suspend fun fetchUserBalanceLogsOnce(uid: String): Result<List<BalanceLog>> = runCatchingFirestore {
        val snap = userRef(uid).collection(AppConstants.BALANCE_LOGS_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .get()
            .await()
        snap.documents.mapNotNull { it.toObject(BalanceLog::class.java) }
    }

    suspend fun fetchUserWithdrawsOnce(uid: String): Result<List<WithdrawRequest>> = runCatchingFirestore {
        val snap = db.collection(AppConstants.WITHDRAW_COLLECTION)
            .whereEqualTo("userId", uid)
            .limit(40)
            .get()
            .await()
        snap.documents.mapNotNull { it.toObject(WithdrawRequest::class.java) }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    suspend fun fetchUserTicketsOnce(uid: String): Result<List<SupportTicket>> = runCatchingFirestore {
        val snap = db.collection(AppConstants.TICKETS_COLLECTION)
            .whereEqualTo("userId", uid)
            .limit(40)
            .get()
            .await()
        snap.documents.mapNotNull { it.toObject(SupportTicket::class.java) }
            .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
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
            if (approve) {
                val payoutRef = db.collection(AppConstants.RECENT_PAYOUTS_COLLECTION).document(request.id)
                tx.set(
                    payoutRef,
                    hashMapOf<String, Any>(
                        "maskedName" to AppConstants.maskName(current.userName),
                        "coins" to current.coins,
                        "fiatAmount" to current.fiatAmount,
                        "currency" to current.currency,
                        "method" to current.method,
                        "network" to current.network,
                        "paidDate" to ServerTimeProvider.todayUtcIso(),
                        "paidAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else if (refundOnReject && uSnap != null) {
                val user = uSnap.toObject(UserProfile::class.java)
                if (user != null) {
                    val refundUpdates = buildLegacyUserMigrationFields(uSnap.data.orEmpty())
                    refundUpdates["coins"] = ProfitCalculator.round6(user.coins + current.coins)
                    refundUpdates["updatedAt"] = FieldValue.serverTimestamp()
                    tx.update(uRef, refundUpdates)
                }
            }
        }.await()

        val formattedWd = AppConstants.formatCoins(request.coins)
        val (notifTitle, notifBody) = when {
            approve -> "Withdraw Approved" to
                "Your ${request.method} (${request.network}) withdrawal of $formattedWd was approved! $cleanNote".trim()
            refundOnReject -> "Withdraw Rejected & Refunded" to
                "Your ${request.method} withdrawal of $formattedWd was rejected and refunded to your balance. $cleanNote".trim()
            else -> "Withdraw Rejected" to
                "Your ${request.method} withdrawal of $formattedWd was rejected without refund. $cleanNote".trim()
        }
        sendUserNotification(
            targetUid = request.userId,
            title = notifTitle,
            body = notifBody,
            category = NotificationCategory.WITHDRAW,
            targetScreen = "WALLET",
            targetId = request.id,
        )
    }

    suspend fun toggleUserBan(user: UserProfile, ban: Boolean): Result<Unit> {
        if (BackendApiClient.isConfigured()) {
            val workerRes = BackendApiClient.post(
                "/api/admin/user/ban",
                JSONObject()
                    .put("userId", user.id)
                    .put("banned", ban),
            )
            if (workerRes.isSuccess) return Result.success(Unit)
            val errMsg = workerRes.exceptionOrNull()?.message.orEmpty()
            // Fall back to direct Firestore only when endpoint is not deployed yet
            if (!errMsg.contains("404") && !errMsg.contains("Not found", ignoreCase = true)) {
                return Result.failure(workerRes.exceptionOrNull() ?: IllegalStateException("Failed to update user ban status"))
            }
        }
        return runCatchingFirestore {
            userRef(user.id).update(
                mapOf(
                    "banned" to ban,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
    }

    suspend fun setUserRiskFlag(user: UserProfile, flagged: Boolean): Result<Unit> {
        if (BackendApiClient.isConfigured()) {
            val workerRes = BackendApiClient.post(
                "/api/admin/user/risk-flag",
                JSONObject()
                    .put("userId", user.id)
                    .put("flagged", flagged),
            )
            if (workerRes.isSuccess) return Result.success(Unit)
            val errMsg = workerRes.exceptionOrNull()?.message.orEmpty()
            if (!errMsg.contains("404") && !errMsg.contains("Not found", ignoreCase = true)) {
                return Result.failure(workerRes.exceptionOrNull() ?: IllegalStateException("Failed to update risk flag"))
            }
        }
        return runCatchingFirestore {
            userRef(user.id).update(
                mapOf(
                    "riskFlag" to flagged,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        }
    }

    /**
     * Atomic Admin balance adjustment (+Add or -Deduct decimal Leaves) instead of raw data editing.
     * Uses the Owner-only Cloudflare Worker Admin SDK endpoint (bypasses stale Firestore rules) and
     * automatically creates an audit log + in-app notification + FCM push.
     */
    suspend fun adjustUserBalance(
        user: UserProfile,
        amount: Double,
        isAdd: Boolean,
        reason: String,
    ): Result<Double> {
        if (amount <= 0.0) {
            return Result.failure(IllegalArgumentException("Amount must be greater than 0 Leaves"))
        }
        val safeAmount = ProfitCalculator.round6(amount)
        val cleanReason = reason.trim().take(240)

        if (BackendApiClient.isConfigured()) {
            val workerRes = BackendApiClient.post(
                "/api/admin/user/adjust-balance",
                JSONObject()
                    .put("userId", user.id)
                    .put("amount", safeAmount)
                    .put("isAdd", isAdd)
                    .put("reason", cleanReason),
            )
            if (workerRes.isSuccess) {
                val json = workerRes.getOrThrow()
                return Result.success(json.optDouble("newBalance", user.coins))
            }
            val errMsg = workerRes.exceptionOrNull()?.message.orEmpty()
            if (!errMsg.contains("404") && !errMsg.contains("Not found", ignoreCase = true)) {
                return Result.failure(workerRes.exceptionOrNull() ?: IllegalStateException("Balance adjustment failed"))
            }
        }

        return runCatchingFirestore {
            val ref = userRef(user.id)
            val logId = "adj_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
            val logRef = ref.collection(AppConstants.BALANCE_LOGS_SUBCOLLECTION).document(logId)

            val newBalance = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val current = snap.toObject(UserProfile::class.java) ?: error("User profile not found")
                val nextCoins = if (isAdd) {
                    ProfitCalculator.round6((current.coins + safeAmount).coerceAtMost(100_000_000.0))
                } else {
                    if (current.coins + 1e-9 < safeAmount) error("User only has ${AppConstants.formatCoins(current.coins)}")
                    ProfitCalculator.round6((current.coins - safeAmount).coerceAtLeast(0.0))
                }
                val updates = hashMapOf<String, Any>(
                    "coins" to nextCoins,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (isAdd) {
                    updates["totalEarned"] = ProfitCalculator.round6((current.totalEarned + safeAmount).coerceAtMost(100_000_000.0))
                }
                tx.update(ref, updates)
                tx.set(
                    logRef,
                    hashMapOf<String, Any>(
                        "userId" to user.id,
                        "type" to if (isAdd) "ADD" else "DEDUCT",
                        "amount" to safeAmount,
                        "balanceBefore" to current.coins,
                        "balanceAfter" to nextCoins,
                        "reason" to cleanReason,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                nextCoins
            }.await()

            val formattedAmount = AppConstants.formatCoins(safeAmount)
            val formattedBalance = AppConstants.formatCoins(newBalance)
            val title = if (isAdd) "+$formattedAmount Leaves Added" else "-$formattedAmount Leaves Deducted"
            val reasonPart = if (cleanReason.isNotBlank()) " Reason: $cleanReason" else ""
            val body = if (isAdd) {
                "Admin added $formattedAmount Leaves to your balance. New balance: $formattedBalance Leaves.$reasonPart"
            } else {
                "Admin deducted $formattedAmount Leaves from your balance. New balance: $formattedBalance Leaves.$reasonPart"
            }
            sendUserNotification(
                targetUid = user.id,
                title = title,
                body = body.take(600),
                category = NotificationCategory.GENERAL,
                targetScreen = "ACTIVITIES",
                targetId = logId,
            )
            newBalance
        }
    }

    private fun buildLegacyUserMigrationFields(raw: Map<String, Any?>): HashMap<String, Any> {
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
        return migrate
    }

    // --- Content Creation Contest & News Moderation ---

    fun observeAllContentSubmissions(): Flow<List<ContentSubmission>> = callbackFlow {
        val reg = db.collection(AppConstants.CONTENT_SUBMISSIONS_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.CONTENT_SUBMISSIONS_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(ContentSubmission::class.java) }.orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun updateContentSubmission(
        submission: ContentSubmission,
        status: ContentSubmissionStatus,
        observeDays: Long,
        adminNote: String,
    ): Result<Unit> = runCatchingFirestore {
        val safeDays = if (observeDays == 30L) 30L else 7L
        val cleanNote = adminNote.trim().take(300)
        db.collection(AppConstants.CONTENT_SUBMISSIONS_COLLECTION)
            .document(submission.id)
            .update(
                mapOf(
                    "status" to status.name,
                    "observeDays" to safeDays,
                    "adminNote" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

        val (title, body) = when (status) {
            ContentSubmissionStatus.APPROVED -> "Content Submission Approved!" to
                "Your ${submission.platform} video submission was approved for the Content Creation Contest. ${cleanNote}".trim()
            ContentSubmissionStatus.REJECTED -> "Content Submission Rejected" to
                "Your ${submission.platform} video submission was rejected. ${cleanNote}".trim()
            ContentSubmissionStatus.OBSERVING -> "Observation Extended (${safeDays}d)" to
                "Your ${submission.platform} video submission is under ${safeDays}-day observation. ${cleanNote}".trim()
        }
        sendUserNotification(
            targetUid = submission.userId,
            title = title,
            body = body.take(600),
            category = NotificationCategory.UPDATE,
            targetScreen = "CONTENT_CONTEST",
            targetId = submission.id,
        )
    }

    fun observeNews(): Flow<List<NewsItem>> = callbackFlow {
        val reg = db.collection(AppConstants.NEWS_COLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, AppConstants.NEWS_COLLECTION)
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toObject(NewsItem::class.java) }
                    .orEmpty()
                    .sortedWith(
                        compareByDescending<NewsItem> { it.pinned }
                            .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    )
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createNewsItem(
        title: String,
        body: String,
        tag: NewsTag,
        pinned: Boolean,
        sendPush: Boolean,
    ): Result<Unit> = runCatchingFirestore {
        val cleanTitle = title.trim().take(120)
        val cleanBody = body.trim().take(1200)
        require(cleanTitle.length >= 2) { "Title must be at least 2 characters" }
        require(cleanBody.length >= 2) { "Body must be at least 2 characters" }
        val id = "nw_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        db.collection(AppConstants.NEWS_COLLECTION).document(id).set(
            hashMapOf<String, Any>(
                "title" to cleanTitle,
                "body" to cleanBody,
                "tag" to tag.name,
                "pinned" to pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()

        if (sendPush) {
            sendGlobalNotification(
                title = cleanTitle.take(100),
                body = cleanBody.take(600),
                category = NotificationCategory.UPDATE,
                targetScreen = "NEWS",
                targetId = id,
            )
        }
    }

    suspend fun toggleNewsPin(item: NewsItem, pinned: Boolean): Result<Unit> = runCatchingFirestore {
        db.collection(AppConstants.NEWS_COLLECTION).document(item.id).update(
            mapOf(
                "pinned" to pinned,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun deleteNewsItem(id: String): Result<Unit> = runCatchingFirestore {
        db.collection(AppConstants.NEWS_COLLECTION).document(id).delete().await()
    }

    private suspend fun <T> runCatchingFirestore(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admin_repository")
            Result.failure(e)
        }
    }
}
