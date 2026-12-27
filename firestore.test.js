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

test("Legacy v1 user doc migrates to v2 safely without PERMISSION_DENIED", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: "AnimeOrdinary98@gmail.com", email_verified: true }).firestore();
  const firebase = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/app");
  require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/firestore");
  const deleteField = () => firebase.firestore.FieldValue.delete();

  // Seed legacy v1 document (missing captchaToday/savedAccounts, has old socialUsername/todayTasks/lastCheckInDate, null lastCheckInAt)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Legacy Alice",
      email: "alice@example.com",
      referralCode: "CMLEG01",
      socialUsername: "@alice",
      todayTasks: 3,
      lastCheckInDate: "2026-12-23",
      lastCheckInAt: null,
      coins: 250,
      totalEarned: 250,
      todayDate: "2026-12-23",
      streakDays: 2,
      referralCount: 0,
      banned: false,
      riskFlag: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Self-migration preserving coins/totalEarned/banned succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      captchaToday: 0,
      quizToday: 0,
      scratchToday: 0,
      spinToday: 0,
      savedAccounts: {},
      socialUsername: deleteField(),
      todayTasks: deleteField(),
      lastCheckInDate: deleteField(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Subsequent daily check-in (from null lastCheckInAt) succeeds!
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 265,
      totalEarned: 265,
      streakDays: 3,
      lastCheckInAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Game reward + taskLog succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 270,
      totalEarned: 270,
      captchaToday: 1,
      quizToday: 0,
      scratchToday: 0,
      spinToday: 0,
      todayDate: "2026-12-24",
      lastTaskAt: new Date(Date.now() - 300),
      riskFlag: false,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("taskLogs").doc("captcha_2026-12-24_abc").set({
      userId: ALICE_UID,
      taskType: "CAPTCHA",
      referenceId: "captcha_2026-12-24_abc",
      grossCoins: 10,
      ownerMarginPercent: 40,
      ownerProfitCoins: 4,
      userCoins: 6,
      adVerified: true,
      createdAt: new Date(Date.now() - 300),
    })
  );

  // Owner moderation (with mixed-case verified owner email) + audit log succeed
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({
      banned: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    ownerDb.collection("auditLogs").doc("ev_1").set({
      actorEmail: OWNER_EMAIL,
      action: "USER_BAN",
      targetId: ALICE_UID,
      details: "test",
      createdAt: new Date(Date.now() - 100),
    })
  );
});

