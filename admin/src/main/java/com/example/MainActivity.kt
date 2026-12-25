package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.admin.AdminPanelScreen
import com.example.admin.AdminViewModel
import com.example.core.AppConstants
import com.example.core.NotificationHelper
import com.example.core.NotificationSyncWorker
import com.example.core.ThemeMode
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.core.signOutUser
import com.example.ui.components.AmbientGlassBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.isAppDarkTheme
import com.example.ui.theme.CoinMintTheme
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AdminRoot()
        }
    }
}

@Composable
private fun AdminRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vm: AdminViewModel = viewModel()
    val state by vm.uiState.collectAsStateWithLifecycle()

    var signedInEmail by remember { mutableStateOf(Firebase.auth.currentUser?.email) }
    var isOwner by remember { mutableStateOf(vm.isAuthorizedOwner()) }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    fun onAuthChanged() {
        val u = Firebase.auth.currentUser
        signedInEmail = u?.email
        isOwner = vm.isAuthorizedOwner()
        if (isOwner) {
            vm.bindOwnerSession()
            NotificationSyncWorker.schedule(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasPermission(context)) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            runCatching {
                com.google.firebase.messaging.FirebaseMessaging.getInstance()
                    .subscribeToTopic(AppConstants.FCM_TOPIC_ADMIN)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser != null) {
            onAuthChanged()
        } else {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { onAuthChanged() },
                onUnauthenticated = { onAuthChanged() },
                scope = scope,
            )
        }
    }

    CoinMintTheme(themeMode = state.themeMode) {
        when {
            signedInEmail == null -> AdminSignInScreen(
                isLoading = authLoading,
                errorMessage = authError,
                onToggleTheme = vm::toggleTheme,
                onSignIn = {
                    authError = null
                    authLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            authLoading = false
                            onAuthChanged()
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
            !isOwner -> AmbientGlassBackground {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    GlassCard(contentPadding = PaddingValues(28.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("Owner Access Only", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Signed in as $signedInEmail.\nOnly ${AppConstants.OWNER_EMAIL} can access Leaf Rewards Admin.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(18.dp))
                            OutlinedButton(
                                onClick = {
                                    signOutUser(credentialManager, scope) {
                                        vm.clearSession()
                                        onAuthChanged()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }
            else -> AdminPanelScreen(
                state = state,
                vm = vm,
                onSignOut = {
                    signOutUser(credentialManager, scope) {
                        vm.clearSession()
                        onAuthChanged()
                    }
                },
            )
        }
    }
}

@Composable
private fun AdminSignInScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onToggleTheme: () -> Unit,
    onSignIn: () -> Unit,
) {
    val isDark = isAppDarkTheme()
    AmbientGlassBackground {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            IconButton(onClick = onToggleTheme, modifier = Modifier.align(Alignment.TopEnd).padding(top = 12.dp)) {
                Icon(if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode, contentDescription = "Theme")
            }
            Column(
                modifier = Modifier.widthIn(max = 400.dp).align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(EmeraldPrimary, GoldAccent))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("Leaf Rewards Admin", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Standalone Owner Console",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                    if (!errorMessage.isNullOrBlank()) {
                        Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
                    }
                    Button(
                        onClick = onSignIn,
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("admin_google_sign_in_btn"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text("Signing in...")
                        } else {
                            Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Sign in as Owner")
                        }
                    }
                }
            }
        }
    }
}
