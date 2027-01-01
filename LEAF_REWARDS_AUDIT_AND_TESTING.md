# Leaf Rewards — Full Technical, Security, Architecture & Testing Audit

**Version Covered:** User App `v2.18` (`versionCode 29`, `com.aistudio.coinmint.qxrkmz`) • Admin App `v3.11-admin` (`versionCode 22`, `com.aistudio.coinmint.admin`) • Cloudflare Worker (`cloudflare-worker/src/index.js`) • Firestore Security Rules (`firestore.rules`)  
**Prepared For:** Pre-launch QA, Security Hardening, and Owner Verification  
**Owner Account:** `animeordinary98@gmail.com`  
**Primary Ad SDK:** Start.io `com.startapp:inapp-sdk:6.0.0` (App ID `211422730`, Rewarded Video only)

---

## 0. Executive Summary & Launch Readiness Verdict

| Area | Status | Verdict |
|---|---|---|
| Core User Flows (UI, UX, Navigation, Copy) | Production Polished | Ready for testing |
| Admin Panel User Controls (Ban, Unflag, Balance) | Fixed via Worker Admin SDK | Ready after Worker deploy |
| Start.io Rewarded Ads (`211422730`) | Fixed (eager init, callback wait, `findActivity()`, preload) | Verify fill rate on real device |
| MFS Deposit (bKash / Nagad Auto SMS + TrxID) | Strong duplicate & amount-mismatch checks; reload button removed | Ready for testing |
| Marketplace (Worker/Advertiser/Escrow/Chargeback) | Transactional backend logic | Ready for testing |
| Offerwall.gg S2S Postback | HMAC-SHA256 + timing-safe compare + idempotency | Good (test live reversal too) |
| **Firestore Client Rules (Tier 2b/2c/2g)** | **CRITICAL RISK** | **MUST tighten before mass public launch** |
| **Watch Ads Server Verification** | **HIGH RISK** | **Client-trusted `adCompleted` (no S2S callback)** |
| **APK Build Type (`assembleDebug`, no R8)** | **HIGH RISK** | **Switch to signed Release + R8 before public rollout** |

### Pre-Launch Mandatory Checklist (Deploy Order)
1. **Deploy updated `cloudflare-worker/src/index.js`** to Cloudflare Workers (`https://leaf-rewards-backend.neazmahmoud2.workers.dev/`). Required for `/api/admin/user/ban`, `/api/admin/user/risk-flag`, `/api/admin/user/adjust-balance`, and forced `STARTIO` config on `/api/ads/watch-status`.
2. **Deploy updated `firestore.rules`** in Firebase Console → Firestore Database → Rules. (Better yet: apply the hardened Tier 2 lockdown described in Section 3.1 below before announcing publicly.)
3. **Verify secrets in Cloudflare Worker:** `OFFERWALL_GG_POSTBACK_SECRET`, `OFFERWALL_GG_PUBLIC_KEY`, Firebase Service Account JSON credentials, `IMGBB` / upload keys, Binance / CryptAPI secrets (if enabled).
4. **Install latest APKs on real Android phone (not emulator):**
   - `APK/LeafRewards-User-v2.18.apk`
   - `APK/LeafRewards-Admin-v3.11.apk`
5. **Confirm Start.io Account `211422730` status:** Ensure the app package `com.aistudio.coinmint.qxrkmz` is added and active in the Start.io dashboard (new apps often return No Fill for several hours or outside targeted GEOs).

---

## 1. System Architecture & Tech Stack

```
┌────────────────────────────┐        ┌────────────────────────────┐
│   Leaf Rewards User App    │        │  Leaf Rewards Admin App    │
│   Kotlin + Jetpack Compose │        │  Kotlin + Jetpack Compose  │
│   Material 3 + Start.io    │        │  SMS Sync Worker (MFS)     │
│   Credential Manager Auth  │        │  Owner-Only Dashboard      │
└──────────────┬─────────────┘        └──────────────┬─────────────┘
               │ HTTPS + Firebase ID Token (Bearer)  │
               ▼                                     ▼
┌──────────────────────────────────────────────────────────────────┐
│            Cloudflare Worker Backend (Edge Serverless)           │
│  • Verifies Firebase JWT (RS256) + Owner email check             │
│  • Uses Google OAuth2 Service Account for Firestore REST/Commit  │
│  • Sends High-Priority FCM HTTP v1 Push Notifications            │
│  • Handles S2S Postbacks (Offerwall.gg, CryptAPI, Binance, EPS)  │
└──────────────────────────────┬───────────────────────────────────┘
                               │
                               ▼
┌──────────────────────────────────────────────────────────────────┐
│                   Firebase (Spark Free Tier)                     │
│  • Firebase Auth (Google Sign-In only)                           │
│  • Cloud Firestore (Rules + Service Account writes)              │
│  • Firebase Cloud Messaging (FCM Topic + Direct Device Token)    │
│  • Firebase Analytics                                            │
└──────────────────────────────────────────────────────────────────┘
```

### Key Currency Rule
- **Exact decimal Leaves everywhere** (`round6` precision, up to 6 decimals; USD shown alongside in Marketplace only where needed using `coinsPerUsd`, e.g. `1000 Leaves = $1`).
- Home balance collapses decimals (e.g., `100.1...`) and expands full value on tap.

