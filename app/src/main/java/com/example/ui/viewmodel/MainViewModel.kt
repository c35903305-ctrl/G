package com.example.ui.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AnalyticsTracker
import com.example.core.AppLanguage
import com.example.core.AppPreferences
import com.example.core.DashboardMode
import com.example.core.NotificationSyncWorker
import com.example.core.SecurityGuard
import com.example.core.SecurityReport
import com.example.core.ServerTimeProvider
import com.example.core.ThemeMode
import com.example.core.toUserFriendlyMessage
import com.example.data.model.AppConfig
import com.example.data.model.BalanceLog
import com.example.data.model.ContentPlatform
import com.example.data.model.ContentSubmission
import com.example.data.model.LeaderboardEntry
import com.example.data.model.NewsItem
import com.example.data.model.NotificationItem
import com.example.data.model.RecentPayout
import com.example.data.model.ReferralContestEntry
import com.example.data.model.ReferralReward
import com.example.data.model.SupportTicket
import com.example.data.model.TaskLog
import com.example.data.model.TaskType
import com.example.data.model.TicketCategory
import com.example.data.model.TicketMessage
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawOption
import com.example.data.model.WithdrawRequest
import com.example.data.remote.ExchangeRateRepository
import com.example.data.repository.FirestoreRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NotificationDeepLink(
    val targetScreen: String = "",
    val targetId: String = "",
    val category: String = "",
    val title: String = "",
)

