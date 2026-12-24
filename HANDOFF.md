# CoinMint — Project Handoff & Continuation Guide

> **Safety Note:** This file contains NO API keys, tokens, or secrets. Never commit `local.properties` or private API keys to GitHub.

## 1. Project Identity
- **App Name:** `CoinMint`
- **Namespace:** `com.example`
- **Application ID:** `com.aistudio.coinmint.qxrkmz`
- **Single Verified Owner:** `animeordinary98@gmail.com` (`email_verified == true` enforced in both app and `firestore.rules`)
- **Language:** Kotlin + Jetpack Compose + Material 3 (glossy/glassy dark obsidian & pearl-ice light theme)
- **Built Debug APK Copies:**
  - `APK/CoinMint-User-debug.apk` (also `APK/CoinMint-debug.apk`) — pure User App (`:app`, zero Admin code)
  - `APK/CoinMint-Admin-debug.apk` — standalone Admin App (`:admin`, own launcher & `MainActivity`)
- **Theme:** **Graphite × Platinum × Emerald** (default Light Mode `#F6F7F3` / `#FFFFFF` / `#EEF1EB` / `#176B4D` / `#10543C` / `#E3F0E7` / `#C5A46D` / `#18211B` / `#6D786F` + harmonious Dark Mode)
- **Push Notifications:** Real Android system status-bar/heads-up notifications (`POST_NOTIFICATIONS` + `NotificationHelper` + channels) triggered by real-time Firestore listeners in both User and Admin apps. Note: app-killed server-side FCM requires a separate backend/Cloud Function.
- **SecurityGuard Ad-Blocker Fix:** Eliminated DNS-timeout false positives; only flags explicit Private DNS adblock hostnames, `/etc/hosts` sinkholes, or DNS resolving strictly to `0.0.0.0`/`127.0.0.1`/`::1`.

