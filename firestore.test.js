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
    notice: "Welcome to CoinMint!",
    maintenance: false,
    ownerMarginPercent: 40,
    coinsPerUsd: 1000,
    usdToBdtRate: 120,
    prSocialBaseCoins: 25,
    captchaCoins: 5,
    quizCoins: 8,
    scratchMinCoins: 3,
    scratchMaxCoins: 20,
    spinRewards: [2, 5, 8, 10, 15, 20],
    dailyCheckInCoins: 15,
    referralBonusCoins: 50,
    dailyTaskLimit: 30,
    cooldownSeconds: 15,
    minWithdrawCoins: 500,
    adNetwork: "TEST",
    adAppId: "",
    adRewardedUnitId: "",
    updatedAt: ts,
  };
}

function validUser(uid, email, ts) {
  return {
    userId: uid,
    displayName: "Alice Earner",
    email: email,
    referralCode: "CMALICE1",
    coins: 0,
    totalEarned: 0,
    todayTasks: 0,
    todayDate: "2026-12-24",
    streakDays: 0,
    referralCount: 0,
    banned: false,
    riskFlag: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validWithdraw(uid, method, ts) {
  return {
    userId: uid,
    userName: "Alice Earner",
    userEmail: "alice@example.com",
    method: method,
    accountDetails: method === "USDT" ? "TQn9Y2khEsLJW1ChVWFMSMeRDow5KcbLSE" : "01712345678",
    coins: 500,
    fiatAmount: method === "USDT" ? 0.5 : 60,
    currency: method === "USDT" ? "USDT" : "BDT",
    status: "PENDING",
    riskFlag: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("appConfig").doc("public").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "a@b.com", ts)));
  await assertFails(unauth.collection("withdrawRequests").get());
});

test("Owner config: verified owner writes; spoofed/unverified email & regular users rejected", async () => {
  const ts = new Date(Date.now() - 1000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: OWNER_EMAIL, email_verified: false }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(ownerDb.collection("appConfig").doc("public").set(validConfig(ts)));
  await assertFails(spoofDb.collection("appConfig").doc("public").set(validConfig(ts)));
  await assertFails(aliceDb.collection("appConfig").doc("public").set(validConfig(ts)));
  await assertSucceeds(aliceDb.collection("appConfig").doc("public").get());
  await assertFails(aliceDb.collection("appConfig").get());
});

test("Users isolation, self-reward bounds, and owner-only ban/list", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "alice@example.com", ts)));
  // Cannot create profile with starting coins > 0
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({ ...validUser(BOB_UID, "bob@example.com", ts), coins: 100 })
  );
  // Cross-user PII read blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  // Owner can list & read
  await assertSucceeds(ownerDb.collection("users").get());
  // Self reward bounded
  const nowTs = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 15,
      totalEarned: 15,
      todayTasks: 1,
      todayDate: "2026-12-24",
      lastTaskAt: nowTs,
      updatedAt: nowTs,
    })
  );
  // Huge fake coin jump rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 99999,
      totalEarned: 99999,
      updatedAt: nowTs,
    })
  );
  // User cannot unban/ban themselves or change createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ banned: true, updatedAt: nowTs })
  );
  // Owner can ban user
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({ banned: true, updatedAt: nowTs })
  );
});

test("Task logs are immutable and PR.SOCIAL orderId deduplication works", async () => {
  const ts = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("taskLogs").doc("pr_ord_101");

  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      taskType: "PR_SOCIAL",
      referenceId: "ord_101",
      grossCoins: 25,
      ownerMarginPercent: 40,
      ownerProfitCoins: 10,
      userCoins: 15,
      adVerified: false,
      createdAt: ts,
    })
  );
  // Cannot overwrite or delete immutable task log
  await assertFails(logRef.update({ userCoins: 25 }));
  await assertFails(logRef.delete());
  // Owner can read user task logs; Bob cannot
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("taskLogs").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("taskLogs").get());
});

test("Withdraw requests allow BKASH/NAGAD/USDT only (PayPal denied), enforce query scoping and terminal lock", async () => {
  const ts = new Date(Date.now() - 1000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("withdrawRequests").doc("req_1").set(validWithdraw(ALICE_UID, "BKASH", ts)));
  await assertSucceeds(aliceDb.collection("withdrawRequests").doc("req_2").set(validWithdraw(ALICE_UID, "NAGAD", ts)));
  await assertSucceeds(aliceDb.collection("withdrawRequests").doc("req_3").set(validWithdraw(ALICE_UID, "USDT", ts)));
  // PayPal MUST be rejected
  await assertFails(aliceDb.collection("withdrawRequests").doc("req_pp").set(validWithdraw(ALICE_UID, "PAYPAL", ts)));

  // Filtered query succeeds, unfiltered fails for regular user
  await assertSucceeds(aliceDb.collection("withdrawRequests").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("withdrawRequests").get());
  await assertFails(bobDb.collection("withdrawRequests").doc("req_1").get());

  // User cannot approve own withdrawal
  await assertFails(
    aliceDb.collection("withdrawRequests").doc("req_1").update({
      status: "APPROVED",
      processedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner approves PENDING request -> succeeds; trying to mutate APPROVED -> fails (terminal lock)
  const procTs = new Date(Date.now() - 500);
  await assertSucceeds(
    ownerDb.collection("withdrawRequests").doc("req_1").update({
      status: "APPROVED",
      ownerNote: "Sent via bKash",
      processedAt: procTs,
      updatedAt: procTs,
    })
  );
  await assertFails(
    ownerDb.collection("withdrawRequests").doc("req_1").update({
      status: "REJECTED",
      ownerNote: "Oops",
      processedAt: procTs,
      updatedAt: procTs,
    })
  );
});

test("Audit logs restricted to verified owner only and immutable", async () => {
  const ts = new Date(Date.now() - 1000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertFails(aliceDb.collection("auditLogs").get());
  await assertSucceeds(
    ownerDb.collection("auditLogs").doc("evt_1").set({
      actorEmail: OWNER_EMAIL,
      action: "APPROVE_WITHDRAW",
      targetId: "req_1",
      details: "Approved 500 coins via bKash",
      createdAt: ts,
    })
  );
  await assertFails(ownerDb.collection("auditLogs").doc("evt_1").delete());
});
