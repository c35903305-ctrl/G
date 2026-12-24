package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.UiState
import com.example.core.signOutUser
import com.example.data.model.TaskType
import com.example.data.repository.FirestoreRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OwnerPanelScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SocialTasksScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CoinMintTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.OwnerViewModel
import com.example.ui.viewmodel.SocialTaskViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("হোম", Icons.Rounded.Home, Icons.Outlined.Home),
    SOCIAL("সোশ্যাল", Icons.Rounded.Share, Icons.Outlined.Share),
    GAMES("গেমস", Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports),
    WALLET("ওয়ালেট", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    PROFILE("প্রোফাইল", Icons.Rounded.Person, Icons.Outlined.Person),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CoinMintTheme {
                CoinMintRoot()
            }
        }
    }
}

@Composable
private fun CoinMintRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedApp(uid = uid)
        }
    }
}

@Composable
private fun AuthenticatedApp(uid: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val repo = remember(context) { FirestoreRepository(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = "main_$uid",
        factory = viewModelFactory {
            initializer { MainViewModel(uid, repo) }
        },
    )
    val socialViewModel: SocialTaskViewModel = viewModel(
        key = "social_$uid",
        factory = viewModelFactory {
            initializer { SocialTaskViewModel(uid, repo) }
        },
    )

    var activeTab by remember { mutableStateOf(AppTab.HOME) }
    var selectedGameTab by remember { mutableStateOf(TaskType.CAPTCHA) }
    var showOwnerPanel by remember { mutableStateOf(false) }

    val appConfig by mainViewModel.appConfig.collectAsStateWithLifecycle()
    val userState by mainViewModel.userState.collectAsStateWithLifecycle()
    val taskLogsState by mainViewModel.taskLogsState.collectAsStateWithLifecycle()
    val withdrawsState by mainViewModel.withdrawsState.collectAsStateWithLifecycle()
    val isBusy by mainViewModel.isBusy.collectAsStateWithLifecycle()
    val message by mainViewModel.message.collectAsStateWithLifecycle()

    val socialState by socialViewModel.state.collectAsStateWithLifecycle()
    val socialHealth by socialViewModel.healthStatus.collectAsStateWithLifecycle()
    val socialNetwork by socialViewModel.selectedNetwork.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearMessage()
        }
    }

    // Strict owner gate: OwnerPanelScreen instantiated ONLY when verified owner email matches
    if (showOwnerPanel && mainViewModel.isOwner) {
        val ownerViewModel: OwnerViewModel = viewModel(
            key = "owner_$uid",
            factory = viewModelFactory {
                initializer { OwnerViewModel(repo) }
            },
        )
        OwnerPanelScreen(
            ownerViewModel = ownerViewModel,
            config = appConfig,
            onBack = { showOwnerPanel = false },
        )
        return
    }

    val user = (userState as? UiState.Success)?.data
    val recentLogs = (taskLogsState as? UiState.Success)?.data.orEmpty()
    val myWithdraws = (withdrawsState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        AppTab.HOME -> HomeScreen(
                            user = user,
                            config = appConfig,
                            recentLogs = recentLogs,
                            isBusy = isBusy,
                            isOwner = mainViewModel.isOwner,
                            onCheckIn = {
                                mainViewModel.claimReward(
                                    taskType = TaskType.CHECK_IN,
                                    referenceId = "checkin_${com.example.core.AppConstants.todayIso()}",
                                    grossCoins = appConfig.dailyCheckInCoins,
                                    adVerified = false,
                                )
                            },
                            onNavigateToSocial = { activeTab = AppTab.SOCIAL },
                            onNavigateToGame = { game ->
                                selectedGameTab = game
                                activeTab = AppTab.GAMES
                            },
                            onNavigateToWallet = { activeTab = AppTab.WALLET },
                        )
                        AppTab.SOCIAL -> SocialTasksScreen(
                            user = user,
                            config = appConfig,
                            uiState = socialState,
                            healthStatus = socialHealth,
                            selectedNetwork = socialNetwork,
                            isApiKeyConfigured = socialViewModel.isApiKeyConfigured,
                            isOwner = mainViewModel.isOwner,
                            onSelectNetwork = { socialViewModel.selectNetwork(it) },
                            onSaveUsername = { socialHandle ->
                                mainViewModel.updateProfile(
                                    displayName = user?.displayName?.ifBlank { "CoinMint User" } ?: "CoinMint User",
                                    socialUsername = socialHandle,
                                    referralCode = null,
                                )
                            },
                            onFetchOrder = { handle -> socialViewModel.fetchNextOrder(handle, appConfig) },
                            onVerifyOrder = { order, handle ->
                                socialViewModel.verifyAndClaim(order, handle, appConfig) { msg ->
                                    mainViewModel.postMessage(msg)
                                }
                            },
                            onSkipOrder = { order, handle -> socialViewModel.skipOrder(order, handle, appConfig) },
                            onRefreshHealth = { socialViewModel.checkHealth() },
                        )
                        AppTab.GAMES -> GamesScreen(
                            user = user,
                            config = appConfig,
                            initialTab = selectedGameTab,
                            isBusy = isBusy,
                            isOwner = mainViewModel.isOwner,
                            onClaimReward = { type, refId, gross, adVerified ->
                                mainViewModel.claimReward(type, refId, gross, adVerified)
                            },
                        )
                        AppTab.WALLET -> WalletScreen(
                            user = user,
                            config = appConfig,
                            withdraws = myWithdraws,
                            isBusy = isBusy,
                            onSubmitWithdraw = { method, account, coins, onDone ->
                                mainViewModel.submitWithdraw(method, account, coins, onDone)
                            },
                        )
                        AppTab.PROFILE -> ProfileScreen(
                            user = user,
                            config = appConfig,
                            isOwner = mainViewModel.isOwner,
                            isBusy = isBusy,
                            onUpdateProfile = { name, social, ref ->
                                mainViewModel.updateProfile(name, social, ref)
                            },
                            onOpenOwnerPanel = { showOwnerPanel = true },
                            onCopyFeedback = { mainViewModel.postMessage(it) },
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            },
                        )
                    }
                }
            }
        }
    }
}