## 2. Backend & Firebase Architecture
- **Auth:** Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` / `GetGoogleIdOption`). **NO** anonymous auth or email/password auth.
- **Firestore:** Uses the **named database** defined in `R.string.firestore_database_id` (`app/src/main/res/values/firebase_applet_config.xml`) — always call `FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))`.
- **Important if Remixing to a New Google Account:** A remixed project may reset `app/google-services.json` with a placeholder project ID. Ask the agent to re-provision Firebase (`ProvisionFirebase` / `DeployRules`) and verify SHA-1 + Google Sign-In if auth or Firestore fails on the new account.
- **Rules & Schema:** `/firestore.rules` + `/firebase-blueprint.json` + `/firestore.test.js` (3/3 test suites pass on Firestore Emulator port `8085`).

## 3. Feature Summary (Current v2 State)
- **Removed permanently:** PR.SOCIAL social tasks, PayPal withdrawals.
- **Minimal Login (`AuthScreen.kt`):** Clean glossy screen with theme toggle + Google Sign-In button only.
- **Isolated Admin (`admin/AdminActivity.kt`):** Separate Activity (`taskAffinity="com.aistudio.coinmint.admin"`, `exported="false"`). Verified owner `animeordinary98@gmail.com` is routed straight to `AdminActivity` and `MainActivity` calls `finish()`. Regular user sessions never load Admin UI/ViewModels/listeners.
- **Theme & Language:** Persistent Dark/Light/System toggle (`AppPreferences.kt`) and `AUTO` (detects country `BD` / lang `bn` → Bengali, else English) + manual `বাংলা` / `English` (`AppStrings.kt`).
- **Server-Time Daily Check-In:** Enforced strictly by Firestore server time (`existing().lastCheckInAt.date() < request.time.date()`) + `ServerTimeProvider` (HTTP `Date` header + `SystemClock.elapsedRealtime()`). Phone clock edits cannot bypass check-in.
- **Cooldown & Per-Game Limits:** Cooldown starts immediately after every `RewardedAdGateDialog` finishes (`markAdFinished()`), backed by monotonic `elapsedRealtime` + UTC timestamp + Firestore `lastTaskAt`. Separate daily limits for `captchaToday`, `quizToday`, `scratchToday`, `spinToday`.
- **Live USDT → BDT Rate:** `ExchangeRateRepository` polls CoinGecko every 60s (with OpenER fallback and owner's `usdToBdtRate` fallback).
- **Dynamic Withdraw Coins & Networks:** Owner adds/edits/toggles/deletes options in `AdminSettingsTab` (defaults: bKash, Nagad, USDT TRC20, USDT BEP20, TRX TRC20; PayPal blocked). User's address/phone auto-saves to `users/{uid}.savedAccounts` + local `AppPreferences`.
- **Support Tickets (non-live):** User creates ticket (`category`, `subject`, `message`), refreshes thread, replies. Admin replies & closes, sending an individual user notification.
- **Notifications:** Global (`/globalNotifications`), Individual (`/users/{uid}/notifications`), Owner alerts (`/ownerNotifications` with unread bell badge for new withdraws, tickets, and security flags).
- **Security Checks (`SecurityGuard.kt`):** Zero dangerous permissions — detects VPN (`TRANSPORT_VPN` + `tun`/`ppp`/`wg`), Ad Blocker (Private DNS keywords + DNS sinkhole probe), Root (`su` paths / `test-keys` / root packages), App Mod/Tamper (package + debuggable release check), and Clock Tamper. Admin toggles enforcement flags in `appConfig/public`.
- **Maintenance & Version Control:** Blocking full-screen `MaintenanceOverlay`, `ForceUpdateOverlay` (`BuildConfig.VERSION_CODE < minRequiredVersionCode`), and optional update dialog (`latestVersionCode`).

## 4. Key File Map
- `app/src/main/java/com/example/MainActivity.kt` — User shell, auth gating, blocking overlays, owner redirect to `AdminActivity`.
- `app/src/main/java/com/example/core/` — `Constants.kt`, `ProfitCalculator.kt`, `AppPreferences.kt`, `AppStrings.kt`, `ServerTimeProvider.kt`, `SecurityGuard.kt`, `GoogleAuthHelper.kt`, `FirestoreErrorHandler.kt`.
- `app/src/main/java/com/example/data/model/Models.kt` — All `@Keep` Firestore models & `WithdrawOption`.
- `app/src/main/java/com/example/data/remote/ExchangeRateApi.kt` — 60s USDT→BDT Retrofit API.
- `app/src/main/java/com/example/data/repository/FirestoreRepository.kt` — Named Firestore repo.
- `app/src/main/java/com/example/ui/theme/` — `Color.kt`, `Theme.kt`.
- `app/src/main/java/com/example/ui/components/CommonComponents.kt` — `AmbientGlassBackground`, `GlassCard`, `RewardedAdGateDialog`, overlays, `NotificationsSheet`.
- `app/src/main/java/com/example/ui/screens/` — `AuthScreen.kt`, `HomeScreen.kt`, `GamesScreen.kt`, `WalletScreen.kt`, `SupportScreen.kt`, `ProfileScreen.kt`.
- `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` — User app state & timers.
- `app/src/main/java/com/example/admin/` — `AdminActivity.kt`, `AdminViewModel.kt`, `AdminPanelScreen.kt`, `AdminSettingsTab.kt`.

## 5. Non-Negotiable Rules for Continuation
1. Keep `applicationId = "com.aistudio.coinmint.qxrkmz"` and `namespace = "com.example"`.
2. Never add product flavors, never change Gradle output paths, never touch `signingConfigs` or `debug.keystore`.
3. Never use `signInAnonymously()`, `Firebase.firestore`, PR.SOCIAL, or PayPal.
4. Always keep owner lock strictly checking `email == 'animeordinary98@gmail.com' && email_verified == true`.
5. Keep user-facing replies in clear, friendly **Bengali** when the user writes in Bengali.
6. After building, update `APK/CoinMint-debug.apk` if requested (`./gradlew :app:assembleDebug && cp app/build/outputs/apk/debug/app-debug.apk APK/CoinMint-debug.apk`).

## 6. Copy-Paste Continuation Prompt (for a new Google account / chat)

```text
আগে HANDOFF.md, metadata.json এবং firestore.rules ফাইলগুলো পড়ে নাও। এটা আমার CoinMint Android অ্যাপ (Kotlin + Jetpack Compose + Firebase Firestore)। আমার owner email: animeordinary98@gmail.com। Social task/PR.SOCIAL এবং PayPal সম্পূর্ণ বাদ থাকবে। Admin আলাদা AdminActivity-তে আছে। আগের কোনো ফিচার বা security rule নষ্ট না করে, এবং যদি এটি একটি নতুন/remixed প্রজেক্ট হয় তবে google-services.json চেক করে প্রয়োজনে Firebase/Rules সেটআপ ঠিক করে আমার পরবর্তী বাগ বা পরিবর্তনের কাজগুলো করো।
```
