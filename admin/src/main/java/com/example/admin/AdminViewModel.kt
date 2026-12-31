package com.example.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.core.AppPreferences
import com.example.core.NotificationHelper
import com.example.core.NotificationSyncWorker
import com.example.core.ThemeMode
import com.example.core.toUserFriendlyMessage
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
import com.example.data.model.TicketMessage
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawRequest
import com.example.data.remote.BackendApiClient
import com.example.data.remote.ExchangeRateRepository
import com.example.data.repository.FirestoreRepository
import org.json.JSONObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class UserDetailBundle(
    val uid: String = "",
    val taskLogs: List<TaskLog> = emptyList(),
    val balanceLogs: List<BalanceLog> = emptyList(),
    val withdraws: List<WithdrawRequest> = emptyList(),
    val tickets: List<SupportTicket> = emptyList(),
    val isLoading: Boolean = false,
)

data class AdminUiState(
    val authorized: Boolean = false,
    val ownerEmail: String = "",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val config: AppConfig = AppConfig(),
    val users: List<UserProfile> = emptyList(),
    val withdraws: List<WithdrawRequest> = emptyList(),
    val tickets: List<SupportTicket> = emptyList(),
    val activeTicketMessages: List<TicketMessage> = emptyList(),
    val ownerNotifications: List<NotificationItem> = emptyList(),
    val unreadAlertsCount: Int = 0,
    val contentSubmissions: List<ContentSubmission> = emptyList(),
    val newsItems: List<NewsItem> = emptyList(),
    val inspectedUserLogs: List<TaskLog> = emptyList(),
    val userDetail: UserDetailBundle? = null,
    val usdtToBdtRate: Double = 120.0,
    val rateSource: String = "Default",
    val isBusy: Boolean = false,
    val isLoadingTickets: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val marketplace: AdminMarketplaceState = AdminMarketplaceState(),
    val roadmapItems: List<AdminRoadmapItem> = emptyList(),
    val isLoadingRoadmap: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
)

class AdminViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private val repository = FirestoreRepository(application)
    private val rateRepository = ExchangeRateRepository()

    private val _uiState = MutableStateFlow(
        AdminUiState(
            authorized = repository.isCurrentUserOwner(),
            ownerEmail = repository.currentEmail().orEmpty(),
            themeMode = prefs.getThemeMode(),
        )
    )
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    private var jobs: MutableList<Job> = mutableListOf()
    private var alertsBaselineSeeded = false

    init {
        NotificationHelper.ensureChannels(application)
        if (_uiState.value.authorized) {
            bindOwnerSession()
        }
    }

    fun isAuthorizedOwner(): Boolean = repository.isCurrentUserOwner()

    fun bindOwnerSession() {
        if (!repository.isCurrentUserOwner()) return
        if (jobs.any { it.isActive }) return
        alertsBaselineSeeded = false
        _uiState.update {
            it.copy(
                authorized = true,
                ownerEmail = repository.currentEmail().orEmpty(),
            )
        }
        NotificationSyncWorker.schedule(getApplication())
        startObservers()
        startRatePolling()
        refreshTickets()
    }

    fun clearSession() {
        jobs.forEach { it.cancel() }
        jobs.clear()
        alertsBaselineSeeded = false
        _uiState.update {
            AdminUiState(themeMode = prefs.getThemeMode())
        }
    }

    fun toggleTheme() {
        val next = if (_uiState.value.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        prefs.setThemeMode(next)
        _uiState.update { it.copy(themeMode = next) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(bannerMessage = null, errorMessage = null) }
    }

    private fun startObservers() {
        jobs.forEach { it.cancel() }
        jobs.clear()

        jobs += viewModelScope.launch {
            repository.observeAppConfig().catch { }.collect { cfg ->
                BackendApiClient.workerUrl = cfg.workerUrl
                _uiState.update { it.copy(config = cfg) }
                if (!_uiState.value.marketplace.loadedOnce && BackendApiClient.isConfigured()) {
                    loadAdminMarketplace()
                    loadRoadmap()
                }
            }
        }
        jobs += viewModelScope.launch {
            repository.observeAllUsers().catch { }.collect { list ->
                _uiState.update { it.copy(users = list) }
            }
        }
        jobs += viewModelScope.launch {
            repository.observeAllWithdrawRequests().catch { }.collect { list ->
                _uiState.update { it.copy(withdraws = list) }
            }
        }
        jobs += viewModelScope.launch {
            repository.observeOwnerNotifications().catch { }.collect { list ->
                val filtered = list.filter { it.category != NotificationCategory.SECURITY.name }
                _uiState.update {
                    it.copy(ownerNotifications = filtered, unreadAlertsCount = filtered.count { n -> !n.read })
                }
                dispatchOwnerPushAlerts(filtered)
            }
        }
        jobs += viewModelScope.launch {
            repository.observeAllContentSubmissions().catch { }.collect { list ->
                _uiState.update { it.copy(contentSubmissions = list) }
            }
        }
        jobs += viewModelScope.launch {
            repository.observeNews().catch { }.collect { list ->
                _uiState.update { it.copy(newsItems = list) }
            }
        }
    }

    private fun dispatchOwnerPushAlerts(list: List<NotificationItem>) {
        // Strictly ignore SECURITY/risk alerts for admin push
        val allowed = list.filter { it.category != NotificationCategory.SECURITY.name }
        if (allowed.isEmpty()) return
        val shown = prefs.getShownPushIds()
        val allKeys = allowed.map { "oa_${it.id}" }
        if (!alertsBaselineSeeded && shown.isEmpty()) {
            prefs.addShownPushIds(allKeys)
            alertsBaselineSeeded = true
            return
        }
        alertsBaselineSeeded = true
        val brandNew = allowed.filter { !it.read && !shown.contains("oa_${it.id}") }
        if (brandNew.isNotEmpty()) {
            prefs.addShownPushIds(brandNew.map { "oa_${it.id}" })
            brandNew.take(3).forEach { alert ->
                NotificationHelper.showPushNotification(
                    context = getApplication(),
                    notificationKey = "oa_${alert.id}",
                    title = alert.title,
                    body = alert.body,
                    targetActivityClass = MainActivity::class.java,
                    important = true,
                )
            }
        }
    }

    private fun startRatePolling() {
        jobs += viewModelScope.launch {
            while (isActive) {
                val fallback = _uiState.value.config.usdToBdtRate.toDouble().coerceAtLeast(10.0)
                val res = rateRepository.fetchUsdtToBdt(fallback)
                _uiState.update { it.copy(usdtToBdtRate = res.usdtToBdt, rateSource = res.source) }
                delay(60_000L)
            }
        }
    }

    fun saveConfig(config: AppConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.saveAppConfig(config)
                .onSuccess { _uiState.update { it.copy(isBusy = false, bannerMessage = "Settings saved live!") } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun processWithdraw(
        request: WithdrawRequest,
        approve: Boolean,
        note: String,
        refundOnReject: Boolean = true,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.processWithdrawRequest(request, approve, note, refundOnReject)
                .onSuccess {
                    val msg = when {
                        approve -> "Withdraw Approved"
                        refundOnReject -> "Withdraw Rejected & Refunded"
                        else -> "Withdraw Rejected (No Refund)"
                    }
                    _uiState.update { it.copy(isBusy = false, bannerMessage = msg) }
                    onDone()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun inspectUserLogs(uid: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(inspectedUserLogs = emptyList()) }
            repository.fetchUserTaskLogsOnce(uid)
                .onSuccess { logs -> _uiState.update { it.copy(inspectedUserLogs = logs) } }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun loadUserDetail(uid: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(userDetail = UserDetailBundle(uid = uid, isLoading = true)) }
            val tasksDeferred = async { repository.fetchUserTaskLogsOnce(uid).getOrDefault(emptyList()) }
            val adjDeferred = async { repository.fetchUserBalanceLogsOnce(uid).getOrDefault(emptyList()) }
            val wdDeferred = async { repository.fetchUserWithdrawsOnce(uid).getOrDefault(emptyList()) }
            val tkDeferred = async { repository.fetchUserTicketsOnce(uid).getOrDefault(emptyList()) }
            _uiState.update {
                it.copy(
                    userDetail = UserDetailBundle(
                        uid = uid,
                        taskLogs = tasksDeferred.await(),
                        balanceLogs = adjDeferred.await(),
                        withdraws = wdDeferred.await(),
                        tickets = tkDeferred.await(),
                        isLoading = false,
                    )
                )
            }
        }
    }

    fun toggleUserBan(user: UserProfile, ban: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.toggleUserBan(user, ban)
                .onSuccess { _uiState.update { it.copy(isBusy = false, bannerMessage = if (ban) "User banned" else "User unbanned") } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun clearRiskFlag(user: UserProfile) {
        viewModelScope.launch {
            repository.setUserRiskFlag(user, false)
                .onSuccess { _uiState.update { it.copy(bannerMessage = "Risk flag cleared") } }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun adjustUserBalance(
        user: UserProfile,
        amount: Double,
        isAdd: Boolean,
        reason: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.adjustUserBalance(
                user = user,
                amount = amount,
                isAdd = isAdd,
                reason = reason,
            )
                .onSuccess { newBal ->
                    val sign = if (isAdd) "+" else "-"
                    val fmtAmt = com.example.core.AppConstants.formatCoins(amount, _uiState.value.config.coinsPerUsd)
                    val fmtBal = com.example.core.AppConstants.formatCoins(newBal, _uiState.value.config.coinsPerUsd)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            bannerMessage = "Balance adjusted ($sign$fmtAmt Leaves) • User notified! New: $fmtBal Leaves",
                        )
                    }
                    if (_uiState.value.userDetail?.uid == user.id) {
                        loadUserDetail(user.id)
                    }
                    onDone()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun sendGlobalNotification(title: String, body: String, category: NotificationCategory, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.sendGlobalNotification(title, body, category)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Global notification sent!") }
                    onDone()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun sendUserNotification(targetUid: String, title: String, body: String, category: NotificationCategory, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.sendUserNotification(targetUid, title, body, category)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "User notification sent!") }
                    onDone()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun markOwnerAlertRead(item: NotificationItem) {
        if (item.read) return
        viewModelScope.launch { repository.markOwnerNotifRead(item.id) }
    }

    fun markAllOwnerAlertsRead() {
        val unread = _uiState.value.ownerNotifications.filter { !it.read }
        viewModelScope.launch { unread.forEach { repository.markOwnerNotifRead(it.id) } }
    }

    fun refreshTickets() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTickets = true) }
            repository.fetchAllTickets()
                .onSuccess { list -> _uiState.update { it.copy(tickets = list, isLoadingTickets = false) } }
                .onFailure { err -> _uiState.update { it.copy(isLoadingTickets = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun loadTicketMessages(ticketId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMessages = true, activeTicketMessages = emptyList()) }
            repository.fetchTicketMessages(ticketId)
                .onSuccess { msgs -> _uiState.update { it.copy(activeTicketMessages = msgs, isLoadingMessages = false) } }
                .onFailure { err -> _uiState.update { it.copy(isLoadingMessages = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun replyTicket(ticket: SupportTicket, body: String, closeAfter: Boolean, onSent: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.replyTicketAsAdmin(ticket, body, closeAfter)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Reply sent & user notified!") }
                    loadTicketMessages(ticket.id)
                    refreshTickets()
                    onSent()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun closeTicketWithoutReply(ticket: SupportTicket, onClosed: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.closeTicketAsAdmin(ticket)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Ticket closed & user notified.") }
                    refreshTickets()
                    onClosed()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun reopenTicket(ticket: SupportTicket, onReopened: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.reopenTicketAsAdmin(ticket)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Ticket reopened & user notified.") }
                    refreshTickets()
                    onReopened()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun updateContentSubmission(
        submission: ContentSubmission,
        status: ContentSubmissionStatus,
        observeDays: Long,
        adminNote: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.updateContentSubmission(submission, status, observeDays, adminNote)
                .onSuccess {
                    val label = when (status) {
                        ContentSubmissionStatus.APPROVED -> "Submission approved & user notified!"
                        ContentSubmissionStatus.REJECTED -> "Submission rejected & user notified."
                        ContentSubmissionStatus.OBSERVING -> "Observation updated to ${observeDays}d & user notified."
                    }
                    _uiState.update { it.copy(isBusy = false, bannerMessage = label) }
                    onDone()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun createNewsItem(
        title: String,
        body: String,
        tag: NewsTag,
        pinned: Boolean,
        sendPush: Boolean,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.createNewsItem(title, body, tag, pinned, sendPush)
                .onSuccess {
                    val msg = if (sendPush) "News published & pushed to all users!" else "News published!"
                    _uiState.update { it.copy(isBusy = false, bannerMessage = msg) }
                    onDone()
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun toggleNewsPin(item: NewsItem) {
        val nextPinned = !item.pinned
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.toggleNewsPin(item, nextPinned)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = if (nextPinned) "News pinned to top" else "News unpinned") }
                }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun deleteNewsItem(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.deleteNewsItem(id)
                .onSuccess { _uiState.update { it.copy(isBusy = false, bannerMessage = "News item deleted") } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun loadAdminMarketplace() {
        if (!BackendApiClient.isConfigured()) {
            _uiState.update {
                it.copy(marketplace = it.marketplace.copy(isLoading = false, error = "Worker URL not configured."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(marketplace = it.marketplace.copy(isLoading = true, error = null))
            }
            BackendApiClient.post("/api/admin/marketplace/overview", JSONObject())
                .onSuccess { json ->
                    if (json.has("error") && !json.optBoolean("ok", false)) {
                        _uiState.update {
                            it.copy(marketplace = it.marketplace.copy(isLoading = false, error = json.optString("error")))
                        }
                    } else {
                        _uiState.update { st ->
                            val cur = st.marketplace
                            st.copy(
                                marketplace = parseAdminMarketplaceOverview(json).copy(
                                    activeCampaignDetailId = cur.activeCampaignDetailId,
                                    campaignSubmissions = cur.campaignSubmissions,
                                    campaignSubmissionsLoading = cur.campaignSubmissionsLoading,
                                    campaignSubmissionsError = cur.campaignSubmissionsError,
                                )
                            )
                        }
                        val activeCid = _uiState.value.marketplace.activeCampaignDetailId
                        if (!activeCid.isNullOrBlank()) {
                            loadAdminCampaignSubmissions(activeCid)
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(marketplace = it.marketplace.copy(isLoading = false, error = err.toUserFriendlyMessage()))
                    }
                }
        }
    }

    fun resolveMarketplaceDispute(disputeId: String, action: String, adminNote: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(marketplace = it.marketplace.copy(isActionBusy = true), errorMessage = null, bannerMessage = null) }
            val body = JSONObject()
                .put("disputeId", disputeId)
                .put("action", action)
                .put("adminNote", adminNote)
            BackendApiClient.post("/api/admin/marketplace/dispute/resolve", body)
                .onSuccess { json ->
                    if (json.has("error") && !json.optBoolean("ok", false)) {
                        _uiState.update {
                            it.copy(
                                marketplace = it.marketplace.copy(isActionBusy = false),
                                errorMessage = json.optString("error"),
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                marketplace = it.marketplace.copy(isActionBusy = false),
                                bannerMessage = "Dispute resolved (${json.optString("resolution", action)})!",
                            )
                        }
                        loadAdminMarketplace()
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            marketplace = it.marketplace.copy(isActionBusy = false),
                            errorMessage = err.toUserFriendlyMessage(),
                        )
                    }
                }
        }
    }

    fun adminCampaignAction(campaignId: String, action: String, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(marketplace = it.marketplace.copy(isActionBusy = true), errorMessage = null, bannerMessage = null) }
            val body = JSONObject()
                .put("campaignId", campaignId)
                .put("action", action)
                .put("reason", reason)
            BackendApiClient.post("/api/admin/marketplace/campaign/action", body)
                .onSuccess { json ->
                    if (json.has("error") && !json.optBoolean("ok", false)) {
                        _uiState.update {
                            it.copy(
                                marketplace = it.marketplace.copy(isActionBusy = false),
                                errorMessage = json.optString("error"),
                            )
                        }
                    } else {
                        val refunded = json.optDouble("refundedUsd", 0.0)
                        val msg = if (action == "CANCEL" && refunded > 0.0) {
                            "Task cancelled & $${String.format(java.util.Locale.US, "%.2f", refunded)} refunded!"
                        } else {
                            "Task updated (${json.optString("status", action)})!"
                        }
                        _uiState.update {
                            it.copy(
                                marketplace = it.marketplace.copy(isActionBusy = false),
                                bannerMessage = msg,
                            )
                        }
                        loadAdminMarketplace()
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            marketplace = it.marketplace.copy(isActionBusy = false),
                            errorMessage = err.toUserFriendlyMessage(),
                        )
                    }
                }
        }
    }

    fun resolveMarketplaceReport(reportId: String, status: String, adminNote: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(marketplace = it.marketplace.copy(isActionBusy = true), errorMessage = null, bannerMessage = null) }
            val body = JSONObject()
                .put("reportId", reportId)
                .put("status", status)
                .put("adminNote", adminNote)
            BackendApiClient.post("/api/admin/marketplace/report/resolve", body)
                .onSuccess { json ->
                    if (json.has("error") && !json.optBoolean("ok", false)) {
                        _uiState.update {
                            it.copy(
                                marketplace = it.marketplace.copy(isActionBusy = false),
                                errorMessage = json.optString("error"),
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                marketplace = it.marketplace.copy(isActionBusy = false),
                                bannerMessage = "Report marked $status.",
                            )
                        }
                        loadAdminMarketplace()
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            marketplace = it.marketplace.copy(isActionBusy = false),
                            errorMessage = err.toUserFriendlyMessage(),
                        )
                    }
                }
        }
    }

    fun reviewMarketplaceSubmission(
        submissionId: String,
        decision: String,
        rejectReason: String = "",
        rejectNote: String = "",
        allowRecheckOnReject: Boolean = false,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(marketplace = it.marketplace.copy(isActionBusy = true), errorMessage = null, bannerMessage = null) }
            val body = JSONObject()
                .put("submissionId", submissionId)
                .put("decision", decision)
                .put("rejectReason", rejectReason)
                .put("rejectNote", rejectNote)
                .put("allowRecheckOnReject", allowRecheckOnReject)
            BackendApiClient.post("/api/admin/marketplace/submission/review", body)
                .onSuccess { json ->
                    if (json.has("error") && !json.optBoolean("ok", false)) {
                        _uiState.update {
                            it.copy(
                                marketplace = it.marketplace.copy(isActionBusy = false),
                                errorMessage = json.optString("error"),
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                marketplace = it.marketplace.copy(isActionBusy = false),
                                bannerMessage = if (decision == "APPROVE") "Submission approved!" else "Submission rejected!",
                            )
                        }
                        loadAdminMarketplace()
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            marketplace = it.marketplace.copy(isActionBusy = false),
                            errorMessage = err.toUserFriendlyMessage(),
                        )
                    }
                }
        }
    }

    fun loadAdminCampaignSubmissions(campaignId: String) {
        if (!BackendApiClient.isConfigured()) {
            _uiState.update {
                it.copy(
                    marketplace = it.marketplace.copy(
                        activeCampaignDetailId = campaignId,
                        campaignSubmissionsLoading = false,
                        campaignSubmissionsError = "Worker URL not configured.",
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    marketplace = it.marketplace.copy(
                        activeCampaignDetailId = campaignId,
                        campaignSubmissionsLoading = true,
                        campaignSubmissionsError = null,
                    )
                )
            }
            BackendApiClient.post(
                "/api/admin/marketplace/campaign/submissions",
                JSONObject().put("campaignId", campaignId),
            ).onSuccess { json ->
                if (json.has("error") && !json.optBoolean("ok", false)) {
                    _uiState.update {
                        it.copy(
                            marketplace = it.marketplace.copy(
                                campaignSubmissionsLoading = false,
                                campaignSubmissionsError = json.optString("error"),
                            )
                        )
                    }
                } else {
                    val list = parseAdminCampaignSubmissions(json)
                    _uiState.update {
                        it.copy(
                            marketplace = it.marketplace.copy(
                                campaignSubmissionsLoading = false,
                                campaignSubmissions = list,
                                campaignSubmissionsError = null,
                            )
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        marketplace = it.marketplace.copy(
                            campaignSubmissionsLoading = false,
                            campaignSubmissionsError = err.toUserFriendlyMessage(),
                        )
                    )
                }
            }
        }
    }

    fun clearAdminCampaignSubmissions() {
        _uiState.update {
            it.copy(
                marketplace = it.marketplace.copy(
                    activeCampaignDetailId = null,
                    campaignSubmissions = emptyList(),
                    campaignSubmissionsLoading = false,
                    campaignSubmissionsError = null,
                )
            )
        }
    }

    fun loadRoadmap() {
        if (!BackendApiClient.isConfigured()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRoadmap = true) }
            BackendApiClient.post("/api/roadmap", JSONObject())
                .onSuccess { json ->
                    val arr = json.optJSONArray("items")
                    val list = mutableListOf<AdminRoadmapItem>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            list += AdminRoadmapItem(
                                id = o.optString("id"),
                                title = o.optString("title"),
                                description = o.optString("description"),
                                status = o.optString("status", "UPCOMING").uppercase(),
                                launchDate = o.optString("launchDate"),
                                imageUrl = o.optString("imageUrl"),
                                order = o.optInt("order", i),
                            )
                        }
                    }
                    _uiState.update { it.copy(roadmapItems = list.sortedBy { r -> r.order }, isLoadingRoadmap = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoadingRoadmap = false, errorMessage = err.toUserFriendlyMessage()) }
                }
        }
    }

    fun saveRoadmapItem(item: AdminRoadmapItem, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            val body = JSONObject()
                .put("id", item.id)
                .put("title", item.title.trim())
                .put("description", item.description.trim())
                .put("status", item.status.uppercase())
                .put("launchDate", item.launchDate.trim())
                .put("imageUrl", item.imageUrl.trim())
                .put("order", item.order)
            BackendApiClient.post("/api/admin/roadmap/save", body)
                .onSuccess { json ->
                    if (json.has("error") && !json.optBoolean("ok", false)) {
                        _uiState.update { it.copy(isBusy = false, errorMessage = json.optString("error")) }
                    } else {
                        _uiState.update { it.copy(isBusy = false, bannerMessage = "Roadmap item saved!") }
                        onDone()
                        loadRoadmap()
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
                }
        }
    }

    fun deleteRoadmapItem(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            BackendApiClient.post("/api/admin/roadmap/delete", JSONObject().put("id", id))
                .onSuccess { json ->
                    if (json.has("error") && !json.optBoolean("ok", false)) {
                        _uiState.update { it.copy(isBusy = false, errorMessage = json.optString("error")) }
                    } else {
                        _uiState.update { it.copy(isBusy = false, bannerMessage = "Roadmap item deleted.") }
                        loadRoadmap()
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
                }
        }
    }

    override fun onCleared() {
        jobs.forEach { it.cancel() }
        super.onCleared()
    }
}
