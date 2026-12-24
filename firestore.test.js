const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid";
const OWNER_EMAIL = "animeordinary98@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validConfig(ts) {
  return {
    appName: "CoinMint",
    notice: "Welcome!",
    maintenance: false,
    maintenanceMessage: "Maintenance in progress",
    minRequiredVersionCode: 1,
    latestVersionCode: 2,
    latestVersionName: "2.0.0",
    updateUrl: "https://example.com/coinmint.apk",
    updateMessage: "Update available",
    ownerMarginPercent: 40,
    coinsPerUsd: 1000,
    usdToBdtRate: 120,
    captchaCoins: 5,
    quizCoins: 8,
    scratchMinCoins: 3,
    scratchMaxCoins: 20,
    spinRewards: [2, 5, 8, 10, 15, 20],
    dailyCheckInCoins: 15,
    referralBonusCoins: 50,
    captchaDailyLimit: 10,
    quizDailyLimit: 10,
    scratchDailyLimit: 8,
    spinDailyLimit: 6,
    cooldownSeconds: 15,
    minWithdrawCoins: 500,
    withdrawOptions: [
      { id: "bkash", label: "bKash", network: "BDT Personal", currency: "BDT", minCoins: 500, enabled: true },
      { id: "usdt_trc20", label: "USDT", network: "TRC20", currency: "USDT", minCoins: 1000, enabled: true },
    ],
    adNetwork: "TEST",
    adAppId: "",
    adRewardedUnitId: "",
    securityEnforceVpn: true,
    securityEnforceAdBlock: true,
    securityEnforceRoot: true,
    securityEnforceMod: true,
    updatedAt: ts,
  };
}

function validUser(uid, email, ts) {
  return {
    userId: uid,
    displayName: "Alice",
    email,
    referralCode: "CMALICE1",
    coins: 0,
    totalEarned: 0,
    captchaToday: 0,
    quizToday: 0,
    scratchToday: 0,
    spinToday: 0,
    todayDate: "2026-12-24",
    streakDays: 0,
    referralCount: 0,
    savedAccounts: {},
    banned: false,
    riskFlag: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Server-time daily check-in blocks same-day replay (anti phone-clock bypass)", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "alice@example.com", ts)));

  // First check-in succeeds
  const checkIn1 = new Date(Date.now() - 2000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 10,
      totalEarned: 10,
      streakDays: 1,
      lastCheckInAt: checkIn1,
      updatedAt: checkIn1,
    })
  );

  // Second check-in on SAME server UTC day MUST FAIL (even if user tries to pass future time)
  const checkIn2 = new Date(Date.now() - 1000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 20,
      totalEarned: 20,
      streakDays: 2,
      lastCheckInAt: checkIn2,
      updatedAt: checkIn2,
    })
  );
  const fakeFuture = new Date(Date.now() + 86400 * 1000 * 5);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 20,
      totalEarned: 20,
      streakDays: 2,
      lastCheckInAt: fakeFuture,
      updatedAt: checkIn2,
    })
  );

  // Seed yesterday's server check-in -> today succeeds!
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({
      lastCheckInAt: new Date(Date.now() - 86400 * 1000 * 2),
    });
  });
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 20,
      totalEarned: 20,
      streakDays: 2,
      lastCheckInAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("AppConfig owner lock + dynamic withdraw options & saved accounts", async () => {
  const ts = new Date(Date.now() - 2000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(ownerDb.collection("appConfig").doc("public").set(validConfig(ts)));
  await assertFails(aliceDb.collection("appConfig").doc("public").set(validConfig(ts)));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "alice@example.com", ts)));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({ coins: 1000, totalEarned: 1000 });
  });

  // Deduct balance + save withdraw address
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 500,
      savedAccounts: { trx_trc20: "TQn9Y2khEsLJW1ChVWFMSMeRDow5KcbLSE" },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Dynamic crypto withdraw request (TRX TRC20)
  await assertSucceeds(
    aliceDb.collection("withdrawRequests").doc("w1").set({
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      optionId: "trx_trc20",
      method: "TRX",
      network: "TRC20",
      accountDetails: "TQn9Y2khEsLJW1ChVWFMSMeRDow5KcbLSE",
      coins: 500,
      fiatAmount: 0.5,
      currency: "USDT",
      status: "PENDING",
      riskFlag: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Notifications (global, individual, owner) & support tickets work securely", async () => {
  const ts = new Date(Date.now() - 1000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Global notifications: owner writes, users read
  await assertSucceeds(ownerDb.collection("globalNotifications").doc("g1").set({
    title: "New Update",
    body: "Version 2.0 is live!",
    category: "UPDATE",
    read: false,
    createdAt: ts,
  }));
  await assertSucceeds(aliceDb.collection("globalNotifications").get());
  await assertFails(aliceDb.collection("globalNotifications").doc("g2").set({
    title: "Fake",
    body: "Spoof",
    category: "GENERAL",
    read: false,
    createdAt: ts,
  }));

  // Owner notifications: users can create alerts, only owner reads
  await assertSucceeds(aliceDb.collection("ownerNotifications").doc("o1").set({
    title: "New Withdraw",
    body: "Alice requested 500 coins",
    category: "WITHDRAW",
    read: false,
    createdAt: ts,
  }));
  await assertFails(aliceDb.collection("ownerNotifications").get());
  await assertSucceeds(ownerDb.collection("ownerNotifications").get());

  // Support ticket isolation
  await assertSucceeds(aliceDb.collection("supportTickets").doc("tk1").set({
    userId: ALICE_UID,
    userName: "Alice",
    userEmail: "alice@example.com",
    category: "WITHDRAW",
    subject: "Payment pending",
    lastMessage: "Please check my bKash payout",
    status: "OPEN",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(aliceDb.collection("supportTickets").doc("tk1").collection("messages").doc("m1").set({
    userId: ALICE_UID,
    senderRole: "USER",
    senderName: "Alice",
    body: "Please check my bKash payout",
    createdAt: ts,
  }));
  await assertFails(bobDb.collection("supportTickets").doc("tk1").get());
  await assertSucceeds(ownerDb.collection("supportTickets").doc("tk1").collection("messages").doc("m2").set({
    userId: ALICE_UID,
    senderRole: "ADMIN",
    senderName: "Owner",
    body: "Checking now!",
    createdAt: ts,
  }));
  await assertSucceeds(ownerDb.collection("supportTickets").doc("tk1").update({
    status: "REPLIED",
    lastMessage: "Checking now!",
    updatedAt: new Date(Date.now() - 500),
  }));
});
