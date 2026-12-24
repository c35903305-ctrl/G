package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.AppConstants
import com.example.core.OperationType
import com.example.core.ProfitCalculator
import com.example.core.ProfitSplit
import com.example.core.handleFirestoreError
import com.example.data.model.AppConfig
import com.example.data.model.AuditLog
import com.example.data.model.TaskLog
import com.example.data.model.TaskType
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawMethod
import com.example.data.model.WithdrawRequest
import com.example.data.model.WithdrawStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class FirestoreRepository(private val db: FirebaseFirestore) {

    // Always resolve the provisioned named database ID (NEVER parameterless Firebase.firestore)
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before accessing Firestore.")

    fun isCurrentUserOwner(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(AppConstants.OWNER_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    fun observeAppConfig(): Flow<AppConfig> = flow {
        val uid = requireUserId()
        val ref = db.collection(AppConstants.CONFIG_COLLECTION).document(AppConstants.CONFIG_DOC_ID)
        emitAll(
            ref.snapshots()
                .map { snap ->
                    if (!snap.exists()) AppConfig()
                    else snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppConfig()
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, ref.path)
                    }
                    emit(AppConfig())
                }
        )
    }

    fun observeCurrentUser(uid: String): Flow<UserProfile?> = flow {
        val ref = db.collection(AppConstants.USERS_COLLECTION).document(uid)
        emitAll(
            ref.snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, ref.path)
                    }
                    throw error
                }
        )
    }

    fun observeMyTaskLogs(uid: String): Flow<List<TaskLog>> = flow {
        val path = "${AppConstants.USERS_COLLECTION}/$uid/${AppConstants.TASK_LOGS_SUBCOLLECTION}"
        val query = db.collection(AppConstants.USERS_COLLECTION)
            .document(uid)
            .collection(AppConstants.TASK_LOGS_SUBCOLLECTION)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(TaskLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyWithdrawRequests(uid: String): Flow<List<WithdrawRequest>> = flow {
        val path = AppConstants.WITHDRAW_COLLECTION
        // Matches `allow list: if isOwner() || existing().userId == request.auth.uid`
        val query = db.collection(AppConstants.WITHDRAW_COLLECTION)
            .whereEqualTo("userId", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(WithdrawRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileExists(user: FirebaseUser): Result<Unit> {
        val path = "${AppConstants.USERS_COLLECTION}/${user.uid}"
        return try {
            val docRef = db.collection(AppConstants.USERS_COLLECTION).document(user.uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName ?: user.email?.substringBefore("@") ?: "CoinMint User")
                    .trim()
                    .take(80)
                    .ifBlank { "CoinMint User" }
                val refCode = "CM${user.uid.take(6).uppercase(Locale.US)}"
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to safeName,
                    "email" to (user.email ?: "").take(200),
                    "referralCode" to refCode,
                    "coins" to 0L,
                    "totalEarned" to 0L,
                    "todayTasks" to 0L,
                    "todayDate" to AppConstants.todayIso(),
                    "streakDays" to 0L,
                    "referralCount" to 0L,
                    "banned" to false,
                    "riskFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        uid: String,
        displayName: String,
        socialUsername: String,
        referralCode: String?,
    ): Result<Unit> {
        val path = "${AppConstants.USERS_COLLECTION}/$uid"
        return try {
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotBlank()) { "নাম খালি রাখা যাবে না।" }
            val cleanSocial = socialUsername.trim().removePrefix("@").take(60)
            val docRef = db.collection(AppConstants.USERS_COLLECTION).document(uid)
            val current = docRef.get().await()
            val existingRef = current.getString("referredBy").orEmpty()
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "socialUsername" to cleanSocial,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val cleanRef = referralCode?.trim()?.uppercase(Locale.US)?.take(24).orEmpty()
            if (existingRef.isBlank() && cleanRef.isNotBlank()) {
                val ownCode = current.getString("referralCode").orEmpty()
                if (cleanRef.equals(ownCode, ignoreCase = true)) {
                    return Result.failure(IllegalArgumentException("নিজের রেফার কোড ব্যবহার করা যাবে না।"))
                }
                updates["referredBy"] = cleanRef
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically computes owner profit FIRST, enforces daily limit & PR.SOCIAL orderId deduplication,
     * credits userCoins, and appends an immutable TaskLog.
     */
    suspend fun claimTaskReward(
        uid: String,
        taskType: TaskType,
        referenceId: String,
        grossCoins: Int,
        config: AppConfig,
        adVerified: Boolean,
    ): Result<ProfitSplit> {
        val sanitizedRef = AppConstants.sanitizeId(referenceId)
        val logId = if (taskType == TaskType.PR_SOCIAL) "pr_$sanitizedRef" else "t_${System.currentTimeMillis()}_${sanitizedRef.take(24)}"
        val userRef = db.collection(AppConstants.USERS_COLLECTION).document(uid)
        val logRef = userRef.collection(AppConstants.TASK_LOGS_SUBCOLLECTION).document(logId)

        return try {
            val split = ProfitCalculator.computeSplit(grossCoins, config.ownerMarginPercent)
            val today = AppConstants.todayIso()
            val resultSplit = db.runTransaction { txn ->
                val userSnap = txn.get(userRef)
                if (!userSnap.exists()) {
                    throw IllegalStateException("প্রোফাইল পাওয়া যায়নি।")
                }
                val existingLog = txn.get(logRef)
                if (existingLog.exists()) {
                    throw FirebaseFirestoreException(
                        "এই টাস্কটির কয়েন আগেই সংগ্রহ করা হয়েছে।",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS
                    )
                }
                val banned = userSnap.getBoolean("banned") ?: false
                if (banned) {
                    throw IllegalStateException("আপনার অ্যাকাউন্টটি সাময়িকভাবে বন্ধ করা হয়েছে।")
                }

                val currentCoins = (userSnap.getLong("coins") ?: 0L)
                val currentEarned = (userSnap.getLong("totalEarned") ?: 0L)
                val storedDate = userSnap.getString("todayDate").orEmpty()
                val currentTodayTasks = if (storedDate == today) (userSnap.getLong("todayTasks") ?: 0L).toInt() else 0
                val lastCheckIn = userSnap.getString("lastCheckInDate").orEmpty()
                val currentStreak = (userSnap.getLong("streakDays") ?: 0L).toInt()
                var riskFlag = userSnap.getBoolean("riskFlag") ?: false

                if (taskType == TaskType.CHECK_IN && lastCheckIn == today) {
                    throw IllegalStateException("আজকের ডেইলি চেক-ইন ইতিমধ্যেই সম্পন্ন হয়েছে।")
                }

                if (taskType != TaskType.CHECK_IN && taskType != TaskType.PR_SOCIAL) {
                    if (currentTodayTasks >= config.dailyTaskLimit) {
                        throw IllegalStateException("আজকের দৈনিক টাস্ক লিমিট (${config.dailyTaskLimit}) শেষ হয়েছে।")
                    }
                    val lastTs = userSnap.getTimestamp("lastTaskAt")
                    if (lastTs != null && config.cooldownSeconds > 0) {
                        val elapsedSec = (System.currentTimeMillis() - lastTs.toDate().time) / 1000L
                        if (elapsedSec in 0 until config.cooldownSeconds.toLong()) {
                            riskFlag = true
                            val waitLeft = config.cooldownSeconds - elapsedSec
                            throw IllegalStateException("দয়া করে আরও $waitLeft সেকেন্ড অপেক্ষা করুন।")
                        }
                    }
                }

                val newCoins = currentCoins + split.userCoins.toLong()
                val newEarned = currentEarned + split.userCoins.toLong()
                val newTodayTasks = if (taskType == TaskType.CHECK_IN) currentTodayTasks else currentTodayTasks + 1
                val newStreak = if (taskType == TaskType.CHECK_IN) currentStreak + 1 else currentStreak

                val userUpdates = mutableMapOf<String, Any>(
                    "coins" to newCoins,
                    "totalEarned" to newEarned,
                    "todayTasks" to newTodayTasks.toLong(),
                    "todayDate" to today,
                    "streakDays" to newStreak.toLong(),
                    "riskFlag" to riskFlag,
                    "lastTaskAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (taskType == TaskType.CHECK_IN) {
                    userUpdates["lastCheckInDate"] = today
                }
                txn.update(userRef, userUpdates)

                val logPayload = mapOf(
                    "userId" to uid,
                    "taskType" to taskType.name,
                    "referenceId" to sanitizedRef,
                    "grossCoins" to split.grossCoins.toLong(),
                    "ownerMarginPercent" to split.ownerMarginPercent.toLong(),
                    "ownerProfitCoins" to split.ownerProfitCoins.toLong(),
                    "userCoins" to split.userCoins.toLong(),
                    "adVerified" to adVerified,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                txn.set(logRef, logPayload)
                split
            }.await()
            Result.success(resultSplit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitWithdrawRequest(
        uid: String,
        method: WithdrawMethod,
        accountDetails: String,
        coins: Long,
        config: AppConfig,
    ): Result<Unit> {
        val cleanAccount = accountDetails.trim()
        val reqRef = db.collection(AppConstants.WITHDRAW_COLLECTION).document()
        val userRef = db.collection(AppConstants.USERS_COLLECTION).document(uid)
        return try {
            require(coins >= config.minWithdrawCoins) {
                "সর্বনিম্ন ${config.minWithdrawCoins} কয়েন হলে উইথড্র করা যাবে।"
            }
            when (method) {
                WithdrawMethod.BKASH, WithdrawMethod.NAGAD ->
                    require(AppConstants.isValidBdPhone(cleanAccount)) {
                        "সঠিক ১১ ডিজিটের ${method.label} নম্বর দিন (01XXXXXXXXX)।"
                    }
                WithdrawMethod.USDT ->
                    require(AppConstants.isValidUsdtAddress(cleanAccount)) {
                        "সঠিক TRC20 (T...) অথবা BEP20 (0x...) USDT অ্যাড্রেস দিন।"
                    }
            }

            val usdVal = ProfitCalculator.coinsToUsd(coins, config)
            val fiatAmount = if (method == WithdrawMethod.USDT) {
                (usdVal * 100.0).toLong() / 100.0
            } else {
                (ProfitCalculator.coinsToBdt(coins, config) * 100.0).toLong() / 100.0
            }
            require(fiatAmount > 0.0) { "কনভার্সন রেট সঠিক নয়।" }

            db.runTransaction { txn ->
                val userSnap = txn.get(userRef)
                if (!userSnap.exists()) throw IllegalStateException("প্রোফাইল পাওয়া যায়নি।")
                if (userSnap.getBoolean("banned") == true) {
                    throw IllegalStateException("আপনার অ্যাকাউন্টটি বন্ধ আছে।")
                }
                val currentCoins = userSnap.getLong("coins") ?: 0L
                if (currentCoins < coins) {
                    throw IllegalStateException("পর্যাপ্ত কয়েন নেই। বর্তমান ব্যালেন্স: $currentCoins")
                }
                val newCoins = currentCoins - coins
                txn.update(
                    userRef,
                    mapOf(
                        "coins" to newCoins,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val reqPayload = mapOf(
                    "userId" to uid,
                    "userName" to (userSnap.getString("displayName") ?: "User").take(80),
                    "userEmail" to (userSnap.getString("email") ?: "").take(200),
                    "method" to method.name,
                    "accountDetails" to cleanAccount.take(120),
                    "coins" to coins,
                    "fiatAmount" to fiatAmount,
                    "currency" to method.currency,
                    "status" to WithdrawStatus.PENDING.name,
                    "riskFlag" to (userSnap.getBoolean("riskFlag") ?: false),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                txn.set(reqRef, reqPayload)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqRef.path)
            Result.failure(e)
        }
    }

    // -------------------- OWNER-ONLY OPERATIONS --------------------

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        requireOwner()
        emitAll(
            db.collection(AppConstants.USERS_COLLECTION)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.coins }
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (isCurrentUserOwner()) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, AppConstants.USERS_COLLECTION)
                    }
                    throw error
                }
        )
    }

    fun observeAllWithdrawRequests(): Flow<List<WithdrawRequest>> = flow {
        requireOwner()
        emitAll(
            db.collection(AppConstants.WITHDRAW_COLLECTION)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WithdrawRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (isCurrentUserOwner()) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, AppConstants.WITHDRAW_COLLECTION)
                    }
                    throw error
                }
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        requireOwner()
        emitAll(
            db.collection(AppConstants.AUDIT_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = error.findFirestoreError()
                    if (fsErr == null && error is CancellationException) throw error
                    if (isCurrentUserOwner()) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, AppConstants.AUDIT_COLLECTION)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchUserTaskLogsForOwner(userId: String): Result<List<TaskLog>> {
        val path = "${AppConstants.USERS_COLLECTION}/$userId/${AppConstants.TASK_LOGS_SUBCOLLECTION}"
        return try {
            requireOwner()
            val snap = db.collection(AppConstants.USERS_COLLECTION)
                .document(userId)
                .collection(AppConstants.TASK_LOGS_SUBCOLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .await()
            val logs = snap.toObjects(TaskLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(logs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun processWithdrawRequest(
        req: WithdrawRequest,
        approve: Boolean,
        ownerNote: String,
    ): Result<Unit> {
        val reqRef = db.collection(AppConstants.WITHDRAW_COLLECTION).document(req.id)
        val userRef = db.collection(AppConstants.USERS_COLLECTION).document(req.userId)
        val auditRef = db.collection(AppConstants.AUDIT_COLLECTION).document()
        return try {
            val ownerEmail = requireOwner()
            val newStatus = if (approve) WithdrawStatus.APPROVED else WithdrawStatus.REJECTED
            val cleanNote = ownerNote.trim().take(300)

            db.runTransaction { txn ->
                val reqSnap = txn.get(reqRef)
                val status = reqSnap.getString("status")
                if (status != WithdrawStatus.PENDING.name) {
                    throw IllegalStateException("এই রিকোয়েস্টটি ইতিমধ্যেই প্রসেস করা হয়েছে।")
                }
                val userSnap = txn.get(userRef)
                if (!approve && userSnap.exists()) {
                    // Refund coins on rejection
                    val currentCoins = userSnap.getLong("coins") ?: 0L
                    txn.update(
                        userRef,
                        mapOf(
                            "coins" to (currentCoins + req.coins),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                txn.update(
                    reqRef,
                    mapOf(
                        "status" to newStatus.name,
                        "ownerNote" to cleanNote,
                        "processedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                txn.set(
                    auditRef,
                    mapOf(
                        "actorEmail" to ownerEmail,
                        "action" to if (approve) "APPROVE_WITHDRAW" else "REJECT_WITHDRAW",
                        "targetId" to req.id,
                        "details" to "${newStatus.name} ${req.coins} coins (${req.method}) for ${req.userEmail}".take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqRef.path)
            Result.failure(e)
        }
    }

    suspend fun setUserBanned(userId: String, banned: Boolean): Result<Unit> {
        val userRef = db.collection(AppConstants.USERS_COLLECTION).document(userId)
        val auditRef = db.collection(AppConstants.AUDIT_COLLECTION).document()
        return try {
            val ownerEmail = requireOwner()
            db.runBatch { batch ->
                batch.update(
                    userRef,
                    mapOf("banned" to banned, "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.set(
                    auditRef,
                    mapOf(
                        "actorEmail" to ownerEmail,
                        "action" to if (banned) "BAN_USER" else "UNBAN_USER",
                        "targetId" to userId,
                        "details" to "Set banned=$banned on user $userId",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearUserRiskFlag(userId: String): Result<Unit> {
        val userRef = db.collection(AppConstants.USERS_COLLECTION).document(userId)
        val auditRef = db.collection(AppConstants.AUDIT_COLLECTION).document()
        return try {
            val ownerEmail = requireOwner()
            db.runBatch { batch ->
                batch.update(
                    userRef,
                    mapOf("riskFlag" to false, "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.set(
                    auditRef,
                    mapOf(
                        "actorEmail" to ownerEmail,
                        "action" to "CLEAR_RISK_FLAG",
                        "targetId" to userId,
                        "details" to "Cleared risk flag for user $userId",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveAppConfig(config: AppConfig): Result<Unit> {
        val cfgRef = db.collection(AppConstants.CONFIG_COLLECTION).document(AppConstants.CONFIG_DOC_ID)
        val auditRef = db.collection(AppConstants.AUDIT_COLLECTION).document()
        return try {
            val ownerEmail = requireOwner()
            val payload = mapOf(
                "appName" to config.appName.trim().take(30).ifBlank { "CoinMint" },
                "notice" to config.notice.trim().take(400),
                "maintenance" to config.maintenance,
                "ownerMarginPercent" to config.ownerMarginPercent.coerceIn(0, 90).toLong(),
                "coinsPerUsd" to config.coinsPerUsd.coerceIn(10, 100000).toLong(),
                "usdToBdtRate" to config.usdToBdtRate.coerceIn(10, 500).toLong(),
                "prSocialBaseCoins" to config.prSocialBaseCoins.coerceIn(1, 5000).toLong(),
                "captchaCoins" to config.captchaCoins.coerceIn(1, 500).toLong(),
                "quizCoins" to config.quizCoins.coerceIn(1, 500).toLong(),
                "scratchMinCoins" to config.scratchMinCoins.coerceIn(1, 500).toLong(),
                "scratchMaxCoins" to config.scratchMaxCoins.coerceIn(config.scratchMinCoins.coerceIn(1, 500), 2000).toLong(),
                "spinRewards" to config.spinRewards.take(12).ifEmpty { listOf(2L, 5L, 8L, 10L, 15L, 20L) },
                "dailyCheckInCoins" to config.dailyCheckInCoins.coerceIn(1, 500).toLong(),
                "referralBonusCoins" to config.referralBonusCoins.coerceIn(1, 5000).toLong(),
                "dailyTaskLimit" to config.dailyTaskLimit.coerceIn(1, 500).toLong(),
                "cooldownSeconds" to config.cooldownSeconds.coerceIn(0, 3600).toLong(),
                "minWithdrawCoins" to config.minWithdrawCoins.coerceIn(10, 1000000).toLong(),
                "adNetwork" to config.resolvedAdNetwork().name,
                "adAppId" to config.adAppId.trim().take(200),
                "adRewardedUnitId" to config.adRewardedUnitId.trim().take(200),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.runBatch { batch ->
                batch.set(cfgRef, payload)
                batch.set(
                    auditRef,
                    mapOf(
                        "actorEmail" to ownerEmail,
                        "action" to "UPDATE_CONFIG",
                        "targetId" to AppConstants.CONFIG_DOC_ID,
                        "details" to "Margin=${payload["ownerMarginPercent"]}%, AdNet=${payload["adNetwork"]}, MinW=${payload["minWithdrawCoins"]}",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, cfgRef.path)
            Result.failure(e)
        }
    }

    private fun requireOwner(): String {
        val user = auth.currentUser
            ?: throw SecurityException("Owner authentication required.")
        if (!user.email.equals(AppConstants.OWNER_EMAIL, ignoreCase = true) || !user.isEmailVerified) {
            throw SecurityException("Access denied: Owner only.")
        }
        return user.email!!
    }

    private fun Throwable.findFirestoreError(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