test("Owner can moderate and refund an un-migrated legacy v1 user doc directly", async () => {
  const ts = new Date(Date.now() - 5000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const firebase = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/app");
  require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/firestore");
  const deleteField = () => firebase.firestore.FieldValue.delete();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Legacy Bob",
      email: "bob@example.com",
      referralCode: "CMBOB01",
      socialUsername: "@bob",
      todayTasks: 1,
      lastCheckInDate: "2026-12-22",
      coins: 100,
      totalEarned: 100,
      streakDays: 1,
      referralCount: 0,
      banned: false,
      riskFlag: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  await assertSucceeds(
    ownerDb.collection("users").doc(BOB_UID).update({
      captchaToday: 0,
      quizToday: 0,
      scratchToday: 0,
      spinToday: 0,
      savedAccounts: {},
      todayDate: "2026-12-24",
      socialUsername: deleteField(),
      todayTasks: deleteField(),
      lastCheckInDate: deleteField(),
      banned: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Self-referral is strictly blocked while valid referral succeeds", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "alice@example.com", ts)));

  // Self-referral (exact match and lowercase) MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      referredBy: "CMALICE1",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      referredBy: "cmalice1",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Applying another user's referral code succeeds once
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      referredBy: "CMBOB01",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Re-applying / changing referral code afterward MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      referredBy: "CMOTHER1",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Check-in and game rewards update monthlyEarned/earnedMonth and privacy-safe leaderboard", async () => {
  const ts = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "alice@example.com", ts)));

  // Daily check-in with monthlyEarned & earnedMonth
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 15,
      totalEarned: 15,
      monthlyEarned: 15,
      earnedMonth: "2026-12",
      streakDays: 1,
      lastCheckInAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Game reward with monthlyEarned & earnedMonth
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 23,
      totalEarned: 23,
      monthlyEarned: 23,
      earnedMonth: "2026-12",
      quizToday: 1,
      todayDate: "2026-12-24",
      lastTaskAt: new Date(Date.now() - 1000),
      riskFlag: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Own leaderboard entry write succeeds
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc("2026-12").collection("entries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      maskedName: "Al***ce",
      monthlyCoins: 23,
      month: "2026-12",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Authenticated user (Bob) can read/list leaderboard entries
  await assertSucceeds(
    bobDb.collection("leaderboard").doc("2026-12").collection("entries").get()
  );

  // Spoofing another user's leaderboard entry MUST FAIL
  await assertFails(
    bobDb.collection("leaderboard").doc("2026-12").collection("entries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      maskedName: "Ha***er",
      monthlyCoins: 99999,
      month: "2026-12",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Month mismatch MUST FAIL
  await assertFails(
    aliceDb.collection("leaderboard").doc("2026-12").collection("entries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      maskedName: "Al***ce",
      monthlyCoins: 50,
      month: "2026-11",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("User can list & reply to ticket messages (including admin replies) without PERMISSION_DENIED", async () => {
  const ts = new Date(Date.now() - 2000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("supportTickets").doc("tk2").set({
    userId: ALICE_UID,
    userName: "Alice",
    userEmail: "alice@example.com",
    category: "WITHDRAW",
    subject: "Delayed payout",
    lastMessage: "Help please",
    status: "OPEN",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(aliceDb.collection("supportTickets").doc("tk2").collection("messages").doc("m1").set({
    userId: ALICE_UID,
    senderRole: "USER",
    senderName: "Alice",
    body: "Help please",
    createdAt: ts,
  }));
  await assertSucceeds(ownerDb.collection("supportTickets").doc("tk2").collection("messages").doc("m2").set({
    userId: ALICE_UID,
    senderRole: "ADMIN",
    senderName: "Owner",
    body: "We are checking",
    createdAt: new Date(Date.now() - 1500),
  }));
  await assertSucceeds(ownerDb.collection("supportTickets").doc("tk2").update({
    status: "REPLIED",
    lastMessage: "We are checking",
    updatedAt: new Date(Date.now() - 1500),
  }));

  // Alice can list messages WITH userId filter AND WITHOUT (parent-ticket check)
  await assertSucceeds(
    aliceDb.collection("supportTickets").doc("tk2").collection("messages").where("userId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("supportTickets").doc("tk2").collection("messages").get()
  );

  // Bob CANNOT list Alice's ticket messages
  await assertFails(
    bobDb.collection("supportTickets").doc("tk2").collection("messages").get()
  );

  // Alice can reply back after admin reply and update status back to OPEN
  await assertSucceeds(aliceDb.collection("supportTickets").doc("tk2").collection("messages").doc("m3").set({
    userId: ALICE_UID,
    senderRole: "USER",
    senderName: "Alice",
    body: "Thank you!",
    createdAt: new Date(Date.now() - 500),
  }));
  await assertSucceeds(aliceDb.collection("supportTickets").doc("tk2").update({
    status: "OPEN",
    lastMessage: "Thank you!",
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("Referral directory, signup bonus, commission rewards, and admin commission % work end-to-end", async () => {
  const ts = new Date(Date.now() - 5000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Admin saves referralCommissionPercent (valid 0..50, invalid >50)
  const cfg = validConfig(ts);
  cfg.referralCommissionPercent = 15;
  await assertSucceeds(ownerDb.collection("appConfig").doc("public").set(cfg));
  const badCfg = Object.assign({}, cfg, { referralCommissionPercent: 80 });
  await assertFails(ownerDb.collection("appConfig").doc("public").set(badCfg));

  // Alice & Bob create profiles and publish referral codes
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "alice@example.com", ts)));
  await assertSucceeds(aliceDb.collection("referralCodes").doc("CMALICE1").set({
    ownerUid: ALICE_UID,
    code: "CMALICE1",
    createdAt: ts,
  }));
  const bobProfile = validUser(BOB_UID, "bob@example.com", ts);
  bobProfile.displayName = "Bob";
  bobProfile.referralCode = "CMBOB01";
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(bobProfile));

  // Bob looks up Alice's referral code (single get allowed, list blocked for privacy)
  await assertSucceeds(bobDb.collection("referralCodes").doc("CMALICE1").get());
  await assertFails(bobDb.collection("referralCodes").get());

  // Bob cannot self-refer via referrerUid == BOB_UID
  await assertFails(bobDb.collection("users").doc(BOB_UID).update({
    referredBy: "CMALICE1",
    referrerUid: BOB_UID,
    updatedAt: new Date(Date.now() - 3000),
  }));

  // Bob links Alice's code and creates SIGNUP reward for Alice
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).update({
    referredBy: "CMALICE1",
    referrerUid: ALICE_UID,
    updatedAt: new Date(Date.now() - 2500),
  }));
  await assertSucceeds(bobDb.collection("referralRewards").doc(`ref_signup_${BOB_UID}`).set({
    referrerUid: ALICE_UID,
    fromUid: BOB_UID,
    fromMaskedName: "B*b",
    type: "SIGNUP",
    sourceTask: "SIGNUP",
    earnedCoins: 0,
    commissionPercent: 0,
    rewardCoins: 50,
    claimed: false,
    createdAt: new Date(Date.now() - 2500),
  }));

  // Bob earns a game reward and emits a COMMISSION reward for Alice
  await assertSucceeds(bobDb.collection("referralRewards").doc("ref_comm_bob_game1").set({
    referrerUid: ALICE_UID,
    fromUid: BOB_UID,
    fromMaskedName: "B*b",
    type: "COMMISSION",
    sourceTask: "CAPTCHA",
    earnedCoins: 80,
    commissionPercent: 15,
    rewardCoins: 12,
    claimed: false,
    createdAt: new Date(Date.now() - 2000),
  }));

  // Bob cannot read Alice's unclaimed rewards list
  await assertFails(
    bobDb.collection("referralRewards").where("referrerUid", "==", ALICE_UID).get()
  );

  // Alice queries, claims both rewards via Tier 2g, and marks claimed = true
  await assertSucceeds(
    aliceDb.collection("referralRewards").where("referrerUid", "==", ALICE_UID).where("claimed", "==", false).get()
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({
    coins: 62,
    totalEarned: 62,
    monthlyEarned: 62,
    earnedMonth: "2026-12",
    referralIncome: 62,
    referralCount: 1,
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(aliceDb.collection("referralRewards").doc(`ref_signup_${BOB_UID}`).update({
    claimed: true,
  }));
  await assertSucceeds(aliceDb.collection("referralRewards").doc("ref_comm_bob_game1").update({
    claimed: true,
  }));
});

test("Daily withdraw limit, fcmToken sync, and privacy-safe recentPayouts work strictly", async () => {
  const ts = new Date(Date.now() - 5000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Seed appConfig with maxWithdrawPerDay = 2 and Alice with 5000 coins
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("appConfig").doc("public").set({
      appName: "CoinMint",
      notice: "Hi",
      maintenance: false,
      maintenanceMessage: "Down",
      minRequiredVersionCode: 1,
      latestVersionCode: 1,
      latestVersionName: "2.0",
      updateUrl: "",
      updateMessage: "",
      ownerMarginPercent: 30,
      coinsPerUsd: 1000,
      usdToBdtRate: 120,
      captchaCoins: 10,
      quizCoins: 12,
      scratchMinCoins: 5,
      scratchMaxCoins: 25,
      spinRewards: [5, 10],
      dailyCheckInCoins: 20,
      referralBonusCoins: 100,
      referralCommissionPercent: 10,
      captchaDailyLimit: 15,
      quizDailyLimit: 15,
      scratchDailyLimit: 10,
      spinDailyLimit: 10,
      cooldownSeconds: 20,
      minWithdrawCoins: 1000,
      maxWithdrawPerDay: 2,
      withdrawOptions: [{ id: "bkash_bdt", label: "bKash", network: "Mobile Banking", currency: "BDT", minCoins: 1000, enabled: true }],
      adNetwork: "TEST",
      adAppId: "",
      adRewardedUnitId: "",
      securityEnforceVpn: true,
      securityEnforceAdBlock: true,
      securityEnforceRoot: true,
      securityEnforceMod: true,
      updatedAt: ts,
    });
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Rahman",
      email: "alice@example.com",
      referralCode: "CMALICE9",
      coins: 5000,
      totalEarned: 5000,
      captchaToday: 0,
      quizToday: 0,
      scratchToday: 0,
      spinToday: 0,
      todayDate: "2026-12-25",
      streakDays: 1,
      referralCount: 0,
      savedAccounts: {},
      banned: false,
      riskFlag: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // 1) User saves FCM token via Tier 2h
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({
    fcmToken: "fcm_sample_token_123456",
    updatedAt: new Date(Date.now() - 4000),
  }));

  // 2) Withdraw #1 (limit = 2) succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({
    coins: 4000,
    savedAccounts: { bkash_bdt: "01712345678" },
    withdrawToday: 1,
    withdrawTodayDate: "2026-12-25",
    updatedAt: new Date(Date.now() - 3000),
  }));

  // 3) Withdraw #2 (limit = 2) succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({
    coins: 3000,
    savedAccounts: { bkash_bdt: "01712345678" },
    withdrawToday: 2,
    withdrawTodayDate: "2026-12-25",
    updatedAt: new Date(Date.now() - 2000),
  }));

  // 4) Withdraw #3 same day MUST fail (exceeds maxWithdrawPerDay = 2)
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({
    coins: 2000,
    savedAccounts: { bkash_bdt: "01712345678" },
    withdrawToday: 3,
    withdrawTodayDate: "2026-12-25",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // 5) Privacy-safe recentPayouts: owner can write, user can read, user cannot write, owner cannot leak email
  await assertSucceeds(ownerDb.collection("recentPayouts").doc("wd_1").set({
    maskedName: "Al***an",
    coins: 1000,
    fiatAmount: 120,
    currency: "BDT",
    method: "bKash",
    network: "Mobile Banking",
    paidDate: "2026-12-25",
    paidAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(aliceDb.collection("recentPayouts").get());
  await assertFails(aliceDb.collection("recentPayouts").doc("wd_fake").set({
    maskedName: "Ha***er",
    coins: 9999,
    fiatAmount: 500,
    currency: "BDT",
    method: "bKash",
    network: "Mobile Banking",
    paidDate: "2026-12-25",
    paidAt: new Date(Date.now() - 500),
  }));
  await assertFails(ownerDb.collection("recentPayouts").doc("wd_leak").set({
    maskedName: "Al***an",
    userEmail: "alice@example.com",
    coins: 1000,
    fiatAmount: 120,
    currency: "BDT",
    method: "bKash",
    network: "Mobile Banking",
    paidDate: "2026-12-25",
    paidAt: new Date(Date.now() - 500),
  }));
});

test("First/repeat withdraw minimums, withdrawCount increment, and Owner user details edit work strictly", async () => {
  const ts = new Date(Date.now() - 5000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Owner sets firstWithdrawMinCoins and subsequentWithdrawMinCoins
  const cfg = validConfig(ts);
  cfg.firstWithdrawMinCoins = 500;
  cfg.subsequentWithdrawMinCoins = 1000;
  await assertSucceeds(ownerDb.collection("appConfig").doc("public").set(cfg));

  // Invalid firstWithdrawMinCoins (< 10) MUST fail
  const badCfg = Object.assign({}, cfg, { firstWithdrawMinCoins: 1 });
  await assertFails(ownerDb.collection("appConfig").doc("public").set(badCfg));

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "alice@example.com", ts)));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({ coins: 3000, totalEarned: 3000 });
  });

  // Valid withdraw increments withdrawCount 0 -> 1
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).update({
    coins: 2500,
    savedAccounts: { bkash: "01712345678" },
    withdrawToday: 1,
    withdrawTodayDate: "2026-12-25",
    withdrawCount: 1,
    updatedAt: new Date(Date.now() - 2000),
  }));

  // Forged withdrawCount jump (1 -> 5) MUST fail
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({
    coins: 1500,
    savedAccounts: { bkash: "01712345678" },
    withdrawToday: 2,
    withdrawTodayDate: "2026-12-25",
    withdrawCount: 5,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Owner edits full user details (displayName, coins, totalEarned, streakDays, withdrawCount, riskFlag)
  await assertSucceeds(ownerDb.collection("users").doc(ALICE_UID).update({
    displayName: "Alice Updated",
    coins: 4200,
    totalEarned: 6000,
    streakDays: 7,
    referralCount: 3,
    referralIncome: 300,
    withdrawCount: 2,
    banned: false,
    riskFlag: true,
    updatedAt: new Date(Date.now() - 500),
  }));

  // Non-owner cannot edit another user's details
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({
    displayName: "Hacked",
    coins: 99999,
    updatedAt: new Date(Date.now() - 200),
  }));
});

test("balanceLogs, notification deep-link fields, and ticket close/reopen enforce strict security", async () => {
  const ts = new Date(Date.now() - 3000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // 1) balanceLogs: owner creates, user reads own, user/bob cannot write/read others
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("balanceLogs").doc("adj_1").set({
      userId: ALICE_UID,
      type: "ADD",
      amount: 250,
      balanceBefore: 100,
      balanceAfter: 350,
      reason: "Bonus reward",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("balanceLogs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("balanceLogs").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("balanceLogs").doc("adj_fake").set({
      userId: ALICE_UID,
      type: "ADD",
      amount: 9999,
      balanceBefore: 350,
      balanceAfter: 10349,
      reason: "Hack",
      createdAt: ts,
    })
  );
  await assertFails(
    ownerDb.collection("users").doc(ALICE_UID).collection("balanceLogs").doc("adj_1").delete()
  );

  // 2) Notification deep-link fields (targetScreen & targetId)
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_dl_1").set({
      title: "Leaves Added",
      body: "Admin added 250 leaves",
      category: "GENERAL",
      read: false,
      targetScreen: "ACTIVITIES",
      targetId: "adj_1",
      createdAt: ts,
    })
  );
  await assertFails(
    ownerDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_dl_bad").set({
      title: "Bad Link",
      body: "Too long screen name",
      category: "GENERAL",
      read: false,
      targetScreen: "X".repeat(60),
      targetId: "adj_1",
      createdAt: ts,
    })
  );

  // 3) Support ticket close (user + admin) & reopen (admin only)
  await assertSucceeds(aliceDb.collection("supportTickets").doc("tk_close").set({
    userId: ALICE_UID,
    userName: "Alice",
    userEmail: "alice@example.com",
    category: "OTHER",
    subject: "Quick question",
    lastMessage: "Need help with leaves",
    status: "OPEN",
    createdAt: ts,
    updatedAt: ts,
  }));
  // User closes own OPEN ticket
  await assertSucceeds(aliceDb.collection("supportTickets").doc("tk_close").update({
    status: "CLOSED",
    updatedAt: new Date(Date.now() - 2000),
  }));
  // User CANNOT reopen their CLOSED ticket
  await assertFails(aliceDb.collection("supportTickets").doc("tk_close").update({
    status: "OPEN",
    updatedAt: new Date(Date.now() - 1500),
  }));
  // Owner CAN reopen CLOSED ticket
  await assertSucceeds(ownerDb.collection("supportTickets").doc("tk_close").update({
    status: "OPEN",
    updatedAt: new Date(Date.now() - 1000),
  }));
  // Owner CAN close again without replying
  await assertSucceeds(ownerDb.collection("supportTickets").doc("tk_close").update({
    status: "CLOSED",
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("Contests, active referrals, nonCheckInEarned, contentSubmissions, and news enforce strict rules", async () => {
  const ts = new Date(Date.now() - 4000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Seed config with contest rules
  const cfg = validConfig(ts);
  cfg.contestLeaderboardMinLevel = 10;
  cfg.contestLbPrize1Usd = 15;
  cfg.contestLbPrize2Usd = 10;
  cfg.contestLbPrize3Usd = 5;
  cfg.contestReferralMinActive = 10;
  cfg.contestReferralMinIncome = 1000;
  cfg.contestActiveRefMinEarned = 100;
  cfg.contestRefPrize1Usd = 15;
  cfg.contestRefPrize2Usd = 10;
  cfg.contestRefPrize3Usd = 5;
  cfg.contestContentPoolUsd = 1000;
  cfg.contestContentMaxSubmissions = 5;
  cfg.contestLeaderboardMinParticipants = 10;
  cfg.contestReferralMinParticipants = 10;
  cfg.offerwallEnabled = true;
  cfg.offerwallCoinsMultiplier = 100;
  cfg.socialEnabled = true;
  cfg.prSocialCoinsMultiplier = 1000;
  cfg.socialAllowLikes = true;
  cfg.socialAllowFollows = true;
  await assertSucceeds(ownerDb.collection("appConfig").doc("public").set(cfg));
  await assertFails(ownerDb.collection("appConfig").doc("public").set(Object.assign({}, cfg, { contestLeaderboardMinParticipants: 0 })));
  await assertFails(ownerDb.collection("appConfig").doc("public").set(Object.assign({}, cfg, { contestReferralMinParticipants: 0 })));
  await assertFails(ownerDb.collection("appConfig").doc("public").set(Object.assign({}, cfg, { offerwallCoinsMultiplier: 0 })));
  await assertFails(ownerDb.collection("appConfig").doc("public").set(Object.assign({}, cfg, { prSocialCoinsMultiplier: 0 })));

  // Clients cannot forge offerwallLogs; users can read own, owner can read all
  await assertFails(aliceDb.collection("offerwallLogs").doc("ow_fake1").set({
    userId: ALICE_UID,
    transId: "fake1",
    provider: "OFFERWALL_ME",
    type: "CREDIT",
    coins: 500,
    createdAt: ts,
  }));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("offerwallLogs").doc("ow_tx1").set({
      userId: ALICE_UID,
      transId: "tx1",
      provider: "OFFERWALL_ME",
      type: "CREDIT",
      coins: 50,
      createdAt: ts,
    });
    await ctx.firestore().collection("socialAccounts").doc(ALICE_UID).set({
      userId: ALICE_UID,
      igUsername: "alice_ig",
      status: "CONFIRMED",
      totalCompleted: 1,
      totalLeavesEarned: 10,
      updatedAt: ts,
    });
    await ctx.firestore().collection("socialUsernames").doc("alice_ig").set({
      userId: ALICE_UID,
      igUsername: "alice_ig",
      createdAt: ts,
    });
    await ctx.firestore().collection("socialTaskLogs").doc("soc_tx1").set({
      userId: ALICE_UID,
      orderId: "123",
      leaves: 10,
      status: "PAID",
      createdAt: ts,
    });
  });
  await assertSucceeds(aliceDb.collection("offerwallLogs").doc("ow_tx1").get());
  await assertFails(bobDb.collection("offerwallLogs").doc("ow_tx1").get());
  await assertSucceeds(ownerDb.collection("offerwallLogs").doc("ow_tx1").get());

  // PR.Social zero-trust checks: clients cannot write; users read own account/log; username lock owner-only
  await assertFails(aliceDb.collection("socialAccounts").doc(ALICE_UID).set({ userId: ALICE_UID, igUsername: "fake", status: "CONFIRMED" }));
  await assertSucceeds(aliceDb.collection("socialAccounts").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("socialAccounts").doc(ALICE_UID).get());
  await assertSucceeds(ownerDb.collection("socialAccounts").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("socialUsernames").doc("alice_ig").get());
  await assertSucceeds(ownerDb.collection("socialUsernames").doc("alice_ig").get());
  await assertFails(aliceDb.collection("socialTaskLogs").doc("soc_fake").set({ userId: ALICE_UID, leaves: 999, status: "PAID" }));
  await assertSucceeds(aliceDb.collection("socialTaskLogs").doc("soc_tx1").get());
  await assertFails(bobDb.collection("socialTaskLogs").doc("soc_tx1").get());
  await assertSucceeds(ownerDb.collection("socialTaskLogs").doc("soc_tx1").get());

  // Seed Alice & Bob profiles
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUser(ALICE_UID, "alice@example.com", ts)));
  const bobProfile = validUser(BOB_UID, "bob@example.com", ts);
  bobProfile.displayName = "Bob";
  bobProfile.referralCode = "CMBOB01";
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(bobProfile));

  // 1) leaderboard entry with optional totalEarned succeeds
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc("2026-12").collection("entries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      maskedName: "Al***ce",
      monthlyCoins: 150,
      totalEarned: 2500,
      month: "2026-12",
      updatedAt: ts,
    })
  );

  // 2) nonCheckInEarned increments properly on game reward
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      coins: 120,
      totalEarned: 120,
      nonCheckInEarned: 120,
      captchaToday: 1,
      todayDate: "2026-12-26",
      lastTaskAt: new Date(Date.now() - 2000),
      riskFlag: false,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // 3) activeReferrals/{fromUid}: Bob qualifies (>= 100 nonCheckInEarned), cannot spoof self or exceed own nonCheckInEarned
  await assertFails(
    bobDb.collection("activeReferrals").doc(BOB_UID).set({
      referrerUid: BOB_UID,
      fromUid: BOB_UID,
      fromMaskedName: "B*b",
      nonCheckInEarned: 120,
      createdAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("activeReferrals").doc(BOB_UID).set({
      referrerUid: ALICE_UID,
      fromUid: BOB_UID,
      fromMaskedName: "B*b",
      nonCheckInEarned: 500,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("activeReferrals").doc(BOB_UID).set({
      referrerUid: ALICE_UID,
      fromUid: BOB_UID,
      fromMaskedName: "B*b",
      nonCheckInEarned: 120,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("activeReferrals").where("referrerUid", "==", ALICE_UID).get()
  );

  // 4) referralContest/{userId}: own entry succeeds without extra 'qualified' field, spoofing fails
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({
      referralIncome: 1200,
      totalEarned: 2500,
    });
  });
  await assertSucceeds(
    aliceDb.collection("referralContest").doc(ALICE_UID).set({
      userId: ALICE_UID,
      maskedName: "Al***ce",
      activeReferrals: 10,
      referralIncome: 1200,
      totalEarned: 2500,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("referralContest").doc(ALICE_UID).set({
      userId: ALICE_UID,
      maskedName: "Al***ce",
      activeReferrals: 10,
      referralIncome: 1200,
      totalEarned: 2500,
      qualified: true,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("referralContest").doc(ALICE_UID).set({
      userId: ALICE_UID,
      maskedName: "Ha***er",
      activeReferrals: 99,
      referralIncome: 99999,
      totalEarned: 99999,
      updatedAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("referralContest").get());

  // 5) contentSubmissions/{id}: user creates OBSERVING 7d, cannot self-approve; owner approves/extends 30d
  await assertSucceeds(
    aliceDb.collection("contentSubmissions").doc("sub_1").set({
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      userTotalEarned: 2500,
      platform: "YOUTUBE",
      profileUrl: "https://youtube.com/@alice",
      videoUrl: "https://youtube.com/watch?v=abc123",
      note: "Review video",
      status: "OBSERVING",
      observeDays: 7,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("contentSubmissions").doc("sub_bad").set({
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      userTotalEarned: 2500,
      platform: "YOUTUBE",
      profileUrl: "https://youtube.com/@alice",
      videoUrl: "https://youtube.com/watch?v=abc123",
      note: "Auto approve",
      status: "APPROVED",
      observeDays: 7,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("contentSubmissions").doc("sub_1").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("contentSubmissions").doc("sub_1").get());
  await assertSucceeds(
    ownerDb.collection("contentSubmissions").doc("sub_1").update({
      status: "OBSERVING",
      observeDays: 30,
      adminNote: "Checking retention for 30 days",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("contentSubmissions").doc("sub_1").update({
      status: "APPROVED",
      observeDays: 30,
      adminNote: "Great video!",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 6) news/{newsId}: owner creates, pins, deletes; signed-in user reads only
  await assertSucceeds(
    ownerDb.collection("news").doc("nw_1").set({
      title: "Contest Live!",
      body: "Join Leafboard, Content, and Referral contests now.",
      tag: "CONTEST",
      pinned: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("news").get());
  await assertFails(
    aliceDb.collection("news").doc("nw_fake").set({
      title: "Fake News",
      body: "Should be blocked",
      tag: "NEWS",
      pinned: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    ownerDb.collection("news").doc("nw_1").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(ownerDb.collection("news").doc("nw_1").delete());
});

test("Referral Marketplace collections enforce zero-trust Worker-only writes and strict read scoping", async () => {
  const ts = new Date(Date.now() - 2000);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("advertiserWallets").doc(ALICE_UID).set({ userId: ALICE_UID, availableUsd: 5, reservedUsd: 1, frozenUsd: 0, spentUsd: 0, updatedAt: ts });
    await db.collection("advertiserLedger").doc("tx1").set({ userId: ALICE_UID, type: "DEPOSIT", amountUsd: 5, createdAt: ts });
    await db.collection("marketplaceDeposits").doc("mpd_1").set({ userId: ALICE_UID, provider: "BINANCE_PAY", amountUsd: 5, status: "VERIFIED", createdAt: ts });
    await db.collection("marketplaceCampaigns").doc("cmp_active").set({ advertiserId: ALICE_UID, status: "ACTIVE", name: "Test App", createdAt: ts });
    await db.collection("marketplaceCampaigns").doc("cmp_paused").set({ advertiserId: ALICE_UID, status: "PAUSED", name: "Hidden App", createdAt: ts });
    await db.collection("marketplaceSubmissions").doc("sub_1").set({ campaignId: "cmp_active", advertiserId: ALICE_UID, workerId: BOB_UID, status: "PENDING", createdAt: ts });
    await db.collection("marketplaceDisputes").doc("dsp_1").set({ submissionId: "sub_1", advertiserId: ALICE_UID, workerId: BOB_UID, type: "APPEAL", status: "OPEN", createdAt: ts });
    await db.collection("marketplaceBlocks").doc(`${ALICE_UID}_${BOB_UID}`).set({ advertiserId: ALICE_UID, workerId: BOB_UID, createdAt: ts });
    await db.collection("marketplaceReports").doc("rpt_1").set({ reporterId: BOB_UID, targetType: "CAMPAIGN", targetId: "cmp_active", status: "OPEN", createdAt: ts });
  });

  // All client writes MUST fail
  await assertFails(aliceDb.collection("advertiserWallets").doc(ALICE_UID).set({ userId: ALICE_UID, availableUsd: 999 }));
  await assertFails(aliceDb.collection("advertiserLedger").doc("fake").set({ userId: ALICE_UID, amountUsd: 100 }));
  await assertFails(aliceDb.collection("marketplaceDeposits").doc("fake").set({ userId: ALICE_UID, status: "VERIFIED" }));
  await assertFails(aliceDb.collection("marketplaceCampaigns").doc("fake").set({ advertiserId: ALICE_UID, status: "ACTIVE" }));
  await assertFails(bobDb.collection("marketplaceSubmissions").doc("sub_1").update({ status: "APPROVED" }));
  await assertFails(bobDb.collection("marketplaceDisputes").doc("dsp_1").update({ status: "RESOLVED" }));
  await assertFails(aliceDb.collection("marketplaceBlocks").doc("b2").set({ advertiserId: ALICE_UID, workerId: BOB_UID }));
  await assertFails(bobDb.collection("marketplaceReports").doc("r2").set({ reporterId: BOB_UID }));

  // Read isolation
  await assertSucceeds(aliceDb.collection("advertiserWallets").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("advertiserWallets").doc(ALICE_UID).get());
  await assertSucceeds(ownerDb.collection("advertiserWallets").doc(ALICE_UID).get());

  await assertSucceeds(aliceDb.collection("advertiserLedger").doc("tx1").get());
  await assertFails(bobDb.collection("advertiserLedger").doc("tx1").get());

  await assertSucceeds(aliceDb.collection("marketplaceDeposits").doc("mpd_1").get());
  await assertFails(bobDb.collection("marketplaceDeposits").doc("mpd_1").get());

  await assertSucceeds(bobDb.collection("marketplaceCampaigns").doc("cmp_active").get());
  await assertFails(bobDb.collection("marketplaceCampaigns").doc("cmp_paused").get());
  await assertSucceeds(aliceDb.collection("marketplaceCampaigns").doc("cmp_paused").get());

  await assertSucceeds(aliceDb.collection("marketplaceSubmissions").doc("sub_1").get());
  await assertSucceeds(bobDb.collection("marketplaceSubmissions").doc("sub_1").get());

  await assertSucceeds(aliceDb.collection("marketplaceDisputes").doc("dsp_1").get());
  await assertSucceeds(bobDb.collection("marketplaceDisputes").doc("dsp_1").get());

  await assertSucceeds(aliceDb.collection("marketplaceBlocks").doc(`${ALICE_UID}_${BOB_UID}`).get());
  await assertSucceeds(bobDb.collection("marketplaceReports").doc("rpt_1").get());
  await assertFails(aliceDb.collection("marketplaceReports").doc("rpt_1").get());
  await assertSucceeds(ownerDb.collection("marketplaceReports").doc("rpt_1").get());
});
