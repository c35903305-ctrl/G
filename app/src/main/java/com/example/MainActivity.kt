package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AnalyticsTracker
import com.example.core.DashboardMode
import com.example.core.LocalStrings
import com.example.core.NotificationHelper
import com.example.core.NotificationSyncWorker
import com.example.core.ThemeMode
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.core.resolveStrings
import com.example.core.signOutUser
import com.example.data.model.NotificationCategory
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.BannedOverlay
import com.example.ui.components.ForceUpdateOverlay
import com.example.ui.components.MaintenanceOverlay
import com.example.ui.components.NotificationsSheet
import com.example.ui.components.SecurityBlockOverlay
import com.example.ui.screens.ActivitiesScreen
import com.example.ui.screens.AirdropScreen
import com.example.ui.screens.AdvertiserWalletScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ContentContestScreen
import com.example.ui.screens.ContestsScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MarketplaceAdvertiserScreen
import com.example.ui.screens.MarketplaceWorkerScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.OfferwallScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoadmapScreen
import com.example.ui.screens.SocialScreen
import com.example.ui.screens.SocialTaskPage
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.screens.WatchAdsScreen
import com.example.ui.screens.WithdrawScreen
import com.example.ui.theme.CoinMintTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.NotificationDeepLink
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val launchIntentState = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        launchIntentState.value = intent
        enableEdgeToEdge()
        setContent {
            CoinMintRoot(
                incomingIntent = launchIntentState.value,
                onIntentConsumed = { launchIntentState.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchIntentState.value = intent
    }
}

@Composable
private fun CoinMintRoot(
    incomingIntent: Intent?,
    onIntentConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vm: MainViewModel = viewModel()
    val state by vm.uiState.collectAsStateWithLifecycle()

    val strings = remember(state.language, context) { resolveStrings(state.language, context) }

    var activeUid by remember { mutableStateOf(Firebase.auth.currentUser?.uid) }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        vm.setPushEnabled(granted)
    }

    fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasPermission(context)) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun handleAuthenticated() {
        val current = Firebase.auth.currentUser
        activeUid = current?.uid
        activeUid?.let {
            AnalyticsTracker.init(context)
            AnalyticsTracker.setUserId(it)
            AnalyticsTracker.logLogin("google")
            vm.bindUserSession(it)
            NotificationSyncWorker.schedule(context)
            requestNotifPermissionIfNeeded()
            com.example.core.StartIoAdManager.preload(context)
            runCatching {
                val messaging = com.google.firebase.messaging.FirebaseMessaging.getInstance()
                messaging.subscribeToTopic(com.example.core.AppConstants.FCM_TOPIC_GLOBAL)
                messaging.token.addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) vm.registerFcmToken(token)
                }
            }
        }
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, activeUid) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && activeUid != null) {
                vm.bindDeviceIdentity()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(incomingIntent) {
        val intent = incomingIntent ?: return@LaunchedEffect
        val screen = intent.getStringExtra(NotificationHelper.EXTRA_TARGET_SCREEN).orEmpty()
        val targetId = intent.getStringExtra(NotificationHelper.EXTRA_TARGET_ID).orEmpty()
        val cat = intent.getStringExtra(NotificationHelper.EXTRA_NOTIF_CATEGORY).orEmpty()
        val title = intent.getStringExtra(NotificationHelper.EXTRA_NOTIF_TITLE).orEmpty()
        // Also support raw FCM background system notification extras
        val fcmScreen = intent.getStringExtra("targetScreen").orEmpty()
        val fcmTargetId = intent.getStringExtra("targetId").orEmpty()
        val fcmCat = intent.getStringExtra("category").orEmpty()
        val fcmTitle = intent.getStringExtra("title").orEmpty()

        val finalScreen = screen.ifBlank { fcmScreen }
        val finalId = targetId.ifBlank { fcmTargetId }
        val finalCat = cat.ifBlank { fcmCat }
        val finalTitle = title.ifBlank { fcmTitle }
        if (finalScreen.isNotBlank() || finalCat.isNotBlank() || finalTitle.isNotBlank()) {
            vm.setPendingDeepLink(
                NotificationDeepLink(
                    targetScreen = finalScreen,
                    targetId = finalId,
                    category = finalCat,
                    title = finalTitle,
                )
            )
        }
        onIntentConsumed()
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser != null) {
            handleAuthenticated()
        } else {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { handleAuthenticated() },
                onUnauthenticated = { activeUid = null },
                scope = scope,
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && activeUid != null) {
                vm.syncServerTimeAndSecurity()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CoinMintTheme(themeMode = state.themeMode) {
        CompositionLocalProvider(LocalStrings provides strings) {
            val uid = activeUid
            if (uid == null) {
                AuthScreen(
                    isLoading = authLoading,
                    errorMessage = authError,
                    themeMode = state.themeMode,
                    onToggleTheme = {
                        val next = if (state.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                        vm.setThemeMode(next)
                    },
                    onGoogleSignIn = {
                        authError = null
                        authLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                authLoading = false
                                handleAuthenticated()
                            },
                            onAuthError = { msg ->
                                authLoading = false
                                authError = msg
                            },
                            onAuthCancelled = { authLoading = false },
                            scope = scope,
                        )
                    },
                )
            } else {
                key(uid) {
                    val cfg = state.config
                    val currentVer = BuildConfig.VERSION_CODE.toLong()
                    val openUpdateUrl = {
                        val url = cfg.updateUrl.trim()
                        if (url.startsWith("http://") || url.startsWith("https://")) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        }
                    }

                    when {
                        state.deviceBlocked || state.user?.deviceBlocked == true -> com.example.ui.screens.DeviceBlockedOverlay(
                            linkedName = state.deviceBlockedName.ifBlank { state.user?.deviceBlockedName.orEmpty() },
                            maskedEmail = state.deviceBlockedEmailMasked.ifBlank { state.user?.deviceBlockedEmailMasked.orEmpty() },
                            whatsAppNumber = cfg.blockedWhatsAppNumber,
                            onBackToLogin = {
                                signOutUser(credentialManager, scope) {
                                    vm.clearSession()
                                    activeUid = null
                                }
                            },
                        )
                        state.user?.banned == true -> BannedOverlay(
                            whatsAppNumber = cfg.blockedWhatsAppNumber,
                            onSignOut = {
                                signOutUser(credentialManager, scope) {
                                    vm.clearSession()
                                    activeUid = null
                                }
                            }
                        )
                        cfg.maintenance -> MaintenanceOverlay(
                            message = cfg.maintenanceMessage,
                            onRetry = { vm.syncServerTimeAndSecurity() },
                        )
                        currentVer < cfg.minRequiredVersionCode -> ForceUpdateOverlay(
                            latestVersionName = cfg.latestVersionName,
                            message = cfg.updateMessage,
                            onUpdateClick = openUpdateUrl,
                        )
                        state.securityReport.hasBlockingIssue -> SecurityBlockOverlay(
                            report = state.securityReport,
                            onRecheck = { vm.refreshSecurityCheck() },
                        )
                        else -> UserAppShell(
                            state = state,
                            vm = vm,
                            onRequestNotifPermission = { requestNotifPermissionIfNeeded() },
                            onOpenUpdateUrl = openUpdateUrl,
                            onSignOut = {
                                signOutUser(credentialManager, scope) {
                                    vm.clearSession()
                                    activeUid = null
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

private enum class MenuSubScreen { NONE, PROFILE, SUPPORT, ACTIVITIES }
private enum class OverlayPage { NONE, NEWS, LEAFBOARD, CONTENT_CONTEST, OFFERWALL, MARKETPLACE_WORKER, WATCH_ADS, AIRDROP, ROADMAP, WITHDRAW }

private fun resolveNotificationRoute(
    targetScreen: String,
    category: String,
    title: String,
): String {
    val cleanScreen = targetScreen.trim().uppercase()
    if (cleanScreen in setOf("ADVERTISER_DASHBOARD", "ADV_DASHBOARD", "ADVERTISER_WALLET", "ADV_WALLET")) {
        return if (cleanScreen.endsWith("WALLET")) "ADVERTISER_WALLET" else "ADVERTISER_DASHBOARD"
    }
    return when (cleanScreen) {
        "HOME", "CONTESTS", "CONTENT_CONTEST", "NEWS", "EARN", "LEADERBOARD", "LEAFBOARD",
        "OFFERWALL", "MARKETPLACE_WORKER", "MARKETPLACE", "TASKS", "WATCH_ADS",
        "WALLET", "WITHDRAW", "ACTIVITIES", "PROFILE", "REFERRAL", "SUPPORT",
        "AIRDROP", "ROADMAP", "UPDATE" -> when (cleanScreen) {
            "LEAFBOARD" -> "LEADERBOARD"
            "MARKETPLACE", "TASKS" -> "MARKETPLACE_WORKER"
            "REFERRAL" -> "PROFILE"
            else -> cleanScreen
        }
        else -> {
            val advTitleHints = listOf(
                "new task submission",
                "worker requested recheck",
                "admin appeal filed",
                "chargeback",
                "escrow refunded",
                "slot reopened",
                "task paused by admin",
                "task resumed by admin",
                "task cancelled by admin",
                "submission reviewed by admin",
            )
            when {
                title.contains("deposit verified", ignoreCase = true) ||
                    title.contains("ডিপোজিট সফল", ignoreCase = true) ||
                    title.contains("ডিপোজিট যাচাই", ignoreCase = true) -> "ADVERTISER_WALLET"
                advTitleHints.any { title.contains(it, ignoreCase = true) } -> "ADVERTISER_DASHBOARD"
                category.trim().uppercase() == NotificationCategory.WITHDRAW.name -> "WALLET"
                category.trim().uppercase() == NotificationCategory.SUPPORT.name -> "SUPPORT"
                category.trim().uppercase() == NotificationCategory.UPDATE.name -> "UPDATE"
                title.contains("airdrop", ignoreCase = true) || title.contains("এয়ারড্রপ", ignoreCase = true) -> "AIRDROP"
                title.contains("roadmap", ignoreCase = true) || title.contains("রোডম্যাপ", ignoreCase = true) -> "ROADMAP"
                title.contains("offerwall", ignoreCase = true) || title.contains("অফারওয়াল", ignoreCase = true) -> "OFFERWALL"
                title.contains("contest", ignoreCase = true) || title.contains("কনটেস্ট", ignoreCase = true) -> "CONTESTS"
                title.contains("leaderboard", ignoreCase = true) || title.contains("লিডারবোর্ড", ignoreCase = true) -> "LEADERBOARD"
                title.contains("news", ignoreCase = true) || title.contains("নিউজ", ignoreCase = true) -> "NEWS"
                title.contains("adjust", ignoreCase = true) ||
                    title.contains("added", ignoreCase = true) ||
                    title.contains("deducted", ignoreCase = true) ||
                    title.contains("referral", ignoreCase = true) ||
                    title.contains("রেফার", ignoreCase = true) ||
                    title.contains("যোগ", ignoreCase = true) ||
                    title.contains("কেটে", ignoreCase = true) -> "ACTIVITIES"
                title.contains("withdraw", ignoreCase = true) ||
                    title.contains("উইথড্র", ignoreCase = true) -> "WALLET"
                title.contains("ticket", ignoreCase = true) ||
                    title.contains("support", ignoreCase = true) ||
                    title.contains("টিকিট", ignoreCase = true) -> "SUPPORT"
                else -> "HOME"
            }
        }
    }
}

@Composable
private fun UserAppShell(
    state: com.example.ui.viewmodel.MainUiState,
    vm: MainViewModel,
    onRequestNotifPermission: () -> Unit,
    onOpenUpdateUrl: () -> Unit,
    onSignOut: () -> Unit,
) {
    val strings = LocalStrings.current
    val isAdvMode = state.dashboardMode == DashboardMode.ADVERTISER
    // Worker tab order: 0=Home, 1=Contests, 2=Earn (CENTER), 3=Wallet, 4=Menu
    // Advertiser tab order: 0=Dashboard, 1=Wallet, 2=Menu (NO Contests, NO Earn)
    var currentTab by remember { mutableIntStateOf(0) }
    var menuSubScreen by remember { mutableStateOf(MenuSubScreen.NONE) }
    var overlayPage by remember { mutableStateOf(OverlayPage.NONE) }
    var socialInitialServiceId by remember { mutableStateOf<String?>(null) }
    var deepLinkTicketId by remember { mutableStateOf<String?>(null) }
    var gamesInitialGame by remember { mutableStateOf<Int?>(null) }
    var showNotifs by remember { mutableStateOf(false) }
    val snackbarHost = remember { SnackbarHostState() }
    val isExpanded = LocalConfiguration.current.screenWidthDp >= 700
    val walletTabIdx = if (isAdvMode) 1 else 3
    val menuTabIdx = if (isAdvMode) 2 else 4

    LaunchedEffect(isAdvMode) {
        val maxIdx = if (isAdvMode) 2 else 4
        if (currentTab > maxIdx) currentTab = 0
    }

    fun navigateForNotification(targetScreen: String, targetId: String, category: String, title: String) {
        overlayPage = OverlayPage.NONE
        when (resolveNotificationRoute(targetScreen, category, title)) {
            "HOME" -> {
                menuSubScreen = MenuSubScreen.NONE
                currentTab = 0
            }
            "CONTESTS" -> {
                menuSubScreen = MenuSubScreen.NONE
                if (isAdvMode) {
                    vm.setDashboardMode(DashboardMode.WORKER)
                    currentTab = 1
                } else {
                    currentTab = 1
                }
            }
            "CONTENT_CONTEST" -> {
                if (isAdvMode) vm.setDashboardMode(DashboardMode.WORKER)
                currentTab = 1
                overlayPage = OverlayPage.CONTENT_CONTEST
            }
            "NEWS" -> {
                overlayPage = OverlayPage.NEWS
            }
            "LEADERBOARD" -> {
                overlayPage = OverlayPage.LEAFBOARD
            }
            "EARN" -> {
                menuSubScreen = MenuSubScreen.NONE
                if (isAdvMode) vm.setDashboardMode(DashboardMode.WORKER)
                currentTab = 2
            }
            "OFFERWALL" -> {
                if (isAdvMode) vm.setDashboardMode(DashboardMode.WORKER)
                overlayPage = OverlayPage.OFFERWALL
            }
            "MARKETPLACE_WORKER" -> {
                if (isAdvMode) vm.setDashboardMode(DashboardMode.WORKER)
                overlayPage = OverlayPage.MARKETPLACE_WORKER
            }
            "WATCH_ADS" -> {
                if (isAdvMode) vm.setDashboardMode(DashboardMode.WORKER)
                overlayPage = OverlayPage.WATCH_ADS
            }
            "AIRDROP" -> overlayPage = OverlayPage.AIRDROP
            "ROADMAP" -> overlayPage = OverlayPage.ROADMAP
            "WALLET" -> {
                menuSubScreen = MenuSubScreen.NONE
                currentTab = walletTabIdx
            }
            "WITHDRAW" -> {
                if (isAdvMode) vm.setDashboardMode(DashboardMode.WORKER)
                overlayPage = OverlayPage.WITHDRAW
            }
            "ACTIVITIES" -> {
                currentTab = menuTabIdx
                menuSubScreen = MenuSubScreen.ACTIVITIES
            }
            "PROFILE" -> {
                currentTab = menuTabIdx
                menuSubScreen = MenuSubScreen.PROFILE
            }
            "SUPPORT" -> {
                currentTab = menuTabIdx
                menuSubScreen = MenuSubScreen.SUPPORT
                deepLinkTicketId = targetId.takeIf { it.isNotBlank() }
                vm.refreshTickets()
            }
            "ADVERTISER_DASHBOARD" -> {
                menuSubScreen = MenuSubScreen.NONE
                vm.setDashboardMode(DashboardMode.ADVERTISER)
                currentTab = 0
            }
            "ADVERTISER_WALLET" -> {
                menuSubScreen = MenuSubScreen.NONE
                vm.setDashboardMode(DashboardMode.ADVERTISER)
                currentTab = 1
            }
            "UPDATE" -> onOpenUpdateUrl()
        }
    }

    LaunchedEffect(state.pendingDeepLink, state.user?.userId) {
        val dl = state.pendingDeepLink ?: return@LaunchedEffect
        if (state.user == null) return@LaunchedEffect
        navigateForNotification(dl.targetScreen, dl.targetId, dl.category, dl.title)
        vm.consumeDeepLink()
    }

    val navItems = if (isAdvMode) {
        listOf(
            Triple(if (strings.isBengali) "ড্যাশবোর্ড" else "Dashboard", Icons.Filled.Campaign, "nav_adv_dashboard"),
            Triple(if (strings.isBengali) "ওয়ালেট" else "Wallet", Icons.Filled.AccountBalanceWallet, "nav_adv_wallet"),
            Triple(if (strings.isBengali) "মেনু" else strings.navMenu, Icons.Filled.Menu, "nav_menu"),
        )
    } else {
        listOf(
            Triple(strings.navHome, Icons.Filled.Home, "nav_home"),
            Triple(strings.navContests, Icons.Filled.WorkspacePremium, "nav_contests"),
            Triple(strings.navEarn, Icons.Filled.MonetizationOn, "nav_earn"),
            Triple(strings.navWallet, Icons.Filled.AccountBalanceWallet, "nav_wallet"),
            Triple(strings.navMenu, Icons.Filled.Menu, "nav_menu"),
        )
    }

    LaunchedEffect(state.bannerMessage, state.errorMessage) {
        state.bannerMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
        state.errorMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
    }

    LaunchedEffect(currentTab, overlayPage, menuSubScreen, isAdvMode) {
        val screenName = when {
            overlayPage != OverlayPage.NONE -> overlayPage.name
            currentTab == menuTabIdx && menuSubScreen != MenuSubScreen.NONE -> "MENU_${menuSubScreen.name}"
            isAdvMode -> when (currentTab) {
                0 -> "ADVERTISER_DASHBOARD"
                1 -> "ADVERTISER_WALLET"
                else -> "ADVERTISER_MENU"
            }
            else -> when (currentTab) {
                0 -> "HOME"
                1 -> "CONTESTS"
                2 -> "EARN"
                3 -> "WALLET"
                else -> "MENU"
            }
        }
        AnalyticsTracker.logScreen(screenName)
    }

    val menuContent: @Composable () -> Unit = {
        when (menuSubScreen) {
            MenuSubScreen.PROFILE -> {
                BackHandler { menuSubScreen = MenuSubScreen.NONE }
                androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
                    SubScreenTopBar(
                        title = strings.profileTitle,
                        onBack = { menuSubScreen = MenuSubScreen.NONE },
                        backTag = "profile_back_to_menu",
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        ProfileScreen(
                            state = state,
                            onSetTheme = vm::setThemeMode,
                            onSetLanguage = vm::setLanguage,
                            onTogglePush = { enabled ->
                                if (enabled) onRequestNotifPermission()
                                vm.setPushEnabled(enabled)
                            },
                            onRecheckSecurity = vm::refreshSecurityCheck,
                            onUpdateName = vm::updateDisplayName,
                            onApplyReferral = vm::applyReferralCode,
                            onSignOut = onSignOut,
                        )
                    }
                }
            }
            MenuSubScreen.ACTIVITIES -> {
                BackHandler { menuSubScreen = MenuSubScreen.NONE }
                androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
                    SubScreenTopBar(
                        title = if (strings.isBengali) "কার্যক্রম" else "Activities",
                        onBack = { menuSubScreen = MenuSubScreen.NONE },
                        backTag = "activities_back_to_menu",
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        ActivitiesScreen(state = state)
                    }
                }
            }
            MenuSubScreen.SUPPORT -> {
                BackHandler { menuSubScreen = MenuSubScreen.NONE }
                androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
                    SubScreenTopBar(
                        title = strings.supportTitle,
                        onBack = { menuSubScreen = MenuSubScreen.NONE },
                        backTag = "support_back_to_menu",
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        SupportScreen(
                            state = state,
                            initialTicketId = deepLinkTicketId,
                            onClearInitialTicketId = { deepLinkTicketId = null },
                            onRefreshTickets = vm::refreshTickets,
                            onCreateTicket = vm::createTicket,
                            onOpenTicket = vm::loadTicketMessages,
                            onReplyTicket = vm::replyTicket,
                            onCloseTicket = vm::closeTicket,
                        )
                    }
                }
            }
            MenuSubScreen.NONE -> MenuScreen(
                state = state,
                onOpenProfile = { menuSubScreen = MenuSubScreen.PROFILE },
                onOpenActivities = { menuSubScreen = MenuSubScreen.ACTIVITIES },
                onOpenNews = { overlayPage = OverlayPage.NEWS },
                onOpenContests = {
                    if (isAdvMode) vm.setDashboardMode(DashboardMode.WORKER)
                    currentTab = 1
                },
                onOpenSupport = { menuSubScreen = MenuSubScreen.SUPPORT },
                onOpenLeaderboard = { overlayPage = OverlayPage.LEAFBOARD },
                onOpenWallet = {
                    menuSubScreen = MenuSubScreen.NONE
                    currentTab = walletTabIdx
                },
                onOpenNotifications = { showNotifs = true },
                onOpenAirdrop = { overlayPage = OverlayPage.AIRDROP },
                onOpenRoadmap = { overlayPage = OverlayPage.ROADMAP },
                onSetTheme = vm::setThemeMode,
                onSetLanguage = vm::setLanguage,
                onSetDashboardMode = { mode ->
                    vm.setDashboardMode(mode)
                    overlayPage = OverlayPage.NONE
                    menuSubScreen = MenuSubScreen.NONE
                    currentTab = 0
                },
                onSignOut = onSignOut,
            )
        }
    }

    AmbientGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            snackbarHost = { SnackbarHost(snackbarHost) },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            val isCenterEarn = !isAdvMode && idx == 2
                            val isSelected = currentTab == idx
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    overlayPage = OverlayPage.NONE
                                    if (idx != menuTabIdx) menuSubScreen = MenuSubScreen.NONE
                                    currentTab = idx
                                },
                                icon = {
                                    if (isCenterEarn) {
                                        Box(
                                            modifier = Modifier
                                                .offset(y = (-2).dp)
                                                .size(44.dp)
                                                .shadow(
                                                    elevation = if (isSelected) 10.dp else 6.dp,
                                                    shape = CircleShape,
                                                    spotColor = Color(0xFF176B45),
                                                )
                                                .background(
                                                    brush = Brush.linearGradient(
                                                        colors = if (isSelected) {
                                                            listOf(Color(0xFF176B45), Color(0xFF32A875))
                                                        } else {
                                                            listOf(Color(0xFF103D2B), Color(0xFF176B45))
                                                        }
                                                    ),
                                                    shape = CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = label,
                                                tint = Color(0xFFF3D9A4),
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    } else {
                                        Icon(icon, contentDescription = label)
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        fontWeight = if (isCenterEarn || isSelected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                modifier = Modifier.testTag(tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            val isHomeHeroVisible = overlayPage == OverlayPage.NONE && !isAdvMode && currentTab == 0
            val layoutDir = LocalLayoutDirection.current
            val view = LocalView.current
            val appIsDark = state.themeMode == ThemeMode.DARK || (state.themeMode == ThemeMode.SYSTEM && androidx.compose.foundation.isSystemInDarkTheme())
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window
                    if (window != null) {
                        val isRoadmapVisible = overlayPage == OverlayPage.ROADMAP
                        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
                            if (isHomeHeroVisible || isRoadmapVisible) false else !appIsDark
                    }
                }
            }
            val contentModifier = if (isHomeHeroVisible) {
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = innerPadding.calculateStartPadding(layoutDir),
                        end = innerPadding.calculateEndPadding(layoutDir),
                        bottom = innerPadding.calculateBottomPadding(),
                    )
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            }
            Row(modifier = contentModifier) {
                if (isExpanded) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            NavigationRailItem(
                                selected = currentTab == idx,
                                onClick = {
                                    overlayPage = OverlayPage.NONE
                                    if (idx != menuTabIdx) menuSubScreen = MenuSubScreen.NONE
                                    currentTab = idx
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tag),
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (overlayPage) {
                        OverlayPage.NEWS -> NewsScreen(
                            state = state,
                            onMarkNewsRead = vm::markNewsRead,
                            onBack = { overlayPage = OverlayPage.NONE },
                        )
                        OverlayPage.LEAFBOARD -> {
                            BackHandler { overlayPage = OverlayPage.NONE }
                            LeaderboardScreen(
                                state = state,
                                onBack = { overlayPage = OverlayPage.NONE },
                                showBackButton = true,
                            )
                        }
                        OverlayPage.CONTENT_CONTEST -> ContentContestScreen(
                            state = state,
                            onBack = { overlayPage = OverlayPage.NONE },
                            onSubmit = { platform, profileUrl, videoUrl, note, onOk ->
                                vm.submitContentCreation(platform, profileUrl, videoUrl, note, onOk)
                            },
                        )
                        OverlayPage.OFFERWALL -> OfferwallScreen(
                            onBack = { overlayPage = OverlayPage.NONE },
                        )
                        OverlayPage.MARKETPLACE_WORKER -> MarketplaceWorkerScreen(
                            onBack = { overlayPage = OverlayPage.NONE },
                            workerUrl = state.config.workerUrl,
                        )
                        OverlayPage.WATCH_ADS -> WatchAdsScreen(
                            onBack = { overlayPage = OverlayPage.NONE },
                        )
                        OverlayPage.AIRDROP -> AirdropScreen(
                            onViewRoadmap = { overlayPage = OverlayPage.ROADMAP },
                            onBack = { overlayPage = OverlayPage.NONE },
                        )
                        OverlayPage.ROADMAP -> RoadmapScreen(
                            onBack = { overlayPage = OverlayPage.NONE },
                        )
                        OverlayPage.WITHDRAW -> WithdrawScreen(
                            state = state,
                            getSavedAccount = vm::getSavedAccount,
                            onSubmitWithdraw = vm::submitWithdraw,
                            onOpenSupport = {
                                overlayPage = OverlayPage.NONE
                                currentTab = menuTabIdx
                                menuSubScreen = MenuSubScreen.SUPPORT
                                vm.refreshTickets()
                            },
                            onBack = { overlayPage = OverlayPage.NONE },
                        )
                        OverlayPage.NONE -> if (isAdvMode) {
                            when (currentTab) {
                                0 -> MarketplaceAdvertiserScreen(
                                    onOpenAdvertiserWallet = { currentTab = 1 },
                                    workerUrl = state.config.workerUrl,
                                )
                                1 -> AdvertiserWalletScreen(
                                    state = state,
                                    onRefreshRate = vm::refreshRateNow,
                                    onOpenSupport = {
                                        currentTab = menuTabIdx
                                        menuSubScreen = MenuSubScreen.SUPPORT
                                        vm.refreshTickets()
                                    },
                                )
                                else -> menuContent()
                            }
                        } else {
                            when (currentTab) {
                                0 -> HomeScreen(
                                    state = state,
                                    onToggleTheme = {
                                        val next = if (state.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                                        vm.setThemeMode(next)
                                    },
                                    onOpenNotifications = { showNotifs = true },
                                    onOpenNews = { overlayPage = OverlayPage.NEWS },
                                    onOpenLeaderboard = { overlayPage = OverlayPage.LEAFBOARD },
                                    onOpenProfile = {
                                        currentTab = 4
                                        menuSubScreen = MenuSubScreen.PROFILE
                                    },
                                    onNavigateToEarn = { currentTab = 2 },
                                    onNavigateToWithdraw = { currentTab = 3 },
                                    onOpenOfferwall = { overlayPage = OverlayPage.OFFERWALL },
                                    onOpenMarketplace = { overlayPage = OverlayPage.MARKETPLACE_WORKER },
                                    onOpenRoadmap = { overlayPage = OverlayPage.ROADMAP },
                                )
                                1 -> ContestsScreen(
                                    state = state,
                                    onOpenFullLeafboard = { overlayPage = OverlayPage.LEAFBOARD },
                                    onOpenContentContest = { overlayPage = OverlayPage.CONTENT_CONTEST },
                                )
                                2 -> GamesScreen(
                                    state = state,
                                    initialGameIndex = gamesInitialGame,
                                    onClearInitialGame = { gamesInitialGame = null },
                                    onClaimCheckIn = vm::claimDailyCheckIn,
                                    onAdFinished = vm::markAdFinished,
                                    onClaimReward = vm::claimGameReward,
                                    onOpenOfferwall = { overlayPage = OverlayPage.OFFERWALL },
                                    onOpenReferMarketplace = { overlayPage = OverlayPage.MARKETPLACE_WORKER },
                                    onOpenWatchAds = { overlayPage = OverlayPage.WATCH_ADS },
                                )
                                3 -> WalletScreen(
                                    state = state,
                                    onRefreshRate = vm::refreshRateNow,
                                    onOpenWithdrawPage = { overlayPage = OverlayPage.WITHDRAW },
                                )
                                else -> menuContent()
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotifs) {
        NotificationsSheet(
            notifications = state.notifications,
            onNotificationClick = { item ->
                vm.markNotificationRead(item)
                showNotifs = false
                navigateForNotification(
                    targetScreen = item.targetScreen,
                    targetId = item.targetId,
                    category = item.category,
                    title = item.title,
                )
            },
            onMarkAllRead = vm::markAllNotificationsRead,
            onDismiss = { showNotifs = false },
        )
    }

    val u = state.user
    val showReferralGate = u != null &&
        !state.isLoadingProfile &&
        !u.referralLocked &&
        !u.referralSkipped &&
        u.referredBy.isBlank()
    if (showReferralGate) {
        com.example.ui.screens.ReferralCodeGateDialog(
            ownCode = u.referralCode,
            isBusy = state.isBusy,
            errorMessage = state.referralGateError,
            onApply = vm::applyReferralCode,
            onSkip = vm::skipReferralCode,
        )
    }

    val cfg = state.config
    if (BuildConfig.VERSION_CODE.toLong() < cfg.latestVersionCode && !state.optionalUpdateDismissed) {
        AlertDialog(
            onDismissRequest = vm::dismissOptionalUpdate,
            title = { Text("${strings.updateAvailableTitle} (v${cfg.latestVersionName})") },
            text = { Text(cfg.updateMessage) },
            confirmButton = {
                Button(onClick = onOpenUpdateUrl) { Text(strings.updateNowBtn) }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissOptionalUpdate) { Text(strings.laterBtn) }
            },
        )
    }
}

@Composable
private fun SubScreenTopBar(
    title: String,
    onBack: () -> Unit,
    backTag: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag(backTag),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
