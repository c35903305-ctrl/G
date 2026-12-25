const { onCall, HttpsError } = require("firebase-functions/v2/https");
const {
  onDocumentCreated,
  onDocumentUpdated,
} = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const DATABASE_ID = "ai-studio-android-f8fa6e9a-95f9-4e68-865a-f10a84b3b702";
const db = getFirestore(DATABASE_ID);
const messaging = getMessaging();

const TOPIC_GLOBAL = "coinmint_global";
const TOPIC_ADMIN = "coinmint_admin";
const CHANNEL_IMPORTANT = "coinmint_important";
const CHANNEL_GENERAL = "coinmint_general";

function todayUtcIso(date = new Date()) {
  return date.toISOString().slice(0, 10);
}

function monthUtcIso(date = new Date()) {
  return date.toISOString().slice(0, 7);
}

function maskName(rawName) {
  const clean = String(rawName || "").trim().replace(/\s+/g, " ");
  if (!clean) return "Pl***r";
  if (clean.length <= 2) return `${clean[0]}*`;
  if (clean.length <= 4) return `${clean[0]}${"*".repeat(clean.length - 2)}${clean[clean.length - 1]}`;
  return `${clean.slice(0, 2)}***${clean.slice(-2)}`;
}

function splitProfit(grossCoins, marginPercent) {
  const gross = Math.max(1, Math.floor(Number(grossCoins) || 0));
  const margin = Math.min(90, Math.max(0, Math.floor(Number(marginPercent) || 0)));
  const ownerProfitCoins = Math.floor((gross * margin) / 100);
  const userCoins = Math.max(1, gross - ownerProfitCoins);
  return { grossCoins: gross, ownerMarginPercent: margin, ownerProfitCoins, userCoins };
}

function round(val, decimals) {
  const factor = Math.pow(10, decimals);
  return Math.round(val * factor) / factor;
}

async function getAppConfig() {
  const snap = await db.collection("appConfig").doc("public").get();
  return snap.exists ? snap.data() : {};
}

async function creditReferralCommissionTx(tx, { fromUid, fromName, referrerUid, sourceTask, earnedCoins, commissionPercent }) {
  const safePct = Math.min(50, Math.max(0, Math.floor(Number(commissionPercent) || 0)));
  if (!referrerUid || referrerUid === fromUid || safePct <= 0 || earnedCoins <= 0) return;
  const rewardCoins = Math.min(5000, Math.floor((earnedCoins * safePct) / 100));
  if (rewardCoins < 1) return;

  const refUserRef = db.collection("users").doc(referrerUid);
  const refSnap = await tx.get(refUserRef);
  if (!refSnap.exists) return;
  const refData = refSnap.data();
  tx.update(refUserRef, {
    coins: (refData.coins || 0) + rewardCoins,
    totalEarned: (refData.totalEarned || 0) + rewardCoins,
    referralIncome: (refData.referralIncome || 0) + rewardCoins,
    updatedAt: FieldValue.serverTimestamp(),
  });

  const rewardRef = db.collection("referralRewards").doc(`comm_${Date.now()}_${fromUid.slice(0, 6)}`);
  tx.set(rewardRef, {
    referrerUid,
    fromUid,
    fromMaskedName: maskName(fromName),
    type: "COMMISSION",
    sourceTask,
    earnedCoins,
    commissionPercent: safePct,
    rewardCoins,
    claimed: true,
    createdAt: FieldValue.serverTimestamp(),
  });
}

/**
 * 1) Server-authoritative Daily Check-In
 */