data class MainUiState(
    val config: AppConfig = AppConfig(),
    val user: UserProfile? = null,
    val taskLogs: List<TaskLog> = emptyList(),
    val balanceLogs: List<BalanceLog> = emptyList(),
    val referralRewards: List<ReferralReward> = emptyList(),
    val withdraws: List<WithdrawRequest> = emptyList(),
    val recentPayouts: List<RecentPayout> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val unreadNotifCount: Int = 0,
    val pendingDeepLink: NotificationDeepLink? = null,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val language: AppLanguage = AppLanguage.AUTO,
    val dashboardMode: DashboardMode = DashboardMode.WORKER,
    val pushEnabled: Boolean = true,
    val usdtToBdtRate: Double = 120.0,
    val rateSource: String = "Default",
    val cooldownByGame: Map<TaskType, Long> = emptyMap(),
    val nextCheckInRemainingSec: Long = 0L,
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val leaderboardPercentile: Int? = null,
    val referralContest: List<ReferralContestEntry> = emptyList(),
    val verifiedActiveReferrals: Long = 0L,
    val contentSubmissions: List<ContentSubmission> = emptyList(),
    val newsItems: List<NewsItem> = emptyList(),
    val readNewsIds: Set<String> = emptySet(),
    val unreadNewsCount: Int = 0,
    val currentMonthIso: String = ServerTimeProvider.currentMonthIso(),
    val isLoadingLeaderboard: Boolean = false,
    val isLoadingNews: Boolean = false,
    val serverTimeSynced: Boolean = false,
    val clockTampered: Boolean = false,
    val securityReport: SecurityReport = SecurityReport(),
    val isCheckingSecurity: Boolean = false,
    val optionalUpdateDismissed: Boolean = false,
    // Non-live support ticket state
    val tickets: List<SupportTicket> = emptyList(),
    val activeTicketMessages: List<TicketMessage> = emptyList(),
    val isLoadingTickets: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val isLoadingProfile: Boolean = true,
    val isBusy: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val deviceBlocked: Boolean = false,
    val deviceBlockedEmailMasked: String = "",
    val deviceBlockedName: String = "",
    val referralGateError: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = AppPreferences(application)
    private val repository = FirestoreRepository(application)
    private val rateRepository = ExchangeRateRepository()

    private val _uiState = MutableStateFlow(
        MainUiState(
            themeMode = prefs.getThemeMode(),
            language = prefs.getLanguage(),
            dashboardMode = prefs.getDashboardMode(),
            pushEnabled = prefs.isPushEnabled(),
            readNewsIds = prefs.getReadNewsIds(),
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var configJob: Job? = null
    private var profileJob: Job? = null
    private var logsJob: Job? = null
    private var balanceLogsJob: Job? = null
    private var myRefRewardsJob: Job? = null
    private var withdrawJob: Job? = null
    private var globalNotifJob: Job? = null
    private var userNotifJob: Job? = null
    private var leaderboardJob: Job? = null
    private var referralContestJob: Job? = null
    private var contentSubJob: Job? = null
    private var newsJob: Job? = null
    private var recentPayoutsJob: Job? = null
    private var referralRewardsJob: Job? = null
    private var ratePollJob: Job? = null
    private var tickerJob: Job? = null

    private var cachedGlobalNotifs: List<NotificationItem> = emptyList()
    private var cachedUserNotifs: List<NotificationItem> = emptyList()
    private var globalBaselineSeeded = false
    private var userBaselineSeeded = false
    private var currentUid: String? = null
    private var securityReportedForSession = false

    init {
        com.example.core.NotificationHelper.ensureChannels(application)
        startClockTicker()
        startRatePolling()
        syncServerTimeAndSecurity()
    }

    fun isOwner(): Boolean = repository.isCurrentUserOwner()

    fun setThemeMode(mode: ThemeMode) {
        prefs.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setLanguage(language: AppLanguage) {
        prefs.setLanguage(language)
        AnalyticsTracker.setUserProperty("app_language", language.key)
        _uiState.update { it.copy(language = language) }
    }

    fun setDashboardMode(mode: DashboardMode) {
        prefs.setDashboardMode(mode)
        AnalyticsTracker.setUserProperty("dashboard_mode", mode.key)
        AnalyticsTracker.logDashboardSwitch(mode.key)
        _uiState.update { it.copy(dashboardMode = mode) }
    }

    fun setPushEnabled(enabled: Boolean) {
        prefs.setPushEnabled(enabled)
        _uiState.update { it.copy(pushEnabled = enabled) }
    }

    fun markNewsRead(newsId: String) {
        if (newsId.isBlank()) return
        prefs.markNewsRead(newsId)
        val updatedRead = prefs.getReadNewsIds()
        _uiState.update { st ->
            st.copy(
                readNewsIds = updatedRead,
                unreadNewsCount = st.newsItems.count { !updatedRead.contains(it.id) },
            )
        }
    }

    fun dismissOptionalUpdate() {
        _uiState.update { it.copy(optionalUpdateDismissed = true) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(bannerMessage = null, errorMessage = null) }
    }

    fun setPendingDeepLink(link: NotificationDeepLink) {
        if (link.targetScreen.isBlank() && link.category.isBlank() && link.title.isBlank()) return
        _uiState.update { it.copy(pendingDeepLink = link) }
    }

    fun consumeDeepLink() {
        _uiState.update { it.copy(pendingDeepLink = null) }
    }

    fun getSavedAccount(optionId: String): String {
        return _uiState.value.user?.savedAccounts?.get(optionId)?.takeIf { it.isNotBlank() }
            ?: prefs.getSavedAccountCache(optionId)
    }

    fun bindUserSession(uid: String) {
        if (currentUid == uid && profileJob?.isActive == true) return
        currentUid = uid
        AnalyticsTracker.init(getApplication())
        AnalyticsTracker.setUserId(uid)
        AnalyticsTracker.setUserProperty("dashboard_mode", _uiState.value.dashboardMode.key)
        AnalyticsTracker.setUserProperty("app_language", _uiState.value.language.key)
        securityReportedForSession = false
        globalBaselineSeeded = false
        userBaselineSeeded = false

        configJob?.cancel()
        configJob = viewModelScope.launch {
            repository.observeAppConfig()
                .catch { /* defaults kept */ }
                .collect { cfg ->
                    com.example.data.remote.BackendApiClient.workerUrl = cfg.workerUrl
                    _uiState.update { it.copy(config = cfg) }
                    refreshSecurityCheck()
                }
        }

        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingProfile = true) }
            repository.ensureUserProfile().onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.toUserFriendlyMessage()) }
            }
            repository.observeUserProfile(uid)
                .catch { err ->
                    _uiState.update { it.copy(isLoadingProfile = false, errorMessage = err.toUserFriendlyMessage()) }
                }
                .collect { profile ->
                    val prevTotal = _uiState.value.user?.totalEarned ?: -1.0
                    _uiState.update { it.copy(user = profile, isLoadingProfile = false) }
                    updateCountdowns()
                    if (profile != null) {
                        if (profile.deviceBlocked) {
                            _uiState.update {
                                it.copy(
                                    deviceBlocked = true,
                                    deviceBlockedEmailMasked = profile.deviceBlockedEmailMasked,
                                    deviceBlockedName = profile.deviceBlockedName,
                                )
                            }
                        } else if (_uiState.value.deviceBlocked) {
                            _uiState.update {
                                it.copy(
                                    deviceBlocked = false,
                                    deviceBlockedEmailMasked = "",
                                    deviceBlockedName = "",
                                )
                            }
                        }
                        if (profile.totalEarned > 0.0 && profile.totalEarned != prevTotal) {
                            val monthIso = _uiState.value.currentMonthIso
                            viewModelScope.launch {
                                repository.syncMyLeaderboardEntry(profile, monthIso)
                            }
                        }
                    }
                }
        }
        viewModelScope.launch {
            bindDeviceIdentity()
        }

        logsJob?.cancel()
        logsJob = viewModelScope.launch {
            repository.observeUserTaskLogs(uid, limitCount = 250L).catch { }.collect { logs ->
                _uiState.update { it.copy(taskLogs = logs) }
            }
        }

        balanceLogsJob?.cancel()
        balanceLogsJob = viewModelScope.launch {
            repository.observeBalanceLogs(uid, limitCount = 60L).catch { }.collect { items ->
                _uiState.update { it.copy(balanceLogs = items) }
            }
        }

        myRefRewardsJob?.cancel()
        myRefRewardsJob = viewModelScope.launch {
            repository.observeMyReferralRewards(uid, limitCount = 60L).catch { }.collect { items ->
                _uiState.update { it.copy(referralRewards = items) }
            }
        }

        withdrawJob?.cancel()
        withdrawJob = viewModelScope.launch {
            repository.observeMyWithdrawRequests(uid).catch { }.collect { items ->
                _uiState.update { it.copy(withdraws = items) }
            }
        }

        globalNotifJob?.cancel()
        globalNotifJob = viewModelScope.launch {
            repository.observeGlobalNotifications().catch { }.collect { list ->
                cachedGlobalNotifs = list
                mergeNotifications(fromGlobal = true)
            }
        }

        userNotifJob?.cancel()
        userNotifJob = viewModelScope.launch {
            repository.observeUserNotifications(uid).catch { }.collect { list ->
                cachedUserNotifs = list
                mergeNotifications(fromUser = true)
            }
        }

        val monthIso = ServerTimeProvider.currentMonthIso()
        _uiState.update { it.copy(currentMonthIso = monthIso, isLoadingLeaderboard = true) }
        leaderboardJob?.cancel()
        leaderboardJob = viewModelScope.launch {
            repository.observeMonthlyLeaderboard(monthIso, limitCount = 100L)
                .catch { _uiState.update { it.copy(isLoadingLeaderboard = false) } }
                .collect { entries ->
                    _uiState.update { it.copy(leaderboard = entries, isLoadingLeaderboard = false) }
                    val me = _uiState.value.user
                    if (me != null && entries.none { it.userId == uid }) {
                        val pct = repository.fetchLeaderboardPercentile(monthIso, me.monthlyEarned)
                        _uiState.update { it.copy(leaderboardPercentile = pct) }
                    } else if (entries.any { it.userId == uid }) {
                        _uiState.update { it.copy(leaderboardPercentile = null) }
                    }
                }
        }

        referralContestJob?.cancel()
        referralContestJob = viewModelScope.launch {
            repository.observeReferralContest(limitCount = 100L)
                .catch { }
                .collect { entries ->
                    _uiState.update { it.copy(referralContest = entries) }
                }
        }

        contentSubJob?.cancel()
        contentSubJob = viewModelScope.launch {
            repository.observeMyContentSubmissions(uid)
                .catch { }
                .collect { subs ->
                    _uiState.update { it.copy(contentSubmissions = subs) }
                }
        }

        newsJob?.cancel()
        _uiState.update { it.copy(isLoadingNews = true) }
        newsJob = viewModelScope.launch {
            repository.observeNews()
                .catch { _uiState.update { it.copy(isLoadingNews = false) } }
                .collect { items ->
                    val readIds = prefs.getReadNewsIds()
                    _uiState.update {
                        it.copy(
                            newsItems = items,
                            readNewsIds = readIds,
                            unreadNewsCount = items.count { n -> !readIds.contains(n.id) },
                            isLoadingNews = false,
                        )
                    }
                }
        }

        recentPayoutsJob?.cancel()
        recentPayoutsJob = viewModelScope.launch {
            repository.observeRecentPayouts()
                .catch { }
                .collect { payouts ->
                    _uiState.update { it.copy(recentPayouts = payouts) }
                }
        }

        referralRewardsJob?.cancel()
        referralRewardsJob = viewModelScope.launch {
            repository.observeUnclaimedReferralRewards(uid)
                .catch { }
                .collect { count ->
                    if (count > 0) {
                        claimPendingReferralsNow()
                    }
                }
        }

        NotificationSyncWorker.schedule(getApplication())
        syncServerTimeAndSecurity()
        refreshTickets()
    }

    fun clearSession() {
        currentUid = null
        AnalyticsTracker.setUserId(null)
        configJob?.cancel()
        profileJob?.cancel()
        logsJob?.cancel()
        balanceLogsJob?.cancel()
        myRefRewardsJob?.cancel()
        withdrawJob?.cancel()
        globalNotifJob?.cancel()
        userNotifJob?.cancel()
        leaderboardJob?.cancel()
        referralContestJob?.cancel()
        contentSubJob?.cancel()
        newsJob?.cancel()
        recentPayoutsJob?.cancel()
        referralRewardsJob?.cancel()
        cachedGlobalNotifs = emptyList()
        cachedUserNotifs = emptyList()
        globalBaselineSeeded = false
        userBaselineSeeded = false
        _uiState.update {
            MainUiState(
                themeMode = prefs.getThemeMode(),
                language = prefs.getLanguage(),
                pushEnabled = prefs.isPushEnabled(),
                readNewsIds = prefs.getReadNewsIds(),
                usdtToBdtRate = it.usdtToBdtRate,
                rateSource = it.rateSource,
                isLoadingProfile = false,
            )
        }
    }

    private fun mergeNotifications(fromGlobal: Boolean = false, fromUser: Boolean = false) {
        val readGlobalIds = prefs.getReadGlobalNotifIds()
        val mappedGlobal = cachedGlobalNotifs.map { item ->
            item.copy(read = readGlobalIds.contains(item.id))
        }
        val combined = (mappedGlobal + cachedUserNotifs)
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        val unread = combined.count { !it.read }
        _uiState.update { it.copy(notifications = combined, unreadNotifCount = unread) }

        val uid = currentUid
        val pending = mutableListOf<NotificationItem>()

        if (fromGlobal) {
            if (!globalBaselineSeeded || !prefs.isPushBaselineSeeded("global")) {
                // Seed existing global items silently on first load of this stream/session
                prefs.addShownPushIds(mappedGlobal.map { it.id })
                prefs.setPushBaselineSeeded("global", true)
                globalBaselineSeeded = true
            } else {
                mappedGlobal.forEach { item ->
                    if (!item.read && prefs.tryMarkPushShown(item.id)) {
                        pending.add(item)
                    }
                }
            }
        }

        if (fromUser && uid != null) {
            val userSeedKey = "user_$uid"
            if (!userBaselineSeeded || !prefs.isPushBaselineSeeded(userSeedKey)) {
                // Seed existing user items silently on first load of this stream/session
                prefs.addShownPushIds(cachedUserNotifs.map { it.id })
                prefs.setPushBaselineSeeded(userSeedKey, true)
                userBaselineSeeded = true
            } else {
                cachedUserNotifs.forEach { item ->
                    if (!item.read && prefs.tryMarkPushShown(item.id)) {
                        pending.add(item)
                    }
                }
            }
        }

        if (pending.isNotEmpty() && _uiState.value.pushEnabled) {
            pending.take(3).forEach { item ->
                com.example.core.NotificationHelper.showPushNotification(
                    context = getApplication(),
                    notificationKey = item.id,
                    title = item.title,
                    body = item.body,
                    targetActivityClass = com.example.MainActivity::class.java,
                    important = item.category != "GENERAL",
                    targetScreen = item.targetScreen,
                    targetId = item.targetId,
                    category = item.category,
                )
            }
        }
    }

    fun markNotificationRead(item: NotificationItem) {
        if (item.read) return
        if (item.globalSource) {
            prefs.markGlobalNotifRead(item.id)
            mergeNotifications()
        } else {
            val uid = currentUid ?: return
            viewModelScope.launch {
                repository.markUserNotifRead(uid, item.id)
            }
        }
    }

    fun markAllNotificationsRead() {
        val globalIds = cachedGlobalNotifs.map { it.id }
        if (globalIds.isNotEmpty()) prefs.markAllGlobalNotifsRead(globalIds)
        val uid = currentUid
        if (uid != null) {
            val unreadUser = cachedUserNotifs.filter { !it.read }
            viewModelScope.launch {
                unreadUser.forEach { repository.markUserNotifRead(uid, it.id) }
            }
        }
        mergeNotifications()
    }

    private fun startRatePolling() {
        ratePollJob?.cancel()
        ratePollJob = viewModelScope.launch {
            while (isActive) {
                val fallback = _uiState.value.config.usdToBdtRate.toDouble().coerceAtLeast(10.0)
                val result = rateRepository.fetchUsdtToBdt(fallback)
                _uiState.update {
                    it.copy(usdtToBdtRate = result.usdtToBdt, rateSource = result.source)
                }
                delay(60_000L) // Poll every 60 seconds as requested
            }
        }
    }

    fun refreshRateNow() {
        viewModelScope.launch {
            val fallback = _uiState.value.config.usdToBdtRate.toDouble().coerceAtLeast(10.0)
            val result = rateRepository.fetchUsdtToBdt(fallback)
            _uiState.update {
                it.copy(usdtToBdtRate = result.usdtToBdt, rateSource = result.source)
            }
        }
    }

    fun syncServerTimeAndSecurity() {
        viewModelScope.launch {
            val synced = ServerTimeProvider.sync()
            _uiState.update {
                it.copy(
                    serverTimeSynced = synced,
                    clockTampered = ServerTimeProvider.isClockTampered(),
                )
            }
            refreshSecurityCheck()
            updateCountdowns()
            claimPendingReferralsNow()
            syncContestsNow()
        }
    }

    fun syncContestsNow() {
        val user = _uiState.value.user ?: return
        val cfg = _uiState.value.config
        viewModelScope.launch {
            val active = repository.syncActiveReferralAndContestEntry(user, cfg)
            _uiState.update { it.copy(verifiedActiveReferrals = active) }
            val uid = currentUid ?: return@launch
            val state = _uiState.value
            repository.syncMyLeaderboardEntry(user, state.currentMonthIso)
            if (state.leaderboard.none { it.userId == uid }) {
                val pct = repository.fetchLeaderboardPercentile(state.currentMonthIso, user.monthlyEarned)
                _uiState.update { it.copy(leaderboardPercentile = pct) }
            }
        }
    }

    fun submitContentCreation(
        platform: ContentPlatform,
        profileUrl: String,
        videoUrl: String,
        note: String,
        onSuccess: () -> Unit = {},
    ) {
        val state = _uiState.value
        val user = state.user ?: return
        if (state.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.submitContentCreation(
                user = user,
                platform = platform,
                profileUrl = profileUrl,
                videoUrl = videoUrl,
                note = note,
                maxSubmissions = state.config.contestContentMaxSubmissions,
            ).onSuccess {
                _uiState.update {
                    it.copy(isBusy = false, bannerMessage = "Submission sent! Status: Observing (7 days)")
                }
                onSuccess()
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
            }
        }
    }

    fun claimPendingReferralsNow() {
        val uid = currentUid ?: return
        viewModelScope.launch {
            repository.claimPendingReferralRewards(uid)
                .onSuccess { credited ->
                    if (credited > 0.0) {
                        val fmt = com.example.core.AppConstants.formatCoins(credited, _uiState.value.config.coinsPerUsd)
                        _uiState.update { it.copy(bannerMessage = "+$fmt Leaves from referrals!") }
                    }
                }
        }
    }

    fun refreshSecurityCheck() {
        val cfg = _uiState.value.config
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingSecurity = true) }
            val report = SecurityGuard.inspect(
                context = getApplication(),
                enforceVpn = cfg.securityEnforceVpn,
                enforceAdBlock = cfg.securityEnforceAdBlock,
                enforceRoot = cfg.securityEnforceRoot,
                enforceMod = cfg.securityEnforceMod,
            )
            _uiState.update {
                it.copy(
                    securityReport = report,
                    clockTampered = report.clockTampered,
                    isCheckingSecurity = false,
                )
            }
            val uid = currentUid
            if (uid != null && report.hasBlockingIssue && !securityReportedForSession) {
                securityReportedForSession = true
                val summary = report.issues.joinToString(", ") { it.code }
                repository.reportSecurityRisk(uid, "Detected: $summary")
            }
        }
    }

    /** Called immediately when a specific game's rewarded ad finishes — starts ONLY that game's cooldown! */
    fun markAdFinished(taskType: TaskType) {
        prefs.saveGameAdFinished(taskType.name, SystemClock.elapsedRealtime(), ServerTimeProvider.nowUtcMs())
        updateCountdowns()
    }

    private fun startClockTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                updateCountdowns()
                delay(1000L)
            }
        }
    }

    private fun updateCountdowns() {
        val state = _uiState.value
        val cdTotalMs = (state.config.cooldownSeconds.coerceAtLeast(0L)) * 1000L
        val nowElapsed = SystemClock.elapsedRealtime()
        val serverNow = ServerTimeProvider.nowUtcMs()

        val perGame = mutableMapOf<TaskType, Long>()
        val gameTypes = listOf(TaskType.CAPTCHA, TaskType.QUIZ, TaskType.SCRATCH)
        gameTypes.forEach { game ->
            var maxRemainingMs = 0L
            if (cdTotalMs > 0L) {
                // 1) Per-game monotonic elapsedRealtime clock (immune to phone clock edits)
                val lastElapsed = prefs.getGameLastAdElapsedMs(game.name)
                if (lastElapsed > 0L && nowElapsed >= lastElapsed) {
                    maxRemainingMs = maxOf(maxRemainingMs, cdTotalMs - (nowElapsed - lastElapsed))
                }
                // 2) Per-game server-UTC persisted timestamp (survives process restart)
                val lastUtc = prefs.getGameLastAdUtcMs(game.name)
                if (lastUtc > 0L && serverNow >= lastUtc) {
                    maxRemainingMs = maxOf(maxRemainingMs, cdTotalMs - (serverNow - lastUtc))
                }
            }
            val sec = ((maxRemainingMs + 999L) / 1000L).coerceAtLeast(0L)
            if (sec > 0L) {
                perGame[game] = sec
            }
        }

        val lastCheckInMs = state.user?.lastCheckInAt?.toDate()?.time
        val checkedInToday = lastCheckInMs != null && ServerTimeProvider.sameUtcDay(lastCheckInMs, serverNow)
        val nextCheckInSec = if (checkedInToday) ServerTimeProvider.msUntilNextUtcDay() / 1000L else 0L

        if (perGame != state.cooldownByGame || nextCheckInSec != state.nextCheckInRemainingSec) {
            _uiState.update {
                it.copy(cooldownByGame = perGame, nextCheckInRemainingSec = nextCheckInSec)
            }
        }
    }

    fun claimDailyCheckIn() {
        val state = _uiState.value
        if (state.isBusy || state.user == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            // Always re-sync server time before check-in attempt
            ServerTimeProvider.sync()
            repository.claimDailyCheckIn(state.config)
                .onSuccess { earned ->
                    AnalyticsTracker.logTaskEarned("CHECK_IN", earned)
                    val fmt = com.example.core.AppConstants.formatCoins(earned, state.config.coinsPerUsd)
                    _uiState.update {
                        it.copy(isBusy = false, bannerMessage = "+$fmt Leaves added!")
                    }
                    updateCountdowns()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
                }
        }
    }

    fun claimGameReward(taskType: TaskType, grossCoins: Long) {
        val state = _uiState.value
        if (state.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.claimGameReward(
                taskType = taskType,
                grossCoins = grossCoins,
                config = state.config,
                adVerified = true,
            ).onSuccess { credited ->
                AnalyticsTracker.logTaskEarned(taskType.name, credited)
                val fmt = com.example.core.AppConstants.formatCoins(credited, state.config.coinsPerUsd)
                _uiState.update {
                    it.copy(isBusy = false, bannerMessage = "+$fmt Leaves earned!")
                }
                updateCountdowns()
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
            }
        }
    }

    fun submitWithdraw(option: WithdrawOption, account: String, coins: Long) {
        val state = _uiState.value
        if (state.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.submitWithdrawRequest(
                option = option,
                accountDetails = account,
                coins = coins,
                config = state.config,
                usdtToBdtRate = state.usdtToBdtRate,
            ).onSuccess {
                AnalyticsTracker.logWithdrawRequest(option.id, coins)
                prefs.saveAccountCache(option.id, account)
                _uiState.update {
                    it.copy(isBusy = false, bannerMessage = "Withdraw request submitted!")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
            }
        }
    }

    fun updateDisplayName(newName: String) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.updateDisplayName(uid, newName)
                .onSuccess { _uiState.update { it.copy(isBusy = false, bannerMessage = "Profile updated!") } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) } }
        }
    }

    fun bindDeviceIdentity() {
        viewModelScope.launch {
            if (!com.example.data.remote.BackendApiClient.awaitConfigured(6000L)) return@launch
            val ids = com.example.core.DeviceIdentity.collect(getApplication())
            val isVpn = _uiState.value.securityReport.issues.any { it.code.equals("VPN", ignoreCase = true) }
            val payload = org.json.JSONObject()
                .put("androidId", ids.androidId)
                .put("drmId", ids.drmId)
                .put("isVpn", isVpn)
            com.example.data.remote.BackendApiClient.post("/api/device/bind", payload)
                .onSuccess { json ->
                    if (json.optBoolean("blocked", false)) {
                        _uiState.update {
                            it.copy(
                                deviceBlocked = true,
                                deviceBlockedEmailMasked = json.optString("maskedEmail", ""),
                                deviceBlockedName = json.optString("linkedName", ""),
                            )
                        }
                    }
                }
        }
    }

    fun applyReferralCode(code: String) {
        val ownCode = _uiState.value.user?.referralCode.orEmpty().trim().uppercase()
        val clean = code.trim().uppercase()
        if (ownCode.isNotEmpty() && clean == ownCode) {
            _uiState.update { it.copy(errorMessage = "You cannot use your own referral code", referralGateError = "You cannot use your own referral code") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null, referralGateError = null) }
            if (com.example.data.remote.BackendApiClient.awaitConfigured(4000L)) {
                val res = com.example.data.remote.BackendApiClient.post(
                    "/api/referral/apply",
                    org.json.JSONObject().put("code", clean),
                )
                res.onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            isBusy = false,
                            bannerMessage = "Referral code applied!",
                            referralGateError = null,
                            user = state.user?.copy(referredBy = clean, referralLocked = true, referralSkipped = false),
                        )
                    }
                }.onFailure { err ->
                    val msg = err.message ?: "Could not apply referral code."
                    _uiState.update { it.copy(isBusy = false, errorMessage = msg, referralGateError = msg) }
                }
            } else {
                val uid = currentUid ?: run {
                    _uiState.update { it.copy(isBusy = false) }
                    return@launch
                }
                repository.applyReferralCode(uid, clean, _uiState.value.config)
                    .onSuccess { _uiState.update { it.copy(isBusy = false, bannerMessage = "Referral code applied!", referralGateError = null) } }
                    .onFailure { err ->
                        val msg = err.toUserFriendlyMessage()
                        _uiState.update { it.copy(isBusy = false, errorMessage = msg, referralGateError = msg) }
                    }
            }
        }
    }

    fun skipReferralCode() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, referralGateError = null) }
            if (com.example.data.remote.BackendApiClient.awaitConfigured(4000L)) {
                com.example.data.remote.BackendApiClient.post("/api/referral/skip", org.json.JSONObject())
                    .onSuccess {
                        _uiState.update { state ->
                            state.copy(
                                isBusy = false,
                                user = state.user?.copy(referralSkipped = true, referralLocked = true),
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(isBusy = false, referralGateError = err.message ?: "Please try again.") }
                    }
            } else {
                _uiState.update { it.copy(isBusy = false, referralGateError = "Unable to connect. Please try again.") }
            }
        }
    }

    // --- Non-live Support Tickets ---

    fun refreshTickets() {
        val uid = currentUid ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTickets = true) }
            repository.fetchMyTickets(uid)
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

    fun createTicket(category: TicketCategory, subject: String, message: String, onCreated: () -> Unit = {}) {
        val user = _uiState.value.user ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, bannerMessage = null) }
            repository.createTicket(user, category, subject, message)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Ticket submitted!") }
                    refreshTickets()
                    onCreated()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
                }
        }
    }

    fun replyTicket(ticket: SupportTicket, body: String, onSent: () -> Unit = {}) {
        val user = _uiState.value.user ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.replyTicketAsUser(ticket, user.displayName, body)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Reply sent!") }
                    loadTicketMessages(ticket.id)
                    refreshTickets()
                    onSent()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
                }
        }
    }

    fun closeTicket(ticket: SupportTicket, onClosed: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.closeTicketAsUser(ticket)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Ticket closed.") }
                    refreshTickets()
                    onClosed()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = err.toUserFriendlyMessage()) }
                }
        }
    }

    fun registerFcmToken(token: String) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            repository.saveFcmToken(uid, token)
        }
    }
}