### Complete API Surface (Cloudflare Worker — `cloudflare-worker/src/index.js`)
- **Public / Health:** `GET /`, `GET /health`, `GET /.well-known/cryptapi-verification.txt`
- **Public Webhooks / Postbacks:** `/api/postback/offerwallgg` (+ `/api/callback/offerwallgg` alias), `/api/marketplace/webhook/binance`, `/api/marketplace/webhook/eps`, `/api/marketplace/webhook/cryptapi`
- **Push:** `/api/push/user`, `/api/push/global`, `/api/push/admin`
- **Core Earning & Wallet:** `/api/actions/checkin`, `/api/actions/game-reward`, `/api/actions/apply-referral`, `/api/actions/withdraw`, `/api/ads/watch-status`, `/api/ads/watch-reward`
- **Offerwall:** `/api/offerwall/signed-url`, `/api/offerwall/offers`
- **Device & Anti-Fraud:** `/api/device/bind`, `/api/risk/event`
- **Referrals & Contests:** `/api/referral/apply`, `/api/referral/skip`, `/api/referral/my-stats`, `/api/contests/leaderboards`
- **Roadmap:** `/api/roadmap`, `/api/admin/roadmap/save`, `/api/admin/roadmap/delete`
- **Marketplace (User & Advertiser):** `/api/marketplace/gateways`, `/api/marketplace/upload-image`, `/api/marketplace/overview`, `/api/marketplace/campaign/create`, `/api/marketplace/campaign/relaunch`, `/api/marketplace/campaign/action`, `/api/marketplace/task/reserve`, `/api/marketplace/task/cancel`, `/api/marketplace/task/submit`, `/api/marketplace/submission/review`, `/api/marketplace/submission/dispute`, `/api/marketplace/submission/chargeback`, `/api/marketplace/block-user`, `/api/marketplace/report`
- **Deposits (Crypto + MFS):** `/api/marketplace/deposit/binance-verify`, `/api/marketplace/deposit/init`, `/api/marketplace/deposit/cryptapi-info`, `/api/marketplace/deposit/cryptapi-init`, `/api/marketplace/deposit/cryptapi-status`, `/api/marketplace/deposit/mfs-info`, `/api/marketplace/deposit/mfs-init`, `/api/marketplace/deposit/mfs-status`, `/api/marketplace/deposit/mfs-verify-trxid`
- **Admin MFS Verification:** `/api/admin/mfs/heartbeat`, `/api/admin/mfs/sms-ingest`, `/api/admin/mfs/overview`, `/api/admin/mfs/senders/save`, `/api/admin/mfs/senders/delete`, `/api/admin/mfs/transaction/action`, `/api/admin/mfs/transaction/manual-create`, `/api/admin/mfs/users/search`
- **Admin Marketplace:** `/api/admin/marketplace/overview`, `/api/admin/marketplace/dispute/resolve`, `/api/admin/marketplace/campaign/action`, `/api/admin/marketplace/report/resolve`, `/api/admin/marketplace/campaign/submissions`, `/api/admin/marketplace/submission/review`
- **Admin User Controls (NEW in `v3.11`):** `/api/admin/user/security`, `/api/admin/device/unlink`, `/api/admin/user/ban`, `/api/admin/user/risk-flag`, `/api/admin/user/adjust-balance`
- **Legacy / Unused (should be removed/disabled):** `/api/social/*` (`SocialScreen.kt` is no longer linked from navigation)

---

## 2. Feature-by-Feature Deep Breakdown & Testing Guide

For every feature below: **How it works**, **How it's built**, **Security posture**, **Pros & Cons**, **Vulnerabilities / Gaps**, **User Testing**, and **Hacker / Exploiter Testing**.

---

### 2.1 Authentication & Account Lifecycle
- **How it works:** Users sign in exclusively with Google Sign-In via Android Jetpack `CredentialManager` (`GetSignInWithGoogleOption`). Anonymous auth is completely disabled. Upon login, `MainActivity.handleAuthenticated()` binds the user session, schedules `NotificationSyncWorker`, registers FCM token, binds device identity, and preloads Start.io rewarded video.
- **Built with:** `CredentialManager`, Firebase Auth, `users/{uid}` Firestore profile creation, `MainViewModel.bindUserSession`.
- **Security Posture:** **Strong** (real Google OAuth ID tokens verified server-side via RS256). Owner privileges are restricted strictly to `animeordinary98@gmail.com`.
- **Pros:** Zero password storage, zero anonymous spam, seamless onboarding.
- **Cons:** Users without Google Play Services (e.g., Huawei) cannot sign in. No account deletion button inside app (required by Google Play Policy if launching on Play Store).
- **Vulnerabilities / Gaps:**
  - Single hardcoded owner email (no MFA/hardware key enforcement in backend, no secondary admin/moderator RBAC roles).
  - If Google Sign-In token is leaked from a rooted phone, attacker holds full user session until revoked.
- **Test as User:**
  1. Fresh install → Tap Sign in with Google → Verify home balance, referral code, and notification permission prompt appear.
  2. Kill app → Reopen → Confirm auto-login persists without prompting again.
  3. Sign out → Sign in with a different Google account → Verify separate state/balance loads cleanly.
- **Test as Hacker / Exploiter:**
  1. Send `POST /api/actions/checkin` with no `Authorization` header → Expect `401`.
  2. Send `Authorization: Bearer fake.jwt.token` → Expect `401`.
  3. Use a normal user's Firebase ID token to call `POST /api/admin/user/ban` → Expect `403 Owner only`.
  4. Modify `users/{ownUid}.banned = false` or `deviceBlocked = false` via Firestore REST API using own token → Expect `PERMISSION_DENIED`.

---

