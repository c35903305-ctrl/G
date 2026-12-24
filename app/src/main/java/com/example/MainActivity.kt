package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Games
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.LocalStrings
import com.example.core.NotificationHelper
import com.example.core.ThemeMode
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.core.resolveStrings
import com.example.core.signOutUser
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.BannedOverlay
import com.example.ui.components.ForceUpdateOverlay
import com.example.ui.components.MaintenanceOverlay
import com.example.ui.components.NotificationsSheet
import com.example.ui.components.SecurityBlockOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CoinMintTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CoinMintRoot()
        }
    }
}

@Composable
private fun CoinMintRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vm: MainViewModel = viewModel()
    val state by vm.uiState.collectAsStateWithLifecycle()

    val strings = remember(state.language) { resolveStrings(state.language) }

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
            vm.bindUserSession(it)
            requestNotifPermissionIfNeeded()
        }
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
                        state.user?.banned == true -> BannedOverlay(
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

@Composable
private fun UserAppShell(
    state: com.example.ui.viewmodel.MainUiState,
    vm: MainViewModel,
    onRequestNotifPermission: () -> Unit,
    onOpenUpdateUrl: () -> Unit,
    onSignOut: () -> Unit,
) {
    val strings = LocalStrings.current
    var currentTab by remember { mutableIntStateOf(0) }
    var gamesInitialTab by remember { mutableIntStateOf(0) }
    var showNotifs by remember { mutableStateOf(false) }
    val snackbarHost = remember { SnackbarHostState() }
    val isExpanded = LocalConfiguration.current.screenWidthDp >= 700

    val navItems = listOf(
        Triple(strings.navHome, Icons.Filled.Home, "nav_home"),
        Triple(strings.navGames, Icons.Filled.Games, "nav_games"),
        Triple(strings.navWallet, Icons.Filled.AccountBalanceWallet, "nav_wallet"),
        Triple(strings.navSupport, Icons.Filled.SupportAgent, "nav_support"),
        Triple(strings.navProfile, Icons.Filled.Person, "nav_profile"),
    )

    LaunchedEffect(state.bannerMessage, state.errorMessage) {
        state.bannerMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
        state.errorMessage?.let { snackbarHost.showSnackbar(it); vm.clearMessages() }
    }

    AmbientGlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHost) },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            NavigationBarItem(
                                selected = currentTab == idx,
                                onClick = { currentTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(tag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isExpanded) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            NavigationRailItem(
                                selected = currentTab == idx,
                                onClick = { currentTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tag),
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        0 -> HomeScreen(
                            state = state,
                            onToggleTheme = {
                                val next = if (state.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                                vm.setThemeMode(next)
                            },
                            onOpenNotifications = { showNotifs = true },
                            onClaimCheckIn = vm::claimDailyCheckIn,
                            onNavigateToGames = { gameTab ->
                                gamesInitialTab = gameTab
                                currentTab = 1
                            },
                        )
                        1 -> GamesScreen(
                            state = state,
                            initialTab = gamesInitialTab,
                            onAdFinished = vm::markAdFinished,
                            onClaimReward = vm::claimGameReward,
                        )
                        2 -> WalletScreen(
                            state = state,
                            getSavedAccount = vm::getSavedAccount,
                            onRefreshRate = vm::refreshRateNow,
                            onSubmitWithdraw = vm::submitWithdraw,
                        )
                        3 -> SupportScreen(
                            state = state,
                            onRefreshTickets = vm::refreshTickets,
                            onCreateTicket = vm::createTicket,
                            onOpenTicket = vm::loadTicketMessages,
                            onReplyTicket = vm::replyTicket,
                        )
                        else -> ProfileScreen(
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
        }
    }

    if (showNotifs) {
        NotificationsSheet(
            notifications = state.notifications,
            onMarkRead = vm::markNotificationRead,
            onMarkAllRead = vm::markAllNotificationsRead,
            onDismiss = { showNotifs = false },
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