exports.claimDailyCheckIn = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");

  const cfg = await getAppConfig();
  const split = splitProfit(cfg.dailyCheckInCoins ?? 20, cfg.ownerMarginPercent ?? 35);
  const now = new Date();
  const today = todayUtcIso(now);
  const currentMonth = monthUtcIso(now);

  const uRef = db.collection("users").doc(uid);
  const lbRef = db.collection("leaderboard").doc(currentMonth).collection("entries").doc(uid);
  const logRef = uRef.collection("taskLogs").doc(`checkin_${today}_${Date.now()}`);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(uRef);
    if (!snap.exists) throw new HttpsError("not-found", "Profile not found.");
    const user = snap.data();
    if (user.banned) throw new HttpsError("permission-denied", "Account is suspended.");

    const lastMs = user.lastCheckInAt?.toMillis?.() ?? 0;
    if (lastMs > 0 && todayUtcIso(new Date(lastMs)) === today) {
      throw new HttpsError("failed-precondition", "Already claimed today.");
    }

    const diffHrs = (now.getTime() - lastMs) / 3600000;
    const nextStreak = lastMs > 0 && diffHrs >= 12 && diffHrs <= 48 ? (user.streakDays || 0) + 1 : 1;
    const nextMonthly = user.earnedMonth === currentMonth ? (user.monthlyEarned || 0) + split.userCoins : split.userCoins;

    await creditReferralCommissionTx(tx, {
      fromUid: uid,
      fromName: user.displayName,
      referrerUid: user.referrerUid,
      sourceTask: "CHECK_IN",
      earnedCoins: split.userCoins,
      commissionPercent: cfg.referralCommissionPercent ?? 10,
    });

    tx.update(uRef, {
      coins: (user.coins || 0) + split.userCoins,
      totalEarned: (user.totalEarned || 0) + split.userCoins,
      monthlyEarned: nextMonthly,
      earnedMonth: currentMonth,
      streakDays: nextStreak,
      lastCheckInAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(logRef, {
      userId: uid,
      taskType: "CHECK_IN",
      referenceId: logRef.id,
      grossCoins: split.grossCoins,
      ownerMarginPercent: split.ownerMarginPercent,
      ownerProfitCoins: split.ownerProfitCoins,
      userCoins: split.userCoins,
      adVerified: true,
      createdAt: FieldValue.serverTimestamp(),
    });
    tx.set(lbRef, {
      userId: uid,
      maskedName: maskName(user.displayName),
      monthlyCoins: nextMonthly,
      month: currentMonth,
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  return { earnedCoins: split.userCoins };
});

/**
 * 2) Server-authoritative Game Reward (enforces daily limits, server reward bounds & profit split)
 */
exports.claimGameReward = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");

  const taskType = String(request.data?.taskType || "").toUpperCase();
  if (!["CAPTCHA", "QUIZ", "SCRATCH"].includes(taskType)) {
    throw new HttpsError("invalid-argument", "Unsupported task type.");
  }

  const cfg = await getAppConfig();
  let grossCoins = 10;
  let limit = 15;
  let counterField = "captchaToday";

  if (taskType === "CAPTCHA") {
    grossCoins = Number(cfg.captchaCoins ?? 10);
    limit = Number(cfg.captchaDailyLimit ?? 15);
    counterField = "captchaToday";
  } else if (taskType === "QUIZ") {
    grossCoins = Number(cfg.quizCoins ?? 12);
    limit = Number(cfg.quizDailyLimit ?? 15);
    counterField = "quizToday";
  } else if (taskType === "SCRATCH") {
    const sMin = Math.max(1, Number(cfg.scratchMinCoins ?? 5));
    const sMax = Math.max(sMin, Number(cfg.scratchMaxCoins ?? 25));
    grossCoins = sMin + Math.floor(Math.random() * (sMax - sMin + 1));
    limit = Number(cfg.scratchDailyLimit ?? 10);
    counterField = "scratchToday";
  }

  const split = splitProfit(grossCoins, cfg.ownerMarginPercent ?? 35);
  const now = new Date();
  const today = todayUtcIso(now);
  const currentMonth = monthUtcIso(now);
  const uRef = db.collection("users").doc(uid);
  const lbRef = db.collection("leaderboard").doc(currentMonth).collection("entries").doc(uid);
  const logRef = uRef.collection("taskLogs").doc(`${taskType.toLowerCase()}_${today}_${Date.now()}`);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(uRef);
    if (!snap.exists) throw new HttpsError("not-found", "Profile not found.");
    const user = snap.data();
    if (user.banned) throw new HttpsError("permission-denied", "Account is suspended.");

    const sameDay = user.todayDate === today;
    const cToday = sameDay ? (user.captchaToday || 0) : 0;
    const qToday = sameDay ? (user.quizToday || 0) : 0;
    const scToday = sameDay ? (user.scratchToday || 0) : 0;
    const spToday = sameDay ? (user.spinToday || 0) : 0;

    const currentCount =
      counterField === "captchaToday" ? cToday : counterField === "quizToday" ? qToday : scToday;
    if (currentCount >= limit) {
      throw new HttpsError("resource-exhausted", `Daily limit reached (${limit}/${limit}).`);
    }

    const nextMonthly = user.earnedMonth === currentMonth ? (user.monthlyEarned || 0) + split.userCoins : split.userCoins;

    await creditReferralCommissionTx(tx, {
      fromUid: uid,
      fromName: user.displayName,
      referrerUid: user.referrerUid,
      sourceTask: taskType,
      earnedCoins: split.userCoins,
      commissionPercent: cfg.referralCommissionPercent ?? 10,
    });

    tx.update(uRef, {
      coins: (user.coins || 0) + split.userCoins,
      totalEarned: (user.totalEarned || 0) + split.userCoins,
      monthlyEarned: nextMonthly,
      earnedMonth: currentMonth,
      captchaToday: counterField === "captchaToday" ? cToday + 1 : cToday,
      quizToday: counterField === "quizToday" ? qToday + 1 : qToday,
      scratchToday: counterField === "scratchToday" ? scToday + 1 : scToday,
      spinToday: spToday,
      todayDate: today,
      lastTaskAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(logRef, {
      userId: uid,
      taskType,
      referenceId: logRef.id,
      grossCoins: split.grossCoins,
      ownerMarginPercent: split.ownerMarginPercent,
      ownerProfitCoins: split.ownerProfitCoins,
      userCoins: split.userCoins,
      adVerified: true,
      createdAt: FieldValue.serverTimestamp(),
    });
    tx.set(lbRef, {
      userId: uid,
      maskedName: maskName(user.displayName),
      monthlyCoins: nextMonthly,
      month: currentMonth,
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  return { earnedCoins: split.userCoins };
});

/**
 * 3) Server-authoritative Referral Code application (blocks self-referral & credits referrer immediately)
 */
exports.applyReferralCode = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");

  const code = String(request.data?.code || "").trim().toUpperCase();
  if (code.length < 4 || code.length > 24) {
    throw new HttpsError("invalid-argument", "Invalid referral code.");
  }

  const cfg = await getAppConfig();
  const bonusCoins = Math.min(5000, Math.max(1, Number(cfg.referralBonusCoins ?? 100)));

  const codeRef = db.collection("referralCodes").doc(code);
  const uRef = db.collection("users").doc(uid);

  await db.runTransaction(async (tx) => {
    const [uSnap, cSnap] = await Promise.all([tx.get(uRef), tx.get(codeRef)]);
    if (!uSnap.exists) throw new HttpsError("not-found", "Profile not found.");
    if (!cSnap.exists) throw new HttpsError("not-found", "Referral code not found.");

    const user = uSnap.data();
    const referrerUid = cSnap.data().ownerUid;

    if (user.referredBy) throw new HttpsError("failed-precondition", "Referral code already applied.");
    if (referrerUid === uid || String(user.referralCode || "").toUpperCase() === code) {
      throw new HttpsError("failed-precondition", "You cannot use your own referral code.");
    }

    const rRef = db.collection("users").doc(referrerUid);
    const rSnap = await tx.get(rRef);
    if (!rSnap.exists) throw new HttpsError("not-found", "Referrer not found.");
    const referrer = rSnap.data();

    tx.update(uRef, {
      referredBy: code,
      referrerUid,
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.update(rRef, {
      coins: (referrer.coins || 0) + bonusCoins,
      totalEarned: (referrer.totalEarned || 0) + bonusCoins,
      referralCount: (referrer.referralCount || 0) + 1,
      referralIncome: (referrer.referralIncome || 0) + bonusCoins,
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(db.collection("referralRewards").doc(`signup_${uid}`), {
      referrerUid,
      fromUid: uid,
      fromMaskedName: maskName(user.displayName),
      type: "SIGNUP",
      sourceTask: "SIGNUP",
      earnedCoins: 0,
      commissionPercent: 0,
      rewardCoins: bonusCoins,
      claimed: true,
      createdAt: FieldValue.serverTimestamp(),
    });
  });

  return { ok: true, bonusCoins };
});

/**
 * 4) Server-authoritative Withdraw Submission (atomic balance check + maxWithdrawPerDay enforcement)
 */
exports.submitWithdraw = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");

  const optionId = String(request.data?.optionId || "").trim();
  const accountDetails = String(request.data?.accountDetails || "").trim().slice(0, 140);
  const coins = Math.floor(Number(request.data?.coins) || 0);
  const usdtToBdtRate = Math.max(10, Math.min(500, Number(request.data?.usdtToBdtRate) || 120));

  const cfg = await getAppConfig();
  const options = Array.isArray(cfg.withdrawOptions) ? cfg.withdrawOptions : [];
  const option = options.find((o) => o.id === optionId && o.enabled !== false);
  if (!option) throw new HttpsError("invalid-argument", "Invalid withdraw option.");
  if (accountDetails.length < 6) throw new HttpsError("invalid-argument", "Invalid account details.");
  if (coins < Math.max(10, Number(option.minCoins || 1000))) {
    throw new HttpsError("invalid-argument", `Minimum withdraw is ${option.minCoins} coins.`);
  }

  const maxPerDay = Math.min(20, Math.max(1, Number(cfg.maxWithdrawPerDay ?? 3)));
  const coinsPerUsd = Math.max(10, Number(cfg.coinsPerUsd ?? 1000));
  const isBdt = String(option.currency || "").toUpperCase() === "BDT";
  const fiatAmount = Math.max(
    0.01,
    isBdt ? round((coins / coinsPerUsd) * usdtToBdtRate, 2) : round(coins / coinsPerUsd, 4)
  );

  const today = todayUtcIso();
  const uRef = db.collection("users").doc(uid);
  const reqRef = db.collection("withdrawRequests").doc(`wd_${Date.now()}_${uid.slice(0, 6)}`);

  let userName = "Player";
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(uRef);
    if (!snap.exists) throw new HttpsError("not-found", "Profile not found.");
    const user = snap.data();
    if (user.banned) throw new HttpsError("permission-denied", "Account is suspended.");
    if ((user.coins || 0) < coins) throw new HttpsError("failed-precondition", "Insufficient balance.");

    const usedToday = user.withdrawTodayDate === today ? (user.withdrawToday || 0) : 0;
    if (usedToday >= maxPerDay) {
      throw new HttpsError("resource-exhausted", `Daily withdraw limit reached (${usedToday}/${maxPerDay}).`);
    }
    userName = String(user.displayName || "Player").slice(0, 80);

    const savedAccounts = { ...(user.savedAccounts || {}), [option.id]: accountDetails };
    tx.update(uRef, {
      coins: user.coins - coins,
      savedAccounts,
      withdrawToday: usedToday + 1,
      withdrawTodayDate: today,
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.set(reqRef, {
      userId: uid,
      userName,
      userEmail: String(user.email || "").slice(0, 200),
      optionId: option.id,
      method: option.label,
      network: option.network,
      accountDetails,
      coins,
      fiatAmount,
      currency: option.currency,
      status: "PENDING",
      riskFlag: Boolean(user.riskFlag),
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
  });

  await db.collection("ownerNotifications").add({
    title: `New Withdraw: ${option.label} (${coins} coins)`,
    body: `${userName} requested ${fiatAmount} ${option.currency} via ${option.network}.`,
    category: "WITHDRAW",
    read: false,
    createdAt: FieldValue.serverTimestamp(),
  });

  return { id: reqRef.id, fiatAmount };
});

/**
 * 5) Instant FCM Push when a user-specific notification is created
 */
exports.onUserNotificationCreated = onDocumentCreated(
  { document: "users/{userId}/notifications/{notifId}", database: DATABASE_ID },
  async (event) => {
    const data = event.data?.data();
    if (!data) return;
    const { userId, notifId } = event.params;
    const userSnap = await db.collection("users").doc(userId).get();
    const token = userSnap.data()?.fcmToken;
    if (!token) return;

    const category = String(data.category || "GENERAL").toUpperCase();
    await messaging.send({
      token,
      notification: { title: String(data.title || "CoinMint"), body: String(data.body || "") },
      data: {
        notifId,
        title: String(data.title || "CoinMint"),
        body: String(data.body || ""),
        category,
      },
      android: {
        priority: "high",
        notification: { channelId: category === "GENERAL" ? CHANNEL_GENERAL : CHANNEL_IMPORTANT },
      },
    }).catch(() => {});
  }
);

/**
 * 6) Instant FCM Push to all users on global broadcast notification
 */
exports.onGlobalNotificationCreated = onDocumentCreated(
  { document: "globalNotifications/{notifId}", database: DATABASE_ID },
  async (event) => {
    const data = event.data?.data();
    if (!data) return;
    const { notifId } = event.params;
    const category = String(data.category || "GENERAL").toUpperCase();
    await messaging.send({
      topic: TOPIC_GLOBAL,
      notification: { title: String(data.title || "CoinMint"), body: String(data.body || "") },
      data: {
        notifId,
        title: String(data.title || "CoinMint"),
        body: String(data.body || ""),
        category,
      },
      android: {
        priority: "high",
        notification: { channelId: category === "GENERAL" ? CHANNEL_GENERAL : CHANNEL_IMPORTANT },
      },
    }).catch(() => {});
  }
);

/**
 * 7) Instant FCM Push to Admin app (strictly skips SECURITY / risk alerts)
 */
exports.onOwnerNotificationCreated = onDocumentCreated(
  { document: "ownerNotifications/{notifId}", database: DATABASE_ID },
  async (event) => {
    const data = event.data?.data();
    if (!data) return;
    const category = String(data.category || "GENERAL").toUpperCase();
    if (category === "SECURITY") return; // Never push risk alerts to Admin

    const { notifId } = event.params;
    await messaging.send({
      topic: TOPIC_ADMIN,
      notification: { title: String(data.title || "CoinMint Admin"), body: String(data.body || "") },
      data: {
        notifId,
        title: String(data.title || "CoinMint Admin"),
        body: String(data.body || ""),
        category,
      },
      android: {
        priority: "high",
        notification: { channelId: CHANNEL_IMPORTANT },
      },
    }).catch(() => {});
  }
);

/**
 * 8) Mirror approved withdrawals into privacy-safe /recentPayouts for Home Daily Paid Notice
 */
exports.onWithdrawStatusUpdated = onDocumentUpdated(
  { document: "withdrawRequests/{reqId}", database: DATABASE_ID },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!before || !after) return;
    if (before.status === "APPROVED" || after.status !== "APPROVED") return;

    const { reqId } = event.params;
    await db.collection("recentPayouts").doc(reqId).set({
      maskedName: maskName(after.userName),
      coins: Number(after.coins || 0),
      fiatAmount: Number(after.fiatAmount || 0),
      currency: String(after.currency || "BDT"),
      method: String(after.method || ""),
      network: String(after.network || ""),
      paidDate: todayUtcIso(),
      paidAt: Timestamp.now(),
    }, { merge: true });
  }
);