### 2.2 Anti-Fraud & Device Blocking System
- **How it works:** On login and every `ON_RESUME`, app calls `POST /api/device/bind` with device fingerprint keys. Worker checks `deviceLinks/{keyHash}` collection. If a device key already belongs to another UID, the system automatically flags/blocks the duplicate account (`deviceBlocked = true`, masked email recorded, `riskEvents` audit created). Admin can inspect linked accounts via `/api/admin/user/security` and clear blocks via `/api/admin/device/unlink` (sets `deviceBlockClearedByAdmin = true` so it won't immediately re-block).
- **Built with:** `MainActivity` `LifecycleEventObserver`, `deviceLinks`, `riskEvents`, `users/{uid}.linkedUids`, Cloudflare Worker `/api/device/bind`.
- **Security Posture:** **Medium.**
- **Pros:** Instant automatic blocking on multi-account attempts; Admin can override cleanly without breaking legit users who share a phone.
- **Cons:** False positives possible on family-shared devices or secondhand phones.
- **Vulnerabilities / Gaps:**
  - **Device ID spoofing:** On rooted phones, emulators, or Android App Cloner / Island / Shelter work profiles, `ANDROID_ID` and derived identifiers change per profile/clone.
  - **Race condition:** Creating 2 accounts simultaneously on the same second before `deviceLinks` write commits can sometimes race (unless transactional preconditions `exists: false` are enforced on every key hash write).
  - **Missing Play Integrity API:** No hardware-backed attestation verifying the request comes from an unmodified APK on a genuine non-rooted device.
- **Test as User:**
  1. Sign in with Account A → Verify normal access.
  2. Have Admin clear device block on Account B → Reopen Account B → Verify access works and does not instantly re-block.
- **Test as Hacker / Exploiter:**
  1. Sign in with Account A, log out, sign in with Account B on the exact same phone → Confirm Account B immediately gets `deviceBlocked = true` and cannot earn/withdraw.
  2. Test using Android Work Profile / App Cloner / Parallel Space → Check if Account C slips through (if it does, add `MediaDrm` Widevine ID / Play Integrity).
  3. Call `POST /api/device/bind` with fabricated/empty `keys: []` → Verify backend rejects or flags missing keys.
  4. Fire 5 simultaneous `POST /api/device/bind` requests from 2 new accounts with the same key hash → Verify only 1 account succeeds and the second is blocked.

---

### 2.3 Start.io Rewarded Ads (`211422730`), Daily Check-In & Watch Ads
- **How it works:**
  - **Daily Check-In** (`GamesScreen.kt`) and **Watch & Earn** (`WatchAdsScreen.kt`) both pass through `RewardedAdGateDialog` (`CommonComponents.kt`).
  - `StartIoAdManager.kt` initializes `StartAppSDK.initParams(appCtx, "211422730").setCallback { ... }.init()` eagerly after login, disables auto-interstitials, waits for SDK initialization callback (with 4s safety fallback), unwraps nested Compose contexts via `Context.findActivity()`, preloads one `REWARDED_VIDEO`, and displays it cleanly.
  - `onCompleted` triggers ONLY inside `adHidden` when `VideoListener` fired (`rewardEarned = true`).
  - `/api/ads/watch-status` now forces `adNetwork: "STARTIO"` and returns `adAppId`.
- **Security Posture:**
  - Daily Check-In: **Medium-Strong** (server enforces UTC date check, but Firestore Tier 2b client rule weakens it — see Section 3.1).
  - **Watch & Earn: WEAK (HIGH vulnerability)** — see below!
- **Pros:** Real monetization with zero intrusive popups/auto-interstitials; user-friendly Bengali/English error messages (never leaks raw SDK codes).
- **Cons:** Dependent on Start.io ad fill rate (especially low in BD for brand-new App IDs until traffic builds).
- **Vulnerabilities / Gaps:**
  - **CRITICAL/HIGH — Fake Ad Completion Attack:** `POST /api/ads/watch-reward` trusts `{ "adCompleted": true, "watchDurationSec": 15 }` sent by the client! There is no Start.io Server-to-Server (S2S) rewarded callback verification or server-issued session token.
  - **Fix Recommendation:** Enable Start.io Rewarded S2S Postback URL (or at minimum issue a short-lived single-use `adSessionId` from `/api/ads/watch-start` and require `>= 15s` elapsed server-side before `/api/ads/watch-reward` accepts it).
- **Test as User:**
  1. Log in on a real device with internet (no ad-blocker / Private DNS). Wait 3–5 seconds for preload.
  2. Open Watch & Earn → Tap Watch Video → Confirm real Start.io video plays.
  3. Close video early (before finishing) → Confirm NO Leaves are credited and friendly warning shows.
  4. Finish full video → Confirm Leaves credited, counter increments (`1/10`), and cooldown timer starts.
  5. Repeat Check-In → Confirm full rewarded video plays and streak increments.
  6. Test with airplane mode → Confirm friendly no-ad/network message (no crash, no raw error text).
- **Test as Hacker / Exploiter:**
  1. Intercept/replay via `curl`:
     ```bash
     curl -X POST https://leaf-rewards-backend.neazmahmoud2.workers.dev/api/ads/watch-reward \
       -H "Authorization: Bearer <USER_ID_TOKEN>" \
       -H "Content-Type: application/json" \
       -d '{"adCompleted":true,"watchDurationSec":12}'
     ```
     **Expected current result:** `200 OK` (confirms the HIGH vulnerability documented above!).
  2. Call it again immediately during cooldown → Expect `429 Please wait Xs`.
  3. Change phone date forward by +1 day and attempt Daily Check-In → Expect rejection (server UTC clock used).
  4. Call with `watchDurationSec: 2` or `adCompleted: false` → Expect `400`.

---

### 2.4 Mini-Games (Captcha, Quiz, Scratch, Spin)
- **How it works:** Users play mini-games in `GamesScreen.kt`, watch Start.io rewarded video gate (`RewardedAdGateDialog`), and credit decimal/integer Leaves via Worker `/api/actions/game-reward`. Daily limits and per-game cooldowns are tracked per user.
- **Built with:** Jetpack Compose animations/canvas, `StartIoAdManager`, Worker `/api/actions/game-reward`, `taskLogs`.
- **Security Posture:** **Medium** at Worker layer, **CRITICAL** at Firestore Rules layer (Tier 2c allows direct client writes!).
- **Pros:** High engagement, clean per-game cooldown UI, server logs every task.
- **Cons:** Client generates scratch/spin visual roll before claiming.
- **Vulnerabilities / Gaps:**
  - If client determines `grossCoins` before calling `/api/actions/game-reward`, a tampered client can always request the configured `max` payout every single spin/scratch. Server must generate the random reward itself and clamp strictly to `[min, max]`.
  - Firestore Tier 2c direct-write bypass (see Section 3.1).
- **Test as User:**
  1. Play each game (Captcha, Quiz, Scratch, Spin) → Verify cooldown starts ONLY for the game played.
  2. Confirm balance and Activities log update accurately.
  3. Hit daily limit → Verify button disables cleanly with reset hint.
- **Test as Hacker / Exploiter:**
  1. Call `/api/actions/game-reward` with `grossCoins: 999999` → Verify server clamps or rejects.
  2. Send 10 parallel requests at the exact same millisecond (race condition / double-spend test) → Verify Firestore precondition (`updateTime`) prevents double crediting.
  3. Send invalid `taskType: "SUPER_ADMIN"` → Expect `400`.

---

### 2.5 Offerwall.gg Integration & S2S Postback
- **How it works:** User views offers fetched via `/api/offerwall/offers` (with Featured horizontal cards showing **Logo left | Price top-right, Tag bottom-right | Full-width Name below**) and opens Offerwall URL signed via `/api/offerwall/signed-url`. When user completes an offer, Offerwall.gg fires `GET`/`POST` to `/api/postback/offerwallgg` with `userId`, `transactionId`, `currencyAmount`, `status`, and HMAC-SHA256 `signature = hex(HMAC_SHA256("userId:transactionId:currencyAmount", OFFERWALL_GG_POSTBACK_SECRET))`. Reversals (`status=reversed` or negative amount) deduct balance and log chargeback.
- **Security Posture:** **Strong** (timing-safe HMAC comparison, idempotent `offerwallEvents/{txDocId}` check, `test=1` skips DB write).
- **Pros:** Accurate decimal Leaves crediting matching exact Offerwall payout; supports both GET and POST (JSON/form).
- **Cons:** Reversals after a user already withdrew leave balance clamped/negative risk (need debt tracking).
- **Vulnerabilities / Gaps:**
  - Verify what happens if `userId` doesn't exist (should return 404 or log safely).
  - Verify `currencyAmount` precision rounding (`round6`) so micro-payouts like `0.375` aren't truncated.
  - Monitor Worker logs to confirm `OFFERWALL_GG_POSTBACK_SECRET` is NOT identical to `OFFERWALL_GG_PUBLIC_KEY`.
- **Test as User:**
  1. Verify Featured Offers card layout on Home: Logo left, Price top-right, Tag bottom-right, Name full-width bottom.
  2. Open Offerwall, complete a small test offer, verify exact decimal Leaves credited and notification received.
  3. Tap balance pill on Home to expand/collapse full decimal precision.
- **Test as Hacker / Exploiter:**
  1. Call `/api/postback/offerwallgg?userId=UID&transactionId=t1&currencyAmount=1000&signature=bad` → Expect `403 Invalid signature`.
  2. Replay the exact same valid signed postback twice → Expect second call returns idempotent OK without double crediting.
  3. Change `currencyAmount=1000` to `currencyAmount=999999` while keeping old signature → Expect `403`.
  4. Send `status=reversed` with valid signature → Confirm balance AND `totalEarned` deduct properly.
  5. Test with `test=1` and valid signature → Confirm HTTP 200 `"OK"` with ZERO balance change.

---

### 2.6 Marketplace (Worker, Advertiser, Escrow, Chargeback, Recheck & Disputes)
- **How it works:**
  - **Advertisers** fund their wallet (`advertiserWallets/{uid}`), create campaigns (cost + fee locked into escrow), review proofs (Approve / Reject with 1x Recheck option / Block worker / Request Chargeback).
  - **Workers** browse tasks (task URL hidden until they tap **Start** to reserve a slot!), wait required timer, upload screenshot proof + text, submit. If rejected once, they can request 1x Recheck or escalate to Admin Appeal/Dispute.
  - **Chargeback:** When approved by Admin, deducted from worker's balance AND `totalEarned` (fixed in previous build).
  - **Featured Tasks** on Home use the exact redesigned card layout (Logo left, Price top-right, Tag bottom-right, Name bottom).
  - All Marketplace screens show Leaves alongside USD conversion.
- **Security Posture:** **Strong** (100% routed through Worker service account; Firestore rules block direct client writes to all `marketplace*` collections).
- **Pros:** Escrow prevents advertisers from running away without paying; task link gating prevents link scraping without reserving; dispute/appeal flow protects workers from unfair rejections.
- **Cons:** Complex state machine (`RESERVED` → `SUBMITTED` → `REJECTED` → `RECHECK` → `DISPUTED` → `APPROVED`/`CHARGEBACK`).
- **Vulnerabilities / Gaps:**
  - **Phishing / Malicious Task URLs:** Advertisers could submit phishing or malware APK links (`javascript:`, `http://`, shorteners). Validate `https://` strictly and consider Safe Browsing check.
  - **Screenshot Upload Abuse:** Ensure `/api/marketplace/upload-image` checks MIME type, file size limit (e.g., <= 5 MB), and rate limits uploads per user so storage/ImgBB quota can't be drained.
  - **Sybil Self-Dealing:** Advertiser creates a task and completes it using an alt account to launder promo/deposit bonus funds. (Mitigated partially by `deviceLinks`, check if Worker blocks `advertiserUid === workerUid`.)
- **Test as User:**
  1. As Worker: Open a task BEFORE tapping Start → Confirm the task URL is NOT visible/clickable. Tap Start → Confirm URL unlocks and proof timer counts down.
  2. Submit screenshot + note → Verify status becomes `PENDING`.
  3. As Advertiser: Create campaign (check Leaves + USD conversion & escrow deduction), Approve 1 submission (worker credited), Reject 1 submission with 1x Recheck, trigger Chargeback on approved one → Confirm Admin approval deducts BOTH worker `coins` and `totalEarned`.
- **Test as Hacker / Exploiter:**
  1. Try calling `POST /api/marketplace/task/submit` without first reserving → Expect `400/403`.
  2. Try reserving your own campaign (`advertiserUid == workerUid`) → Expect `400/403`.
  3. Try `POST /api/marketplace/campaign/create` with `rewardPerTask: -10` or `totalSlots: 0` or `taskUrl: "javascript:alert(1)"` → Expect `400`.
  4. Try approving/rejecting another advertiser's submission via `/api/marketplace/submission/review` → Expect `403`.
  5. Upload a 20 MB non-image file renamed to `.png` to `/api/marketplace/upload-image` → Confirm rejection.
  6. Race 2 simultaneous `/api/marketplace/task/cancel` + `/api/marketplace/submission/review` calls → Verify escrow is never refunded twice.

---

### 2.7 Mobile Banking Deposits (bKash & Nagad Auto SMS + TrxID)
- **How it works:**
  - User selects bKash or Nagad, sees numbered Bengali/English step-by-step instructions (Send Money to configured number, exact BDT amount, copy TrxID).
  - Reload status button was **removed** (`v2.18`) for cleaner UX.
  - Admin's phone runs `MfsSmsSyncWorker` + heartbeat (`/api/admin/mfs/heartbeat`) to sync real SMS messages from trusted senders (`/api/admin/mfs/sms-ingest`). Checking online status automatically triggers an SMS sync.
  - User submits TrxID via `/api/marketplace/deposit/mfs-verify-trxid`:
    - If matched with an unmatched `AUTO_SMS`/`MANUAL_SMS` of the exact same provider and amount (`±0.5 BDT`) → atomic `VERIFIED` credit!
    - If duplicate TrxID → `409 DUPLICATE` + audit log (`DUPLICATE_TRXID_ATTEMPT`).
    - If amount mismatches → marked `SUSPICIOUS`, NOT auto-credited.
    - If SMS hasn't arrived yet → stays pending (`WAITING_PAYMENT`/pending message depending on Admin online/offline status; if offline, shows bKash/Nagad server busy message).
- **Security Posture:** **Strong** (strict trusted-sender allowlist, exact amount matching, duplicate TrxID protection, atomic commit, audit trail).
- **Pros:** Zero gateway fee, instant auto-verification when Admin phone is online, robust fraud logging.
- **Cons:** Relies on Admin's physical Android phone staying powered on, connected, and exempted from OEM battery killers (Xiaomi/Realme/Oppo aggressively kill background workers).
- **Vulnerabilities / Gaps:**
  - **SMS Spoofing Risk:** If an attacker sends a normal personal SMS disguised to look like a bKash message from a random phone number → blocked by `trustedSenders` allowlist! Make sure Admin NEVER adds generic/personal numbers to `trustedSenders`.
  - **Reference-less Collision:** Two users sending the exact same amount within minutes still need unique `TrxID` to match — good since auto reference-only matching was disabled!
  - **Admin Battery Optimization:** If Android kills `MfsSmsSyncWorker`, heartbeats stall and users see server-busy pending messages.
- **Test as User:**
  1. Start bKash/Nagad deposit → Verify numbered instructions (1., 2., ...) show exact number & amount.
  2. Confirm NO reload/refresh payment status button appears.
  3. Send real ৳20 → Paste TrxID → Verify instant credit when Admin phone syncs.
  4. Test with invalid TrxID when Admin phone is online vs offline → Confirm accurate pending / server-busy message (no raw error text).
- **Test as Hacker / Exploiter:**
  1. Submit a TrxID already verified by User A from User B's account → Expect `409` duplicate error and `DUPLICATE_TRXID_ATTEMPT` in Admin verification logs.
  2. Send ৳10 for a ৳100 deposit request and submit that TrxID → Expect `SUSPICIOUS` flag, zero balance credited.
  3. Call `/api/admin/mfs/sms-ingest` with a normal user token → Expect `403 Owner only`.
  4. Send fake SMS containing bKash wording from a personal SIM number to Admin's phone → Confirm Worker ignores untrusted sender.
  5. Rapidly fire 5 parallel `mfs-verify-trxid` requests with the same valid TrxID → Verify atomic credit happens strictly ONCE.

---

### 2.8 Crypto Deposits (Binance Pay / CryptAPI)
- **How it works:** Users can deposit via Binance Pay (`/api/marketplace/deposit/binance-verify`) or CryptAPI (`/api/marketplace/deposit/cryptapi-init` + webhook `/api/marketplace/webhook/cryptapi`). Admin sets per-method enable toggle, min USD, logo, and priority.
- **Security Posture:** **Medium-Strong** (server-side webhook/API verification; Firestore client rules deny direct writes to `marketplaceDeposits`).
- **Pros:** Global payment reach, automated blockchain confirmation.
- **Cons:** Requires valid merchant/API secrets configured in Cloudflare Worker; minimum network gas/dust limits.
- **Vulnerabilities / Gaps:**
  - Verify CryptAPI webhook verifies RSA signature header (`x-ca-signature`) so forged `GET`/`POST` callbacks cannot credit fake crypto deposits!
  - Verify Binance Pay transaction ID replay prevention across different user accounts.
- **Test as User:** Select Binance/Crypto option → Verify min USD, fee label, and wallet address/instructions render cleanly with no `"Admin Settings"` text.
- **Test as Hacker / Exploiter:**
  1. Send forged `POST /api/marketplace/webhook/cryptapi?order_id=...&value_coin=999` with no valid signature → Confirm rejection.
  2. Reuse an already-credited Binance Order ID from a second account → Confirm rejection.

---

### 2.9 Withdrawals (Per-Method First/Next Minimums, No Daily Limit)
- **How it works:** Daily withdrawal limit was removed. Admin configures **First-Time Min** and **Next-Time Min** individually per withdrawal method (`WithdrawOption`). User submits withdrawal via `/api/actions/withdraw` (atomic deduction of `coins`, creates `withdrawRequests/{reqId}`, increments `withdrawCount`). Admin approves/rejects (with/without refund) in Admin App.
- **Security Posture:** **Strong** via Worker, **Medium** if client writes directly via Firestore Tier 2d.
- **Pros:** Flexible payout economics per rail (bKash/Nagad/USDT/etc.); automatic refund option on reject with push notification.
- **Cons:** Manual approval queue (good for fraud control, slower payout for users).
- **Vulnerabilities / Gaps:**
  - Confirm backend enforces `firstMin` vs `nextMin` using server-side `withdrawCount` (NOT client-sent value).
  - Verify negative/zero/NaN/Infinity withdrawal amounts are rejected.
  - Check **race condition:** Two simultaneous withdrawal requests for 100% of balance must NOT both succeed.
- **Test as User:**
  1. On fresh account (`withdrawCount == 0`), try withdrawing below First-Time Min → Expect clear error. Withdraw at exact First-Time Min → Succeeds.
  2. After 1st withdrawal (`withdrawCount >= 1`), verify UI switches to Next-Time Min.
  3. Have Admin Reject WITH Refund → Verify Leaves return cleanly + notification links to Wallet.
- **Test as Hacker / Exploiter:**
  1. Send `POST /api/actions/withdraw` with `amount: -500` or `amount: 0` or `amount: 0.000001` → Expect `400`.
  2. Fire 5 simultaneous `POST /api/actions/withdraw` requests each requesting 100% of balance → Verify ONLY 1 succeeds (others fail with insufficient balance).
  3. Try withdrawing while `banned: true` or `deviceBlocked: true` → Expect `403`.

---

### 2.10 Referrals, Active Referrals & Contests / Leaderboards
- **How it works:** One-time referral code binding (`/api/referral/apply` or skip), blocks self-referral and locked users. Active referral stats via `/api/referral/my-stats`. Monthly / Referral / Content Creation contest leaderboards fetched via `/api/contests/leaderboards` (locked/ineligible bottom banner wrapping fixed so text is not clipped).
- **Security Posture:** **Medium** (Tier 2a locks self-referral, **but Tier 2g in `firestore.rules` is vulnerable — see Section 3.1**).
- **Pros:** Viral growth loop; clear active-referral anti-abuse filter.
- **Cons:** Referral farming using virtual devices requires Play Integrity + withdrawal-gate verification.
- **Test as User:**
  1. Try entering your own referral code → Expect blocked.
  2. Enter valid friend's code once → Confirm locked (cannot change later).
  3. Open Contests when ineligible → Confirm bottom helper text is fully readable (not clipped).
- **Test as Hacker / Exploiter:**
  1. Call `/api/referral/apply` twice with two different codes → Expect second call rejected.
  2. Apply own referral code via raw API request → Expect `400`.
  3. **Test Tier 2g exploit** (Section 3.1) via Firestore REST API.

---

### 2.11 Crypto Airdrop & Product Roadmap
- **How it works:** Separate **Airdrop** page accessible from the app menu (blurred teaser card: *"our crypto airdrop launches soon, view roadmap"*). **Roadmap** page displays Admin-managed items (`/api/roadmap` + `/api/admin/roadmap/save` + `/delete`) over the full-length scrollable background artwork provided by the owner (scrolls directly with content).
- **Security Posture:** **Strong** (public read-only roadmap for users, Owner-only write).
- **Pros:** Builds anticipation for future token launch without cluttering the Home screen; live Admin-editable roadmap without APK updates.
- **Cons:** No wallet-connect / snapshot logic yet (intentionally teaser-only).
- **Test as User:** Open Menu → Crypto Airdrop → Tap View Roadmap → Scroll top to bottom and verify background scrolls smoothly alongside cards.
- **Test as Hacker / Exploiter:** Call `POST /api/admin/roadmap/save` with a normal user token → Expect `403`.

---

### 2.12 Notifications & Deep Linking
- **How it works:** Dual delivery: high-priority FCM HTTP v1 push (`CoinMintMessagingService`) + background `NotificationSyncWorker` (15 min) + in-app Firestore listener. Payloads carry `targetScreen` and `targetId` so tapping opens the exact screen (Wallet, Ticket, Marketplace Submission, etc.).
- **Security Posture:** **Strong** (direct FCM sends gated behind Worker auth; users can only delete/mark-read their own notifications).
- **Pros:** Works even when app is killed; deduplication strips channel prefixes.
- **Cons:** FCM topic `global` doesn't guarantee instant delivery on battery-restricted Chinese ROMs (mitigated by WorkManager sync).
- **Vulnerabilities / Gaps:**
  - Validate `targetScreen` whitelist inside `MainActivity` so a malformed deep link never crashes navigation.
  - Note `firestore.rules` line 387: `users/{userId}/notifications` allows `isSignedIn()` to create notifications in *another* user's subcollection (spam vector! Restrict `allow create` to `isOwner()` or server-side only, except specific referral/support events).
- **Test as User:** Send global + direct notification from Admin App while User App is backgrounded/killed → Tap notification → Verify it opens the exact target screen.
- **Test as Hacker / Exploiter:** Call `POST /api/push/global` or `/api/push/user` with normal user token → Expect `403`. Try creating a spoofed `"You won $1000!"` notification in another user's `users/{victimUid}/notifications` via Firestore REST API (checks the line 387 rule gap!).

---

### 2.13 Admin App (`v3.11-admin`)
- **How it works:** Separate APK (`com.aistudio.coinmint.admin`) installed side-by-side. Owner signs in with `animeordinary98@gmail.com`. In `v3.11`, **Ban User**, **Clear Risk Flag**, and **Adjust Balance** now call dedicated **Owner-only Cloudflare Worker Admin SDK endpoints** (`/api/admin/user/ban`, `/api/admin/user/risk-flag`, `/api/admin/user/adjust-balance`) so they work reliably **even if Firestore client rules are stale or have legacy fields**. Also logs every action to `riskEvents`/`balanceLogs` and sends push notification on balance adjust.
- **Security Posture:** **Strong** (Worker checks verified Google email `isOwner`).
- **Pros:** Immune to stale client rules & legacy user schema drift; atomic balance logs + automatic user push.
- **Cons:** Still relies on `workerUrl` being populated from `appConfig/public` (already synced in `AdminViewModel`).
- **Test as Owner:**
  1. Deploy updated `cloudflare-worker/src/index.js` first!
  2. Open Admin App → Users → Pick a test user → **Ban** → Verify immediate success (NO Permission Denied!).
  3. **Unban** → Verify immediate success.
  4. **Clear Risk Flag** → Verify immediate success.
  5. **Adjust Balance (+1.25 Leaves / -0.50 Leaves)** → Verify User App balance updates instantly, Activity log records before/after, and push notification arrives!
- **Test as Hacker / Exploiter:**
  1. Install Admin APK on a non-owner phone and sign in with another Gmail account → Verify access denied at login AND every Worker endpoint returns `403`.
  2. Call `POST /api/admin/user/adjust-balance` with `amount: -100` or `amount: 0` → Expect `400`.

---

## 3. Critical Vulnerabilities & Hardening Roadmap

### 3.1 [CRITICAL] `firestore.rules` Allows Direct Client-Side Coin Minting
- **Exact Location:** `firestore.rules` lines **286–312** (`Tier 2b`, `Tier 2c`, `Tier 2g`).
- **The Problem:** Because those legacy client-update rules still exist, ANY logged-in user with a valid Firebase ID token can skip the Android app and hit Firestore's public REST API directly (`PATCH https://firestore.googleapis.com/v1/projects/<PROJECT>/databases/<DB>/documents/users/<UID>`):
  - **Tier 2b:** Credit `+500` Leaves once per UTC day without watching an ad.
  - **Tier 2c:** Credit **`+2,000` Leaves per request — UNLIMITED times per minute!** (Because Tier 2c checks `delta <= 2000` with NO cooldown or daily cap check!)
  - **Tier 2g:** Credit **`+5,000` Leaves per request — UNLIMITED times!** (No check that a real `referralRewards` document exists!)
- **How to Fix (Recommended Immediately):** Since Check-In, Games, Watch Ads, Referrals, Withdrawals, and Admin Actions now ALL go through the **Cloudflare Worker Service Account** (which bypasses client rules completely), remove `Tier 2b`, `Tier 2c`, `Tier 2d`, and `Tier 2g` from `isValidSelfUserUpdate` in `firestore.rules`! Only allow clients to update `fcmToken`, `displayName`, and `riskFlag: true`.
- **How to Test as Hacker (Verify Before & After Fix):**
  ```bash
  # Replace <PROJECT>, <DB>, <UID>, and <USER_ID_TOKEN>
  curl -X PATCH \
    "https://firestore.googleapis.com/v1/projects/<PROJECT>/databases/<DB>/documents/users/<UID>?updateMask.fieldPaths=coins&updateMask.fieldPaths=totalEarned&updateMask.fieldPaths=nonCheckInEarned&updateMask.fieldPaths=updatedAt" \
    -H "Authorization: Bearer <USER_ID_TOKEN>" \
    -H "Content-Type: application/json" \
    -d '{"fields":{"coins":{"doubleValue":2000},"totalEarned":{"doubleValue":2000},"nonCheckInEarned":{"doubleValue":2000},"updatedAt":{"timestampValue":"2027-01-01T00:00:00Z"}}}'
  ```
  - **Before hardening:** Returns `200 OK` (CRITICAL exploit!).
  - **After hardening:** Returns `403 PERMISSION_DENIED`.

### 3.2 [HIGH] Watch & Earn Has No Server-Side Ad Proof
- **Exact Location:** `cloudflare-worker/src/index.js` lines `7075–7152`.
- **Fix:** Integrate Start.io Rewarded S2S callback (or add `/api/ads/watch-start` issuing a server-timestamped one-time nonce requiring `now - startedAt >= 15s`).

### 3.3 [HIGH] APKs Are Debug Builds Without R8 Obfuscation
- **Exact Location:** `app/build.gradle.kts` (`isMinifyEnabled = false`, `debugConfig`), `admin/build.gradle.kts`.
- **Fix:** Before launching widely (or publishing to Play Store), generate a real release keystore (outside git), enable `isMinifyEnabled = true` and `isShrinkResources = true`, and build signed release AAB/APK.

### 3.4 [MEDIUM] Cross-User Notification Spam Rule
- **Exact Location:** `firestore.rules` line `387` (`users/{userId}/notifications` `allow create: if isSignedIn()...`).
- **Fix:** Change `allow create` to `isOwner()` only (all legitimate cross-user notifications should be written by the Cloudflare Worker service account).

### 3.5 [MEDIUM] Game Reward Client-Trusted Amount
- **Fix:** Ensure `/api/actions/game-reward` generates random Spin/Scratch rewards strictly on the server (using `crypto.getRandomValues`) instead of trusting client-passed `grossCoins`.

### 3.6 [MEDIUM] No Rate Limiting / Firebase App Check
- **Fix:** Add Cloudflare WAF rate-limiting rules (e.g., 60 req/min/IP on `/api/*`, 10 req/min on `/api/marketplace/deposit/mfs-verify-trxid`) and enable Firebase App Check (Play Integrity provider).

### 3.7 [LOW] Dead/Legacy Code Cleanup
- `app/src/main/java/com/example/ui/screens/SocialScreen.kt` (no longer linked in navigation, still contains `/api/social/debug` + `BugReport` icon). Delete when convenient.
- `cloudflare-worker/src/index.js` global `catch (err)` (line 8964): returns `err?.message` on 500s; replace with generic `"Internal server error"` and log details to `console.error`.
- `app/src/main/AndroidManifest.xml`: `android:allowBackup="true"` should be set to `false` (or strict exclusion rules) so attackers cannot extract cached preferences via ADB backup.

---

## 4. Pros & Cons Summary

### Strengths (Pros)
- Zero-Blaze architecture: runs completely on **Firebase Spark Free + Cloudflare Workers Free**.
- Real **decimal Leaves** precision matching Offerwall payouts without rounding loss.
- **HMAC-SHA256 Offerwall.gg** postback with timing-safe comparison & idempotency.
- **Automated bKash/Nagad SMS verification** with trusted sender allowlist, duplicate blocking, and mismatch detection.
- **Marketplace Escrow + 1x Recheck + Admin Appeals + Chargeback deducting `totalEarned`**.
- **Owner-only Admin SDK endpoints** eliminate stale client-rule Permission Denied failures.
- Polished dual-language (**Bangla + English**) Material 3 UI with no developer/sample leaks.

### Weaknesses (Cons) & Missing Features for Scale
- No **in-app Account Deletion** button (mandatory for Google Play Store approval!).
- No **Privacy Policy / Terms of Service** hosted links inside Settings (mandatory for Google Play & Start.io compliance).
- No **Play Integrity API / Firebase App Check** yet.
- No **automated server-side S2S verification** for Start.io rewarded video ads.
- No **multi-admin RBAC** (only 1 hardcoded owner email) or **2FA audit enforcement**.
- No **Cloudflare KV/Durable Object rate limiting** or **automated daily Firestore backup**.
- No **Crashlytics / Sentry** error monitoring yet for production crashes.

---

## 5. Final Pre-Publish QA Checklist

### Normal User Journey (Pass = Ready)
- [ ] Fresh install `LeafRewards-User-v2.18.apk` → Google Sign-In works cleanly.
- [ ] Home balance shows collapsed decimals (`100.1...`) and expands full value on tap.
- [ ] Featured Offers & Featured Tasks show **Logo left | Price top-right, Tag bottom-right | Full-width Name bottom**.
- [ ] Start.io Rewarded Video plays cleanly on both **Daily Check-In** and **Watch & Earn** (no reward on early close).
- [ ] Mini-games credit correctly with per-game cooldowns.
- [ ] Offerwall opens, lists live offers, credits decimal Leaves via S2S postback.
- [ ] Marketplace shows Leaves + USD; worker cannot see task URL until Start is tapped.
- [ ] Mobile Banking deposit (bKash/Nagad) shows numbered steps (1., 2., ...), **NO reload status button**, verifies real TrxID, shows server-busy message when Admin device offline.
- [ ] Withdrawals honor First-Time Min & Next-Time Min per method with no daily limit.
- [ ] Contests/Leaderboard bottom text is completely readable (no clipping).
- [ ] Menu → Crypto Airdrop (blurred teaser) → View Roadmap (scrollable full-length background).
- [ ] Notifications deep-link accurately from both in-app bell and Android system tray.
- [ ] Zero occurrences of `"Admin Settings"`, `"Cloudflare"`, `"Firestore"`, `"Test Mode"`, `"example.com"`, or raw `Permission denied` errors visible to end users.

### Admin Owner Journey (Pass = Ready)
- [ ] Fresh install `LeafRewards-Admin-v3.11.apk` → Owner login succeeds.
- [ ] Ban / Unban user succeeds with NO Permission Denied.
- [ ] Clear Risk Flag succeeds with NO Permission Denied.
- [ ] Adjust Balance (+Add / -Deduct) updates user balance, writes balanceLog, sends push notification.
- [ ] Clear Device Block works and prevents immediate re-block.
- [ ] MFS SMS Sync heartbeat works & auto-syncs missed SMS on status check.
- [ ] Chargeback approval deducts both `coins` and `totalEarned`.
- [ ] Roadmap add/edit/delete updates live User App.
- [ ] Withdraw approve/reject (with/without refund) sends deep-linked notification.

### Hacker / Exploiter Journey (Run Before Public Launch!)
- [ ] **Check Firestore REST Tier 2b/2c/2g exploit** (Section 3.1) — confirm locked down after updating `firestore.rules`!
- [ ] Test every `/api/admin/*` route with a normal user token → ALL must return `403`.
- [ ] Test `/api/postback/offerwallgg` with wrong signature, tampered amount, and replayed `transactionId`.
- [ ] Test double-spend race conditions on Withdraw, Game Reward, MFS Verify, and Marketplace Escrow.
- [ ] Test duplicate TrxID across 2 accounts and wrong-amount TrxID.
- [ ] Test multi-account blocking using 2 accounts on same device and cloned work profile.
- [ ] Verify non-owner Gmail cannot sign into Admin App or trigger any Admin action.
