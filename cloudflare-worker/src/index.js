/**
 * CoinMint Free Serverless Backend (Cloudflare Worker — NO Blaze / NO Credit Card!)
 *
 * Works with your free Firebase Spark project (gen-lang-client-0371032936)
 * using pure Web Crypto API (zero npm packages required!).
 *
 * Required Cloudflare Secret:
 *   FIREBASE_SERVICE_ACCOUNT = full JSON contents from Firebase Console
 *     -> Project Settings -> Service accounts -> Generate new private key
 *
 * Optional Cloudflare Vars:
 *   FIREBASE_PROJECT_ID = "gen-lang-client-0371032936"
 *   FIRESTORE_DATABASE_ID = "ai-studio-android-f8fa6e9a-95f9-4e68-865a-f10a84b3b702"
 *   OWNER_EMAIL = "animeordinary98@gmail.com"
 */

const DEFAULT_PROJECT_ID = "gen-lang-client-0371032936";
const DEFAULT_DB_ID = "ai-studio-android-f8fa6e9a-95f9-4e68-865a-f10a84b3b702";
const DEFAULT_OWNER_EMAIL = "animeordinary98@gmail.com";

const TOPIC_GLOBAL = "coinmint_global";
const TOPIC_ADMIN = "coinmint_admin";
const CHANNEL_IMPORTANT = "coinmint_important";
const CHANNEL_GENERAL = "coinmint_general";

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization",
};

// In-memory isolate caches (reused across requests for speed)
let cachedGoogleToken = { token: "", expiresAtMs: 0 };
let cachedCerts = { keys: {}, expiresAtMs: 0 };

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json", ...CORS_HEADERS },
  });
}

function getEnvConfig(env) {
  return {
    projectId: (env.FIREBASE_PROJECT_ID || DEFAULT_PROJECT_ID).trim(),
    databaseId: (env.FIRESTORE_DATABASE_ID || DEFAULT_DB_ID).trim(),
    ownerEmail: (env.OWNER_EMAIL || DEFAULT_OWNER_EMAIL).trim().toLowerCase(),
  };
}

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

function splitProfit(grossCoins, _marginPercent) {
  const gross = Math.max(1, Math.floor(Number(grossCoins) || 0));
  return { grossCoins: gross, ownerMarginPercent: 0, ownerProfitCoins: 0, userCoins: gross };
}

function round(val, decimals) {
  const factor = Math.pow(10, decimals);
  return Math.round(val * factor) / factor;
}

// --- Base64URL & Web Crypto Helpers ---

function base64UrlEncode(input) {
  const bytes = input instanceof Uint8Array ? input : new TextEncoder().encode(input);
  let binary = "";
  for (let i = 0; i < bytes.length; i++) binary += String.fromCharCode(bytes[i]);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlDecodeToBytes(b64u) {
  const padded = b64u.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((b64u.length + 3) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

function pemToArrayBuffer(pem) {
  const clean = pem
    .replace(/-----BEGIN [A-Z ]+-----/g, "")
    .replace(/-----END [A-Z ]+-----/g, "")
    .replace(/\s+/g, "");
  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes.buffer;
}

function bytesToHex(bytes) {
  return Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
}

function timingSafeEqualStr(a, b) {
  const s1 = String(a || "");
  const s2 = String(b || "");
  if (s1.length !== s2.length) return false;
  let diff = 0;
  for (let i = 0; i < s1.length; i++) {
    diff |= s1.charCodeAt(i) ^ s2.charCodeAt(i);
  }
  return diff === 0;
}

async function hmacSha256Hex(message, secret) {
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", key, enc.encode(message));
  return bytesToHex(new Uint8Array(sig));
}

// Pure JS MD5 (RFC 1321) — Web Crypto does not expose MD5 in Cloudflare Workers.
function md5Hex(input) {
  const bytes = new TextEncoder().encode(String(input));
  const msgLen = bytes.length;
  const wordCount = (((msgLen + 8) >> 6) + 1) << 4;
  const words = new Uint32Array(wordCount);
  for (let i = 0; i < msgLen; i++) words[i >> 2] |= bytes[i] << ((i % 4) * 8);
  words[msgLen >> 2] |= 0x80 << ((msgLen % 4) * 8);
  words[wordCount - 2] = (msgLen * 8) >>> 0;
  words[wordCount - 1] = Math.floor((msgLen * 8) / 0x100000000) >>> 0;

  const s = [
    7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
    5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
    4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
    6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
  ];
  const k = new Uint32Array(64);
  for (let i = 0; i < 64; i++) k[i] = Math.floor(Math.abs(Math.sin(i + 1)) * 0x100000000) >>> 0;

  let a0 = 0x67452301;
  let b0 = 0xefcdab89;
  let c0 = 0x98badcfe;
  let d0 = 0x10325476;

  for (let offset = 0; offset < wordCount; offset += 16) {
    let A = a0, B = b0, C = c0, D = d0;
    for (let i = 0; i < 64; i++) {
      let F, g;
      if (i < 16) { F = (B & C) | (~B & D); g = i; }
      else if (i < 32) { F = (D & B) | (~D & C); g = (5 * i + 1) % 16; }
      else if (i < 48) { F = B ^ C ^ D; g = (3 * i + 5) % 16; }
      else { F = C ^ (B | ~D); g = (7 * i) % 16; }
      F = (F + A + k[i] + words[offset + g]) >>> 0;
      A = D;
      D = C;
      C = B;
      B = (B + ((F << s[i]) | (F >>> (32 - s[i])))) >>> 0;
    }
    a0 = (a0 + A) >>> 0;
    b0 = (b0 + B) >>> 0;
    c0 = (c0 + C) >>> 0;
    d0 = (d0 + D) >>> 0;
  }

  const out = new Uint8Array(16);
  const view = new DataView(out.buffer);
  view.setUint32(0, a0, true);
  view.setUint32(4, b0, true);
  view.setUint32(8, c0, true);
  view.setUint32(12, d0, true);
  return bytesToHex(out);
}

function textResponse(body, status = 200) {
  return new Response(body, {
    status,
    headers: { "Content-Type": "text/plain; charset=utf-8", ...CORS_HEADERS },
  });
}

function sanitizeDocId(raw, prefix = "ow_") {
  const cleaned = String(raw || "").trim().replace(/[^a-zA-Z0-9_-]/g, "_");
  return `${prefix}${cleaned}`.slice(0, 120);
}

// --- Google OAuth2 Access Token (Service Account JWT) ---

async function getGoogleAccessToken(env) {
  const nowMs = Date.now();
  if (cachedGoogleToken.token && cachedGoogleToken.expiresAtMs - 60_000 > nowMs) {
    return cachedGoogleToken.token;
  }
  if (!env.FIREBASE_SERVICE_ACCOUNT) {
    throw new Error("Missing FIREBASE_SERVICE_ACCOUNT secret in Cloudflare Worker.");
  }
  const sa = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT);
  const nowSec = Math.floor(nowMs / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = base64UrlEncode(
    JSON.stringify({
      iss: sa.client_email,
      scope: "https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/firebase.messaging",
      aud: "https://oauth2.googleapis.com/token",
      iat: nowSec,
      exp: nowSec + 3600,
    })
  );
  const signingInput = `${header}.${claim}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToArrayBuffer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sigBuf = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(signingInput)
  );
  const jwt = `${signingInput}.${base64UrlEncode(new Uint8Array(sigBuf))}`;

  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: `grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=${jwt}`,
  });
  const tokenJson = await tokenRes.json();
  if (!tokenRes.ok || !tokenJson.access_token) {
    throw new Error(`OAuth token exchange failed: ${JSON.stringify(tokenJson)}`);
  }
  cachedGoogleToken = {
    token: tokenJson.access_token,
    expiresAtMs: nowMs + (tokenJson.expires_in || 3600) * 1000,
  };
  return cachedGoogleToken.token;
}

// --- Verify Firebase Auth ID Token (RS256 via Google JWKS) ---

async function getFirebasePublicKeys() {
  const nowMs = Date.now();
  if (cachedCerts.expiresAtMs > nowMs && Object.keys(cachedCerts.keys).length > 0) {
    return cachedCerts.keys;
  }
  const res = await fetch(
    "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"
  );
  if (!res.ok) throw new Error("Failed to fetch Firebase public keys.");
  const jwks = await res.json();
  const keys = {};
  for (const jwk of jwks.keys || []) {
    if (jwk.kid) keys[jwk.kid] = jwk;
  }
  cachedCerts = { keys, expiresAtMs: nowMs + 3600_000 };
  return keys;
}

async function verifyFirebaseIdToken(request, projectId) {
  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) return null;
  const token = authHeader.slice(7).trim();
  const parts = token.split(".");
  if (parts.length !== 3) return null;

  try {
    const header = JSON.parse(new TextDecoder().decode(base64UrlDecodeToBytes(parts[0])));
    const payload = JSON.parse(new TextDecoder().decode(base64UrlDecodeToBytes(parts[1])));
    const nowSec = Math.floor(Date.now() / 1000);

    if (header.alg !== "RS256" || !header.kid) return null;
    if (payload.aud !== projectId) return null;
    if (payload.iss !== `https://securetoken.google.com/${projectId}`) return null;
    if (!payload.sub || typeof payload.sub !== "string") return null;
    if (typeof payload.exp !== "number" || payload.exp <= nowSec) return null;

    const jwks = await getFirebasePublicKeys();
    const jwk = jwks[header.kid];
    if (!jwk) return null;

    const pubKey = await crypto.subtle.importKey(
      "jwk",
      jwk,
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
      false,
      ["verify"]
    );
    const ok = await crypto.subtle.verify(
      "RSASSA-PKCS1-v1_5",
      pubKey,
      base64UrlDecodeToBytes(parts[2]),
      new TextEncoder().encode(`${parts[0]}.${parts[1]}`)
    );
    if (!ok) return null;

    return {
      uid: payload.sub,
      email: String(payload.email || "").toLowerCase(),
      emailVerified: Boolean(payload.email_verified),
    };
  } catch {
    return null;
  }
}

// --- Firestore REST Helpers (supports named databases!) ---

function fsBaseUrl(cfg) {
  return `https://firestore.googleapis.com/v1/projects/${cfg.projectId}/databases/${cfg.databaseId}/documents`;
}

function toFsValue(val) {
  if (val === null || val === undefined) return { nullValue: null };
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    return Number.isInteger(val) ? { integerValue: String(val) } : { doubleValue: val };
  }
  if (typeof val === "string") return { stringValue: val };
  if (val instanceof Date) return { timestampValue: val.toISOString() };
  if (Array.isArray(val)) return { arrayValue: { values: val.map(toFsValue) } };
  if (typeof val === "object") {
    const fields = {};
    for (const [k, v] of Object.entries(val)) fields[k] = toFsValue(v);
    return { mapValue: { fields } };
  }
  return { stringValue: String(val) };
}

function fromFsValue(v) {
  if (!v || typeof v !== "object") return null;
  if ("nullValue" in v) return null;
  if ("booleanValue" in v) return v.booleanValue;
  if ("integerValue" in v) return Number(v.integerValue);
  if ("doubleValue" in v) return Number(v.doubleValue);
  if ("stringValue" in v) return v.stringValue;
  if ("timestampValue" in v) return v.timestampValue;
  if ("arrayValue" in v) return (v.arrayValue.values || []).map(fromFsValue);
  if ("mapValue" in v) return fromFsFields(v.mapValue.fields || {});
  return null;
}

function fromFsFields(fields = {}) {
  const out = {};
  for (const [k, v] of Object.entries(fields)) out[k] = fromFsValue(v);
  return out;
}

async function fsGet(cfg, token, docPath) {
  const res = await fetch(`${fsBaseUrl(cfg)}/${docPath}`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (res.status === 404) return null;
  const json = await res.json();
  if (!res.ok) throw new Error(json.error?.message || `Firestore GET failed (${res.status})`);
  const cleanPath = String(docPath || "").replace(/^\/+|\/+$/g, "");
  return {
    id: cleanPath.split("/").pop() || "",
    path: cleanPath,
    data: fromFsFields(json.fields || {}),
    updateTime: json.updateTime,
    name: json.name,
  };
}

async function fsCommit(cfg, token, writes) {
  const res = await fetch(`${fsBaseUrl(cfg)}:commit`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ writes }),
  });
  const json = await res.json();
  if (!res.ok) throw new Error(json.error?.message || `Firestore commit failed (${res.status})`);
  return json;
}

function docName(cfg, docPath) {
  return `projects/${cfg.projectId}/databases/${cfg.databaseId}/documents/${docPath}`;
}

function fsUpdateWrite(cfg, docPath, fieldsObj, preconditionUpdateTime) {
  const fields = {};
  const fieldPaths = [];
  for (const [k, v] of Object.entries(fieldsObj)) {
    fields[k] = toFsValue(v);
    fieldPaths.push(k);
  }
  const write = {
    update: { name: docName(cfg, docPath), fields },
    updateMask: { fieldPaths },
  };
  if (preconditionUpdateTime) {
    write.currentDocument = { updateTime: preconditionUpdateTime };
  }
  return write;
}

function fsSetWrite(cfg, docPath, fieldsObj) {
  const fields = {};
  for (const [k, v] of Object.entries(fieldsObj)) {
    fields[k] = toFsValue(v);
  }
  return { update: { name: docName(cfg, docPath), fields } };
}

function fsCreateWrite(cfg, docPath, fieldsObj) {
  const fields = {};
  for (const [k, v] of Object.entries(fieldsObj)) {
    fields[k] = toFsValue(v);
  }
  return {
    update: { name: docName(cfg, docPath), fields },
    currentDocument: { exists: false },
  };
}

// --- FCM HTTP v1 Push Helper (100% Free on Firebase Spark!) ---

async function sendFcm(cfg, accessToken, { token, topic, title, body, category, notifId, targetScreen, targetId }) {
  const cat = String(category || "GENERAL").toUpperCase();
  const safeTitle = String(title || "Leaf Rewards").slice(0, 100);
  const safeBody = String(body || "").slice(0, 600);
  const safeNotifId = String(notifId || Date.now()).slice(0, 120);
  const message = {
    notification: { title: safeTitle, body: safeBody },
    data: {
      notifId: safeNotifId,
      title: safeTitle,
      body: safeBody,
      category: cat,
      targetScreen: String(targetScreen || "").slice(0, 40),
      targetId: String(targetId || "").slice(0, 128),
    },
    android: {
      priority: "HIGH",
      notification: {
        tag: safeNotifId,
        channel_id: cat === "GENERAL" ? CHANNEL_GENERAL : CHANNEL_IMPORTANT,
      },
    },
  };
  if (token) message.token = token;
  else if (topic) message.topic = topic;
  else return { skipped: true };

  const res = await fetch(`https://fcm.googleapis.com/v1/projects/${cfg.projectId}/messages:send`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ message }),
  });
  const json = await res.json().catch(() => ({}));
  return { ok: res.ok, status: res.status, result: json };
}

function round6(val) {
  const n = Number(val);
  if (!Number.isFinite(n)) return 0;
  return Math.round(n * 1_000_000) / 1_000_000;
}

function fmtLeaves(leaves) {
  const n = round6(leaves);
  if (!Number.isFinite(n) || n === 0) return "0";
  const sign = n < 0 ? "-" : "";
  const [intPart, decPart] = Math.abs(n).toFixed(6).split(".");
  const formattedInt = Number(intPart).toLocaleString("en-US");
  const trimmedDec = (decPart || "").replace(/0+$/, "");
  return trimmedDec ? `${sign}${formattedInt}.${trimmedDec}` : `${sign}${formattedInt}`;
}

async function addReferralCommissionWrite(cfg, accessToken, writes, {
  fromUid, fromName, referrerUid, sourceTask, earnedCoins, commissionPercent,
}) {
  // Zero referral bonus on Social tasks
  if (String(sourceTask || "").toUpperCase().startsWith("SOCIAL")) return;
  const safePct = Math.min(50, Math.max(0, Math.floor(Number(commissionPercent) || 0)));
  if (!referrerUid || referrerUid === fromUid || safePct <= 0 || earnedCoins <= 0) return;

  // Suppress commission if source user is banned or device-blocked
  const fromDoc = await fsGet(cfg, accessToken, `users/${fromUid}`).catch(() => null);
  if (fromDoc?.data?.banned || fromDoc?.data?.deviceBlocked) return;

  const rewardCoins = round6(Math.min(5000, (Number(earnedCoins) * safePct) / 100));
  if (rewardCoins <= 0) return;

  const refDoc = await fsGet(cfg, accessToken, `users/${referrerUid}`);
  if (!refDoc) return;
  const r = refDoc.data;
  const now = new Date();
  const currentMonth = monthUtcIso(now);
  const nextTotalEarned = round6((Number(r.totalEarned) || 0) + rewardCoins);
  const nextMonthly = r.earnedMonth === currentMonth
    ? round6((Number(r.monthlyEarned) || 0) + rewardCoins)
    : rewardCoins;
  writes.push(
    fsUpdateWrite(cfg, `users/${referrerUid}`, {
      coins: round6((Number(r.coins) || 0) + rewardCoins),
      totalEarned: nextTotalEarned,
      monthlyEarned: nextMonthly,
      earnedMonth: currentMonth,
      referralIncome: round6((Number(r.referralIncome) || 0) + rewardCoins),
      updatedAt: now,
    }, refDoc.updateTime)
  );
  writes.push(
    fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${referrerUid}`, {
      userId: referrerUid,
      maskedName: maskName(r.displayName),
      monthlyCoins: nextMonthly,
      totalEarned: nextTotalEarned,
      month: currentMonth,
      updatedAt: now,
    })
  );
  const rewardId = `ref_comm_${fromUid.slice(0, 6)}_${Date.now()}`;
  writes.push(
    fsSetWrite(cfg, `referralRewards/${rewardId}`, {
      referrerUid,
      fromUid,
      fromMaskedName: maskName(fromName),
      type: "COMMISSION",
      sourceTask,
      earnedCoins,
      commissionPercent: safePct,
      rewardCoins,
      claimed: true,
      createdAt: now,
    })
  );
}

// --- Route Handler ---

function fsDeleteWrite(cfg, docPath) {
  return { delete: docName(cfg, docPath) };
}

// --- PR.Social Worker API v1 Helpers (Instagram-only Social Tasks) ---

const PR_SOCIAL_BASE = "https://api.pr.social/api/v1";
const PR_SOCIAL_SERVICES_CACHE_MS = 180_000; // 3 minutes global cache
let prServicesMemCache = { ts: 0, services: null };
let prGlobalCooldownUntilMs = 0;

function normalizeIgUsername(raw) {
  let clean = String(raw || "").trim();
  clean = clean.replace(/^https?:\/\/(www\.)?instagram\.com\//i, "");
  clean = clean.split("?")[0].split("#")[0].split("/")[0];
  clean = clean.replace(/^@+/, "").trim().toLowerCase();
  if (!/^[a-z0-9._]{1,30}$/.test(clean)) return "";
  return clean;
}

function classifyInstagramService(svc) {
  const platformStr = String(svc?.platform ?? svc?.network ?? "").trim().toLowerCase();
  const actionStr = String(svc?.action ?? svc?.type ?? "").trim().toLowerCase();
  const hay = [
    platformStr,
    svc?.category,
    actionStr,
    svc?.name,
    svc?.title,
  ].filter(Boolean).join(" ").toLowerCase();
  const isIg = platformStr.includes("instagram") || hay.includes("instagram") || /\big\b/.test(hay) || hay.startsWith("ig_");
  if (!isIg) return null;
  if (actionStr.includes("follow") || actionStr.includes("subscrib")) return "FOLLOW";
  if (actionStr.includes("like") || actionStr.includes("heart")) return "LIKE";
  if (hay.includes("follow") || hay.includes("subscrib")) return "FOLLOW";
  if (hay.includes("like") || hay.includes("heart")) return "LIKE";
  return null;
}

function detectInstagramTargetKind(rawUrl) {
  const u = String(rawUrl || "").toLowerCase();
  if (/\/(p|reel|reels|tv)\//.test(u)) return "POST";
  if (/(instagram\.com|instagr\.am)\/[a-z0-9._]+/.test(u)) return "PROFILE";
  return "UNKNOWN";
}

function friendlyPrSocialError(code, retryAfter = 0) {
  const c = String(code || "").toLowerCase();
  switch (c) {
    case "empty":
      return `No Instagram tasks available right now. Please retry in ${retryAfter || 60}s.`;
    case "flood":
      return `Too many requests. Please wait ${retryAfter || 60}s and try again.`;
    case "account_limit":
      return `Instagram daily/hourly limit reached. Please wait ${retryAfter || 120}s.`;
    case "account_paused":
      return `Your Instagram account is temporarily paused. Retry in ${retryAfter || 120}s.`;
    case "account_check_pending":
      return "Your Instagram account check is still in progress. Please wait a moment.";
    case "account_check_failed":
      return "Your Instagram account failed verification. Check it is public and active.";
    case "account_not_linked":
      return "Your Instagram username is not linked. Please link it again.";
    case "taken":
      return "This Instagram username is already linked to another account on PR.Social.";
    case "on_site":
      return "This Instagram username is already registered directly on PR.Social website.";
    case "completion_not_registered":
      return "The task closed before your action was verified.";
    case "order_not_taken":
      return "Assignment expired or released by PR.Social (10-min limit). Please grab a new task.";
    case "service_id_invalid":
      return "This task service is no longer active. Please refresh tasks.";
    case "api_token_invalid":
    case "api_key_not_active":
    case "api_key_blocked":
      return "Social tasks service is temporarily unavailable (admin key issue).";
    case "service_unavailable":
    case "server_error":
    case "busy":
      return "PR.Social is busy right now. Please retry shortly.";
    default:
      return code ? `Task error: ${code}` : "Unable to reach PR.Social right now.";
  }
}

function remainingPrCooldownSec(nowMs = Date.now(), acct = null) {
  const globalLeft = prGlobalCooldownUntilMs > nowMs ? Math.ceil((prGlobalCooldownUntilMs - nowMs) / 1000) : 0;
  const acctUntil = Number(acct?.nextRetryAtMs || 0);
  const acctLeft = acctUntil > nowMs ? Math.ceil((acctUntil - nowMs) / 1000) : 0;
  return Math.max(0, Math.min(60, Math.max(globalLeft, acctLeft)));
}

function normalizeTaskUrl(raw) {
  let u = String(raw || "").trim();
  if (!u) return "";
  if (u.startsWith("https://") || u.startsWith("http://")) return u;
  if (/^(www\.)?(instagram\.com|instagr\.am)\//i.test(u)) return `https://${u}`;
  return "";
}

function findFirstInstagramUrl(value, depth = 0) {
  if (depth > 5 || value === null || value === undefined) return "";
  if (typeof value === "string") {
    const direct = normalizeTaskUrl(value);
    if (direct && /(instagram\.com|instagr\.am)\//i.test(direct)) return direct;
    const match = value.match(/https?:\/\/(?:www\.)?(?:instagram\.com|instagr\.am)\/[^\s"'<>)]+/i);
    return match ? match[0] : "";
  }
  if (Array.isArray(value)) {
    for (const item of value) {
      const found = findFirstInstagramUrl(item, depth + 1);
      if (found) return found;
    }
    return "";
  }
  if (typeof value === "object") {
    for (const v of Object.values(value)) {
      const found = findFirstInstagramUrl(v, depth + 1);
      if (found) return found;
    }
  }
  return "";
}

function safeSnippet(payload) {
  try {
    return JSON.stringify(payload)
      .replace(/prsa_[a-z0-9_-]+/gi, "[REDACTED]")
      .slice(0, 180);
  } catch {
    return "";
  }
}

function extractConfirmTask(payload) {
  if (!payload || typeof payload !== "object") {
    return { url: "", orderId: "", state: "", retryAfter: 0, untilMs: 0, notLinked: [], accountsCount: -1 };
  }
  const acctEntry = Array.isArray(payload.accounts) && payload.accounts.length > 0 && typeof payload.accounts[0] === "object"
    ? payload.accounts[0]
    : null;
  const confirmObj = (acctEntry?.confirm && typeof acctEntry.confirm === "object" ? acctEntry.confirm : null)
    || (payload.confirm && typeof payload.confirm === "object" ? payload.confirm : null);
  const responseObj = payload.response && typeof payload.response === "object" && !Array.isArray(payload.response)
    ? payload.response
    : null;
  const candidates = [
    confirmObj,
    acctEntry,
    responseObj,
    payload,
    payload.like_task,
    payload.post,
    payload.task,
    payload.order,
    payload.data,
    confirmObj?.like_task,
    confirmObj?.post,
    confirmObj?.task,
  ].filter((obj) => obj && typeof obj === "object");

  const notLinked = Array.isArray(payload.not_linked) ? payload.not_linked : [];
  const accountsCount = Array.isArray(payload.accounts) ? payload.accounts.length : -1;

  let state = "";
  let url = "";
  let orderId = "";
  let retryAfter = 0;
  let untilMs = 0;

  for (const obj of candidates) {
    if (!state) {
      const s = String(obj.state ?? obj.status ?? obj.result ?? "").trim().toLowerCase();
      if (s && s !== "ok" && s !== "error") state = s;
    }
    if (!url) {
      const rawUrl = obj.post_url ?? obj.url ?? obj.link ?? obj.target_url ?? obj.target ?? (typeof obj.post === "string" ? obj.post : "") ?? (typeof obj.like_task === "string" ? obj.like_task : "");
      const u = normalizeTaskUrl(rawUrl);
      if (u) url = u;
    }
    if (!orderId) {
      const id = String(obj.order_id ?? obj.post_id ?? obj.task_id ?? obj.id ?? "").trim();
      if (id) orderId = id;
    }
    if (!retryAfter) {
      const r = Number(obj.retry_after || 0);
      if (r > 0) retryAfter = Math.max(5, Math.min(60, Math.round(r)));
    }
    if (!untilMs && obj.until) {
      const parsed = Date.parse(String(obj.until));
      if (!Number.isNaN(parsed) && parsed > Date.now()) untilMs = parsed;
    }
  }
  // Last-resort deep scan for any Instagram URL inside nested fields
  if (!url) {
    url = findFirstInstagramUrl(payload);
  }
  return { url, orderId, state, retryAfter, untilMs, notLinked, accountsCount };
}

async function prSocialRequest(apiToken, method, endpoint, { query = {}, body = null } = {}) {
  const nowMs = Date.now();
  // Only block briefly on genuine IP-level HTTP 429s — never lock out all users for per-account JSON flood errors
  if (prGlobalCooldownUntilMs > nowMs) {
    const retry = Math.max(1, Math.min(30, Math.ceil((prGlobalCooldownUntilMs - nowMs) / 1000)));
    return { error: "flood", retry_after: retry, _cachedCooldown: true };
  }
  const url = new URL(`${PR_SOCIAL_BASE}${endpoint}`);
  url.searchParams.set("api_token", apiToken);
  for (const [k, v] of Object.entries(query)) {
    if (v !== undefined && v !== null && String(v) !== "") {
      url.searchParams.set(k, String(v));
    }
  }
  const init = {
    method,
    headers: {
      "Accept": "application/json",
      "User-Agent": "LeafRewards-Worker/1.2",
    },
  };
  if (method === "POST" && body !== null) {
    init.headers["Content-Type"] = "application/json";
    init.body = JSON.stringify(body);
  }
  const res = await fetch(url.toString(), init);
  if (res.status === 429) {
    const retry = Math.max(10, Math.min(30, parseInt(res.headers.get("Retry-After") || "20", 10) || 20));
    prGlobalCooldownUntilMs = Math.max(prGlobalCooldownUntilMs, Date.now() + retry * 1000);
    return { error: "flood", retry_after: retry, _httpStatus: 429 };
  }
  const rawText = await res.text().catch(() => "");
  let data;
  try {
    data = rawText ? JSON.parse(rawText) : { error: "empty" };
  } catch {
    return {
      error: "server_error",
      _httpStatus: res.status,
      _rawPreview: rawText.replace(/prsa_[a-z0-9_-]+/gi, "[REDACTED]").slice(0, 120),
    };
  }
  if (data && typeof data === "object") {
    data._httpStatus = res.status;
    if (String(data.error || "").toLowerCase() === "flood") {
      data.retry_after = Math.max(5, Math.min(60, Number(data.retry_after || 20) || 20));
    }
  }
  if (!res.ok && !data?.error) {
    return { error: res.status === 400 ? "bad_request" : "service_unavailable", _httpStatus: res.status };
  }
  return data;
}

function parseActiveOrderFromAccount(acct, nowMs = Date.now()) {
  if (!acct || !acct.activeOrderId) return null;
  const expiresAtMs = Number(acct.activeOrderExpiresAtMs || 0);
  const status = String(acct.activeOrderStatus || "ASSIGNED").toUpperCase();
  if (status === "ASSIGNED" && expiresAtMs > 0 && nowMs > expiresAtMs) {
    return null;
  }
  return {
    orderId: String(acct.activeOrderId),
    url: String(acct.activeOrderUrl || ""),
    targetKind: String(acct.activeOrderTargetKind || detectInstagramTargetKind(acct.activeOrderUrl)),
    action: String(acct.activeOrderAction || ""),
    serviceId: String(acct.activeServiceId || ""),
    serviceType: String(acct.activeServiceType || "LIKE"),
    requestedType: String(acct.activeRequestedType || ""),
    rate: Number(acct.activeOrderRate || 0),
    rewardLeaves: Math.max(1, Number(acct.activeOrderRewardLeaves || 1)),
    status,
    isExam: status === "EXAM" || Boolean(acct.activeOrderIsExam),
    expiresAtMs,
    retryAtMs: Number(acct.activeOrderRetryAtMs || 0),
  };
}

function buildSocialAccountResponse(acct, nowMs = Date.now()) {
  if (!acct) return null;
  return {
    igUsername: String(acct.igUsername || ""),
    status: String(acct.status || "EXAM"),
    totalCompleted: Number(acct.totalCompleted || 0),
    totalLeavesEarned: Number(acct.totalLeavesEarned || 0),
    lastError: String(acct.lastError || ""),
    activeOrder: parseActiveOrderFromAccount(acct, nowMs),
  };
}

function emptyActiveOrderFields() {
  return {
    activeOrderId: "",
    activeOrderUrl: "",
    activeOrderTargetKind: "",
    activeOrderAction: "",
    activeServiceId: "",
    activeServiceType: "",
    activeRequestedType: "",
    activeOrderRate: 0,
    activeOrderRewardLeaves: 0,
    activeOrderStatus: "",
    activeOrderIsExam: false,
    activeOrderExpiresAtMs: 0,
    activeOrderRetryAtMs: 0,
  };
}

function redactSecretsDeep(value, depth = 0) {
  if (depth > 6 || value === null || value === undefined) return value;
  if (typeof value === "string") {
    return value.replace(/prsa_[a-z0-9_-]+/gi, "[REDACTED]");
  }
  if (Array.isArray(value)) {
    return value.slice(0, 50).map((item) => redactSecretsDeep(item, depth + 1));
  }
  if (typeof value === "object") {
    const out = {};
    for (const [k, v] of Object.entries(value)) {
      if (/api_?token|secret|password|authorization/i.test(k)) {
        out[k] = "[REDACTED]";
      } else {
        out[k] = redactSecretsDeep(v, depth + 1);
      }
    }
    return out;
  }
  return value;
}

function extractServiceAvailableCount(svc) {
  const sources = [svc, svc?.stats, svc?.meta, svc?.queue_info].filter((o) => o && typeof o === "object");
  const keys = [
    "available",
    "orders_available",
    "available_orders",
    "open_orders",
    "active_orders",
    "orders_count",
    "orders",
    "count",
    "waiting",
    "remaining",
    "free",
    "tasks",
    "queue",
    "volume",
    "qty",
    "quantity",
  ];
  for (const src of sources) {
    for (const key of keys) {
      const val = src[key];
      if (val !== undefined && val !== null && val !== "" && !Array.isArray(val) && typeof val !== "object") {
        const num = Number(val);
        if (Number.isFinite(num) && num >= 0) return Math.floor(num);
      }
    }
  }
  return 0;
}

// --- Referral Marketplace (Peer-to-Peer Escrow & Dual Wallet) Helpers ---

const MP_MIN_DEPOSIT_USD = 0.10;
const MP_MIN_BUDGET_USD = 0.10;
const MP_MIN_REWARD_USD = 0.01;
const MP_COMMISSION_RATE = 0.10;
const MP_RESERVE_MS = 3 * 3600_000;
const MP_AUTO_APPROVE_MS = 48 * 3600_000;
const MP_DISPUTE_WINDOW_MS = 24 * 3600_000;
const MP_ALLOWED_TAGS = new Set([
  "REFERRAL", "FOLLOW", "LIKE", "VIEW", "SUBSCRIBE", "COMMENT", "SHARE",
  "SIGNUP", "APP INSTALL", "KYC", "EMAIL VERIFY", "PHONE VERIFY",
  "BONUS CLAIM", "DEPOSIT", "PURCHASE", "SUBSCRIPTION", "TASK COMPLETE",
  "SOCIAL", "OTHER",
]);
const MP_SUBMITTED_STATUSES = new Set([
  "PENDING", "RECHECK_PENDING", "APPROVED", "AUTO_APPROVED",
  "REJECTED_OPEN", "APPEALED", "FINAL_REJECTED",
  "CHARGEBACK_OPEN", "CHARGEBACK_APPROVED", "CHARGEBACK_REJECTED",
]);

const MP_ALLOWED_PROOF_TYPES = new Set(["TEXT", "SINGLE_IMAGE", "MULTI_IMAGE", "VIDEO_LINK"]);

function normalizeProofTypes(rawTypes, fallback = "SINGLE_IMAGE") {
  const arr = Array.isArray(rawTypes)
    ? [...new Set(rawTypes.map((t) => String(t || "").trim().toUpperCase()).filter((t) => MP_ALLOWED_PROOF_TYPES.has(t)))]
    : [];
  if (arr.includes("MULTI_IMAGE") && arr.includes("SINGLE_IMAGE")) {
    arr.splice(arr.indexOf("SINGLE_IMAGE"), 1);
  }
  if (arr.length === 0) {
    const fb = String(fallback || "SINGLE_IMAGE").trim().toUpperCase();
    arr.push(MP_ALLOWED_PROOF_TYPES.has(fb) ? fb : "SINGLE_IMAGE");
  }
  const primary = arr.includes("MULTI_IMAGE")
    ? "MULTI_IMAGE"
    : arr.includes("SINGLE_IMAGE")
      ? "SINGLE_IMAGE"
      : arr.includes("VIDEO_LINK")
        ? "VIDEO_LINK"
        : "TEXT";
  return { proofTypes: arr, proofType: primary };
}

function effectiveMaxPerUser(camp = {}) {
  const explicit = Number(camp.maxPerUser || 0);
  if (Number.isFinite(explicit) && explicit >= 1) return Math.min(1000, Math.floor(explicit));
  return camp.allowRepeat ? 99 : 1;
}

function effectiveMinSubmitMinutes(camp = {}) {
  const mins = Number(camp.minSubmitMinutes || 0);
  if (!Number.isFinite(mins) || mins <= 0) return 0;
  return Math.min(120, Math.floor(mins));
}

async function closeOpenRecheckDisputes(cfg, accessToken, submissionId, resolution, now = new Date()) {
  if (!submissionId) return;
  try {
    const openDisputes = await fsQuery(cfg, accessToken, "marketplaceDisputes", [
      fieldFilterEq("submissionId", submissionId),
      fieldFilterEq("type", "RECHECK"),
      fieldFilterEq("status", "OPEN"),
    ], 10);
    if (openDisputes.length === 0) return;
    await fsCommit(cfg, accessToken, openDisputes.map((d) =>
      fsUpdateWrite(cfg, d.path, {
        status: "RESOLVED",
        resolution: String(resolution || "CLOSED"),
        lockedFinal: true,
        resolvedAt: now,
        updatedAt: now,
      }, d.updateTime)
    ));
  } catch (err) {
    console.error(`[mp-recheck-close] sid=${submissionId}:`, err?.message || err);
  }
}

async function notifyMarketplaceUser(cfg, accessToken, { uid, notifId, title, body, targetScreen = "ACTIVITIES", targetId = "", now = new Date(), userDoc = null }) {
  if (!uid) return;
  try {
    await fsCommit(cfg, accessToken, [
      fsSetWrite(cfg, `users/${uid}/notifications/${notifId}`, {
        title: String(title || "Task Update").slice(0, 120),
        body: String(body || "").slice(0, 280),
        category: "GENERAL",
        read: false,
        targetScreen,
        targetId: String(targetId || ""),
        createdAt: now,
      }),
    ]);
    const resolvedDoc = userDoc || await fsGet(cfg, accessToken, `users/${uid}`).catch(() => null);
    const token = resolvedDoc?.data?.fcmToken;
    if (token) {
      await sendFcm(cfg, accessToken, {
        token,
        title: String(title || "Task Update").slice(0, 120),
        body: String(body || "").slice(0, 280),
        category: "GENERAL",
        notifId,
        targetScreen,
        targetId: String(targetId || ""),
      }).catch(() => {});
    }
  } catch (err) {
    console.error(`[mp-notify] failed uid=${uid}:`, err?.message || err);
  }
}

function usdRound(val) {
  const n = Number(val) || 0;
  return Math.round(n * 10000) / 10000;
}

function safeHttpUrl(raw, maxLen = 500) {
  const s = String(raw || "").trim();
  if (!s || s.length > maxLen) return "";
  try {
    const u = new URL(s);
    if (u.protocol !== "https:" && u.protocol !== "http:") return "";
    return u.toString();
  } catch {
    return "";
  }
}

async function sha256Hex(str) {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(String(str)));
  return bytesToHex(new Uint8Array(buf));
}

async function hmacSha512Hex(message, secret) {
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(secret),
    { name: "HMAC", hash: "SHA-512" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign("HMAC", key, enc.encode(message));
  return bytesToHex(new Uint8Array(sig)).toUpperCase();
}

function randomNonce(len = 32) {
  const chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
  const arr = new Uint8Array(len);
  crypto.getRandomValues(arr);
  return Array.from(arr, (b) => chars[b % chars.length]).join("");
}

function defaultAdvWallet(uid) {
  return {
    userId: uid,
    availableUsd: 0,
    reservedUsd: 0,
    frozenUsd: 0,
    spentUsd: 0,
    totalDepositedUsd: 0,
    totalPurchasedReferrals: 0,
  };
}

const HARD_MIN_DEPOSIT_USD = 0.10;
const CRYPTAPI_SESSION_TTL_MS = 30 * 60 * 1000; // 30-minute pending deposit session timer

const CRYPTAPI_NETWORKS = {
  BEP20: {
    network: "BEP20",
    ticker: "bep20/usdt",
    provider: "CRYPTAPI_BEP20",
    symbol: "USDT",
    label: "USDT (BEP20)",
    chainName: "BNB Smart Chain",
    envKey: "CRYPTAPI_WALLET_BEP20",
    appFlag: "depositCryptApiBep20Enabled",
    minFlag: "depositMinBep20Usd",
    logoFlag: "depositLogoBep20Url",
    priorityFlag: "depositPriorityBep20",
    isStablecoin: true,
    decimals: 4,
    fallbackMin: 1.0,
    fallbackFeeUsd: 0.05,
    fallbackPriceUsd: 1.0,
  },
  POLYGON: {
    network: "POLYGON",
    ticker: "polygon/usdt",
    provider: "CRYPTAPI_POLYGON",
    symbol: "USDT",
    label: "USDT (Polygon)",
    chainName: "Polygon PoS",
    envKey: "CRYPTAPI_WALLET_POLYGON",
    appFlag: "depositCryptApiPolygonEnabled",
    minFlag: "depositMinPolygonUsd",
    logoFlag: "depositLogoPolygonUrl",
    priorityFlag: "depositPriorityPolygon",
    isStablecoin: true,
    decimals: 4,
    fallbackMin: 0.5,
    fallbackFeeUsd: 0.03,
    fallbackPriceUsd: 1.0,
  },
  ERC20: {
    network: "ERC20",
    ticker: "erc20/usdt",
    provider: "CRYPTAPI_ERC20",
    symbol: "USDT",
    label: "USDT (ERC20)",
    chainName: "Ethereum Mainnet",
    envKey: "CRYPTAPI_WALLET_ERC20",
    appFlag: "depositCryptApiErc20Enabled",
    minFlag: "depositMinErc20Usd",
    logoFlag: "depositLogoErc20Url",
    priorityFlag: "depositPriorityErc20",
    isStablecoin: true,
    decimals: 4,
    fallbackMin: 2.0,
    fallbackFeeUsd: 1.25,
    fallbackPriceUsd: 1.0,
  },
  LTC: {
    network: "LTC",
    ticker: "ltc",
    provider: "CRYPTAPI_LTC",
    symbol: "LTC",
    label: "Litecoin (LTC)",
    chainName: "Litecoin Network",
    envKey: "CRYPTAPI_WALLET_LTC",
    appFlag: "depositCryptApiLtcEnabled",
    minFlag: "depositMinLtcUsd",
    logoFlag: "depositLogoLtcUrl",
    priorityFlag: "depositPriorityLtc",
    isStablecoin: false,
    decimals: 8,
    fallbackMin: 0.002,
    fallbackFeeUsd: 0.02,
    fallbackPriceUsd: 0.0,
  },
};

const CRYPTAPI_SERVICE_FEE_PERCENT = 1.0;
const CRYPTAPI_PUBKEY_CACHE = { key: null, pem: "", fetchedAtMs: 0 };
const CRYPTAPI_INFO_CACHE = new Map();

function ceilUsd2(val) {
  const n = Number(val || 0);
  if (!Number.isFinite(n) || n <= 0) return HARD_MIN_DEPOSIT_USD;
  return Math.ceil(n * 100 - 1e-9) / 100;
}

function ceilBdt(val) {
  const n = Number(val || 0);
  if (!Number.isFinite(n) || n <= 0) return 0;
  return Math.ceil(n - 1e-9);
}

function floorDec(val, decimals = 2) {
  const n = Number(val || 0);
  if (!Number.isFinite(n) || n <= 0) return 0;
  const f = Math.pow(10, decimals);
  return Math.floor(n * f + 1e-9) / f;
}

const LIVE_BDT_RATE_CACHE = { rate: 0, source: "Fallback", fetchedAtMs: 0 };

async function fetchLiveUsdToBdtRate(appCfg = {}) {
  const now = Date.now();
  if (LIVE_BDT_RATE_CACHE.rate > 10 && now - LIVE_BDT_RATE_CACHE.fetchedAtMs < 5 * 60_000) {
    return LIVE_BDT_RATE_CACHE;
  }
  const sources = [
    {
      name: "CoinGecko",
      fn: async () => {
        const r = await fetch("https://api.coingecko.com/api/v3/simple/price?ids=tether&vs_currencies=bdt", {
          headers: { Accept: "application/json" },
          signal: AbortSignal.timeout(4000),
        });
        if (!r.ok) return 0;
        const j = await r.json().catch(() => ({}));
        return Number(j?.tether?.bdt || 0);
      },
    },
    {
      name: "ExchangeRate",
      fn: async () => {
        const r = await fetch("https://open.er-api.com/v6/latest/USD", {
          headers: { Accept: "application/json" },
          signal: AbortSignal.timeout(4000),
        });
        if (!r.ok) return 0;
        const j = await r.json().catch(() => ({}));
        return Number(j?.rates?.BDT || 0);
      },
    },
    {
      name: "CurrencyAPI",
      fn: async () => {
        const r = await fetch("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.json", {
          headers: { Accept: "application/json" },
          signal: AbortSignal.timeout(4000),
        });
        if (!r.ok) return 0;
        const j = await r.json().catch(() => ({}));
        return Number(j?.usd?.bdt || 0);
      },
    },
  ];
  for (const s of sources) {
    try {
      const rate = await s.fn();
      if (Number.isFinite(rate) && rate > 10 && rate < 500) {
        LIVE_BDT_RATE_CACHE.rate = Math.round(rate * 100) / 100;
        LIVE_BDT_RATE_CACHE.source = s.name;
        LIVE_BDT_RATE_CACHE.fetchedAtMs = now;
        return LIVE_BDT_RATE_CACHE;
      }
    } catch {}
  }
  const fallback = Math.max(10, Math.min(500, Number(appCfg?.usdToBdtRate ?? 120) || 120));
  return { rate: fallback, source: "Fallback", fetchedAtMs: now };
}

function cryptApiEtaLabel(network) {
  const n = String(network || "").toUpperCase();
  if (n === "POLYGON") return "~1–2 min";
  if (n === "BEP20") return "~1–3 min";
  if (n === "ERC20") return "~5–10 min";
  if (n === "LTC") return "~5–15 min";
  return "~2–10 min";
}

function ceilCoin(val, decimals = 8) {
  const n = Number(val || 0);
  if (!Number.isFinite(n) || n <= 0) return 0;
  const f = Math.pow(10, decimals);
  return Math.ceil(n * f - 1e-9) / f;
}

function effectiveAdminMinUsd(appCfg, minFlag, fallbackUsd = HARD_MIN_DEPOSIT_USD) {
  const raw = Number(appCfg?.[minFlag]);
  const base = Number.isFinite(raw) && raw > 0 ? raw : fallbackUsd;
  return Math.max(HARD_MIN_DEPOSIT_USD, Math.min(5000, Math.round(base * 100) / 100));
}

function depositSessionExpiryMs(d = {}) {
  const stored = Number(d.expiresAtMs || 0);
  if (Number.isFinite(stored) && stored > 0) return stored;
  const createdMs = Date.parse(String(d.createdAt || ""));
  if (Number.isFinite(createdMs) && createdMs > 0) return createdMs + CRYPTAPI_SESSION_TTL_MS;
  return 0;
}

function withDepositSessionState(d = {}, nowMs = Date.now()) {
  const provider = String(d.provider || "").toUpperCase();
  const rawStatus = String(d.status || "PENDING").toUpperCase();
  const isCryptApi = provider.startsWith("CRYPTAPI_");
  const expiresAtMs = isCryptApi ? depositSessionExpiryMs(d) : Number(d.expiresAtMs || 0);
  const effectiveStatus = (isCryptApi && rawStatus === "PENDING" && expiresAtMs > 0 && nowMs >= expiresAtMs)
    ? "EXPIRED"
    : rawStatus;
  return { ...d, status: effectiveStatus, expiresAtMs };
}

function normalizeCryptApiNetwork(raw) {
  const k = String(raw || "").trim().toUpperCase();
  if (k === "BEP20" || k === "BSC" || k === "BEP20/USDT" || k === "CRYPTAPI_BEP20") return CRYPTAPI_NETWORKS.BEP20;
  if (k === "POLYGON" || k === "MATIC" || k === "POL" || k === "POLYGON/USDT" || k === "CRYPTAPI_POLYGON") return CRYPTAPI_NETWORKS.POLYGON;
  if (k === "ERC20" || k === "ETH" || k === "ETHEREUM" || k === "ERC20/USDT" || k === "CRYPTAPI_ERC20") return CRYPTAPI_NETWORKS.ERC20;
  if (k === "LTC" || k === "LITECOIN" || k === "CRYPTAPI_LTC") return CRYPTAPI_NETWORKS.LTC;
  return null;
}

function cryptApiWalletFor(env, net) {
  return String(env[net.envKey] || "").trim();
}

function isCryptApiNetworkEnabled(appCfg, net) {
  return appCfg?.[net.appFlag] !== false;
}

function mpGatewayStatus(env, appCfg = {}) {
  const binanceConfigured = Boolean(
    String(env.BINANCE_PAY_API_KEY || "").trim() &&
    String(env.BINANCE_PAY_SECRET_KEY || "").trim()
  );
  const cryptApiBep20Configured = Boolean(cryptApiWalletFor(env, CRYPTAPI_NETWORKS.BEP20));
  const cryptApiPolygonConfigured = Boolean(cryptApiWalletFor(env, CRYPTAPI_NETWORKS.POLYGON));
  const cryptApiErc20Configured = Boolean(cryptApiWalletFor(env, CRYPTAPI_NETWORKS.ERC20));
  const cryptApiLtcConfigured = Boolean(cryptApiWalletFor(env, CRYPTAPI_NETWORKS.LTC));
  const cryptApiBep20Enabled = isCryptApiNetworkEnabled(appCfg, CRYPTAPI_NETWORKS.BEP20);
  const cryptApiPolygonEnabled = isCryptApiNetworkEnabled(appCfg, CRYPTAPI_NETWORKS.POLYGON);
  const cryptApiErc20Enabled = isCryptApiNetworkEnabled(appCfg, CRYPTAPI_NETWORKS.ERC20);
  const cryptApiLtcEnabled = isCryptApiNetworkEnabled(appCfg, CRYPTAPI_NETWORKS.LTC);
  const imgbbConfigured = Boolean(String(env.IMGBB_API_KEY || "").trim());
  const binancePayId = String(env.BINANCE_PAY_ID || "886757149").trim();
  const coinsPerUsd = Math.max(10, Math.min(100000, Number(appCfg.coinsPerUsd ?? 1000) || 1000));
  const usdToBdtRate = Math.max(10, Math.min(500, Number(appCfg.usdToBdtRate ?? 120) || 120));
  return {
    epsConfigured: false,
    epsEnabled: false,
    binanceConfigured,
    binanceEnabled: appCfg.depositBinanceEnabled !== false,
    cryptApiBep20Configured,
    cryptApiPolygonConfigured,
    cryptApiErc20Configured,
    cryptApiLtcConfigured,
    cryptApiBep20Enabled,
    cryptApiPolygonEnabled,
    cryptApiErc20Enabled,
    cryptApiLtcEnabled,
    cryptApiEnabled: cryptApiBep20Enabled || cryptApiPolygonEnabled || cryptApiErc20Enabled || cryptApiLtcEnabled,
    cryptApiConfigured: cryptApiBep20Configured || cryptApiPolygonConfigured || cryptApiErc20Configured || cryptApiLtcConfigured,
    depositMinBep20Usd: effectiveAdminMinUsd(appCfg, "depositMinBep20Usd", 1.0),
    depositMinPolygonUsd: effectiveAdminMinUsd(appCfg, "depositMinPolygonUsd", 0.5),
    depositMinErc20Usd: effectiveAdminMinUsd(appCfg, "depositMinErc20Usd", 2.0),
    depositMinLtcUsd: effectiveAdminMinUsd(appCfg, "depositMinLtcUsd", 0.25),
    depositMinBinanceUsd: effectiveAdminMinUsd(appCfg, "depositMinBinanceUsd", 0.10),
    depositLogoBep20Url: safeHttpUrl(appCfg.depositLogoBep20Url || ""),
    depositLogoPolygonUrl: safeHttpUrl(appCfg.depositLogoPolygonUrl || ""),
    depositLogoErc20Url: safeHttpUrl(appCfg.depositLogoErc20Url || ""),
    depositLogoLtcUrl: safeHttpUrl(appCfg.depositLogoLtcUrl || ""),
    depositLogoBinanceUrl: safeHttpUrl(appCfg.depositLogoBinanceUrl || ""),
    depositPriorityBep20: appCfg.depositPriorityBep20 === true,
    depositPriorityPolygon: appCfg.depositPriorityPolygon === true,
    depositPriorityErc20: appCfg.depositPriorityErc20 === true,
    depositPriorityLtc: appCfg.depositPriorityLtc === true,
    depositPriorityBinance: appCfg.depositPriorityBinance !== false,
    depositBkashEnabled: appCfg.depositBkashEnabled !== false,
    depositNagadEnabled: appCfg.depositNagadEnabled !== false,
    depositBkashNumber: String(appCfg.depositBkashNumber || "").trim(),
    depositNagadNumber: String(appCfg.depositNagadNumber || "").trim(),
    depositMinBkashBdt: Math.max(1, Math.min(100000, Number(appCfg.depositMinBkashBdt ?? 20) || 20)),
    depositMinNagadBdt: Math.max(1, Math.min(100000, Number(appCfg.depositMinNagadBdt ?? 20) || 20)),
    depositLogoBkashUrl: safeHttpUrl(appCfg.depositLogoBkashUrl || ""),
    depositLogoNagadUrl: safeHttpUrl(appCfg.depositLogoNagadUrl || ""),
    depositPriorityBkash: appCfg.depositPriorityBkash === true,
    depositPriorityNagad: appCfg.depositPriorityNagad === true,
    binanceMode: "PERSONAL_ID",
    binancePayId,
    imgbbConfigured,
    minDepositUsd: HARD_MIN_DEPOSIT_USD,
    minBudgetUsd: MP_MIN_BUDGET_USD,
    minRewardUsd: MP_MIN_REWARD_USD,
    commissionPercent: Math.round(MP_COMMISSION_RATE * 100),
    coinsPerUsd,
    usdToBdtRate: LIVE_BDT_RATE_CACHE.rate > 10 ? LIVE_BDT_RATE_CACHE.rate : usdToBdtRate,
    usdToBdtSource: LIVE_BDT_RATE_CACHE.rate > 10 ? LIVE_BDT_RATE_CACHE.source : "Fallback",
    binanceEtaLabel: "Instant",
    mfsEtaLabel: "~1–3 min",
  };
}

function base64ToUint8Array(b64) {
  const clean = String(b64 || "").replace(/\s+/g, "");
  const bin = atob(clean);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

function pemToSpkiDer(pem) {
  const body = String(pem || "")
    .replace(/-----BEGIN [A-Z0-9 ]+-----/g, "")
    .replace(/-----END [A-Z0-9 ]+-----/g, "")
    .replace(/\s+/g, "");
  return base64ToUint8Array(body);
}

async function getCryptApiCryptoKey(forceRefresh = false) {
  const now = Date.now();
  if (!forceRefresh && CRYPTAPI_PUBKEY_CACHE.key && now - CRYPTAPI_PUBKEY_CACHE.fetchedAtMs < 6 * 3600_000) {
    return CRYPTAPI_PUBKEY_CACHE.key;
  }
  const res = await fetch("https://api.cryptapi.io/pubkey/", {
    headers: { Accept: "text/plain, application/json" },
  });
  if (!res.ok) throw new Error(`Failed to fetch CryptAPI pubkey (${res.status})`);
  const raw = (await res.text()).trim();
  let pem = raw;
  if (raw.startsWith("{")) {
    const parsed = JSON.parse(raw);
    pem = String(parsed.pubkey || parsed.key || "").trim();
  }
  if (!pem.includes("BEGIN")) {
    throw new Error("Invalid CryptAPI public key format");
  }
  const der = pemToSpkiDer(pem);
  const cryptoKey = await crypto.subtle.importKey(
    "spki",
    der,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );
  CRYPTAPI_PUBKEY_CACHE.key = cryptoKey;
  CRYPTAPI_PUBKEY_CACHE.pem = pem;
  CRYPTAPI_PUBKEY_CACHE.fetchedAtMs = now;
  return cryptoKey;
}

async function verifyCryptApiRsaSignature(payloadStr, sigBase64) {
  const cleanSig = String(sigBase64 || "").trim();
  if (!cleanSig) return false;
  const sigBytes = (() => {
    try { return base64ToUint8Array(cleanSig); } catch { return null; }
  })();
  if (!sigBytes || sigBytes.length === 0) return false;
  const dataBytes = new TextEncoder().encode(String(payloadStr || ""));
  for (const force of [false, true]) {
    try {
      const key = await getCryptApiCryptoKey(force);
      const ok = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, sigBytes, dataBytes);
      if (ok) return true;
    } catch (err) {
      console.error("[cryptapi-sig]", err?.message || err);
    }
  }
  return false;
}

async function fetchLiveLtcSpotUsd() {
  // Multi-source public spot price lookup — NEVER invent a fake $80 fallback!
  const sources = [
    async () => {
      const r = await fetch("https://api.coingecko.com/api/v3/simple/price?ids=litecoin&vs_currencies=usd", {
        headers: { Accept: "application/json" },
        signal: AbortSignal.timeout(4000),
      });
      if (!r.ok) return 0;
      const j = await r.json().catch(() => ({}));
      return Number(j?.litecoin?.usd || 0);
    },
    async () => {
      const r = await fetch("https://api.coinbase.com/v2/prices/LTC-USD/spot", {
        headers: { Accept: "application/json" },
        signal: AbortSignal.timeout(4000),
      });
      if (!r.ok) return 0;
      const j = await r.json().catch(() => ({}));
      return Number(j?.data?.amount || 0);
    },
    async () => {
      const r = await fetch("https://api.binance.com/api/v3/ticker/price?symbol=LTCUSDT", {
        headers: { Accept: "application/json" },
        signal: AbortSignal.timeout(4000),
      });
      if (!r.ok) return 0;
      const j = await r.json().catch(() => ({}));
      return Number(j?.price || 0);
    },
  ];
  for (const fn of sources) {
    try {
      const p = await fn();
      if (Number.isFinite(p) && p > 0) return p;
    } catch {}
  }
  return 0;
}

async function fetchCryptApiInfo(net) {
  const now = Date.now();
  const cached = CRYPTAPI_INFO_CACHE.get(net.ticker);
  if (cached && cached.data.priceUsd > 0 && now - cached.fetchedAtMs < 2 * 60_000) return cached.data;
  try {
    const res = await fetch(`https://api.cryptapi.io/${net.ticker}/info/?prices=1`, {
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(5000),
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const j = await res.json();
    const minCoinRaw = Number(j?.minimum_transaction_coin || net.fallbackMin);
    const minCoin = Number.isFinite(minCoinRaw) && minCoinRaw > 0
      ? Math.round(minCoinRaw * Math.pow(10, net.decimals)) / Math.pow(10, net.decimals)
      : net.fallbackMin;
    const estCostObj = j?.estimated_cost_currency || {};
    const estUsdRaw = Number(estCostObj?.USD ?? j?.estimated_cost_usd ?? net.fallbackFeeUsd);

    let priceUsd = Number(j?.prices?.USD || 0);
    if (net.isStablecoin) {
      priceUsd = 1.0;
    } else if (!Number.isFinite(priceUsd) || priceUsd <= 0) {
      priceUsd = await fetchLiveLtcSpotUsd();
    }

    const hasLivePrice = Number.isFinite(priceUsd) && priceUsd > 0;
    const cryptApiMinUsd = net.isStablecoin
      ? ceilUsd2(Math.max(HARD_MIN_DEPOSIT_USD, minCoin))
      : (hasLivePrice ? ceilUsd2(Math.max(HARD_MIN_DEPOSIT_USD, minCoin * priceUsd)) : HARD_MIN_DEPOSIT_USD);

    const data = {
      minimumCoin: minCoin,
      cryptApiMinUsd,
      priceUsd: hasLivePrice ? Math.round(priceUsd * 10000) / 10000 : 0,
      estimatedFeeUsd: Number.isFinite(estUsdRaw) && estUsdRaw >= 0 ? Math.round(estUsdRaw * 10000) / 10000 : net.fallbackFeeUsd,
      serviceFeePercent: CRYPTAPI_SERVICE_FEE_PERCENT,
      live: hasLivePrice,
    };
    if (hasLivePrice) {
      CRYPTAPI_INFO_CACHE.set(net.ticker, { data, fetchedAtMs: now });
    }
    return data;
  } catch {
    const priceUsd = net.isStablecoin ? 1.0 : await fetchLiveLtcSpotUsd();
    const hasLivePrice = Number.isFinite(priceUsd) && priceUsd > 0;
    const cryptApiMinUsd = net.isStablecoin
      ? ceilUsd2(Math.max(HARD_MIN_DEPOSIT_USD, net.fallbackMin))
      : (hasLivePrice ? ceilUsd2(Math.max(HARD_MIN_DEPOSIT_USD, net.fallbackMin * priceUsd)) : HARD_MIN_DEPOSIT_USD);
    return {
      minimumCoin: net.fallbackMin,
      cryptApiMinUsd,
      priceUsd: hasLivePrice ? Math.round(priceUsd * 10000) / 10000 : 0,
      estimatedFeeUsd: net.fallbackFeeUsd,
      serviceFeePercent: CRYPTAPI_SERVICE_FEE_PERCENT,
      live: hasLivePrice,
    };
  }
}

async function convertUsdToCoinExact(net, amountUsd, fallbackPriceUsd) {
  const factor = Math.pow(10, net.decimals);
  try {
    const res = await fetch(
      `https://api.cryptapi.io/${net.ticker}/convert/?value=${encodeURIComponent(amountUsd.toFixed(2))}&from=USD`,
      { headers: { Accept: "application/json" }, signal: AbortSignal.timeout(5000) }
    );
    if (res.ok) {
      const j = await res.json().catch(() => ({}));
      const coinVal = Number(j?.value_coin || 0);
      const exRate = Number(j?.exchange_rate || 0);
      if (Number.isFinite(coinVal) && coinVal > 0) {
        const rounded = Math.ceil(coinVal * factor - 1e-9) / factor;
        const unitPrice = exRate > 0 ? Math.round((1 / exRate) * 10000) / 10000 : fallbackPriceUsd;
        return {
          coinAmount: rounded,
          coinStr: rounded.toFixed(net.decimals),
          priceUsd: net.isStablecoin ? 1.0 : (Number.isFinite(unitPrice) && unitPrice > 0 ? unitPrice : fallbackPriceUsd),
          live: true,
        };
      }
    }
  } catch {}
  let price = net.isStablecoin ? 1.0 : Number(fallbackPriceUsd || 0);
  if (!net.isStablecoin && (!Number.isFinite(price) || price <= 0)) {
    price = await fetchLiveLtcSpotUsd();
  }
  if (!Number.isFinite(price) || price <= 0) {
    return { coinAmount: 0, coinStr: "0", priceUsd: 0, live: false };
  }
  const raw = amountUsd / price;
  const rounded = Math.ceil(raw * factor - 1e-9) / factor;
  return { coinAmount: rounded, coinStr: rounded.toFixed(net.decimals), priceUsd: price, live: true };
}

function cryptApiProviderLabel(provider) {
  const p = String(provider || "").toUpperCase();
  if (p === "CRYPTAPI_BEP20") return "USDT BEP20";
  if (p === "CRYPTAPI_POLYGON") return "USDT Polygon";
  if (p === "CRYPTAPI_ERC20") return "USDT ERC20";
  if (p === "CRYPTAPI_LTC") return "Litecoin (LTC)";
  return "Crypto Instant";
}

async function fsQuery(cfg, token, collectionId, whereFilters = [], limit = 60) {
  const structuredQuery = {
    from: [{ collectionId }],
    limit,
  };
  if (whereFilters.length === 1) {
    structuredQuery.where = { fieldFilter: whereFilters[0] };
  } else if (whereFilters.length > 1) {
    structuredQuery.where = {
      compositeFilter: {
        op: "AND",
        filters: whereFilters.map((f) => ({ fieldFilter: f })),
      },
    };
  }
  const res = await fetch(`${fsBaseUrl(cfg)}:runQuery`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ structuredQuery }),
  });
  const json = await res.json().catch(() => []);
  if (!res.ok || !Array.isArray(json)) return [];
  return json
    .filter((row) => row && row.document)
    .map((row) => {
      const fullName = String(row.document.name || "");
      const docId = fullName.split("/").pop() || "";
      const path = fullName.split("/documents/")[1] || `${collectionId}/${docId}`;
      return {
        id: docId,
        path,
        updateTime: row.document.updateTime,
        data: fromFsFields(row.document.fields || {}),
      };
    });
}

function fieldFilterEq(fieldPath, val) {
  return { field: { fieldPath }, op: "EQUAL", value: toFsValue(val) };
}

function ledgerWrite(cfg, uid, type, amountUsd, meta = {}, now = new Date()) {
  const txId = `mpl_${type.toLowerCase()}_${uid.slice(0, 6)}_${Date.now()}_${Math.floor(Math.random() * 1000)}`;
  return fsSetWrite(cfg, `advertiserLedger/${txId}`, {
    userId: uid,
    type,
    amountUsd: usdRound(amountUsd),
    campaignId: String(meta.campaignId || ""),
    submissionId: String(meta.submissionId || ""),
    depositOrderId: String(meta.depositOrderId || ""),
    note: String(meta.note || "").slice(0, 200),
    balanceAfterUsd: usdRound(meta.balanceAfterUsd ?? 0),
    createdAt: now,
  });
}

async function approveSubmissionAtomic(cfg, accessToken, subDoc, appCfg, isAuto = false, isAdminFinal = false) {
  const sub = subDoc.data;
  const nowMs = Date.now();
  const now = new Date(nowMs);
  const rewardUsd = usdRound(sub.rewardUsd || 0);
  const commissionUsd = usdRound(sub.commissionUsd || rewardUsd * MP_COMMISSION_RATE);
  const workerNetUsd = usdRound(sub.workerNetUsd || (rewardUsd - commissionUsd));
  const coinsPerUsd = Math.max(10, Math.min(100000, Number(appCfg.coinsPerUsd ?? 1000) || 1000));
  const workerLeaves = round6(workerNetUsd * coinsPerUsd);

  const [campDoc, advWalletDoc, workerDoc] = await Promise.all([
    fsGet(cfg, accessToken, `marketplaceCampaigns/${sub.campaignId}`),
    fsGet(cfg, accessToken, `advertiserWallets/${sub.advertiserId}`),
    fsGet(cfg, accessToken, `users/${sub.workerId}`),
  ]);
  if (!workerDoc) return { ok: false, error: "Worker account not found." };

  const w = advWalletDoc?.data || defaultAdvWallet(sub.advertiserId);
  const nextReserved = usdRound(Math.max(0, Number(w.reservedUsd || 0) - rewardUsd));
  const nextSpent = usdRound(Number(w.spentUsd || 0) + rewardUsd);
  const nextPurchased = Number(w.totalPurchasedReferrals || 0) + 1;
  const user = workerDoc.data;
  const currentMonth = monthUtcIso(now);
  const nextCoins = round6(Number(user.coins || 0) + workerLeaves);
  const nextTotalEarned = round6(Number(user.totalEarned || 0) + workerLeaves);
  const nextNonCheckIn = round6(Number(user.nonCheckInEarned || 0) + workerLeaves);
  const nextMonthly = user.earnedMonth === currentMonth
    ? round6(Number(user.monthlyEarned || 0) + workerLeaves)
    : workerLeaves;

  const submittedAtMs = Number(sub.submittedAtMs || nowMs);
  const approvalSec = Math.max(1, Math.floor((nowMs - submittedAtMs) / 1000));
  const chargebackDeadlineMs = isAdminFinal ? 0 : (nowMs + MP_DISPUTE_WINDOW_MS);
  const writes = [
    fsUpdateWrite(cfg, subDoc.path, {
      status: isAuto ? "AUTO_APPROVED" : "APPROVED",
      workerLeaves,
      finalizedByAdmin: Boolean(isAdminFinal),
      chargebackDeadlineMs,
      chargebackRequested: false,
      referralPending: !isAdminFinal,
      referralPaid: Boolean(isAdminFinal),
      referralEligibleAtMs: isAdminFinal ? 0 : (nowMs + MP_DISPUTE_WINDOW_MS),
      decidedAtMs: nowMs,
      decidedAt: now,
      updatedAt: now,
    }, subDoc.updateTime),
    fsSetWrite(cfg, `advertiserWallets/${sub.advertiserId}`, {
      ...w,
      userId: sub.advertiserId,
      reservedUsd: nextReserved,
      spentUsd: nextSpent,
      totalPurchasedReferrals: nextPurchased,
      updatedAt: now,
    }),
    ledgerWrite(cfg, sub.advertiserId, "SUBMISSION_PAYOUT", -workerNetUsd, {
      campaignId: sub.campaignId,
      submissionId: subDoc.id,
      note: isAdminFinal
        ? "Approved by Admin appeal (final)"
        : isAuto ? "Auto-approved after 48h" : "Approved submission payout",
      balanceAfterUsd: Number(w.availableUsd || 0),
    }, now),
    ledgerWrite(cfg, sub.advertiserId, "PLATFORM_FEE", -commissionUsd, {
      campaignId: sub.campaignId,
      submissionId: subDoc.id,
      note: "10% platform commission (deducted from reward)",
      balanceAfterUsd: Number(w.availableUsd || 0),
    }, now),
    fsUpdateWrite(cfg, `users/${sub.workerId}`, {
      coins: nextCoins,
      totalEarned: nextTotalEarned,
      nonCheckInEarned: nextNonCheckIn,
      monthlyEarned: nextMonthly,
      earnedMonth: currentMonth,
      updatedAt: now,
    }, workerDoc.updateTime),
    fsSetWrite(cfg, `users/${sub.workerId}/taskLogs/${subDoc.id}`, {
      userId: sub.workerId,
      taskType: "MARKETPLACE",
      referenceId: subDoc.id,
      grossCoins: Math.round(rewardUsd * coinsPerUsd),
      ownerMarginPercent: 10,
      ownerProfitCoins: Math.round(commissionUsd * coinsPerUsd),
      userCoins: workerLeaves,
      adVerified: true,
      createdAt: now,
    }),
    fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${sub.workerId}`, {
      userId: sub.workerId,
      maskedName: maskName(user.displayName),
      monthlyCoins: nextMonthly,
      totalEarned: nextTotalEarned,
      month: currentMonth,
      updatedAt: now,
    }),
    fsSetWrite(cfg, `users/${sub.workerId}/notifications/n_mp_app_${nowMs}`, {
      title: isAdminFinal ? "Appeal Approved!" : isAuto ? "Task Auto-Approved!" : "Task Approved!",
      body: `You earned +${fmtLeaves(workerLeaves)} Leaves from ${campDoc?.data?.name || "a task"}.`,
      category: "GENERAL",
      read: false,
      targetScreen: "ACTIVITIES",
      targetId: subDoc.id,
      createdAt: now,
    }),
    fsSetWrite(cfg, `users/${sub.advertiserId}/notifications/n_mp_adv_app_${nowMs}`, {
      title: isAdminFinal ? "Appeal Final Decision" : isAuto ? "Submission Auto-Approved" : "Submission Approved",
      body: isAdminFinal
        ? `Admin approved ${sub.workerName || "worker"}'s appeal for "${campDoc?.data?.name || "your task"}". This decision is final.`
        : `Paid ${sub.workerName || "worker"} for "${campDoc?.data?.name || "your task"}". 24h chargeback request window is open.`,
      category: "GENERAL",
      read: false,
      targetScreen: "ADVERTISER_DASHBOARD",
      targetId: subDoc.id,
      createdAt: now,
    }),
  ];

  if (campDoc) {
    const c = campDoc.data;
    const prevApproved = Number(c.approvedCount || 0);
    const nextApproved = prevApproved + 1;
    const prevAvg = Number(c.avgApprovalSec || 0);
    const nextAvg = prevApproved === 0
      ? approvalSec
      : Math.round(((prevAvg * prevApproved) + approvalSec) / nextApproved);
    const nextCompleted = Number(c.completedCount || 0) + 1;
    // Do NOT mark COMPLETED here; reconcileMarketplace finalizes COMPLETED only after all disputes/chargeback windows settle.
    writes.push(fsUpdateWrite(cfg, `marketplaceCampaigns/${sub.campaignId}`, {
      approvedCount: nextApproved,
      completedCount: nextCompleted,
      avgApprovalSec: nextAvg,
      updatedAt: now,
    }, campDoc.updateTime));
  }

  // Only pay referral bonus immediately when Admin approves appeal (final decision, no chargeback window).
  // Normal approvals defer referral bonus until the 24h chargeback window expires cleanly.
  if (isAdminFinal) {
    await addReferralCommissionWrite(cfg, accessToken, writes, {
      fromUid: sub.workerId,
      fromName: user.displayName,
      referrerUid: user.referrerUid,
      sourceTask: "MARKETPLACE",
      earnedCoins: workerLeaves,
      commissionPercent: appCfg.referralCommissionPercent ?? 10,
    });
  }

  await fsCommit(cfg, accessToken, writes);
  await closeOpenRecheckDisputes(
    cfg,
    accessToken,
    subDoc.id,
    isAdminFinal ? "APPEAL_APPROVED" : isAuto ? "AUTO_APPROVED" : "APPROVED",
    now,
  );

  if (user.fcmToken) {
    await sendFcm(cfg, accessToken, {
      token: user.fcmToken,
      title: isAdminFinal ? "Appeal Approved!" : isAuto ? "Task Auto-Approved!" : "Task Approved!",
      body: `You earned +${fmtLeaves(workerLeaves)} Leaves from Tasks.`,
      category: "GENERAL",
      notifId: `n_mp_app_${nowMs}`,
      targetScreen: "ACTIVITIES",
      targetId: subDoc.id,
    }).catch(() => {});
  }
  await fsGet(cfg, accessToken, `users/${sub.advertiserId}`).then((advDoc) => {
    if (advDoc?.data?.fcmToken) {
      return sendFcm(cfg, accessToken, {
        token: advDoc.data.fcmToken,
        title: isAdminFinal ? "Appeal Final Decision" : isAuto ? "Submission Auto-Approved" : "Submission Approved",
        body: isAdminFinal
          ? `Admin approved ${sub.workerName || "worker"}'s appeal for "${campDoc?.data?.name || "your task"}". Decision is final.`
          : `Paid ${sub.workerName || "worker"} for "${campDoc?.data?.name || "your task"}".`,
        category: "GENERAL",
        notifId: `n_mp_adv_app_${nowMs}`,
        targetScreen: "ADVERTISER_DASHBOARD",
        targetId: subDoc.id,
      }).catch(() => {});
    }
  }).catch(() => {});
  return { ok: true, workerLeaves };
}

async function reconcileMarketplace(cfg, accessToken, appCfg = {}) {
  const nowMs = Date.now();
  const now = new Date(nowMs);
  let expiredSlots = 0;
  let autoApproved = 0;
  let finalizedRejects = 0;

  // 1) Expire 3h unsubmitted reservations -> release slot only for legacy reserved rows
  const reservedDocs = await fsQuery(cfg, accessToken, "marketplaceSubmissions", [fieldFilterEq("status", "RESERVED")], 40);
  for (const sDoc of reservedDocs) {
    if (Number(sDoc.data.reservedUntilMs || 0) > 0 && nowMs > Number(sDoc.data.reservedUntilMs)) {
      const writes = [
        fsUpdateWrite(cfg, sDoc.path, { status: "EXPIRED", slotReserved: false, updatedAt: now }, sDoc.updateTime),
      ];
      if (sDoc.data.slotReserved !== false) {
        const cDoc = await fsGet(cfg, accessToken, `marketplaceCampaigns/${sDoc.data.campaignId}`).catch(() => null);
        if (cDoc) {
          const nextAct = Math.max(0, Number(cDoc.data.activeReservations || 0) - 1);
          writes.push(fsUpdateWrite(cfg, `marketplaceCampaigns/${sDoc.data.campaignId}`, {
            activeReservations: nextAct,
            updatedAt: now,
          }, cDoc.updateTime));
        }
      }
      await fsCommit(cfg, accessToken, writes).catch(() => {});
      expiredSlots++;
    }
  }

  // 2) Auto-approve PENDING and RECHECK_PENDING submissions past 48h reviewDeadline
  const [pendingDocs, recheckDocs] = await Promise.all([
    fsQuery(cfg, accessToken, "marketplaceSubmissions", [fieldFilterEq("status", "PENDING")], 30),
    fsQuery(cfg, accessToken, "marketplaceSubmissions", [fieldFilterEq("status", "RECHECK_PENDING")], 20),
  ]);
  for (const sDoc of [...pendingDocs, ...recheckDocs]) {
    if (Number(sDoc.data.reviewDeadlineMs || 0) > 0 && nowMs > Number(sDoc.data.reviewDeadlineMs)) {
      const res = await approveSubmissionAtomic(cfg, accessToken, sDoc, appCfg, true).catch(() => null);
      if (res?.ok) autoApproved++;
    }
  }

  // 3) Finalize REJECTED_OPEN past 24h disputeDeadline -> free slot & restore escrow (or refund if campaign closed)
  const rejectedDocs = await fsQuery(cfg, accessToken, "marketplaceSubmissions", [fieldFilterEq("status", "REJECTED_OPEN")], 30);
  for (const sDoc of rejectedDocs) {
    if (Number(sDoc.data.disputeDeadlineMs || 0) > 0 && nowMs > Number(sDoc.data.disputeDeadlineMs)) {
      const rewardUsd = usdRound(sDoc.data.rewardUsd || 0);
      const [wDoc, cDoc] = await Promise.all([
        fsGet(cfg, accessToken, `advertiserWallets/${sDoc.data.advertiserId}`),
        fsGet(cfg, accessToken, `marketplaceCampaigns/${sDoc.data.campaignId}`),
      ]);
      const w = wDoc?.data || defaultAdvWallet(sDoc.data.advertiserId);
      const nextFrozen = usdRound(Math.max(0, Number(w.frozenUsd || 0) - rewardUsd));
      const campStillOpen = Boolean(cDoc && (cDoc.data.status === "ACTIVE" || cDoc.data.status === "PAUSED"));
      const shouldFreeSlot = campStillOpen && sDoc.data.slotReserved !== false;
      const nextAvail = shouldFreeSlot ? usdRound(Number(w.availableUsd || 0)) : usdRound(Number(w.availableUsd || 0) + rewardUsd);
      const nextReserved = shouldFreeSlot ? usdRound(Number(w.reservedUsd || 0) + rewardUsd) : usdRound(Number(w.reservedUsd || 0));
      const writes = [
        fsUpdateWrite(cfg, sDoc.path, {
          status: "FINAL_REJECTED",
          slotReserved: false,
          decidedAtMs: nowMs,
          updatedAt: now,
        }, sDoc.updateTime),
        fsSetWrite(cfg, `advertiserWallets/${sDoc.data.advertiserId}`, {
          ...w,
          userId: sDoc.data.advertiserId,
          frozenUsd: nextFrozen,
          reservedUsd: nextReserved,
          availableUsd: nextAvail,
          updatedAt: now,
        }),
        ledgerWrite(cfg, sDoc.data.advertiserId, shouldFreeSlot ? "FREEZE_TO_RESERVE" : "FREEZE_RELEASE", rewardUsd, {
          campaignId: sDoc.data.campaignId,
          submissionId: sDoc.id,
          note: shouldFreeSlot
            ? "24h dispute window ended — slot reopened & escrow restored"
            : "24h dispute window ended — refunded to Available",
          balanceAfterUsd: nextAvail,
        }, now),
      ];
      if (cDoc) {
        const campPatch = {
          finalRejectedCount: Number(cDoc.data.finalRejectedCount || 0) + 1,
          updatedAt: now,
        };
        if (shouldFreeSlot) {
          campPatch.usedSlots = Math.max(0, Number(cDoc.data.usedSlots || 0) - 1);
        }
        writes.push(fsUpdateWrite(cfg, `marketplaceCampaigns/${sDoc.data.campaignId}`, campPatch, cDoc.updateTime));
      }
      await fsCommit(cfg, accessToken, writes).catch(() => {});
      await Promise.allSettled([
        notifyMarketplaceUser(cfg, accessToken, {
          uid: sDoc.data.workerId,
          notifId: `n_mp_frej_${nowMs}_${sDoc.id.slice(-4)}`,
          title: "Submission Final Rejected",
          body: `The 24h dispute window closed for "${sDoc.data.campaignName || "task"}".`,
          targetId: sDoc.id,
          now,
        }),
        notifyMarketplaceUser(cfg, accessToken, {
          uid: sDoc.data.advertiserId,
          notifId: `n_mp_adv_frej_${nowMs}_${sDoc.id.slice(-4)}`,
          title: shouldFreeSlot ? "Slot Reopened & Escrow Restored" : "Escrow Refunded",
          body: shouldFreeSlot
            ? `Final rejection for "${sDoc.data.campaignName || "task"}" reopened 1 slot.`
            : `Final rejection refunded $${rewardUsd.toFixed(2)} to Available.`,
          targetScreen: "ADVERTISER_DASHBOARD",
          targetId: sDoc.id,
          now,
        }),
      ]);
      finalizedRejects++;
    }
  }

  // 4) Release delayed referral bonuses once 24h chargeback window clears without open chargeback
  let paidReferrals = 0;
  try {
    const pendingRefSubs = await fsQuery(cfg, accessToken, "marketplaceSubmissions", [
      fieldFilterEq("referralPending", true),
    ], 40);
    for (const sDoc of pendingRefSubs) {
      const sd = sDoc.data || {};
      const st = String(sd.status || "");
      if (st !== "APPROVED" && st !== "AUTO_APPROVED") continue;
      if (sd.referralPaid || sd.chargebackRequested) continue;
      const eligibleAt = Number(sd.referralEligibleAtMs || sd.chargebackDeadlineMs || 0);
      if (eligibleAt <= 0 || nowMs < eligibleAt) continue;
      const workerDoc = await fsGet(cfg, accessToken, `users/${sd.workerId}`).catch(() => null);
      const writes = [
        fsUpdateWrite(cfg, sDoc.path, {
          referralPending: false,
          referralPaid: true,
          referralPaidAtMs: nowMs,
          updatedAt: now,
        }, sDoc.updateTime),
      ];
      if (workerDoc && workerDoc.data?.referrerUid && Number(sd.workerLeaves || 0) > 0) {
        await addReferralCommissionWrite(cfg, accessToken, writes, {
          fromUid: sd.workerId,
          fromName: workerDoc.data.displayName,
          referrerUid: workerDoc.data.referrerUid,
          sourceTask: "MARKETPLACE",
          earnedCoins: Number(sd.workerLeaves || 0),
          commissionPercent: appCfg.referralCommissionPercent ?? 10,
        });
      }
      await fsCommit(cfg, accessToken, writes).catch(() => {});
      paidReferrals++;
    }
  } catch (err) {
    console.error("[mp-reconcile-ref]", err?.message || err);
  }

  // 5) Auto-close stale OPEN RECHECK disputes where submission is no longer RECHECK_PENDING
  let closedStaleRechecks = 0;
  try {
    const openRechecks = await fsQuery(cfg, accessToken, "marketplaceDisputes", [
      fieldFilterEq("type", "RECHECK"),
      fieldFilterEq("status", "OPEN"),
    ], 30);
    for (const dDoc of openRechecks) {
      const sid = String(dDoc.data?.submissionId || "");
      if (!sid) continue;
      const sDoc = await fsGet(cfg, accessToken, `marketplaceSubmissions/${sid}`).catch(() => null);
      const sStatus = String(sDoc?.data?.status || "").toUpperCase();
      if (sStatus !== "RECHECK_PENDING") {
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, dDoc.path, {
            status: "RESOLVED",
            resolution: sStatus || "AUTO_CLOSED",
            lockedFinal: true,
            resolvedAt: now,
            updatedAt: now,
          }, dDoc.updateTime),
        ]).catch(() => {});
        closedStaleRechecks++;
      }
    }
  } catch (err) {
    console.error("[mp-reconcile-recheck]", err?.message || err);
  }

  // 6) Finalize ACTIVE campaigns as COMPLETED ONLY when all slots are used AND every submission is finally settled
  let completedCampaigns = 0;
  try {
    const activeCamps = await fsQuery(cfg, accessToken, "marketplaceCampaigns", [
      fieldFilterEq("status", "ACTIVE"),
    ], 50);
    for (const cDoc of activeCamps) {
      const c = cDoc.data || {};
      const totalSlots = Number(c.totalSlots || 0);
      const usedSlots = Number(c.usedSlots || 0);
      if (totalSlots <= 0 || usedSlots < totalSlots) continue;
      const campSubs = await fsQuery(cfg, accessToken, "marketplaceSubmissions", [
        fieldFilterEq("campaignId", cDoc.id),
      ], 100);
      const hasUnsettled = campSubs.some((sDoc) => {
        const sd = sDoc.data || {};
        const st = String(sd.status || "").toUpperCase();
        if (st === "PENDING" || st === "RECHECK_PENDING" || st === "REJECTED_OPEN" || st === "APPEALED") {
          return true;
        }
        if (sd.chargebackRequested && String(sd.chargebackStatus || "").toUpperCase() === "OPEN") {
          return true;
        }
        if ((st === "APPROVED" || st === "AUTO_APPROVED") && !sd.finalizedByAdmin) {
          const cbEnd = Number(sd.chargebackDeadlineMs || 0);
          if (cbEnd > nowMs) return true;
        }
        return false;
      });
      if (!hasUnsettled) {
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, cDoc.path, {
            status: "COMPLETED",
            updatedAt: now,
          }, cDoc.updateTime),
        ]).catch(() => {});
        completedCampaigns++;
      }
    }
  } catch (err) {
    console.error("[mp-reconcile-complete]", err?.message || err);
  }

  return { expiredSlots, autoApproved, finalizedRejects, paidReferrals, closedStaleRechecks, completedCampaigns };
}

async function creditVerifiedDeposit(cfg, accessToken, depDoc, gatewayTxId) {
  const dep = depDoc.data;
  if (dep.status === "VERIFIED") return { ok: true, alreadyVerified: true };
  const cleanTx = String(gatewayTxId || "").trim();
  if (!cleanTx) return { ok: false, error: "Missing gateway transaction ID" };

  // Anti-duplicate transaction ID check across all deposits
  const dupes = await fsQuery(cfg, accessToken, "marketplaceDeposits", [fieldFilterEq("gatewayTxId", cleanTx)], 2);
  if (dupes.some((d) => d.id !== depDoc.id && d.data.status === "VERIFIED")) {
    return { ok: false, error: "Duplicate transaction ID rejected" };
  }

  const now = new Date();
  const amountUsd = usdRound(dep.amountUsd || 0);
  const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${dep.userId}`);
  const w = wDoc?.data || defaultAdvWallet(dep.userId);
  const nextAvail = usdRound(Number(w.availableUsd || 0) + amountUsd);
  const nextTotalDep = usdRound(Number(w.totalDepositedUsd || 0) + amountUsd);

  await fsCommit(cfg, accessToken, [
    fsUpdateWrite(cfg, depDoc.path, {
      status: "VERIFIED",
      gatewayTxId: cleanTx,
      verifiedAt: now,
      updatedAt: now,
    }, depDoc.updateTime),
    fsSetWrite(cfg, `advertiserWallets/${dep.userId}`, {
      ...w,
      userId: dep.userId,
      availableUsd: nextAvail,
      totalDepositedUsd: nextTotalDep,
      updatedAt: now,
    }),
    ledgerWrite(cfg, dep.userId, "DEPOSIT", amountUsd, {
      depositOrderId: depDoc.id,
      note: `Verified ${dep.provider} deposit (${cleanTx.slice(0, 24)})`,
      balanceAfterUsd: nextAvail,
    }, now),
  ]);
  await notifyMarketplaceUser(cfg, accessToken, {
    uid: dep.userId,
    notifId: `n_mp_dep_${Date.now()}`,
    title: "Deposit Verified",
    body: `$${amountUsd.toFixed(2)} added to your Advertiser Wallet via ${dep.provider}.`,
    targetScreen: "ADVERTISER_WALLET",
    targetId: depDoc.id,
    now,
  });
  return { ok: true, amountUsd, availableUsd: nextAvail };
}

async function creditVerifiedCryptApiDeposit(cfg, accessToken, depDoc, cbMeta = {}) {
  const dep = depDoc.data;
  if (dep.status === "VERIFIED") return { ok: true, alreadyVerified: true };
  const cleanTx = String(cbMeta.txidIn || "").trim();
  if (!cleanTx) return { ok: false, error: "Missing blockchain transaction ID" };

  // Strict anti-duplicate check on txid_in across all deposits
  const dupes = await fsQuery(cfg, accessToken, "marketplaceDeposits", [fieldFilterEq("gatewayTxId", cleanTx)], 2);
  if (dupes.some((d) => d.id !== depDoc.id && d.data.status === "VERIFIED")) {
    return { ok: false, error: "Duplicate transaction ID rejected" };
  }

  const net = normalizeCryptApiNetwork(dep.network || dep.provider);
  const receivedCoin = Math.max(0, Number(cbMeta.receivedCoin || 0));
  const feeCoin = Math.max(0, Number(cbMeta.feeCoin || 0));
  const forwardedRaw = Number(cbMeta.forwardedCoin || 0);
  const netCoin = forwardedRaw > 0 ? forwardedRaw : Math.max(0, receivedCoin - feeCoin);
  if (!Number.isFinite(netCoin) || netCoin <= 0) {
    return { ok: false, error: "Invalid forwarded amount" };
  }

  let priceUsdUsed = 1.0;
  if (net && !net.isStablecoin) {
    const live = await fetchCryptApiInfo(net);
    const liveP = Number(live?.priceUsd || 0);
    const createdP = Number(dep.priceUsdAtCreate || 0);
    priceUsdUsed = liveP > 0 ? liveP : (createdP > 0 ? createdP : net.fallbackPriceUsd);
  }
  const amountUsd = usdRound(netCoin * priceUsdUsed);
  if (!Number.isFinite(amountUsd) || amountUsd <= 0) {
    return { ok: false, error: "Invalid credited USD value" };
  }

  const now = new Date();
  const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${dep.userId}`);
  const w = wDoc?.data || defaultAdvWallet(dep.userId);
  const nextAvail = usdRound(Number(w.availableUsd || 0) + amountUsd);
  const nextTotalDep = usdRound(Number(w.totalDepositedUsd || 0) + amountUsd);
  const label = cryptApiProviderLabel(dep.provider);
  const scale = net && !net.isStablecoin ? 100_000_000 : 1_000_000;

  await fsCommit(cfg, accessToken, [
    fsUpdateWrite(cfg, depDoc.path, {
      status: "VERIFIED",
      gatewayTxId: cleanTx,
      txidIn: cleanTx,
      txidOut: String(cbMeta.txidOut || "").trim(),
      receivedCoin: Math.round(receivedCoin * scale) / scale,
      feeCoin: Math.round(feeCoin * scale) / scale,
      forwardedCoin: Math.round(netCoin * scale) / scale,
      settledPriceUsd: Math.round(priceUsdUsed * 10000) / 10000,
      confirmations: Math.max(1, Math.floor(Number(cbMeta.confirmations || 1))),
      amountUsd,
      usdAmount: amountUsd,
      verifiedAt: now,
      paidAt: now,
      updatedAt: now,
    }, depDoc.updateTime),
    fsSetWrite(cfg, `advertiserWallets/${dep.userId}`, {
      ...w,
      userId: dep.userId,
      availableUsd: nextAvail,
      totalDepositedUsd: nextTotalDep,
      updatedAt: now,
    }),
    ledgerWrite(cfg, dep.userId, "DEPOSIT", amountUsd, {
      depositOrderId: depDoc.id,
      note: `Auto ${label} deposit (${netCoin.toFixed(net?.decimals || 4)} ${net?.symbol || "USDT"} net • ${cleanTx.slice(0, 12)})`,
      balanceAfterUsd: nextAvail,
    }, now),
  ]);

  await notifyMarketplaceUser(cfg, accessToken, {
    uid: dep.userId,
    notifId: `n_mp_dep_${Date.now()}`,
    title: `${label} Deposit Verified`,
    body: `$${amountUsd.toFixed(2)} net added to your Advertiser Wallet via ${label}.`,
    targetScreen: "ADVERTISER_WALLET",
    targetId: depDoc.id,
    now,
  });
  return { ok: true, amountUsd, availableUsd: nextAvail };
}

// --- Device Uniqueness, Risk Events, Leaf Levels & PR.Social Cron Reconciler ---

function maskEmail(email) {
  const clean = String(email || "").trim();
  const at = clean.indexOf("@");
  if (at <= 0) return "***";
  const local = clean.slice(0, at);
  const domain = clean.slice(at + 1);
  const vis = local.length <= 2 ? local.slice(0, 1) : local.slice(0, 2);
  const stars = "*".repeat(Math.max(3, Math.min(6, local.length - vis.length)));
  return `${vis}${stars}@${domain}`;
}

function isDummyDeviceId(raw) {
  const s = String(raw || "").trim().toLowerCase();
  if (!s || s.length < 10) return true;
  if (s === "9774d56d682e549c") return true; // Classic Android emulator dummy ANDROID_ID
  if (/^0+$/.test(s) || /^f+$/.test(s)) return true;
  if (s === "unknown" || s === "null" || s === "none") return true;
  return false;
}

function leafLevelFromTotalEarned(totalEarned) {
  const e = Number(totalEarned || 0);
  if (e >= 50000) return 10;
  if (e >= 30000) return 9;
  if (e >= 20000) return 8;
  if (e >= 12000) return 7;
  if (e >= 7000) return 6;
  if (e >= 4000) return 5;
  if (e >= 2000) return 4;
  if (e >= 1000) return 3;
  if (e >= 400) return 2;
  return 1;
}

function recordRiskEventWrite(cfg, { userId, eventType, details, country = "", now = new Date() }) {
  const evId = `rk_${String(userId || "u").slice(0, 8)}_${now.getTime()}_${Math.floor(Math.random() * 999)}`;
  return fsSetWrite(cfg, `riskEvents/${evId}`, {
    userId: String(userId || ""),
    eventType: String(eventType || "INFO").slice(0, 40),
    details: String(details || "").slice(0, 400),
    country: String(country || "").slice(0, 8),
    createdAtMs: now.getTime(),
    createdAt: now,
  });
}

async function reconcileSocialSubmissions(cfg, accessToken, env, appCfg = {}) {
  const apiToken = String(env.PR_SOCIAL_API_TOKEN || "").trim();
  if (!apiToken) return { checked: 0, skipped: "no_token" };

  const nowMs = Date.now();
  const now = new Date(nowMs);
  const pendingDocs = await fsQuery(cfg, accessToken, "socialSubmissions", [
    fieldFilterEq("status", "PENDING"),
  ], 40).catch(() => []);

  let checked = 0;
  for (const doc of pendingDocs) {
    const s = doc.data || {};
    const nextCheckAtMs = Number(s.nextCheckAtMs || 0);
    if (nextCheckAtMs > nowMs) continue;
    checked++;

    const attempts = Number(s.checkAttempts || 0) + 1;
    const orderId = String(s.orderId || "").trim();
    const igUsername = String(s.igUsername || "").trim();
    const userId = String(s.userId || "").trim();
    const taskId = String(s.taskId || orderId).trim();

    if (!orderId || !userId) {
      await fsCommit(cfg, accessToken, [
        fsUpdateWrite(cfg, `socialSubmissions/${doc.id}`, {
          status: "FAILED",
          checkAttempts: attempts,
          details: "Missing order or user reference",
          updatedAt: now,
        }),
      ]).catch(() => {});
      continue;
    }

    const prCheck = await prSocialRequest(apiToken, "GET", "/check", {
      query: { order_id: orderId, account_identity: igUsername },
    }).catch(() => ({ error: "network_error" }));

    const checkPayload = (prCheck?.response && typeof prCheck.response === "object" && !Array.isArray(prCheck.response))
      ? prCheck.response
      : prCheck;
    const errCode = String(prCheck?.error || checkPayload?.error || "").toLowerCase();
    const statusStr = String(
      checkPayload?.status || checkPayload?.state || checkPayload?.result ||
      prCheck?.status || prCheck?.state || prCheck?.result || ""
    ).toLowerCase();

    const isBroken = statusStr === "broken" || errCode === "order_not_found" || errCode === "post_deleted" || errCode === "link_broken";
    const isRejected = statusStr === "rejected" || statusStr === "failed" || statusStr === "unpaid" || statusStr === "closed";
    const isPending = !isBroken && !isRejected && (
      statusStr === "on_check" || statusStr === "checking" || statusStr === "pending" ||
      statusStr === "waiting" || errCode === "flood" || errCode === "busy" || errCode === "network_error"
    );
    const isApproved = !isBroken && !isRejected && !isPending && !errCode && (
      statusStr === "approved" || statusStr === "paid" || statusStr === "done" ||
      statusStr === "completed" || statusStr === "confirmed" || statusStr === "ok"
    );

    if (isApproved) {
      const userDoc = await fsGet(cfg, accessToken, `users/${userId}`).catch(() => null);
      if (userDoc) {
        const u = userDoc.data || {};
        const multiplier = Math.max(1, Math.min(100000, Number(appCfg.prSocialCoinsMultiplier ?? 1000) || 1000));
        const confirmedRate = Number(checkPayload?.reward ?? checkPayload?.paid ?? checkPayload?.rate ?? s.rate ?? 0) || 0;
        const leaves = Math.max(1, Number(s.rewardLeaves || 0) || Math.round(confirmedRate * multiplier));
        const currentMonth = monthUtcIso(now);
        const nextCoins = Number(u.coins || 0) + leaves;
        const nextTotalEarned = Number(u.totalEarned || 0) + leaves;
        const nextNonCheckIn = Number(u.nonCheckInEarned || 0) + leaves;
        const nextMonthly = u.earnedMonth === currentMonth ? Number(u.monthlyEarned || 0) + leaves : leaves;
        const txDocId = sanitizeDocId(`socsub_${doc.id}`, "soc_");

        // Strictly NO referral bonus on Social tasks
        const writes = [
          fsUpdateWrite(cfg, `socialSubmissions/${doc.id}`, {
            status: "APPROVED",
            checkAttempts: attempts,
            rewardLeaves: leaves,
            details: "Approved & credited",
            checkedAtMs: nowMs,
            updatedAt: now,
          }),
          fsUpdateWrite(cfg, `users/${userId}`, {
            coins: nextCoins,
            totalEarned: nextTotalEarned,
            nonCheckInEarned: nextNonCheckIn,
            monthlyEarned: nextMonthly,
            earnedMonth: currentMonth,
            updatedAt: now,
          }, userDoc.updateTime),
          fsSetWrite(cfg, `users/${userId}/taskLogs/${txDocId}`, {
            userId,
            taskType: "SOCIAL",
            referenceId: txDocId,
            grossCoins: leaves,
            ownerMarginPercent: 0,
            ownerProfitCoins: 0,
            userCoins: leaves,
            adVerified: true,
            createdAt: now,
          }),
          fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${userId}`, {
            userId,
            maskedName: maskName(u.displayName),
            monthlyCoins: nextMonthly,
            totalEarned: nextTotalEarned,
            month: currentMonth,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `users/${userId}/notifications/n_soc_${nowMs}`, {
            title: "Social Task Approved!",
            body: `You earned +${fmtLeaves(leaves)} Leaves from your social task.`,
            category: "GENERAL",
            read: false,
            targetScreen: "ACTIVITIES",
            targetId: txDocId,
            createdAt: now,
          }),
        ];
        await fsCommit(cfg, accessToken, writes).catch(() => {});
      }
      continue;
    }

    if (isBroken) {
      const brokenDocId = sanitizeDocId(taskId, "brk_");
      await fsCommit(cfg, accessToken, [
        fsUpdateWrite(cfg, `socialSubmissions/${doc.id}`, {
          status: "BROKEN",
          checkAttempts: attempts,
          details: errCode || "Broken or removed link",
          checkedAtMs: nowMs,
          updatedAt: now,
        }),
        fsSetWrite(cfg, `socialBrokenTasks/${brokenDocId}`, {
          taskId,
          orderId,
          reason: errCode || "BROKEN_LINK",
          createdAtMs: nowMs,
          createdAt: now,
        }),
      ]).catch(() => {});
      continue;
    }

    if (isRejected) {
      await fsCommit(cfg, accessToken, [
        fsUpdateWrite(cfg, `socialSubmissions/${doc.id}`, {
          status: "REJECTED",
          checkAttempts: attempts,
          details: errCode || statusStr || "Rejected by verifier",
          checkedAtMs: nowMs,
          updatedAt: now,
        }),
      ]).catch(() => {});
      continue;
    }

    // Still pending -> re-check after 15 min, max 4 attempts then FAILED
    const maxAttempts = 4;
    if (attempts >= maxAttempts) {
      await fsCommit(cfg, accessToken, [
        fsUpdateWrite(cfg, `socialSubmissions/${doc.id}`, {
          status: "FAILED",
          checkAttempts: attempts,
          details: "Exceeded 4 verification checks",
          checkedAtMs: nowMs,
          updatedAt: now,
        }),
      ]).catch(() => {});
    } else {
      await fsCommit(cfg, accessToken, [
        fsUpdateWrite(cfg, `socialSubmissions/${doc.id}`, {
          status: "PENDING",
          checkAttempts: attempts,
          nextCheckAtMs: nowMs + 15 * 60_000,
          details: errCode ? `Waiting (${errCode}), attempt ${attempts}/${maxAttempts}` : `Pending verification (${attempts}/${maxAttempts})`,
          checkedAtMs: nowMs,
          updatedAt: now,
        }),
      ]).catch(() => {});
    }
  }
  return { checked };
}

export default {
  async scheduled(_event, env, ctx) {
    ctx.waitUntil((async () => {
      try {
        const cfg = getEnvConfig(env);
        const accessToken = await getGoogleAccessToken(env);
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        await Promise.all([
          reconcileMarketplace(cfg, accessToken, appCfg).catch(() => {}),
          reconcileSocialSubmissions(cfg, accessToken, env, appCfg).catch(() => {}),
        ]);
      } catch {}
    })());
  },

  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    const cfg = getEnvConfig(env);

    // CryptAPI HTTPS domain ownership verification file route (supports GET & HEAD)
    if (request.method === "GET" || request.method === "HEAD") {
      const verifyContent = String(env.CRYPTAPI_VERIFY_CONTENT || "").trim().replace(/^["']|["']$/g, "");
      const verifyPathRaw = String(env.CRYPTAPI_VERIFY_PATH || "").trim().replace(/^["']|["']$/g, "");
      let normalizedVerifyPath = "/.well-known/cryptapi-verification.txt";
      if (verifyPathRaw) {
        try {
          if (/^https?:\/\//i.test(verifyPathRaw)) {
            normalizedVerifyPath = new URL(verifyPathRaw).pathname.replace(/\/+$/, "");
          } else {
            normalizedVerifyPath = ("/" + verifyPathRaw.replace(/^\/+/, "")).replace(/\/+$/, "");
          }
        } catch {
          normalizedVerifyPath = ("/" + verifyPathRaw.replace(/^\/+/, "")).replace(/\/+$/, "");
        }
      }
      if (path === normalizedVerifyPath || path === "/.well-known/cryptapi-verification.txt") {
        if (!verifyContent) {
          return new Response("CRYPTAPI_VERIFY_CONTENT secret is not set in Cloudflare Worker.", {
            status: 404,
            headers: { "Content-Type": "text/plain; charset=utf-8", "X-Content-Type-Options": "nosniff" },
          });
        }
        return new Response(request.method === "HEAD" ? null : verifyContent, {
          status: 200,
          headers: { "Content-Type": "text/plain; charset=utf-8", "X-Content-Type-Options": "nosniff" },
        });
      }
    }

    if (request.method === "GET" && path === "/health") {
      return jsonResponse({ ok: true, service: "coinmint-backend", time: new Date().toISOString() });
    }

    if (request.method === "GET" && path === "/") {
      const landingUrl = String(env.LANDING_PAGE_URL || "https://c35903305-ctrl.github.io/leafrewards/").trim();
      return Response.redirect(landingUrl, 302);
    }

    // Public S2S Postback from Offerwall.gg (/api/postback/offerwallgg — HMAC-SHA256 verified; keeps /api/callback/offerwallgg alias)
    if ((path === "/api/postback/offerwallgg" || path === "/api/callback/offerwallgg") && (request.method === "GET" || request.method === "POST")) {
      const secretKey = String(env.OFFERWALL_GG_POSTBACK_SECRET || "").trim();
      if (!secretKey) {
        console.error("[offerwallgg-postback] Missing OFFERWALL_GG_POSTBACK_SECRET");
        return jsonResponse({ ok: false, error: "Service temporarily unavailable" }, 503);
      }

      const params = new Map();
      for (const [k, v] of url.searchParams.entries()) params.set(k, v);
      if (request.method === "POST") {
        const ct = (request.headers.get("content-type") || "").toLowerCase();
        if (ct.includes("application/json")) {
          const j = await request.json().catch(() => ({}));
          if (j && typeof j === "object") {
            for (const [k, v] of Object.entries(j)) params.set(k, String(v ?? ""));
          }
        } else {
          const form = await request.formData().catch(() => null);
          if (form) {
            for (const [k, v] of form.entries()) params.set(k, String(v ?? ""));
          }
        }
      }

      const userId = String(params.get("userId") || params.get("user_id") || "").trim();
      const transactionId = String(params.get("transactionId") || params.get("transaction_id") || "").trim();
      const currencyAmountRaw = String(params.get("currencyAmount") || params.get("currency_amount") || "").trim();
      const status = String(params.get("status") || "credited").trim().toLowerCase();
      const isTest = String(params.get("test") || "0").trim() === "1";
      const signature = String(params.get("signature") || "").trim().toLowerCase();

      if (!userId || !transactionId || !currencyAmountRaw || !signature) {
        return jsonResponse({ ok: false, error: "Missing parameters" }, 400);
      }

      const sigPayload = `${userId}:${transactionId}:${currencyAmountRaw}`;
      const expectedSig = (await hmacSha256Hex(sigPayload, secretKey)).toLowerCase();
      if (!timingSafeEqualStr(expectedSig, signature)) {
        const publicKeyCheck = String(env.OFFERWALL_GG_PUBLIC_KEY || "").trim();
        console.warn("[offerwallgg-postback] Invalid signature", {
          method: request.method,
          paramKeys: Array.from(params.keys()),
          userId,
          transactionId,
          currencyAmountRaw,
          isTest,
          sigLen: signature.length,
          expectedLen: expectedSig.length,
          secretLen: secretKey.length,
          secretSameAsPublic: Boolean(publicKeyCheck && secretKey === publicKeyCheck),
          secretStartsWithQuote: secretKey.startsWith('"') || secretKey.startsWith("'"),
        });
        return jsonResponse({ ok: false, error: "Invalid signature" }, 403);
      }

      const parsedAmount = Number(currencyAmountRaw);
      if (!Number.isFinite(parsedAmount) || parsedAmount === 0) {
        return jsonResponse({ ok: false, error: "Invalid currencyAmount" }, 400);
      }

      // Safe test mode — validate signature only, skip live balance write
      if (isTest) {
        return textResponse("OK", 200);
      }

      const rawRewardAbs = Math.abs(parsedAmount);
      const isReversal = status === "reversed" || status === "reversal" || parsedAmount < 0;

      try {
        const accessToken = await getGoogleAccessToken(env);
        const txDocId = sanitizeDocId(transactionId, "owg_");
        const existingTx = await fsGet(cfg, accessToken, `offerwallEvents/${txDocId}`);
        if (existingTx) {
          // Idempotent success — never double credit/debit on retries
          return textResponse("OK", 200);
        }

        const [appCfgDoc, userDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${userId}`),
        ]);
        if (!userDoc) {
          return jsonResponse({ ok: false, error: "User not found" }, 404);
        }
        const appCfg = appCfgDoc?.data || {};
        const user = userDoc.data;
        const multiplier = Math.max(1, Number(appCfg.offerwallCoinsMultiplier || 1) || 1);
        const coinsPerUsd = Math.max(10, Math.min(100000, Number(appCfg.coinsPerUsd ?? 1000) || 1000));
        const coinsDelta = round6(rawRewardAbs * multiplier);
        if (coinsDelta <= 0) {
          return textResponse("OK", 200);
        }
        const leavesLabel = `${fmtLeaves(coinsDelta)} Leaves`;
        const now = new Date();
        const currentMonth = monthUtcIso(now);

        if (isReversal) {
          const prevCoins = Number(user.coins || 0);
          const nextCoins = round6(Math.max(0, prevCoins - coinsDelta));
          const notifId = `n_owg_rev_${Date.now()}`;
          const evData = {
            userId,
            transactionId: transactionId.slice(0, 128),
            provider: "OFFERWALL_GG",
            type: "REVERSAL",
            status: "reversed",
            rawReward: -rawRewardAbs,
            multiplier,
            coins: coinsDelta,
            amountUsd: round6(coinsDelta / coinsPerUsd),
            offerName: String(params.get("offerName") || params.get("offer_name") || "").slice(0, 120),
            createdAt: now,
          };
          await fsCommit(cfg, accessToken, [
            fsUpdateWrite(cfg, `users/${userId}`, {
              coins: nextCoins,
              updatedAt: now,
            }, userDoc.updateTime),
            fsSetWrite(cfg, `offerwallEvents/${txDocId}`, evData),
            fsSetWrite(cfg, `offerwallLogs/${txDocId}`, {
              userId,
              transId: transactionId.slice(0, 128),
              provider: "OFFERWALL_GG",
              type: "REVERSAL",
              status: "reversed",
              rawReward: rawRewardAbs,
              multiplier,
              coins: coinsDelta,
              createdAt: now,
            }),
            fsSetWrite(cfg, `users/${userId}/notifications/${notifId}`, {
              title: "Offerwall Adjustment",
              body: `-${leavesLabel} reversed by advertiser.`,
              category: "GENERAL",
              read: false,
              targetScreen: "ACTIVITIES",
              targetId: txDocId,
              createdAt: now,
            }),
          ]);
          return textResponse("OK", 200);
        }

        const nextCoins = round6(Number(user.coins || 0) + coinsDelta);
        const nextTotalEarned = round6(Number(user.totalEarned || 0) + coinsDelta);
        const nextNonCheckIn = round6(Number(user.nonCheckInEarned || 0) + coinsDelta);
        const nextMonthly = user.earnedMonth === currentMonth
          ? round6(Number(user.monthlyEarned || 0) + coinsDelta)
          : coinsDelta;
        const notifId = `n_owg_${Date.now()}`;
        const evData = {
          userId,
          transactionId: transactionId.slice(0, 128),
          provider: "OFFERWALL_GG",
          type: "CREDIT",
          status: "credited",
          rawReward: rawRewardAbs,
          multiplier,
          coins: coinsDelta,
          amountUsd: round6(coinsDelta / coinsPerUsd),
          offerName: String(params.get("offerName") || params.get("offer_name") || "").slice(0, 120),
          createdAt: now,
        };

        const writes = [
          fsUpdateWrite(cfg, `users/${userId}`, {
            coins: nextCoins,
            totalEarned: nextTotalEarned,
            nonCheckInEarned: nextNonCheckIn,
            monthlyEarned: nextMonthly,
            earnedMonth: currentMonth,
            updatedAt: now,
          }, userDoc.updateTime),
          fsSetWrite(cfg, `offerwallEvents/${txDocId}`, evData),
          fsSetWrite(cfg, `offerwallLogs/${txDocId}`, {
            userId,
            transId: transactionId.slice(0, 128),
            provider: "OFFERWALL_GG",
            type: "CREDIT",
            status: "credited",
            rawReward: rawRewardAbs,
            multiplier,
            coins: coinsDelta,
            createdAt: now,
          }),
          fsSetWrite(cfg, `users/${userId}/taskLogs/${txDocId}`, {
            userId,
            taskType: "OFFERWALL",
            referenceId: txDocId,
            grossCoins: coinsDelta,
            ownerMarginPercent: 0,
            ownerProfitCoins: 0,
            userCoins: coinsDelta,
            adVerified: true,
            createdAt: now,
          }),
          fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${userId}`, {
            userId,
            maskedName: maskName(user.displayName),
            monthlyCoins: nextMonthly,
            totalEarned: nextTotalEarned,
            month: currentMonth,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `users/${userId}/notifications/${notifId}`, {
            title: "Offerwall Reward Credited!",
            body: `You earned +${leavesLabel} from Offerwall.`,
            category: "GENERAL",
            read: false,
            targetScreen: "ACTIVITIES",
            targetId: txDocId,
            createdAt: now,
          }),
        ];

        await addReferralCommissionWrite(cfg, accessToken, writes, {
          fromUid: userId,
          fromName: user.displayName,
          referrerUid: user.referrerUid,
          sourceTask: "OFFERWALL",
          earnedCoins: coinsDelta,
          commissionPercent: appCfg.referralCommissionPercent ?? 10,
        });

        await fsCommit(cfg, accessToken, writes);

        if (user.fcmToken) {
          await sendFcm(cfg, accessToken, {
            token: user.fcmToken,
            title: "Offerwall Reward Credited!",
            body: `You earned +${leavesLabel} from Offerwall.`,
            category: "GENERAL",
            notifId,
            targetScreen: "ACTIVITIES",
            targetId: txDocId,
          }).catch(() => {});
        }
        return textResponse("OK", 200);
      } catch (err) {
        console.error("[offerwallgg-postback]", err?.message || err);
        return jsonResponse({ ok: false, error: "Internal error" }, 500);
      }
    }

    // Public Webhooks: Binance Pay (RSA-SHA256 signature verification over raw body)
    if (path === "/api/marketplace/webhook/binance" && request.method === "POST") {
      const binanceKey = String(env.BINANCE_PAY_API_KEY || "").trim();
      const binanceSecret = String(env.BINANCE_PAY_SECRET_KEY || "").trim();
      if (!binanceKey || !binanceSecret) {
        console.error("[binance-webhook] Missing Binance Pay keys");
        return jsonResponse({ returnCode: "FAIL", returnMessage: "Service temporarily unavailable" }, 503);
      }
      const rawBody = await request.text();
      const ts = request.headers.get("BinancePay-Timestamp") || "";
      const nonce = request.headers.get("BinancePay-Nonce") || "";
      const sigB64 = request.headers.get("BinancePay-Signature") || request.headers.get("BinancePay-Signature-New") || "";
      const certSn = request.headers.get("BinancePay-Certificate-SN") || request.headers.get("BinancePay-Certificate-SN-New") || "";
      if (!ts || !nonce || !sigB64 || !certSn) {
        return jsonResponse({ returnCode: "FAIL", returnMessage: "Missing signature headers" }, 400);
      }
      try {
        // Fetch official Binance Pay public certificate
        const certNonce = randomNonce(32);
        const certTs = String(Date.now());
        const certBody = "{}";
        const certSig = await hmacSha512Hex(`${certTs}\n${certNonce}\n${certBody}\n`, binanceSecret);
        const certRes = await fetch("https://bpay.binanceapi.com/binancepay/openapi/certificates", {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "BinancePay-Timestamp": certTs,
            "BinancePay-Nonce": certNonce,
            "BinancePay-Certificate-SN": binanceKey,
            "BinancePay-Signature": certSig,
          },
          body: certBody,
        });
        const certJson = await certRes.json().catch(() => ({}));
        const matched = (certJson?.data || []).find((c) => c.certSerial === certSn);
        if (!matched?.certPublic) {
          return jsonResponse({ returnCode: "FAIL", returnMessage: "Unknown certificate serial" }, 403);
        }
        const pubKey = await crypto.subtle.importKey(
          "spki",
          pemToArrayBuffer(matched.certPublic),
          { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
          false,
          ["verify"],
        );
        const sigBytes = Uint8Array.from(atob(sigB64), (c) => c.charCodeAt(0));
        const valid = await crypto.subtle.verify(
          "RSASSA-PKCS1-v1_5",
          pubKey,
          sigBytes,
          new TextEncoder().encode(`${ts}\n${nonce}\n${rawBody}\n`),
        );
        if (!valid) {
          return jsonResponse({ returnCode: "FAIL", returnMessage: "Invalid signature" }, 403);
        }
        const payload = JSON.parse(rawBody);
        const inner = typeof payload.data === "string" ? JSON.parse(payload.data) : (payload.data || {});
        if (payload.bizStatus === "PAY_SUCCESS" && inner.merchantTradeNo) {
          const accessToken = await getGoogleAccessToken(env);
          const depDoc = await fsGet(cfg, accessToken, `marketplaceDeposits/${inner.merchantTradeNo}`);
          if (depDoc && Math.abs(Number(inner.orderAmount || 0) - Number(depDoc.data.amountUsd || 0)) <= 0.001) {
            await creditVerifiedDeposit(cfg, accessToken, depDoc, inner.transactionId || inner.prepayId || payload.bizIdStr);
          }
        }
        return jsonResponse({ returnCode: "SUCCESS", returnMessage: null }, 200);
      } catch (err) {
        return jsonResponse({ returnCode: "FAIL", returnMessage: err?.message || "Webhook error" }, 500);
      }
    }

    // Public Webhook: EPS Pay IPN (S2S verify required — never trusts bare browser redirect)
    if (path === "/api/marketplace/webhook/eps" && (request.method === "POST" || request.method === "GET")) {
      const epsStore = String(env.EPS_STORE_ID || "").trim();
      const epsSecret = String(env.EPS_PASSWORD || env.EPS_SECRET_KEY || "").trim();
      if (!epsStore || !epsSecret) {
        console.error("[eps-webhook] Missing EPS Pay credentials");
        return jsonResponse({ error: "Service temporarily unavailable" }, 503);
      }
      try {
        const j = request.method === "POST" ? await request.json().catch(() => ({})) : {};
        const orderId = String(j.merchantTransactionId || j.tran_id || url.searchParams.get("tran_id") || "").trim();
        if (!orderId) return jsonResponse({ error: "Missing orderId" }, 400);
        const verifyBase = String(env.EPS_VERIFY_URL || "https://api.eps.com.bd/v1/transaction/verify").trim();
        const vRes = await fetch(`${verifyBase}?store_id=${encodeURIComponent(epsStore)}&tran_id=${encodeURIComponent(orderId)}`, {
          headers: { Accept: "application/json" },
        });
        const vJson = await vRes.json().catch(() => ({}));
        const statusStr = String(vJson?.Status || vJson?.status || "").toUpperCase();
        if (statusStr !== "SUCCESS" && statusStr !== "VALID") {
          return jsonResponse({ ok: false, status: statusStr || "UNVERIFIED" }, 400);
        }
        const accessToken = await getGoogleAccessToken(env);
        const depDoc = await fsGet(cfg, accessToken, `marketplaceDeposits/${orderId}`);
        if (!depDoc) return jsonResponse({ error: "Deposit not found" }, 404);
        const paidBdt = Number(vJson?.TotalAmount || vJson?.amount || 0);
        if (paidBdt + 0.5 < Number(depDoc.data.amountBdt || 0)) {
          return jsonResponse({ error: "Paid amount mismatch" }, 400);
        }
        await creditVerifiedDeposit(cfg, accessToken, depDoc, vJson?.EpsTransactionId || vJson?.eps_tran_id || orderId);
        return jsonResponse({ ok: true });
      } catch (err) {
        return jsonResponse({ error: err?.message || "EPS verify failed" }, 500);
      }
    }

    // Public Webhook: CryptAPI Custom Payment Flow (RSA-SHA256 x-ca-signature verified)
    if (path === "/api/marketplace/webhook/cryptapi" && (request.method === "POST" || request.method === "GET")) {
      try {
        const sigHeader = request.headers.get("x-ca-signature") || request.headers.get("X-CA-Signature") || "";
        const rawBody = request.method === "POST" ? await request.text() : "";
        const signedPayload = request.method === "POST" ? rawBody : request.url;
        const validSig = await verifyCryptApiRsaSignature(signedPayload, sigHeader);
        if (!validSig) {
          console.error("[cryptapi-webhook] Invalid or missing x-ca-signature");
          return textResponse("invalid signature", 403);
        }

        let data = {};
        if (request.method === "POST") {
          const ct = (request.headers.get("content-type") || "").toLowerCase();
          if (ct.includes("application/json") || rawBody.trim().startsWith("{")) {
            data = JSON.parse(rawBody || "{}");
          } else {
            const formParams = new URLSearchParams(rawBody);
            for (const [k, v] of formParams.entries()) data[k] = v;
          }
        } else {
          for (const [k, v] of url.searchParams.entries()) data[k] = v;
        }

        const orderId = String(url.searchParams.get("orderId") || data.orderId || "").trim();
        if (!/^[a-zA-Z0-9_-]{8,80}$/.test(orderId)) {
          return textResponse("invalid orderId", 400);
        }

        const accessToken = await getGoogleAccessToken(env);
        const depDoc = await fsGet(cfg, accessToken, `marketplaceDeposits/${orderId}`);
        if (!depDoc) return textResponse("order not found", 404);
        const dep = depDoc.data || {};
        if (!String(dep.provider || "").toUpperCase().startsWith("CRYPTAPI_")) {
          return textResponse("provider mismatch", 400);
        }
        if (dep.status === "VERIFIED") {
          return textResponse("*ok*", 200);
        }

        const cbAddressIn = String(data.address_in || "").trim().toLowerCase();
        const storedAddressIn = String(dep.addressIn || "").trim().toLowerCase();
        if (!cbAddressIn || !storedAddressIn || cbAddressIn !== storedAddressIn) {
          console.error("[cryptapi-webhook] address_in mismatch", orderId);
          return textResponse("address mismatch", 400);
        }

        const pendingFlag = Number(data.pending ?? 0);
        const txidIn = String(data.txid_in || "").trim();
        const txidOut = String(data.txid_out || "").trim();
        const receivedCoin = Number(data.value_coin || 0);
        const feeCoin = Number(data.fee_coin || 0);
        const forwardedCoin = Number(data.value_forwarded_coin || 0);
        const confirmations = Math.max(0, Math.floor(Number(data.confirmations || 0)));

        // Unconfirmed / mempool callback — update UI state only, NEVER credit yet
        if (pendingFlag === 1) {
          await fsCommit(cfg, accessToken, [
            fsUpdateWrite(cfg, depDoc.path, {
              status: "DETECTED",
              txidIn: txidIn || String(dep.txidIn || ""),
              receivedCoin: Number.isFinite(receivedCoin) && receivedCoin > 0 ? Math.round(receivedCoin * 1_000_000) / 1_000_000 : Number(dep.receivedCoin || 0),
              confirmations,
              updatedAt: new Date(),
            }, depDoc.updateTime),
          ]);
          return textResponse("*ok*", 200);
        }

        // Confirmed callback — credit exact net forwarded USDT atomically
        const creditRes = await creditVerifiedCryptApiDeposit(cfg, accessToken, depDoc, {
          txidIn,
          txidOut,
          receivedCoin,
          feeCoin,
          forwardedCoin,
          confirmations,
        });
        if (!creditRes.ok) {
          console.error("[cryptapi-webhook] credit rejected:", creditRes.error, orderId);
          // Return *ok* on duplicate txid to stop retry storm
          if (String(creditRes.error || "").toLowerCase().includes("duplicate")) {
            return textResponse("*ok*", 200);
          }
          return textResponse(creditRes.error || "credit failed", 400);
        }
        return textResponse("*ok*", 200);
      } catch (err) {
        console.error("[cryptapi-webhook]", err?.message || err);
        return textResponse("webhook error", 500);
      }
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "Method not allowed" }, 405);
    }

    const auth = await verifyFirebaseIdToken(request, cfg.projectId);
    if (!auth) {
      return jsonResponse({ error: "Unauthorized: valid Firebase ID token required." }, 401);
    }
    const isOwner = auth.email === cfg.ownerEmail && auth.emailVerified;

    let body = {};
    try {
      body = await request.json();
    } catch {
      body = {};
    }

    try {
      const accessToken = await getGoogleAccessToken(env);

      // 1) Instant Push -> Specific User
      if (path === "/api/push/user") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const targetUid = String(body.targetUid || "").trim();
        if (!targetUid) return jsonResponse({ error: "targetUid required" }, 400);
        const userDoc = await fsGet(cfg, accessToken, `users/${targetUid}`);
        const fcmToken = userDoc?.data?.fcmToken;
        if (!fcmToken) return jsonResponse({ ok: false, skipped: "no_fcm_token" });
        const pushRes = await sendFcm(cfg, accessToken, {
          token: fcmToken,
          title: body.title,
          body: body.body,
          category: body.category || "GENERAL",
          notifId: body.notifId,
          targetScreen: body.targetScreen || "",
          targetId: body.targetId || "",
        });
        return jsonResponse(pushRes);
      }

      // 2) Instant Push -> All Users (Global topic)
      if (path === "/api/push/global") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const pushRes = await sendFcm(cfg, accessToken, {
          topic: TOPIC_GLOBAL,
          title: body.title,
          body: body.body,
          category: body.category || "GENERAL",
          notifId: body.notifId,
          targetScreen: body.targetScreen || "",
          targetId: body.targetId || "",
        });
        return jsonResponse(pushRes);
      }

      // 3) Instant Push -> Admin App (STRICTLY skips SECURITY / risk alerts!)
      if (path === "/api/push/admin") {
        const category = String(body.category || "GENERAL").toUpperCase();
        if (category === "SECURITY") {
          return jsonResponse({ ok: true, skipped: "security_alert_filtered" });
        }
        const pushRes = await sendFcm(cfg, accessToken, {
          topic: TOPIC_ADMIN,
          title: body.title,
          body: body.body,
          category,
          notifId: body.notifId,
          targetScreen: body.targetScreen || "",
          targetId: body.targetId || "",
        });
        return jsonResponse(pushRes);
      }

      // 4) Server-Authoritative Daily Check-In
      if (path === "/api/actions/checkin") {
        const [appCfgDoc, userDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
        ]);
        if (!userDoc) return jsonResponse({ error: "Profile not found" }, 404);
        const appCfg = appCfgDoc?.data || {};
        const user = userDoc.data;
        if (user.banned) return jsonResponse({ error: "Account is suspended" }, 403);

        const now = new Date();
        const today = todayUtcIso(now);
        const currentMonth = monthUtcIso(now);
        const lastIso = user.lastCheckInAt;
        if (lastIso && todayUtcIso(new Date(lastIso)) === today) {
          return jsonResponse({ error: "Already claimed today" }, 409);
        }

        const lastMs = lastIso ? new Date(lastIso).getTime() : 0;
        const diffHrs = (now.getTime() - lastMs) / 3600000;
        const nextStreak = lastMs > 0 && diffHrs >= 12 && diffHrs <= 48 ? (user.streakDays || 0) + 1 : 1;
        const split = splitProfit(appCfg.dailyCheckInCoins ?? 20, 0);
        const nextMonthly = user.earnedMonth === currentMonth
          ? (user.monthlyEarned || 0) + split.userCoins
          : split.userCoins;

        const logId = `checkin_${today}_${Date.now()}`;
        const writes = [
          fsUpdateWrite(cfg, `users/${auth.uid}`, {
            coins: (user.coins || 0) + split.userCoins,
            totalEarned: (user.totalEarned || 0) + split.userCoins,
            monthlyEarned: nextMonthly,
            earnedMonth: currentMonth,
            streakDays: nextStreak,
            lastCheckInAt: now,
            updatedAt: now,
          }, userDoc.updateTime),
          fsSetWrite(cfg, `users/${auth.uid}/taskLogs/${logId}`, {
            userId: auth.uid,
            taskType: "CHECK_IN",
            referenceId: logId,
            grossCoins: split.grossCoins,
            ownerMarginPercent: split.ownerMarginPercent,
            ownerProfitCoins: split.ownerProfitCoins,
            userCoins: split.userCoins,
            adVerified: true,
            createdAt: now,
          }),
          fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${auth.uid}`, {
            userId: auth.uid,
            maskedName: maskName(user.displayName),
            monthlyCoins: nextMonthly,
            totalEarned: (user.totalEarned || 0) + split.userCoins,
            month: currentMonth,
            updatedAt: now,
          }),
        ];

        await addReferralCommissionWrite(cfg, accessToken, writes, {
          fromUid: auth.uid,
          fromName: user.displayName,
          referrerUid: user.referrerUid,
          sourceTask: "CHECK_IN",
          earnedCoins: split.userCoins,
          commissionPercent: appCfg.referralCommissionPercent ?? 10,
        });

        await fsCommit(cfg, accessToken, writes);
        return jsonResponse({ ok: true, earnedCoins: split.userCoins });
      }

      // 5) Server-Authoritative Game Reward
      if (path === "/api/actions/game-reward") {
        const taskType = String(body.taskType || "").toUpperCase();
        if (!["CAPTCHA", "QUIZ", "SCRATCH"].includes(taskType)) {
          return jsonResponse({ error: "Unsupported taskType" }, 400);
        }
        const [appCfgDoc, userDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
        ]);
        if (!userDoc) return jsonResponse({ error: "Profile not found" }, 404);
        const appCfg = appCfgDoc?.data || {};
        const user = userDoc.data;
        if (user.banned) return jsonResponse({ error: "Account is suspended" }, 403);

        let grossCoins = 10;
        let limit = 15;
        let counterKey = "captchaToday";
        if (taskType === "CAPTCHA") {
          grossCoins = Number(appCfg.captchaCoins ?? 10);
          limit = Number(appCfg.captchaDailyLimit ?? 15);
          counterKey = "captchaToday";
        } else if (taskType === "QUIZ") {
          grossCoins = Number(appCfg.quizCoins ?? 12);
          limit = Number(appCfg.quizDailyLimit ?? 15);
          counterKey = "quizToday";
        } else {
          const sMin = Math.max(1, Number(appCfg.scratchMinCoins ?? 5));
          const sMax = Math.max(sMin, Number(appCfg.scratchMaxCoins ?? 25));
          const reqCoins = Number(body.requestedCoins);
          if (Number.isFinite(reqCoins) && reqCoins >= sMin && reqCoins <= sMax) {
            grossCoins = Math.floor(reqCoins);
          } else {
            grossCoins = sMin + Math.floor(Math.random() * (sMax - sMin + 1));
          }
          limit = Number(appCfg.scratchDailyLimit ?? 10);
          counterKey = "scratchToday";
        }

        const now = new Date();
        const today = todayUtcIso(now);
        const currentMonth = monthUtcIso(now);
        const sameDay = user.todayDate === today;
        const cToday = sameDay ? (user.captchaToday || 0) : 0;
        const qToday = sameDay ? (user.quizToday || 0) : 0;
        const scToday = sameDay ? (user.scratchToday || 0) : 0;
        const spToday = sameDay ? (user.spinToday || 0) : 0;
        const currentCount = counterKey === "captchaToday" ? cToday : counterKey === "quizToday" ? qToday : scToday;
        if (currentCount >= limit) {
          return jsonResponse({ error: `Daily limit reached (${limit}/${limit})` }, 429);
        }

        const split = splitProfit(grossCoins, 0);
        const nextMonthly = user.earnedMonth === currentMonth
          ? (user.monthlyEarned || 0) + split.userCoins
          : split.userCoins;
        const logId = `${taskType.toLowerCase()}_${today}_${Date.now()}`;

        const writes = [
          fsUpdateWrite(cfg, `users/${auth.uid}`, {
            coins: (user.coins || 0) + split.userCoins,
            totalEarned: (user.totalEarned || 0) + split.userCoins,
            nonCheckInEarned: (user.nonCheckInEarned || 0) + split.userCoins,
            monthlyEarned: nextMonthly,
            earnedMonth: currentMonth,
            captchaToday: counterKey === "captchaToday" ? cToday + 1 : cToday,
            quizToday: counterKey === "quizToday" ? qToday + 1 : qToday,
            scratchToday: counterKey === "scratchToday" ? scToday + 1 : scToday,
            spinToday: spToday,
            todayDate: today,
            lastTaskAt: now,
            updatedAt: now,
          }, userDoc.updateTime),
          fsSetWrite(cfg, `users/${auth.uid}/taskLogs/${logId}`, {
            userId: auth.uid,
            taskType,
            referenceId: logId,
            grossCoins: split.grossCoins,
            ownerMarginPercent: split.ownerMarginPercent,
            ownerProfitCoins: split.ownerProfitCoins,
            userCoins: split.userCoins,
            adVerified: true,
            createdAt: now,
          }),
          fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${auth.uid}`, {
            userId: auth.uid,
            maskedName: maskName(user.displayName),
            monthlyCoins: nextMonthly,
            totalEarned: (user.totalEarned || 0) + split.userCoins,
            month: currentMonth,
            updatedAt: now,
          }),
        ];

        await addReferralCommissionWrite(cfg, accessToken, writes, {
          fromUid: auth.uid,
          fromName: user.displayName,
          referrerUid: user.referrerUid,
          sourceTask: taskType,
          earnedCoins: split.userCoins,
          commissionPercent: appCfg.referralCommissionPercent ?? 10,
        });

        await fsCommit(cfg, accessToken, writes);
        return jsonResponse({ ok: true, earnedCoins: split.userCoins });
      }

      // 6) Server-Authoritative Referral Application
      if (path === "/api/actions/apply-referral") {
        const code = String(body.code || "").trim().toUpperCase();
        if (code.length < 4 || code.length > 24) {
          return jsonResponse({ error: "Invalid referral code" }, 400);
        }
        const [appCfgDoc, userDoc, codeDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
          fsGet(cfg, accessToken, `referralCodes/${code}`),
        ]);
        if (!userDoc) return jsonResponse({ error: "Profile not found" }, 404);
        if (!codeDoc) return jsonResponse({ error: "Referral code not found" }, 404);

        const user = userDoc.data;
        const referrerUid = codeDoc.data.ownerUid;
        if (user.referredBy) return jsonResponse({ error: "Referral code already applied" }, 409);
        if (referrerUid === auth.uid || String(user.referralCode || "").toUpperCase() === code) {
          return jsonResponse({ error: "You cannot use your own referral code" }, 400);
        }

        const refDoc = await fsGet(cfg, accessToken, `users/${referrerUid}`);
        if (!refDoc) return jsonResponse({ error: "Referrer not found" }, 404);

        const bonusCoins = Math.min(5000, Math.max(1, Number(appCfgDoc?.data?.referralBonusCoins ?? 100)));
        const now = new Date();
        const currentMonth = monthUtcIso(now);
        const r = refDoc.data;
        const nextTotalEarned = (r.totalEarned || 0) + bonusCoins;
        const nextMonthly = r.earnedMonth === currentMonth
          ? (r.monthlyEarned || 0) + bonusCoins
          : bonusCoins;

        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `users/${auth.uid}`, {
            referredBy: code,
            referrerUid,
            updatedAt: now,
          }, userDoc.updateTime),
          fsUpdateWrite(cfg, `users/${referrerUid}`, {
            coins: (r.coins || 0) + bonusCoins,
            totalEarned: nextTotalEarned,
            monthlyEarned: nextMonthly,
            earnedMonth: currentMonth,
            referralCount: (r.referralCount || 0) + 1,
            referralIncome: (r.referralIncome || 0) + bonusCoins,
            updatedAt: now,
          }, refDoc.updateTime),
          fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${referrerUid}`, {
            userId: referrerUid,
            maskedName: maskName(r.displayName),
            monthlyCoins: nextMonthly,
            totalEarned: nextTotalEarned,
            month: currentMonth,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `referralRewards/ref_signup_${auth.uid}`, {
            referrerUid,
            fromUid: auth.uid,
            fromMaskedName: maskName(user.displayName),
            type: "SIGNUP",
            sourceTask: "SIGNUP",
            earnedCoins: 0,
            commissionPercent: 0,
            rewardCoins: bonusCoins,
            claimed: true,
            createdAt: now,
          }),
        ]);
        return jsonResponse({ ok: true, bonusCoins });
      }

      // 7) Server-Authoritative Withdraw + Instant Admin Push
      if (path === "/api/actions/withdraw") {
        const optionId = String(body.optionId || "").trim();
        const accountDetails = String(body.accountDetails || "").trim().slice(0, 140);
        const coins = Math.floor(Number(body.coins) || 0);
        const usdtToBdtRate = Math.max(10, Math.min(500, Number(body.usdtToBdtRate) || 120));

        const [appCfgDoc, userDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
        ]);
        if (!userDoc) return jsonResponse({ error: "Profile not found" }, 404);
        const appCfg = appCfgDoc?.data || {};
        const user = userDoc.data;
        if (user.banned || user.deviceBlocked) return jsonResponse({ error: "Account is suspended" }, 403);

        const options = Array.isArray(appCfg.withdrawOptions) ? appCfg.withdrawOptions : [];
        const option = options.find((o) => o && o.id === optionId && o.enabled !== false);
        if (!option) return jsonResponse({ error: "Invalid withdraw option" }, 400);
        if (accountDetails.length < 6) return jsonResponse({ error: "Invalid account details" }, 400);
        const isFirstWithdraw = (Number(user.withdrawCount || 0)) === 0;
        const perMethodFirst = Number(option.firstWithdrawMinCoins || 0);
        const perMethodNext = Number(option.subsequentWithdrawMinCoins || 0);
        const methodFallback = Number(option.minCoins || 0);
        const rawMin = isFirstWithdraw
          ? (perMethodFirst > 0 ? perMethodFirst : (methodFallback > 0 ? methodFallback : Number(appCfg.firstWithdrawMinCoins ?? 500)))
          : (perMethodNext > 0 ? perMethodNext : (methodFallback > 0 ? methodFallback : Number(appCfg.subsequentWithdrawMinCoins ?? 1000)));
        const effectiveMin = Math.max(10, rawMin);
        if (coins < effectiveMin) {
          return jsonResponse({ error: `Minimum withdraw is ${effectiveMin} leaves` }, 400);
        }
        if ((user.coins || 0) < coins) {
          return jsonResponse({ error: "Insufficient balance" }, 400);
        }

        const now = new Date();
        const today = todayUtcIso(now);
        const usedToday = user.withdrawTodayDate === today ? (user.withdrawToday || 0) : 0;

        const coinsPerUsd = Math.max(10, Number(appCfg.coinsPerUsd ?? 1000));
        const liveRateInfo = await fetchLiveUsdToBdtRate(appCfg);
        const effRate = liveRateInfo.rate > 10 ? liveRateInfo.rate : usdtToBdtRate;
        const isBdt = String(option.currency || "").toUpperCase() === "BDT";
        // Withdraw ALWAYS floors (never overpays)
        const fiatAmount = Math.max(
          0.01,
          isBdt ? floorDec((coins / coinsPerUsd) * effRate, 2) : floorDec(coins / coinsPerUsd, 4)
        );
        const reqId = `wd_${Date.now()}_${auth.uid.slice(0, 6)}`;
        const oaId = `oa_${Date.now()}_${auth.uid.slice(0, 4)}`;
        const userName = String(user.displayName || "Player").slice(0, 80);
        const savedAccounts = { ...(user.savedAccounts || {}), [option.id]: accountDetails };

        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `users/${auth.uid}`, {
            coins: user.coins - coins,
            savedAccounts,
            withdrawToday: usedToday + 1,
            withdrawTodayDate: today,
            withdrawCount: Number(user.withdrawCount || 0) + 1,
            updatedAt: now,
          }, userDoc.updateTime),
          fsSetWrite(cfg, `withdrawRequests/${reqId}`, {
            userId: auth.uid,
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
            createdAt: now,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `ownerNotifications/${oaId}`, {
            title: `New Withdraw: ${option.label} (${coins} leaves)`,
            body: `${userName} requested ${fiatAmount} ${option.currency} via ${option.network}.`,
            category: "WITHDRAW",
            read: false,
            createdAt: now,
          }),
        ]);

        // Instant FCM push to Admin (non-blocking)
        await sendFcm(cfg, accessToken, {
          topic: TOPIC_ADMIN,
          title: `New Withdraw: ${option.label} (${coins} leaves)`,
          body: `${userName} requested ${fiatAmount} ${option.currency} via ${option.network}.`,
          category: "WITHDRAW",
          notifId: oaId,
        }).catch(() => {});

        return jsonResponse({ ok: true, id: reqId, fiatAmount });
      }

      // 8) Generate Offerwall.gg Hosted Wall URL (No separate user login needed)
      if (path === "/api/offerwall/signed-url") {
        const publicKey = String(env.OFFERWALL_GG_PUBLIC_KEY || "").trim();
        if (!publicKey) {
          console.error("[offerwallgg-wall-url] Missing OFFERWALL_GG_PUBLIC_KEY");
          return jsonResponse({ error: "Offerwall is temporarily unavailable. Please try again later." }, 503);
        }

        const [appCfgDoc, userDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
        ]);
        const appCfg = appCfgDoc?.data || {};
        if (appCfg.offerwallEnabled === false) {
          return jsonResponse({ error: "Offerwall is currently disabled." }, 403);
        }
        if (userDoc?.data?.banned || userDoc?.data?.deviceBlocked) {
          return jsonResponse({ error: "Account is suspended." }, 403);
        }

        const wallUrl = `https://offerwall.gg/wall/${encodeURIComponent(publicKey)}?userId=${encodeURIComponent(auth.uid)}`;
        return jsonResponse({
          ok: true,
          url: wallUrl,
          provider: "OFFERWALL_GG",
          expiresAt: Math.floor(Date.now() / 1000) + 3600,
        });
      }

      // 8b) Fetch live Offerwall.gg offers sorted highest payout first (no mocks)
      if (path === "/api/offerwall/offers") {
        const publicKey = String(env.OFFERWALL_GG_PUBLIC_KEY || "").trim();
        const apiKey = String(env.OFFERWALL_GG_API_KEY || "").trim();
        if (!publicKey || !apiKey) {
          return jsonResponse({ ok: true, offers: [], unavailableReason: "not_configured" });
        }
        const [appCfgDoc, userDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
        ]);
        const appCfg = appCfgDoc?.data || {};
        if (appCfg.offerwallEnabled === false || userDoc?.data?.banned || userDoc?.data?.deviceBlocked) {
          return jsonResponse({ ok: true, offers: [], unavailableReason: "disabled" });
        }
        const userIp = String(request.headers.get("CF-Connecting-IP") || request.headers.get("x-forwarded-for") || "1.1.1.1").split(",")[0].trim();
        const country = String(request.headers.get("CF-IPCountry") || "BD").trim().toUpperCase().slice(0, 2) || "BD";
        const multiplier = Math.max(1, Number(appCfg.offerwallCoinsMultiplier || 1) || 1);

        const feedUrl = `https://offerwall.gg/api/v1/offers?appId=${encodeURIComponent(publicKey)}&userId=${encodeURIComponent(auth.uid)}&country=${encodeURIComponent(country)}&ip=${encodeURIComponent(userIp)}&limit=50`;
        const upstream = await fetch(feedUrl, {
          method: "GET",
          headers: {
            Accept: "application/json",
            "X-Api-Key": apiKey,
          },
        }).catch(() => null);
        if (!upstream || !upstream.ok) {
          return jsonResponse({ ok: true, offers: [], unavailableReason: upstream ? `http_${upstream.status}` : "network" });
        }
        const payload = await upstream.json().catch(() => null);
        const rawList = Array.isArray(payload?.data?.offers)
          ? payload.data.offers
          : (Array.isArray(payload?.offers) ? payload.offers : (Array.isArray(payload?.data) ? payload.data : []));
        const offers = rawList
          .map((item, idx) => {
            if (!item || typeof item !== "object") return null;
            const id = String(item.id ?? item.offerId ?? idx);
            const title = String(item.name ?? item.title ?? "Offer").trim().slice(0, 100);
            const description = String(item.requirements ?? item.description ?? "").trim().slice(0, 160);
            const imageUrl = safeHttpUrl(String(item.image ?? item.icon ?? item.logo ?? item.imageUrl ?? ""));
            const clickUrl = safeHttpUrl(String(item.clickUrl ?? item.url ?? item.link ?? ""));
            const rawReward = Number(item.reward ?? item.currency ?? 0) || 0;
            const rewardLeaves = Math.max(0, round6(rawReward * multiplier));
            const payoutUsd = Number(appCfg.coinsPerUsd || 1000) > 0 ? round6(rewardLeaves / Number(appCfg.coinsPerUsd || 1000)) : 0;
            const category = String(item.category ?? item.type ?? "Offer").trim().slice(0, 30);
            const rawTags = [];
            if (Array.isArray(item.tags)) rawTags.push(...item.tags);
            if (Array.isArray(item.badges)) rawTags.push(...item.badges);
            if (Array.isArray(item.labels)) rawTags.push(...item.labels);
            if (typeof item.tag === "string" && item.tag.trim()) rawTags.push(item.tag);
            const isMultiStep = Boolean(
              item.multiStep === true ||
              item.isMultiStep === true ||
              item.is_multi_step === true ||
              item.multistep === true ||
              String(item.type || "").toLowerCase().includes("multi") ||
              (Array.isArray(item.events) && item.events.length > 1) ||
              (Array.isArray(item.steps) && item.steps.length > 1) ||
              rawTags.some((t) => String(t).toLowerCase().includes("multi"))
            );
            const tags = [];
            const seenTags = new Set();
            if (isMultiStep) {
              tags.push("Multi-step");
              seenTags.add("multi-step");
            }
            for (const t of rawTags) {
              const s = String(t || "").trim().slice(0, 22);
              const k = s.toLowerCase();
              if (s && !seenTags.has(k)) {
                seenTags.add(k);
                tags.push(s);
              }
              if (tags.length >= 3) break;
            }
            if (tags.length === 0 && category) {
              tags.push(category.slice(0, 22));
            }
            return { id, title, description, imageUrl, clickUrl, payoutUsd, rewardLeaves, category, isMultiStep, tags };
          })
          .filter((o) => o && o.title && o.rewardLeaves > 0)
          .sort((a, b) => b.rewardLeaves - a.rewardLeaves)
          .slice(0, 12);
        return jsonResponse({ ok: true, offers, provider: "OFFERWALL_GG" });
      }

      // 9) PR.Social (Instagram-only) Status
      if (path === "/api/social/status") {
        const [appCfgDoc, acctDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `socialAccounts/${auth.uid}`),
        ]);
        const appCfg = appCfgDoc?.data || {};
        const nowMs = Date.now();
        let acct = acctDoc?.data || null;

        // Clear stale expired ASSIGNED order automatically (never clear ON_CHECK while PR.Social verifies)
        if (acct && acct.activeOrderId && String(acct.activeOrderStatus || "ASSIGNED") === "ASSIGNED") {
          const exp = Number(acct.activeOrderExpiresAtMs || 0);
          if (exp > 0 && nowMs > exp) {
            const cleared = { ...emptyActiveOrderFields(), updatedAt: new Date(nowMs) };
            await fsCommit(cfg, accessToken, [
              fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, cleared),
            ]).catch(() => {});
            acct = { ...acct, ...cleared };
          }
        }

        return jsonResponse({
          ok: true,
          enabled: appCfg.socialEnabled !== false,
          configured: Boolean(String(env.PR_SOCIAL_API_TOKEN || "").trim()),
          multiplier: Math.max(1, Math.min(100000, Number(appCfg.prSocialCoinsMultiplier ?? 1000) || 1000)),
          allowLikes: appCfg.socialAllowLikes !== false,
          allowFollows: appCfg.socialAllowFollows !== false,
          retryAfter: remainingPrCooldownSec(nowMs, acct),
          serverNowMs: nowMs,
          account: buildSocialAccountResponse(acct, nowMs),
        });
      }

      // 10) PR.Social Link Instagram Account
      if (path === "/api/social/link") {
        const apiToken = String(env.PR_SOCIAL_API_TOKEN || "").trim();
        if (!apiToken) {
          console.error("[social-link] Missing PR_SOCIAL_API_TOKEN");
          return jsonResponse({ error: "Social tasks are temporarily unavailable. Please try again later." }, 503);
        }
        const igUsername = normalizeIgUsername(body.username);
        if (!igUsername) {
          return jsonResponse({ error: "Enter a valid Instagram username (letters, numbers, . or _)." }, 400);
        }

        const [appCfgDoc, userDoc, existingAcctDoc, usernameLockDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
          fsGet(cfg, accessToken, `socialAccounts/${auth.uid}`),
          fsGet(cfg, accessToken, `socialUsernames/${igUsername}`),
        ]);
        const appCfg = appCfgDoc?.data || {};
        if (appCfg.socialEnabled === false) {
          return jsonResponse({ error: "Social tasks are currently disabled." }, 403);
        }
        if (userDoc?.data?.banned) {
          return jsonResponse({ error: "Account is suspended." }, 403);
        }
        if (usernameLockDoc?.data?.userId && usernameLockDoc.data.userId !== auth.uid) {
          return jsonResponse({ error: "This Instagram username is already linked to another Leaf Rewards user." }, 409);
        }

        const prevAcct = existingAcctDoc?.data || null;
        const prRes = await prSocialRequest(apiToken, "POST", "/accounts/add", {
          body: { platform: "instagram", usernames: [igUsername] },
        });
        if (prRes.error) {
          return jsonResponse({
            error: friendlyPrSocialError(prRes.error, prRes.retry_after),
            code: prRes.error,
            retryAfter: Number(prRes.retry_after || 0),
          }, 200);
        }

        // Inspect per-account result if PR.Social returns detailed lists/maps
        let nextStatus = "EXAM";
        const resultStr = JSON.stringify(prRes).toLowerCase();
        if (resultStr.includes('"taken"') && !resultStr.includes("added")) {
          return jsonResponse({ error: friendlyPrSocialError("taken"), code: "taken" }, 200);
        }
        if (resultStr.includes('"on_site"') && !resultStr.includes("added")) {
          return jsonResponse({ error: friendlyPrSocialError("on_site"), code: "on_site" }, 200);
        }
        if (resultStr.includes('"confirmed"')) {
          nextStatus = "CONFIRMED";
        } else if (resultStr.includes('"account_check_pending"') || resultStr.includes('"checking"')) {
          nextStatus = "PENDING";
        }

        // Best-effort unlink old username if switching
        const oldUsername = normalizeIgUsername(prevAcct?.igUsername);
        if (oldUsername && oldUsername !== igUsername) {
          await prSocialRequest(apiToken, "POST", "/accounts/unlink", {
            body: { platform: "instagram", usernames: [oldUsername] },
          }).catch(() => {});
        }

        const now = new Date();
        const acctData = {
          userId: auth.uid,
          igUsername,
          status: prevAcct && oldUsername === igUsername && prevAcct.status === "CONFIRMED" ? "CONFIRMED" : nextStatus,
          totalCompleted: Number(prevAcct?.totalCompleted || 0),
          totalLeavesEarned: Number(prevAcct?.totalLeavesEarned || 0),
          lastError: "",
          nextRetryAtMs: 0,
          ...emptyActiveOrderFields(),
          updatedAt: now,
        };
        const writes = [
          fsSetWrite(cfg, `socialAccounts/${auth.uid}`, acctData),
          fsSetWrite(cfg, `socialUsernames/${igUsername}`, {
            userId: auth.uid,
            igUsername,
            createdAt: now,
          }),
        ];
        if (oldUsername && oldUsername !== igUsername) {
          writes.push(fsDeleteWrite(cfg, `socialUsernames/${oldUsername}`));
        }
        await fsCommit(cfg, accessToken, writes);

        return jsonResponse({
          ok: true,
          account: buildSocialAccountResponse(acctData, now.getTime()),
        });
      }

      // 11) PR.Social List Available Instagram Services ONLY
      if (path === "/api/social/services") {
        const apiToken = String(env.PR_SOCIAL_API_TOKEN || "").trim();
        if (!apiToken) {
          console.error("[social-services] Missing PR_SOCIAL_API_TOKEN");
          return jsonResponse({ error: "Social tasks are temporarily unavailable. Please try again later." }, 503);
        }
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        if (appCfg.socialEnabled === false) {
          return jsonResponse({ error: "Social tasks are currently disabled." }, 403);
        }
        const multiplier = Math.max(1, Math.min(100000, Number(appCfg.prSocialCoinsMultiplier ?? 1000) || 1000));
        const allowLikes = appCfg.socialAllowLikes !== false;
        const allowFollows = appCfg.socialAllowFollows !== false;

        const nowMs = Date.now();
        let rawList = null;
        if (prServicesMemCache.services && nowMs - prServicesMemCache.ts < PR_SOCIAL_SERVICES_CACHE_MS) {
          rawList = prServicesMemCache.services;
        } else {
          const cacheKey = new Request("https://internal.leafrewards.local/pr-social-services-v3");
          const cfCache = typeof caches !== "undefined" ? caches.default : null;
          if (cfCache) {
            const cachedResp = await cfCache.match(cacheKey).catch(() => null);
            if (cachedResp) {
              const cachedJson = await cachedResp.json().catch(() => null);
              if (Array.isArray(cachedJson)) {
                rawList = cachedJson;
                prServicesMemCache = { ts: nowMs, services: cachedJson };
              }
            }
          }
          if (!rawList) {
            const prRes = await prSocialRequest(apiToken, "GET", "/services");
            if (prRes.error) {
              return jsonResponse({
                error: friendlyPrSocialError(prRes.error, prRes.retry_after),
                code: prRes.error,
                retryAfter: Number(prRes.retry_after || 0),
              }, 200);
            }
            rawList = Array.isArray(prRes)
              ? prRes
              : (Array.isArray(prRes.response)
                  ? prRes.response
                  : (Array.isArray(prRes.services) ? prRes.services : (Array.isArray(prRes.data) ? prRes.data : [])));
            prServicesMemCache = { ts: nowMs, services: rawList };
            if (cfCache) {
              await cfCache.put(
                cacheKey,
                new Response(JSON.stringify(rawList), {
                  headers: {
                    "Content-Type": "application/json",
                    "Cache-Control": "public, max-age=180",
                  },
                }),
              ).catch(() => {});
            }
          }
        }

        const igServices = [];
        for (const svc of rawList) {
          const kind = classifyInstagramService(svc);
          if (!kind) continue;
          if (kind === "LIKE" && !allowLikes) continue;
          if (kind === "FOLLOW" && !allowFollows) continue;
          const sid = String(svc.service_id ?? svc.id ?? "").trim();
          if (!sid) continue;
          const rate = Number(svc.reward ?? svc.rate ?? svc.price ?? svc.pay_rate ?? 0) || 0;
          const available = extractServiceAvailableCount(svc);
          const delaySec = Number(svc.delay ?? 0) || 0;
          const holdDays = Number(svc.hold_days ?? 0) || 0;
          igServices.push({
            serviceId: sid,
            name: String(svc.name || svc.title || `Instagram ${kind === "LIKE" ? "Like" : "Follow"}`),
            serviceType: kind,
            action: String(svc.action || svc.type || kind.toLowerCase()),
            description: String(svc.description || ""),
            rate,
            rewardLeaves: Math.max(1, Math.round(rate * multiplier)),
            available,
            delaySec,
            holdDays,
          });
        }
        igServices.sort((a, b) => {
          if ((a.available > 0) !== (b.available > 0)) return a.available > 0 ? -1 : 1;
          if (a.serviceType !== b.serviceType) return a.serviceType === "LIKE" ? -1 : 1;
          return b.available - a.available;
        });

        return jsonResponse({ ok: true, services: igServices, multiplier });
      }

      // 12) PR.Social Take One Instagram Order (Single Mode /getOrder + Exam Fallback)
      if (path === "/api/social/order") {
        const apiToken = String(env.PR_SOCIAL_API_TOKEN || "").trim();
        if (!apiToken) {
          console.error("[social-order] Missing PR_SOCIAL_API_TOKEN");
          return jsonResponse({ error: "Social tasks are temporarily unavailable. Please try again later." }, 503);
        }
        const [appCfgDoc, userDoc, acctDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
          fsGet(cfg, accessToken, `socialAccounts/${auth.uid}`),
        ]);
        const appCfg = appCfgDoc?.data || {};
        if (appCfg.socialEnabled === false) {
          return jsonResponse({ error: "Social tasks are currently disabled." }, 403);
        }
        if (userDoc?.data?.banned) {
          return jsonResponse({ error: "Account is suspended." }, 403);
        }
        const acct = acctDoc?.data || null;
        if (!acct || !acct.igUsername) {
          return jsonResponse({ error: "Please link your Instagram username first.", code: "account_not_linked" }, 400);
        }

        const nowMs = Date.now();
        const existingActive = parseActiveOrderFromAccount(acct, nowMs);
        if (existingActive) {
          return jsonResponse({
            ok: true,
            activeOrder: existingActive,
            account: buildSocialAccountResponse(acct, nowMs),
          });
        }

        const cooldownLeft = remainingPrCooldownSec(nowMs, acct);
        if (cooldownLeft > 0) {
          return jsonResponse({
            error: friendlyPrSocialError("flood", cooldownLeft),
            code: "flood",
            retryAfter: cooldownLeft,
          }, 200);
        }

        const multiplier = Math.max(1, Math.min(100000, Number(appCfg.prSocialCoinsMultiplier ?? 1000) || 1000));
        const requestedServiceId = String(body.serviceId || "").trim();
        const requestedType = String(body.serviceType || "LIKE").toUpperCase() === "FOLLOW" ? "FOLLOW" : "LIKE";
        const isExam = Boolean(body.isExam) || acct.status === "EXAM";
        const preferExamPost = isExam && body.preferExamPost !== false;

        let prOrder = null;
        let usedExamPost = false;
        let confirmUntilMs = 0;

        // Call /accounts/confirm using `usernames` (PR.Social /accounts/* schema returns { ok, required, accounts[], not_linked[] })
        if (preferExamPost) {
          let examRes = await prSocialRequest(apiToken, "GET", "/accounts/confirm", {
            query: {
              platform: "instagram",
              usernames: acct.igUsername,
              post: 1,
            },
          });
          let parsedConfirm = extractConfirmTask(examRes);

          // If PR.Social returned empty accounts[] and empty not_linked[], try POST /accounts/confirm with usernames[]
          if (!examRes?.error && parsedConfirm.accountsCount === 0 && parsedConfirm.notLinked.length === 0 && !parsedConfirm.url) {
            const postExamRes = await prSocialRequest(apiToken, "POST", "/accounts/confirm", {
              body: {
                platform: "instagram",
                usernames: [acct.igUsername],
                post: 1,
              },
            });
            const postParsed = extractConfirmTask(postExamRes);
            if (!postExamRes?.error || postParsed.url || postParsed.accountsCount > 0 || postParsed.notLinked.length > 0) {
              examRes = postExamRes;
              parsedConfirm = postParsed;
            }
          }

          if (parsedConfirm.notLinked.length > 0 && !parsedConfirm.url) {
            const msg = "This Instagram username is not linked on PR.Social yet. Please link it again.";
            await fsCommit(cfg, accessToken, [
              fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, {
                lastError: msg,
                updatedAt: new Date(nowMs),
              }),
            ]).catch(() => {});
            return jsonResponse({ error: msg, code: "account_not_linked" }, 200);
          }

          if (parsedConfirm.state === "confirmed") {
            const promoted = {
              ...emptyActiveOrderFields(),
              status: "CONFIRMED",
              lastError: "",
              nextRetryAtMs: 0,
              updatedAt: new Date(nowMs),
            };
            await fsCommit(cfg, accessToken, [
              fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, promoted),
            ]);
            return jsonResponse({
              ok: true,
              alreadyConfirmed: true,
              account: buildSocialAccountResponse({ ...acct, ...promoted }, nowMs),
            });
          }
          if (parsedConfirm.url) {
            prOrder = {
              order_id: parsedConfirm.orderId || `exam_${nowMs}`,
              url: parsedConfirm.url,
              rate: 0,
            };
            usedExamPost = true;
            confirmUntilMs = parsedConfirm.untilMs || 0;
          } else if (parsedConfirm.state === "checking") {
            const retrySec = parsedConfirm.retryAfter || 30;
            const patch = {
              lastError: `Your confirmation like is being verified. Please retry in ${retrySec}s.`,
              nextRetryAtMs: nowMs + retrySec * 1000,
              updatedAt: new Date(nowMs),
            };
            await fsCommit(cfg, accessToken, [
              fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, patch),
            ]).catch(() => {});
            return jsonResponse({
              error: patch.lastError,
              code: "account_check_pending",
              retryAfter: retrySec,
            }, 200);
          } else {
            prOrder = examRes;
          }
        }

        // Only call /getOrder if not already resolved and NOT blocked by rate-limit/account errors
        const stopFallbackErrors = new Set([
          "flood",
          "account_limit",
          "account_paused",
          "account_check_pending",
          "account_check_failed",
          "account_not_linked",
          "api_token_invalid",
          "api_key_not_active",
          "api_key_blocked",
        ]);
        const shouldTryRegularOrder = (
          !usedExamPost &&
          !preferExamPost &&
          requestedServiceId &&
          (!prOrder || !prOrder.error || !stopFallbackErrors.has(String(prOrder.error).toLowerCase()))
        );
        if (shouldTryRegularOrder) {
          const regRes = await prSocialRequest(apiToken, "GET", "/getOrder", {
            query: {
              service_id: requestedServiceId,
              account_identity: acct.igUsername,
            },
          });
          // Handle PR.Social returning account_not_confirmed with nested confirm.post_url on /getOrder
          if (regRes && String(regRes.error || "").toLowerCase() === "account_not_confirmed") {
            const regConfirm = extractConfirmTask(regRes);
            if (regConfirm.url) {
              prOrder = {
                order_id: regConfirm.orderId || `exam_${nowMs}`,
                url: regConfirm.url,
                rate: 0,
              };
              usedExamPost = true;
              confirmUntilMs = regConfirm.untilMs || 0;
            } else {
              prOrder = regRes;
            }
          } else if (regRes && (!regRes.error || !prOrder || !prOrder.error)) {
            prOrder = regRes;
          }
        }

        if (!prOrder || prOrder.error) {
          const code = String(prOrder?.error || "empty").toLowerCase();
          const retryAfter = Math.max(5, Math.min(60, Number(prOrder?.retry_after || 20) || 20));
          const nextAcctStatus = code === "account_check_failed"
            ? "FAILED"
            : (code === "account_check_pending" ? "PENDING" : acct.status);
          const friendlyMsg = code === "account_not_confirmed"
            ? `No confirmation post is available right now. Please retry in a moment. [${safeSnippet(prOrder)}]`
            : (code === "flood" && prOrder?._cachedCooldown
                ? `Temporary rate limit (${retryAfter}s). Please wait a moment and tap once.`
                : friendlyPrSocialError(code, retryAfter));
          const patch = {
            lastError: friendlyMsg,
            updatedAt: new Date(nowMs),
          };
          if (nextAcctStatus !== acct.status) {
            patch.status = nextAcctStatus;
          }
          if (code === "account_limit" || code === "account_paused") {
            patch.nextRetryAtMs = nowMs + retryAfter * 1000;
          } else if (code === "flood") {
            patch.nextRetryAtMs = nowMs + Math.min(retryAfter, 25) * 1000;
          }
          await fsCommit(cfg, accessToken, [
            fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, patch),
          ]).catch(() => {});
          return jsonResponse({
            error: friendlyMsg,
            code,
            retryAfter,
          }, 200);
        }

        const orderPayload = (prOrder.response && typeof prOrder.response === "object" && !Array.isArray(prOrder.response))
          ? prOrder.response
          : prOrder;
        const parsedAny = extractConfirmTask(prOrder);
        const orderUrl = normalizeTaskUrl(orderPayload.url ?? orderPayload.post_url ?? orderPayload.link ?? prOrder.url ?? parsedAny.url ?? "");
        const fallbackOrderId = (usedExamPost || isExam || preferExamPost) ? `exam_${nowMs}` : "";
        const orderId = String(orderPayload.order_id ?? orderPayload.id ?? prOrder.order_id ?? prOrder.id ?? parsedAny.orderId ?? fallbackOrderId).trim();
        if (!orderId || !orderUrl) {
          const ep = preferExamPost && !shouldTryRegularOrder ? "confirm" : "order";
          return jsonResponse({
            error: `Received an invalid task link from PR.Social. [${ep} http=${prOrder?._httpStatus || "?"} body=${safeSnippet(prOrder)}]`,
          }, 200);
        }

        const rate = Number(orderPayload.reward ?? orderPayload.rate ?? orderPayload.price ?? prOrder.reward ?? prOrder.rate ?? prOrder.price ?? body.estimatedRate ?? 0) || 0;
        const rewardLeaves = usedExamPost ? 0 : Math.max(1, Math.round(rate * multiplier));
        const resolvedAction = String(orderPayload.action ?? "").toLowerCase();
        const resolvedServiceType = usedExamPost
          ? "EXAM_POST"
          : (resolvedAction.includes("follow") ? "FOLLOW" : (resolvedAction.includes("like") ? "LIKE" : requestedType));
        const expiresAtMs = confirmUntilMs > nowMs ? confirmUntilMs : (nowMs + 600_000); // PR.Social 10-minute assignment lock
        const targetKind = detectInstagramTargetKind(orderUrl);
        const nextFields = {
          activeOrderId: orderId,
          activeOrderUrl: orderUrl,
          activeOrderTargetKind: targetKind,
          activeOrderAction: resolvedAction || (usedExamPost ? "exam_like" : requestedType.toLowerCase()),
          activeServiceId: String(orderPayload.service_id ?? requestedServiceId ?? (usedExamPost ? "exam" : "")),
          activeServiceType: resolvedServiceType,
          activeRequestedType: requestedType,
          activeOrderRate: rate,
          activeOrderRewardLeaves: rewardLeaves,
          activeOrderStatus: isExam ? "EXAM" : "ASSIGNED",
          activeOrderIsExam: isExam,
          activeOrderExpiresAtMs: expiresAtMs,
          activeOrderRetryAtMs: 0,
          nextRetryAtMs: 0,
          lastError: "",
          updatedAt: new Date(nowMs),
        };
        const updatedAcct = { ...acct, ...nextFields };
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, nextFields),
        ]);

        return jsonResponse({
          ok: true,
          activeOrder: parseActiveOrderFromAccount(updatedAcct, nowMs),
          account: buildSocialAccountResponse(updatedAcct, nowMs),
        });
      }

      // 13) PR.Social Check & Credit (Supports Auto-Poll & Manual Check; ONLY credits when confirmed/paid!)
      if (path === "/api/social/check") {
        const apiToken = String(env.PR_SOCIAL_API_TOKEN || "").trim();
        if (!apiToken) {
          console.error("[social-check] Missing PR_SOCIAL_API_TOKEN");
          return jsonResponse({ error: "Social tasks are temporarily unavailable. Please try again later." }, 503);
        }
        const [appCfgDoc, userDoc, acctDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
          fsGet(cfg, accessToken, `socialAccounts/${auth.uid}`),
        ]);
        const appCfg = appCfgDoc?.data || {};
        const user = userDoc?.data || null;
        const acct = acctDoc?.data || null;
        const nowMs = Date.now();
        const now = new Date(nowMs);

        if (!user || !acct || !acct.activeOrderId) {
          return jsonResponse({
            ok: true,
            state: "NONE",
            account: buildSocialAccountResponse(acct, nowMs),
          });
        }

        const orderId = String(acct.activeOrderId);
        const igUsername = String(acct.igUsername);
        const isExamPost = String(acct.activeServiceType) === "EXAM_POST";
        const isExam = Boolean(acct.activeOrderIsExam) || acct.status === "EXAM";
        const txDocId = sanitizeDocId(`${orderId}_${igUsername}`, "soc_");

        // Idempotency guard: never credit the same PR.Social order twice
        const existingLog = await fsGet(cfg, accessToken, `socialTaskLogs/${txDocId}`);
        if (existingLog?.data?.status === "PAID") {
          const cleared = { ...emptyActiveOrderFields(), status: "CONFIRMED", updatedAt: now };
          await fsCommit(cfg, accessToken, [fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, cleared)]);
          return jsonResponse({
            ok: true,
            state: "PAID",
            alreadyCredited: true,
            leaves: 0,
            account: buildSocialAccountResponse({ ...acct, ...cleared }, nowMs),
          });
        }

        let prCheck = isExamPost
          ? await prSocialRequest(apiToken, "GET", "/accounts/confirm", {
              query: { platform: "instagram", usernames: igUsername },
            })
          : await prSocialRequest(apiToken, "GET", "/check", {
              query: { order_id: orderId, account_identity: igUsername },
            });
        if (isExamPost && !prCheck?.error && Array.isArray(prCheck?.accounts) && prCheck.accounts.length === 0 && (!Array.isArray(prCheck?.not_linked) || prCheck.not_linked.length === 0)) {
          const postCheck = await prSocialRequest(apiToken, "POST", "/accounts/confirm", {
            body: { platform: "instagram", usernames: [igUsername] },
          });
          if (!postCheck?.error || (Array.isArray(postCheck?.accounts) && postCheck.accounts.length > 0)) {
            prCheck = postCheck;
          }
        }

        const checkPayload = (prCheck?.response && typeof prCheck.response === "object" && !Array.isArray(prCheck.response))
          ? prCheck.response
          : prCheck;
        const errCode = String(prCheck?.error || checkPayload?.error || "").toLowerCase();
        const parsedCheckConfirm = isExamPost ? extractConfirmTask(prCheck) : null;
        const statusStr = String(
          (parsedCheckConfirm && parsedCheckConfirm.state) ||
          checkPayload?.status ||
          checkPayload?.state ||
          checkPayload?.result ||
          prCheck?.status ||
          prCheck?.state ||
          prCheck?.result ||
          ""
        ).toLowerCase();
        const retrySec = Math.max(
          15,
          Math.min(300, Number(parsedCheckConfirm?.retryAfter || checkPayload?.retry_after || prCheck?.retry_after || 20) || 20),
        );

        // 1) Still verifying (on_check / checking / waiting / pending, or exam state="none") -> ZERO credit yet!
        const isConfirmWaiting = isExamPost && (
          statusStr === "checking" ||
          statusStr === "waiting" ||
          statusStr === "none"
        );
        const isPending = (
          statusStr === "on_check" ||
          statusStr === "checking" ||
          statusStr === "pending" ||
          statusStr === "waiting" ||
          (isConfirmWaiting && (!errCode || errCode === "account_not_confirmed")) ||
          errCode === "account_check_pending" ||
          errCode === "flood" ||
          errCode === "busy" ||
          errCode === "service_unavailable"
        );
        if (isPending) {
          const patch = {
            activeOrderStatus: "ON_CHECK",
            activeOrderRetryAtMs: nowMs + retrySec * 1000,
            lastError: "",
            updatedAt: now,
          };
          await fsCommit(cfg, accessToken, [fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, patch)]);
          return jsonResponse({
            ok: true,
            state: "ON_CHECK",
            retryAfter: retrySec,
            message: errCode === "flood"
              ? `Rate limit reached — retrying automatically in ${retrySec}s.`
              : `PR.Social is verifying your action — auto-checking in ${retrySec}s.`,
            account: buildSocialAccountResponse({ ...acct, ...patch }, nowMs),
          });
        }

        // 2) Failed / closed / unseen -> close task with ZERO credit
        const isFailed = (Boolean(errCode) && !(isExamPost && statusStr === "confirmed")) || (
          statusStr === "failed" ||
          statusStr === "rejected" ||
          statusStr === "unpaid" ||
          statusStr === "closed" ||
          statusStr === "not_found" ||
          statusStr === "expired" ||
          (!isExamPost && statusStr === "none")
        );
        if (isFailed) {
          const msg = errCode
            ? friendlyPrSocialError(errCode, retrySec)
            : "PR.Social could not verify this action, so it closed unpaid.";
          const patch = {
            ...emptyActiveOrderFields(),
            status: errCode === "account_check_failed" ? "FAILED" : acct.status,
            nextRetryAtMs: nowMs + 5000,
            lastError: msg,
            updatedAt: now,
          };
          const writes = [fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, patch)];
          if (!isExamPost) {
            writes.push(fsSetWrite(cfg, `socialTaskLogs/${txDocId}`, {
              userId: auth.uid,
              igUsername,
              orderId,
              serviceId: String(acct.activeServiceId || ""),
              serviceType: String(acct.activeServiceType || "LIKE"),
              rate: Number(acct.activeOrderRate || 0),
              leaves: 0,
              status: "FAILED",
              errorCode: errCode || statusStr,
              createdAt: now,
            }));
          }
          await fsCommit(cfg, accessToken, writes);
          return jsonResponse({
            ok: true,
            state: "FAILED",
            retryAfter: 5,
            code: errCode || statusStr,
            message: msg,
            account: buildSocialAccountResponse({ ...acct, ...patch }, nowMs),
          });
        }

        // 3) Confirmed / Paid!
        if (isExamPost) {
          const patch = {
            ...emptyActiveOrderFields(),
            status: "CONFIRMED",
            nextRetryAtMs: nowMs + 5000,
            lastError: "",
            updatedAt: now,
          };
          await fsCommit(cfg, accessToken, [fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, patch)]);
          return jsonResponse({
            ok: true,
            state: "CONFIRMED_EXAM",
            retryAfter: 5,
            leaves: 0,
            message: "Instagram account verified! You can now complete paid Instagram tasks.",
            account: buildSocialAccountResponse({ ...acct, ...patch }, nowMs),
          });
        }

        const multiplier = Math.max(1, Math.min(100000, Number(appCfg.prSocialCoinsMultiplier ?? 1000) || 1000));
        const confirmedRate = Number(
          checkPayload?.reward ?? checkPayload?.paid ?? checkPayload?.rate ??
          prCheck?.reward ?? prCheck?.paid ?? prCheck?.rate ?? acct.activeOrderRate ?? 0
        ) || Number(acct.activeOrderRate || 0);
        const leaves = Math.max(1, Number(acct.activeOrderRewardLeaves || 0) || Math.round(confirmedRate * multiplier));
        const currentMonth = monthUtcIso(now);

        const nextCoins = Number(user.coins || 0) + leaves;
        const nextTotalEarned = Number(user.totalEarned || 0) + leaves;
        const nextNonCheckIn = Number(user.nonCheckInEarned || 0) + leaves;
        const nextMonthly = user.earnedMonth === currentMonth
          ? Number(user.monthlyEarned || 0) + leaves
          : leaves;
        const notifId = `n_soc_${nowMs}`;

        const acctPatch = {
          ...emptyActiveOrderFields(),
          status: isExam ? "CONFIRMED" : (acct.status || "CONFIRMED"),
          totalCompleted: Number(acct.totalCompleted || 0) + 1,
          totalLeavesEarned: Number(acct.totalLeavesEarned || 0) + leaves,
          nextRetryAtMs: nowMs + 5000,
          lastError: "",
          updatedAt: now,
        };

        const writes = [
          fsUpdateWrite(cfg, `users/${auth.uid}`, {
            coins: nextCoins,
            totalEarned: nextTotalEarned,
            nonCheckInEarned: nextNonCheckIn,
            monthlyEarned: nextMonthly,
            earnedMonth: currentMonth,
            updatedAt: now,
          }, userDoc.updateTime),
          fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, acctPatch),
          fsSetWrite(cfg, `socialTaskLogs/${txDocId}`, {
            userId: auth.uid,
            igUsername,
            orderId,
            serviceId: String(acct.activeServiceId || ""),
            serviceType: String(acct.activeServiceType || "LIKE"),
            rate: confirmedRate,
            multiplier,
            leaves,
            status: "PAID",
            createdAt: now,
          }),
          fsSetWrite(cfg, `users/${auth.uid}/taskLogs/${txDocId}`, {
            userId: auth.uid,
            taskType: "SOCIAL",
            referenceId: txDocId,
            grossCoins: leaves,
            ownerMarginPercent: 0,
            ownerProfitCoins: 0,
            userCoins: leaves,
            adVerified: true,
            createdAt: now,
          }),
          fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${auth.uid}`, {
            userId: auth.uid,
            maskedName: maskName(user.displayName),
            monthlyCoins: nextMonthly,
            totalEarned: nextTotalEarned,
            month: currentMonth,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `users/${auth.uid}/notifications/${notifId}`, {
            title: "Social Task Reward Credited!",
            body: `You earned +${fmtLeaves(leaves)} Leaves from Instagram task.`,
            category: "GENERAL",
            read: false,
            targetScreen: "ACTIVITIES",
            targetId: txDocId,
            createdAt: now,
          }),
        ];

        await addReferralCommissionWrite(cfg, accessToken, writes, {
          fromUid: auth.uid,
          fromName: user.displayName,
          referrerUid: user.referrerUid,
          sourceTask: "SOCIAL",
          earnedCoins: leaves,
          commissionPercent: appCfg.referralCommissionPercent ?? 10,
        });

        await fsCommit(cfg, accessToken, writes);

        if (user.fcmToken) {
          await sendFcm(cfg, accessToken, {
            token: user.fcmToken,
            title: "Social Task Reward Credited!",
            body: `You earned +${fmtLeaves(leaves)} Leaves from Instagram task.`,
            category: "GENERAL",
            notifId,
            targetScreen: "ACTIVITIES",
            targetId: txDocId,
          }).catch(() => {});
        }

        return jsonResponse({
          ok: true,
          state: "PAID",
          retryAfter: 5,
          leaves,
          message: `Confirmed! +${fmtLeaves(leaves)} Leaves credited to your balance.`,
          account: buildSocialAccountResponse({ ...acct, ...acctPatch }, nowMs),
        });
      }

      // 14) PR.Social Skip (/ignore) or Broken Link (/cancel)
      if (path === "/api/social/skip") {
        const apiToken = String(env.PR_SOCIAL_API_TOKEN || "").trim();
        const acctDoc = await fsGet(cfg, accessToken, `socialAccounts/${auth.uid}`);
        const acct = acctDoc?.data || null;
        const nowMs = Date.now();
        const now = new Date(nowMs);
        if (!acct || !acct.activeOrderId) {
          return jsonResponse({ ok: true, account: buildSocialAccountResponse(acct, nowMs) });
        }
        const reason = String(body.reason || "ignore").toLowerCase() === "cancel" ? "cancel" : "ignore";
        let prSkipResponse = null;
        if (apiToken && String(acct.activeServiceType) !== "EXAM_POST") {
          prSkipResponse = await prSocialRequest(apiToken, "GET", reason === "cancel" ? "/cancel" : "/ignore", {
            query: {
              order_id: acct.activeOrderId,
              account_identity: acct.igUsername,
            },
          }).catch((e) => ({ error: e?.message || "skip_request_failed" }));
        }
        const cleared = { ...emptyActiveOrderFields(), nextRetryAtMs: nowMs + 5000, lastError: "", updatedAt: now };
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, cleared),
        ]);
        return jsonResponse({
          ok: true,
          retryAfter: 5,
          prError: prSkipResponse?.error ? String(prSkipResponse.error) : "",
          account: buildSocialAccountResponse({ ...acct, ...cleared }, nowMs),
        });
      }

      // 15) Owner-only PR.Social Diagnostics (inspect live redacted JSON responses)
      if (path === "/api/social/debug") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const apiToken = String(env.PR_SOCIAL_API_TOKEN || "").trim();
        if (!apiToken) {
          return jsonResponse({ error: "PR_SOCIAL_API_TOKEN is missing on Cloudflare Worker." }, 503);
        }
        const acctDoc = await fsGet(cfg, accessToken, `socialAccounts/${auth.uid}`);
        const acct = acctDoc?.data || null;
        const rawServices = await prSocialRequest(apiToken, "GET", "/services");
        const servicesList = Array.isArray(rawServices)
          ? rawServices
          : (Array.isArray(rawServices?.response)
              ? rawServices.response
              : (Array.isArray(rawServices?.services) ? rawServices.services : (Array.isArray(rawServices?.data) ? rawServices.data : [])));
        const igRaw = servicesList.filter((s) => {
          const h = JSON.stringify(s || {}).toLowerCase();
          return h.includes("instagram") || classifyInstagramService(s) !== null;
        });
        let confirmRaw = null;
        if (acct?.igUsername) {
          confirmRaw = await prSocialRequest(apiToken, "GET", "/accounts/confirm", {
            query: { platform: "instagram", usernames: acct.igUsername },
          }).catch((e) => ({ error: e?.message || "confirm_failed" }));
        }
        return jsonResponse(redactSecretsDeep({
          ok: true,
          workerVersion: "v3",
          servicesHttpStatus: rawServices?._httpStatus || 200,
          servicesTopKeys: rawServices && typeof rawServices === "object" && !Array.isArray(rawServices) ? Object.keys(rawServices) : ["<array>"],
          totalServicesCount: servicesList.length,
          instagramServicesRaw: igRaw.slice(0, 20),
          activeOrderSaved: parseActiveOrderFromAccount(acct, Date.now()),
          confirmRaw,
        }));
      }

      // ============================================================
      // 16) Referral Marketplace (Dual Wallet, Escrow, Campaigns, Disputes)
      // ============================================================

      if (path === "/api/marketplace/gateways") {
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfgG = appCfgDoc?.data || {};
        await fetchLiveUsdToBdtRate(appCfgG);
        return jsonResponse({ ok: true, ...mpGatewayStatus(env, appCfgG) });
      }

      if (path === "/api/marketplace/upload-image") {
        const imgbbKey = String(env.IMGBB_API_KEY || "").trim();
        if (!imgbbKey) {
          console.error("[upload-image] Missing IMGBB_API_KEY");
          return jsonResponse({
            ok: false,
            configured: false,
            code: "upload_unavailable",
            error: "Direct upload is currently unavailable. You can paste an image link instead.",
          }, 200);
        }
        const rawB64 = String(body.base64Image || "").replace(/^data:image\/[a-z+]+;base64,/i, "").trim();
        if (!rawB64) return jsonResponse({ error: "Missing image data" }, 400);
        if (rawB64.length > 7_000_000) return jsonResponse({ error: "Image too large (max 5 MB)" }, 400);
        const form = new FormData();
        form.append("image", rawB64);
        form.append("name", `leaf_${String(body.purpose || "proof").toLowerCase()}_${Date.now()}`);
        const upRes = await fetch(`https://api.imgbb.com/1/upload?key=${encodeURIComponent(imgbbKey)}`, {
          method: "POST",
          body: form,
        });
        const upJson = await upRes.json().catch(() => ({}));
        const outUrl = safeHttpUrl(upJson?.data?.display_url || upJson?.data?.url || "");
        if (!upRes.ok || !outUrl) {
          return jsonResponse({ error: upJson?.error?.message || "Image upload failed" }, 502);
        }
        return jsonResponse({ ok: true, url: outUrl });
      }

      if (path === "/api/marketplace/deposit/binance-verify") {
        const cfgCheckDoc = await fsGet(cfg, accessToken, "appConfig/public");
        if (cfgCheckDoc?.data?.depositBinanceEnabled === false) {
          return jsonResponse({ ok: false, errorCode: "DISABLED", error: "Binance Pay is temporarily unavailable. Please try another method or contact support." }, 403);
        }
        const bKey = String(env.BINANCE_PAY_API_KEY || "").trim();
        const bSec = String(env.BINANCE_PAY_SECRET_KEY || "").trim();
        if (!bKey || !bSec) {
          console.error("[binance-verify] Missing BINANCE_PAY_API_KEY or BINANCE_PAY_SECRET_KEY");
          return jsonResponse({
            ok: false,
            configured: false,
            errorCode: "UNAVAILABLE",
            error: "Automatic Binance Pay verification is temporarily busy. Please try again shortly or contact support.",
          }, 200);
        }
        const rawOrderId = String(body.orderId || "").trim();
        const normalizedOrderId = rawOrderId.toUpperCase();
        const expectedUsd = usdRound(Number(body.amountUsd));
        if (!rawOrderId || rawOrderId.length < 6 || rawOrderId.length > 80 || !/^[A-Za-z0-9_-]+$/.test(rawOrderId)) {
          return jsonResponse({
            ok: false,
            errorCode: "INVALID_ORDER_ID",
            error: "Please enter a valid Binance Pay Order ID from your transfer history.",
          }, 400);
        }
        const binanceMinUsd = effectiveAdminMinUsd(cfgCheckDoc?.data, "depositMinBinanceUsd", HARD_MIN_DEPOSIT_USD);
        if (!Number.isFinite(expectedUsd) || expectedUsd < binanceMinUsd || expectedUsd > 5000) {
          return jsonResponse({
            ok: false,
            errorCode: "MIN_AMOUNT",
            error: `Minimum deposit for Binance Pay is $${binanceMinUsd.toFixed(2)} USDT.`,
          }, 400);
        }

        // Strict anti-duplicate check BEFORE hitting Binance API
        const detOrderDocId = sanitizeDocId(`mpd_bn_${rawOrderId}`, "mpd_bn_");
        const [existingDet, dupQuery] = await Promise.all([
          fsGet(cfg, accessToken, `marketplaceDeposits/${detOrderDocId}`),
          fsQuery(cfg, accessToken, "marketplaceDeposits", [fieldFilterEq("gatewayTxId", rawOrderId)], 2),
        ]);
        if (existingDet || dupQuery.some((d) => d.data.status === "VERIFIED")) {
          return jsonResponse({
            ok: false,
            errorCode: "DUPLICATE_ORDER",
            error: "This Binance Pay Order ID has already been verified and credited.",
          }, 409);
        }

        // Call Binance Personal Account Read-Only API: GET /sapi/v1/pay/transactions
        // Supports optional env.BINANCE_API_BASE (non-Cloudflare proxy relay) + safe fallback hosts.
        const customBase = String(env.BINANCE_API_BASE || env.BINANCE_PROXY_URL || "").trim().replace(/\/+$/, "");
        const proxySecret = String(env.BINANCE_PROXY_SECRET || "").trim();
        const candidateBases = customBase
          ? [customBase]
          : ["https://api.binance.com", "https://api-gcp.binance.com", "https://api1.binance.com"];

        const nowMs = Date.now();
        const lookbackStartMs = nowMs - (7 * 24 * 60 * 60 * 1000);
        const queryString = `startTime=${lookbackStartMs}&limit=100&recvWindow=30000&timestamp=${nowMs}`;
        const sig = await hmacSha256Hex(queryString, bSec);

        let bnJson = null;

        for (const base of candidateBases) {
          const isCustom = Boolean(customBase && base === customBase);
          const headers = {
            "X-MBX-APIKEY": bKey,
            Accept: "application/json",
            "User-Agent": "LeafRewards-Verifier/1.7",
          };
          if (isCustom && proxySecret) {
            headers["X-Proxy-Secret"] = proxySecret;
          }

          let bnRes;
          let rawText = "";
          try {
            bnRes = await fetch(`${base}/sapi/v1/pay/transactions?${queryString}&signature=${sig}`, {
              method: "GET",
              headers,
              signal: AbortSignal.timeout(5500),
            });
            rawText = await bnRes.text();
          } catch (fetchErr) {
            console.error(`[binance-verify] Network error on ${base}:`, String(fetchErr?.message || fetchErr));
            continue;
          }

          let parsed = null;
          try {
            parsed = rawText ? JSON.parse(rawText) : null;
          } catch {
            parsed = null;
          }

          if (bnRes.ok && parsed && (Array.isArray(parsed.data) || parsed.code === "000000")) {
            bnJson = parsed;
            break;
          }

          if (parsed && (parsed.code !== undefined || parsed.msg || parsed.message)) {
            console.error(`[binance-verify] Binance error on ${base}: HTTP ${bnRes.status} code=${parsed.code} msg=${parsed.msg || parsed.message}`);
            return jsonResponse({
              ok: false,
              errorCode: "UPSTREAM_BUSY",
              error: "Binance verification is temporarily busy. Please wait a minute and tap Verify again.",
            }, 502);
          }

          const titleMatch = rawText.match(/<title[^>]*>([^<]+)<\/title>/i);
          const preview = (titleMatch ? titleMatch[1] : rawText.replace(/<[^>]+>/g, " "))
            .replace(/\s+/g, " ")
            .trim()
            .slice(0, 140);
          console.error(
            `[binance-verify] Non-JSON response on ${base}: HTTP ${bnRes.status} server=${bnRes.headers.get("server") || ""} x-cache=${bnRes.headers.get("x-cache") || ""} ray=${bnRes.headers.get("cf-ray") || ""} body=${preview}`
          );

          if (![403, 451, 502, 503, 504].includes(bnRes.status)) {
            break;
          }
        }

        if (!bnJson) {
          return jsonResponse({
            ok: false,
            errorCode: "SERVICE_BUSY",
            error: "Automatic verification is temporarily busy right now. Please try again in a moment or contact support.",
          }, 502);
        }

        const txList = Array.isArray(bnJson?.data) ? bnJson.data : [];
        const matchedTx = txList.find((tx) => {
          const oid = String(tx?.orderId || "").trim().toUpperCase();
          const tid = String(tx?.transactionId || "").trim().toUpperCase();
          return oid === normalizedOrderId || tid === normalizedOrderId;
        });
        if (!matchedTx) {
          return jsonResponse({
            ok: false,
            errorCode: "ORDER_NOT_FOUND",
            error: "Order ID not found in recent incoming USDT transfers. Please double-check the ID and retry after 1 minute.",
          }, 404);
        }

        const txCurrency = String(matchedTx.currency || matchedTx.asset || "").toUpperCase();
        if (txCurrency !== "USDT") {
          console.error(`[binance-verify] Non-USDT currency: ${txCurrency} for order=${rawOrderId}`);
          return jsonResponse({
            ok: false,
            errorCode: "UNSUPPORTED_CURRENCY",
            error: `Only USDT transfers are accepted on Binance Pay (found ${txCurrency || "other coin"}). Please contact support.`,
          }, 400);
        }

        const receivedAmount = Number(matchedTx.amount || 0);
        if (!Number.isFinite(receivedAmount) || receivedAmount <= 0) {
          return jsonResponse({
            ok: false,
            errorCode: "NOT_INCOMING",
            error: "This Order ID does not appear to be an incoming USDT deposit.",
          }, 400);
        }
        if (Math.abs(receivedAmount - expectedUsd) > 0.01) {
          console.error(`[binance-verify] Amount mismatch: expected=${expectedUsd} received=${receivedAmount} ${txCurrency} order=${rawOrderId}`);
          return jsonResponse({
            ok: false,
            errorCode: "AMOUNT_MISMATCH",
            error: `Amount does not match. Please enter the exact USDT amount you sent (${receivedAmount.toFixed(2)} USDT).`,
          }, 400);
        }

        // Guard against duplicate by alternate ID (orderId vs transactionId)
        const canonicalTxId = String(matchedTx.orderId || matchedTx.transactionId || rawOrderId).trim();
        const altTxId = String(matchedTx.transactionId || "").trim();
        const canonicalDocId = sanitizeDocId(`mpd_bn_${canonicalTxId}`, "mpd_bn_");
        if (canonicalDocId !== detOrderDocId) {
          const existingCanonical = await fsGet(cfg, accessToken, `marketplaceDeposits/${canonicalDocId}`);
          if (existingCanonical) {
            return jsonResponse({
              ok: false,
              errorCode: "DUPLICATE_ORDER",
              error: "This Binance Pay transfer has already been verified and credited.",
            }, 409);
          }
        }
        if (altTxId && altTxId !== rawOrderId) {
          const dupAlt = await fsQuery(cfg, accessToken, "marketplaceDeposits", [fieldFilterEq("gatewayTxId", altTxId)], 2);
          if (dupAlt.some((d) => d.data.status === "VERIFIED")) {
            return jsonResponse({
              ok: false,
              errorCode: "DUPLICATE_ORDER",
              error: "This Binance Pay transfer has already been verified and credited.",
            }, 409);
          }
        }

        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const gw = mpGatewayStatus(env, appCfgDoc?.data || {});
        const verifiedUsd = usdRound(receivedAmount);
        const verifiedBdt = Math.round(verifiedUsd * gw.usdToBdtRate * 100) / 100;
        const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${auth.uid}`);
        const w = wDoc?.data || defaultAdvWallet(auth.uid);
        const nextAvail = usdRound(Number(w.availableUsd || 0) + verifiedUsd);
        const nextTotalDep = usdRound(Number(w.totalDepositedUsd || 0) + verifiedUsd);
        const now = new Date();

        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `marketplaceDeposits/${canonicalDocId}`, {
            orderId: canonicalTxId,
            userId: auth.uid,
            provider: "BINANCE_PAY",
            currency: txCurrency,
            amountUsd: verifiedUsd,
            amountBdt: verifiedBdt,
            exchangeRate: gw.usdToBdtRate,
            status: "VERIFIED",
            gatewayRef: altTxId,
            gatewayTxId: canonicalTxId,
            checkoutUrl: "",
            verifiedAt: now,
            createdAt: now,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `advertiserWallets/${auth.uid}`, {
            ...w,
            userId: auth.uid,
            availableUsd: nextAvail,
            totalDepositedUsd: nextTotalDep,
            updatedAt: now,
          }),
          ledgerWrite(cfg, auth.uid, "DEPOSIT", verifiedUsd, {
            depositOrderId: canonicalDocId,
            note: `Verified Binance Pay ${txCurrency} (${canonicalTxId.slice(0, 24)})`,
            balanceAfterUsd: nextAvail,
          }, now),
        ]);
        await notifyMarketplaceUser(cfg, accessToken, {
          uid: auth.uid,
          notifId: `n_mp_dep_${Date.now()}`,
          title: "Deposit Verified",
          body: `$${verifiedUsd.toFixed(2)} added to your Advertiser Wallet via Binance Pay.`,
          targetScreen: "ADVERTISER_WALLET",
          targetId: canonicalDocId,
          now,
        });

        return jsonResponse({
          ok: true,
          orderId: canonicalTxId,
          currency: txCurrency,
          amountUsd: verifiedUsd,
          amountBdt: verifiedBdt,
          availableUsd: nextAvail,
        });
      }

      if (path === "/api/marketplace/deposit/init") {
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const gw = mpGatewayStatus(env, appCfgDoc?.data || {});
        const provider = String(body.provider || "").toUpperCase();
        if (provider !== "EPS" && provider !== "BINANCE_PAY") {
          return jsonResponse({ error: "Unsupported payment gateway" }, 400);
        }
        if (provider === "EPS" && !gw.epsEnabled) {
          return jsonResponse({ ok: false, error: "EPS Pay deposit is currently unavailable. Contact support for manual deposit." }, 403);
        }
        if (provider === "BINANCE_PAY" && !gw.binanceEnabled) {
          return jsonResponse({ ok: false, error: "Binance Pay deposit is currently unavailable. Contact support for manual deposit." }, 403);
        }
        const amountUsd = usdRound(Number(body.amountUsd));
        if (!Number.isFinite(amountUsd) || amountUsd < MP_MIN_DEPOSIT_USD || amountUsd > 5000) {
          return jsonResponse({ error: `Minimum deposit is $${MP_MIN_DEPOSIT_USD.toFixed(2)} USD.` }, 400);
        }
        const amountBdt = Math.round(amountUsd * gw.usdToBdtRate * 100) / 100;
        if ((provider === "EPS" && !gw.epsConfigured) || (provider === "BINANCE_PAY" && !gw.binanceConfigured)) {
          console.error(`[deposit-init] Missing credentials for ${provider}`);
          return jsonResponse({
            ok: false,
            configured: false,
            code: "gateway_unavailable",
            error: "This deposit method is temporarily unavailable. Contact support for manual deposit.",
          }, 200);
        }
        const orderId = `mpd_${provider.toLowerCase()}_${Date.now()}_${Math.floor(Math.random() * 9999)}`;
        const now = new Date();
        let checkoutUrl = "";
        let gatewayRef = "";
        if (provider === "BINANCE_PAY") {
          const bKey = String(env.BINANCE_PAY_API_KEY).trim();
          const bSec = String(env.BINANCE_PAY_SECRET_KEY).trim();
          const payload = JSON.stringify({
            env: { terminalType: "APP" },
            merchantTradeNo: orderId,
            orderAmount: amountUsd.toFixed(2),
            currency: "USDT",
            goods: {
              goodsType: "02",
              goodsCategory: "Z000",
              referenceGoodsId: "adv_deposit",
              goodsName: "Leaf Rewards Advertiser Deposit",
            },
            webhookUrl: `${url.origin}/api/marketplace/webhook/binance`,
          });
          const ts = String(Date.now());
          const nonce = randomNonce(32);
          const sig = await hmacSha512Hex(`${ts}\n${nonce}\n${payload}\n`, bSec);
          const res = await fetch("https://bpay.binanceapi.com/binancepay/openapi/v2/order", {
            method: "POST",
            headers: {
              "Content-Type": "application/json",
              "BinancePay-Timestamp": ts,
              "BinancePay-Nonce": nonce,
              "BinancePay-Certificate-SN": bKey,
              "BinancePay-Signature": sig,
            },
            body: payload,
          });
          const j = await res.json().catch(() => ({}));
          if (j.status !== "SUCCESS" || !j?.data?.checkoutUrl) {
            return jsonResponse({ error: j?.errorMessage || "Binance Pay order creation failed." }, 502);
          }
          checkoutUrl = j.data.checkoutUrl;
          gatewayRef = String(j.data.prepayId || "");
        } else {
          // EPS Pay init (requires EPS_INIT_URL, EPS_STORE_ID, EPS_PASSWORD / EPS_SECRET_KEY)
          const initUrl = String(env.EPS_INIT_URL || "").trim();
          if (!initUrl) {
            console.error("[deposit-init] Missing EPS_INIT_URL");
            return jsonResponse({
              ok: false,
              configured: false,
              code: "gateway_unavailable",
              error: "This deposit method is temporarily unavailable. Contact support for manual deposit.",
            }, 200);
          }
          const epsRes = await fetch(initUrl, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              store_id: String(env.EPS_STORE_ID).trim(),
              tran_id: orderId,
              total_amount: amountBdt,
              currency: "BDT",
              cus_email: auth.email || "advertiser@leafrewards.app",
              success_url: `${url.origin}/api/marketplace/webhook/eps?tran_id=${encodeURIComponent(orderId)}`,
              fail_url: `${url.origin}/`,
              cancel_url: `${url.origin}/`,
            }),
          });
          const epsJson = await epsRes.json().catch(() => ({}));
          checkoutUrl = safeHttpUrl(epsJson?.RedirectURL || epsJson?.gateway_url || "");
          if (!epsRes.ok || !checkoutUrl) {
            return jsonResponse({ error: epsJson?.ErrorMessage || "EPS Pay initialization failed." }, 502);
          }
          gatewayRef = String(epsJson?.TransactionId || "");
        }
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `marketplaceDeposits/${orderId}`, {
            orderId,
            userId: auth.uid,
            provider,
            amountUsd,
            amountBdt,
            exchangeRate: gw.usdToBdtRate,
            status: "PENDING",
            gatewayRef,
            gatewayTxId: "",
            checkoutUrl,
            createdAt: now,
            updatedAt: now,
          }),
        ]);
        return jsonResponse({ ok: true, configured: true, orderId, checkoutUrl, amountUsd, amountBdt, exchangeRate: gw.usdToBdtRate });
      }

      if (path === "/api/marketplace/deposit/cryptapi-info") {
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        const reqList = [
          CRYPTAPI_NETWORKS.BEP20,
          CRYPTAPI_NETWORKS.POLYGON,
          CRYPTAPI_NETWORKS.ERC20,
          CRYPTAPI_NETWORKS.LTC,
        ];
        const infos = await Promise.all(
          reqList.map(async (net) => {
            const live = await fetchCryptApiInfo(net);
            const enabled = isCryptApiNetworkEnabled(appCfg, net);
            const configured = Boolean(cryptApiWalletFor(env, net));
            const adminMinUsd = effectiveAdminMinUsd(appCfg, net.minFlag, HARD_MIN_DEPOSIT_USD);
            const minimumUsd = Math.max(HARD_MIN_DEPOSIT_USD, adminMinUsd, live.cryptApiMinUsd);
            const effectiveMinCoin = Math.max(
              live.minimumCoin,
              ceilCoin(minimumUsd / Math.max(0.01, live.priceUsd), net.decimals)
            );
            return {
              network: net.network,
              ticker: net.ticker,
              provider: net.provider,
              symbol: net.symbol,
              label: net.label,
              chainName: net.chainName,
              isStablecoin: net.isStablecoin,
              decimals: net.decimals,
              enabled,
              configured,
              logoUrl: safeHttpUrl(appCfg[net.logoFlag] || ""),
              priority: appCfg[net.priorityFlag] === true,
              priceUsd: live.priceUsd,
              cryptApiMinCoin: live.minimumCoin,
              minimumCoin: effectiveMinCoin,
              cryptApiMinUsd: live.cryptApiMinUsd,
              adminMinUsd,
              minimumUsd,
              estimatedFeeUsd: live.estimatedFeeUsd,
              serviceFeePercent: live.serviceFeePercent,
              etaLabel: cryptApiEtaLabel(net.network),
              live: live.live,
            };
          })
        );
        const binanceMinUsd = effectiveAdminMinUsd(appCfg, "depositMinBinanceUsd", HARD_MIN_DEPOSIT_USD);
        return jsonResponse({
          ok: true,
          networks: infos,
          binanceMinUsd,
          binanceLogoUrl: safeHttpUrl(appCfg.depositLogoBinanceUrl || ""),
          binancePriority: appCfg.depositPriorityBinance !== false,
          hardMinUsd: HARD_MIN_DEPOSIT_USD,
          sessionTtlMs: CRYPTAPI_SESSION_TTL_MS,
        });
      }

      if (path === "/api/marketplace/deposit/cryptapi-init") {
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        const net = normalizeCryptApiNetwork(body.network);
        if (!net) return jsonResponse({ error: "Please select a valid crypto network." }, 400);
        if (!isCryptApiNetworkEnabled(appCfg, net)) {
          return jsonResponse({
            ok: false,
            error: `${net.label} deposit is currently unavailable. Contact support for manual deposit.`,
          }, 403);
        }
        const destWallet = cryptApiWalletFor(env, net);
        if (!destWallet) {
          console.error(`[cryptapi-init] Missing destination wallet secret for ${net.network}`);
          return jsonResponse({
            ok: false,
            configured: false,
            error: `${net.label} deposit is currently unavailable. Contact support for manual deposit.`,
          }, 200);
        }

        const liveInfo = await fetchCryptApiInfo(net);
        const adminMinUsd = effectiveAdminMinUsd(appCfg, net.minFlag, HARD_MIN_DEPOSIT_USD);
        const effectiveMinUsd = Math.max(HARD_MIN_DEPOSIT_USD, adminMinUsd, liveInfo.cryptApiMinUsd);
        const effectiveMinCoin = Math.max(
          liveInfo.minimumCoin,
          ceilCoin(effectiveMinUsd / Math.max(0.01, liveInfo.priceUsd), net.decimals)
        );

        const rawCoin = Number(body.amountCoin);
        let requestedUsd = 0;
        let conv;
        if (Number.isFinite(rawCoin) && rawCoin > 0) {
          const coinRounded = ceilCoin(rawCoin, net.decimals);
          const estUsd = usdRound(coinRounded * Math.max(0.01, liveInfo.priceUsd));
          if (coinRounded + 1e-12 < effectiveMinCoin || estUsd + 0.005 < effectiveMinUsd) {
            return jsonResponse({
              error: `Minimum deposit for ${net.label} is ${effectiveMinCoin.toFixed(net.decimals)} ${net.symbol} (≈ $${effectiveMinUsd.toFixed(2)} USD).`,
            }, 400);
          }
          if (estUsd > 5000) {
            return jsonResponse({ error: "Maximum deposit per session is $5000 USD." }, 400);
          }
          requestedUsd = estUsd;
          conv = {
            coinAmount: coinRounded,
            coinStr: coinRounded.toFixed(net.decimals),
            priceUsd: net.isStablecoin ? 1.0 : Math.max(0.01, liveInfo.priceUsd),
            live: liveInfo.live,
          };
        } else {
          requestedUsd = usdRound(Number(body.amountUsd));
          if (!Number.isFinite(requestedUsd) || requestedUsd < effectiveMinUsd || requestedUsd > 5000) {
            return jsonResponse({
              error: `Minimum deposit for ${net.label} is ${effectiveMinCoin.toFixed(net.decimals)} ${net.symbol} (≈ $${effectiveMinUsd.toFixed(2)} USD, max $5000).`,
            }, 400);
          }
          conv = await convertUsdToCoinExact(net, requestedUsd, liveInfo.priceUsd);
          if (conv.coinAmount + 1e-12 < liveInfo.minimumCoin) {
            conv = {
              ...conv,
              coinAmount: effectiveMinCoin,
              coinStr: effectiveMinCoin.toFixed(net.decimals),
            };
          }
        }

        const orderId = `mpd_ca_${net.network.toLowerCase()}_${Date.now()}_${Math.floor(Math.random() * 9999)}`;
        const callbackUrl = `${url.origin}/api/marketplace/webhook/cryptapi?orderId=${encodeURIComponent(orderId)}`;
        const createUrl =
          `https://api.cryptapi.io/${net.ticker}/create/` +
          `?address=${encodeURIComponent(destWallet)}` +
          `&callback=${encodeURIComponent(callbackUrl)}` +
          `&pending=1&confirmations=1&post=1&json=1`;

        const createRes = await fetch(createUrl, { headers: { Accept: "application/json" } });
        const createJson = await createRes.json().catch(() => ({}));
        const addressIn = String(createJson?.address_in || "").trim();
        if (!createRes.ok || createJson?.status !== "success" || !addressIn) {
          console.error("[cryptapi-init] create failed:", createRes.status, createJson?.error || "");
          return jsonResponse({
            ok: false,
            error: "Could not create a deposit address right now. Please try again or contact support.",
          }, 502);
        }

        // Fetch QR code WITHOUT value= parameter for maximum wallet & exchange compatibility
        let qrCodeBase64 = "";
        try {
          const qrRes = await fetch(
            `https://api.cryptapi.io/${net.ticker}/qrcode/?address=${encodeURIComponent(addressIn)}&size=380`,
            { headers: { Accept: "application/json" } }
          );
          const qrJson = await qrRes.json().catch(() => ({}));
          if (qrRes.ok && qrJson?.status === "success" && qrJson?.qr_code) {
            qrCodeBase64 = String(qrJson.qr_code).trim();
          }
        } catch (err) {
          console.error("[cryptapi-init] qr failed:", err?.message || err);
        }

        const nowMs = Date.now();
        const now = new Date(nowMs);
        const expiresAtMs = nowMs + CRYPTAPI_SESSION_TTL_MS;
        const expiresAt = new Date(expiresAtMs);
        const depositRecord = {
          orderId,
          userId: auth.uid,
          provider: net.provider,
          network: net.network,
          ticker: net.ticker,
          currency: net.symbol,
          addressIn,
          qrCodeBase64,
          requestedUsd,
          amountUsd: requestedUsd,
          usdAmount: requestedUsd,
          amountBdt: 0,
          expectedCoin: conv.coinAmount,
          expectedCoinStr: conv.coinStr,
          priceUsdAtCreate: conv.priceUsd,
          minimumUsd: effectiveMinUsd,
          minimumCoin: effectiveMinCoin,
          estimatedFeeUsd: liveInfo.estimatedFeeUsd,
          serviceFeePercent: liveInfo.serviceFeePercent,
          receivedCoin: 0,
          feeCoin: 0,
          forwardedCoin: 0,
          confirmations: 0,
          txidIn: "",
          txidOut: "",
          gatewayTxId: "",
          status: "PENDING",
          expiresAtMs,
          expiresAt,
          createdAt: now,
          updatedAt: now,
        };
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `marketplaceDeposits/${orderId}`, depositRecord),
        ]);
        return jsonResponse({
          ok: true,
          deposit: {
            id: orderId,
            ...depositRecord,
            expiresAt: expiresAt.toISOString(),
            createdAt: now.toISOString(),
            updatedAt: now.toISOString(),
          },
        });
      }

      if (path === "/api/marketplace/deposit/cryptapi-status") {
        const orderId = String(body.orderId || "").trim();
        if (!/^[a-zA-Z0-9_-]{8,80}$/.test(orderId)) {
          return jsonResponse({ error: "Invalid order ID" }, 400);
        }
        const depDoc = await fsGet(cfg, accessToken, `marketplaceDeposits/${orderId}`);
        if (!depDoc) return jsonResponse({ error: "Deposit not found" }, 404);
        const d = withDepositSessionState(depDoc.data || {});
        if (d.userId !== auth.uid && !isOwner) {
          return jsonResponse({ error: "Forbidden" }, 403);
        }
        return jsonResponse({
          ok: true,
          deposit: {
            id: depDoc.id,
            provider: String(d.provider || ""),
            network: String(d.network || ""),
            currency: String(d.currency || "USDT"),
            status: String(d.status || "PENDING"),
            addressIn: String(d.addressIn || ""),
            qrCodeBase64: String(d.qrCodeBase64 || ""),
            requestedUsd: Number(d.requestedUsd || d.amountUsd || 0),
            amountUsd: Number(d.amountUsd || 0),
            expectedCoin: Number(d.expectedCoin || 0),
            expectedCoinStr: String(d.expectedCoinStr || ""),
            priceUsdAtCreate: Number(d.priceUsdAtCreate || 1.0),
            minimumUsd: Number(d.minimumUsd || HARD_MIN_DEPOSIT_USD),
            minimumCoin: Number(d.minimumCoin || 0),
            estimatedFeeUsd: Number(d.estimatedFeeUsd || 0),
            serviceFeePercent: Number(d.serviceFeePercent || CRYPTAPI_SERVICE_FEE_PERCENT),
            receivedCoin: Number(d.receivedCoin || 0),
            feeCoin: Number(d.feeCoin || 0),
            forwardedCoin: Number(d.forwardedCoin || 0),
            confirmations: Number(d.confirmations || 0),
            txidIn: String(d.txidIn || d.gatewayTxId || ""),
            txidOut: String(d.txidOut || ""),
            gatewayTxId: String(d.gatewayTxId || ""),
            expiresAtMs: Number(d.expiresAtMs || 0),
            createdAt: String(d.createdAt || ""),
          },
        });
      }

      if (path === "/api/marketplace/overview") {
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        await reconcileMarketplace(cfg, accessToken, appCfg).catch(() => {});
        const [wDoc, activeCamps, myCamps, mySubs, advSubs, ledger, deposits] = await Promise.all([
          fsGet(cfg, accessToken, `advertiserWallets/${auth.uid}`),
          fsQuery(cfg, accessToken, "marketplaceCampaigns", [fieldFilterEq("status", "ACTIVE")], 60),
          fsQuery(cfg, accessToken, "marketplaceCampaigns", [fieldFilterEq("advertiserId", auth.uid)], 50),
          fsQuery(cfg, accessToken, "marketplaceSubmissions", [fieldFilterEq("workerId", auth.uid)], 80),
          fsQuery(cfg, accessToken, "marketplaceSubmissions", [fieldFilterEq("advertiserId", auth.uid)], 80),
          fsQuery(cfg, accessToken, "advertiserLedger", [fieldFilterEq("userId", auth.uid)], 40),
          fsQuery(cfg, accessToken, "marketplaceDeposits", [fieldFilterEq("userId", auth.uid)], 20),
        ]);
        const wallet = wDoc?.data || defaultAdvWallet(auth.uid);
        await fetchLiveUsdToBdtRate(appCfg);
        const gw = mpGatewayStatus(env, appCfg);

        const workerStats = {
          completed: 0,
          pending: 0,
          pendingLeaves: 0,
          approved: 0,
          rejected: 0,
          rejectedOpen: 0,
          recheckCount: 0,
          appealCount: 0,
          earnedLeaves: 0,
        };
        const myAttemptsByCamp = new Map();
        for (const s of mySubs) {
          const d = s.data;
          const st = String(d.status || "");
          if (MP_SUBMITTED_STATUSES.has(st) && d.campaignId) {
            myAttemptsByCamp.set(d.campaignId, (myAttemptsByCamp.get(d.campaignId) || 0) + 1);
          }
          if (st === "APPROVED" || st === "AUTO_APPROVED") {
            workerStats.approved++;
            workerStats.completed++;
            workerStats.earnedLeaves += Number(d.workerLeaves || 0) > 0
              ? Number(d.workerLeaves)
              : Math.max(1, Math.round(Number(d.workerNetUsd || 0) * gw.coinsPerUsd));
          } else if (st === "PENDING" || st === "RECHECK_PENDING" || st === "RESERVED") {
            workerStats.pending++;
            if (st !== "RESERVED") {
              workerStats.pendingLeaves += Number(d.workerLeaves || 0) > 0
                ? Number(d.workerLeaves)
                : Math.max(1, Math.round(Number(d.workerNetUsd || 0) * gw.coinsPerUsd));
            }
          } else if (st === "REJECTED_OPEN") {
            workerStats.rejectedOpen++;
          } else if (st === "FINAL_REJECTED" || st === "CHARGEBACK_APPROVED") {
            workerStats.rejected++;
          } else if (st === "APPEALED") {
            workerStats.pendingLeaves += Number(d.workerLeaves || 0) > 0
              ? Number(d.workerLeaves)
              : Math.max(1, Math.round(Number(d.workerNetUsd || 0) * gw.coinsPerUsd));
          }
          // Count submissions sent for recheck and awaiting advertiser action
          if (st === "RECHECK_PENDING") {
            workerStats.recheckCount++;
          }
          if (st === "APPEALED") workerStats.appealCount++;
        }

        // Hide unsubmitted / expired / cancelled rows from Advertiser completely
        const visibleAdvSubs = advSubs.filter((s) => MP_SUBMITTED_STATUSES.has(String(s.data.status || "")));
        const pendingByCamp = new Map();
        for (const s of visibleAdvSubs) {
          const st = String(s.data.status || "");
          if (st === "PENDING" || st === "RECHECK_PENDING") {
            const cid = String(s.data.campaignId || "");
            pendingByCamp.set(cid, (pendingByCamp.get(cid) || 0) + 1);
          }
        }

        const advStats = {
          activeCampaigns: myCamps.filter((c) => c.data.status === "ACTIVE").length,
          completedCampaigns: myCamps.filter((c) => c.data.status === "COMPLETED").length,
          totalPurchased: Number(wallet.totalPurchasedReferrals || 0),
          approved: visibleAdvSubs.filter((s) => s.data.status === "APPROVED" || s.data.status === "AUTO_APPROVED").length,
          pending: visibleAdvSubs.filter((s) => s.data.status === "PENDING" || s.data.status === "RECHECK_PENDING").length,
          rejected: visibleAdvSubs.filter((s) => s.data.status === "FINAL_REJECTED").length,
        };

        const sortNewest = (arr) =>
          arr.map((x) => ({ id: x.id, ...x.data }))
            .sort((a, b) => String(b.createdAt || "").localeCompare(String(a.createdAt || "")));

        const nowMs = Date.now();
        const campStatusMap = new Map();
        const campDocMap = new Map();
        for (const c of [...activeCamps, ...myCamps]) {
          const exp = Number(c.data.expiresAtMs || 0);
          const eff = (c.data.status === "ACTIVE" && exp > 0 && nowMs > exp) ? "EXPIRED" : String(c.data.status || "ACTIVE");
          campStatusMap.set(c.id, eff);
          campDocMap.set(c.id, c.data);
        }
        const missingIds = [...new Set(
          mySubs
            .filter((s) => s.data.campaignId && !campDocMap.has(s.data.campaignId))
            .map((s) => String(s.data.campaignId))
        )];
        if (missingIds.length > 0) {
          const fetched = await Promise.all(
            missingIds.map((cid) => fsGet(cfg, accessToken, `marketplaceCampaigns/${cid}`).catch(() => null))
          );
          missingIds.forEach((cid, i) => {
            const doc = fetched[i];
            if (!doc) {
              campStatusMap.set(cid, "CANCELLED");
            } else {
              const exp = Number(doc.data.expiresAtMs || 0);
              const eff = (doc.data.status === "ACTIVE" && exp > 0 && nowMs > exp) ? "EXPIRED" : String(doc.data.status || "ACTIVE");
              campStatusMap.set(cid, eff);
              campDocMap.set(cid, doc.data);
            }
          });
        }

        // Hide own campaigns, campaigns at maxPerUser (including rejections/chargebacks), AND full campaigns (availableSlots <= 0)
        const visibleActiveCamps = activeCamps.filter((c) => {
          if (c.data.advertiserId === auth.uid) return false;
          const avail = Number(c.data.totalSlots || 0) - Number(c.data.usedSlots || 0) - Number(c.data.activeReservations || 0);
          if (avail <= 0) return false;
          const maxPer = effectiveMaxPerUser(c.data);
          const attempts = myAttemptsByCamp.get(c.id) || 0;
          return attempts < maxPer;
        });

        // Hide EXPIRED & CANCELLED clutter from Worker history; keep active RESERVED + submitted tasks
        const visibleMySubs = mySubs.filter((s) => {
          const st = String(s.data.status || "");
          if (st === "EXPIRED" || st === "CANCELLED") return false;
          if (st === "RESERVED") {
            const until = Number(s.data.reservedUntilMs || 0);
            return until === 0 || until > nowMs;
          }
          return MP_SUBMITTED_STATUSES.has(st);
        });
        const enrichedMySubs = sortNewest(visibleMySubs).map((s) => {
          const cData = campDocMap.get(s.campaignId) || {};
          const pt = normalizeProofTypes(s.proofTypes || cData.proofTypes, s.proofType || cData.proofType || "SINGLE_IMAGE");
          const isChargebackApproved = String(s.status || "") === "CHARGEBACK_APPROVED";
          const safeSub = isChargebackApproved
            ? s
            : {
                ...s,
                chargebackRequested: false,
                chargebackStatus: "",
                chargebackReason: "",
                chargebackRequestedAtMs: 0,
                chargebackDeadlineMs: 0,
                chargebackDeductedLeaves: 0,
              };
          return {
            ...safeSub,
            campaignStatus: campStatusMap.get(s.campaignId) || String(s.campaignStatus || "ACTIVE"),
            taskUrl: String(s.taskUrl || cData.taskUrl || ""),
            description: String(cData.description || ""),
            instructions: String(cData.instructions || ""),
            videoUrl: String(cData.videoUrl || ""),
            mediaUrls: Array.isArray(cData.mediaUrls) ? cData.mediaUrls : [],
            proofType: pt.proofType,
            proofTypes: pt.proofTypes,
            textProofLabel: String(s.textProofLabel || cData.textProofLabel || ""),
            imageProofLabel: String(s.imageProofLabel || cData.imageProofLabel || ""),
            allowRecheckOnReject: s.allowRecheckOnReject === true,
            finalizedByAdmin: s.finalizedByAdmin === true,
          };
        });
        const enrichedMyCamps = sortNewest(myCamps).map((c) => {
          const pt = normalizeProofTypes(c.proofTypes, c.proofType || "SINGLE_IMAGE");
          return {
            ...c,
            proofType: pt.proofType,
            proofTypes: pt.proofTypes,
            textProofLabel: String(c.textProofLabel || ""),
            imageProofLabel: String(c.imageProofLabel || ""),
            taskUrl: String(c.taskUrl || ""),
            maxPerUser: effectiveMaxPerUser(c),
            minSubmitMinutes: effectiveMinSubmitMinutes(c),
            pendingReviewCount: pendingByCamp.get(c.id) || 0,
          };
        });
        const enrichedActiveCamps = sortNewest(visibleActiveCamps).map((c) => {
          const pt = normalizeProofTypes(c.proofTypes, c.proofType || "SINGLE_IMAGE");
          return {
            ...c,
            proofType: pt.proofType,
            proofTypes: pt.proofTypes,
            textProofLabel: String(c.textProofLabel || ""),
            imageProofLabel: String(c.imageProofLabel || ""),
            taskUrl: String(c.taskUrl || ""),
            maxPerUser: effectiveMaxPerUser(c),
            minSubmitMinutes: effectiveMinSubmitMinutes(c),
            myAttemptCount: myAttemptsByCamp.get(c.id) || 0,
          };
        });

        const userDeposits = sortNewest(deposits).map((dep) => withDepositSessionState(dep, nowMs));
        return jsonResponse({
          ok: true,
          gateways: gw,
          wallet,
          workerStats,
          advStats,
          activeCampaigns: enrichedActiveCamps,
          myCampaigns: enrichedMyCamps,
          mySubmissions: enrichedMySubs,
          advSubmissions: sortNewest(visibleAdvSubs),
          ledger: sortNewest(ledger),
          deposits: userDeposits,
        });
      }

      if (path === "/api/marketplace/campaign/create") {
        const name = String(body.name || "").trim().slice(0, 80);
        const description = String(body.description || "").trim().slice(0, 600);
        const instructions = String(body.instructions || "").trim().slice(0, 2000);
        const taskUrl = body.taskUrl ? safeHttpUrl(body.taskUrl) : "";
        const logoUrl = body.logoUrl ? safeHttpUrl(body.logoUrl) : "";
        const videoUrl = body.videoUrl ? safeHttpUrl(body.videoUrl) : "";
        const mediaUrls = Array.isArray(body.mediaUrls)
          ? body.mediaUrls.map((u) => safeHttpUrl(u)).filter(Boolean).slice(0, 5)
          : [];
        const tags = Array.isArray(body.tags)
          ? [...new Set(body.tags.map((t) => String(t).trim().toUpperCase()).filter((t) => MP_ALLOWED_TAGS.has(t)))].slice(0, 5)
          : ["REFERRAL"];
        const rewardUsd = usdRound(Number(body.rewardUsd));
        const totalSlots = Math.floor(Number(body.totalSlots));
        const budgetUsd = usdRound(rewardUsd * totalSlots);
        const dailyLimit = Math.max(0, Math.floor(Number(body.dailyLimit || 0)));
        const durationDays = Math.max(0, Math.min(365, Math.floor(Number(body.durationDays || 0))));
        const rawCountryMode = String(body.countryMode || "ALL").toUpperCase();
        const countryMode = ["ALL", "INCLUDE", "EXCLUDE"].includes(rawCountryMode) ? rawCountryMode : "ALL";
        const countries = countryMode === "ALL"
          ? []
          : (Array.isArray(body.countries)
              ? [...new Set(body.countries.map((c) => String(c || "").trim().toUpperCase()).filter((c) => /^[A-Z]{2}$/.test(c)))].slice(0, 40)
              : []);
        if (countryMode !== "ALL" && countries.length === 0) {
          return jsonResponse({ error: "Select at least one country or choose All Countries." }, 400);
        }
        const allowedCountries = countryMode === "ALL"
          ? "ALL"
          : (countryMode === "INCLUDE" ? `ONLY: ${countries.join(", ")}` : `EXCEPT: ${countries.join(", ")}`);

        const allowedDeviceSet = new Set(["ANDROID", "IOS", "DESKTOP"]);
        const rawDevices = Array.isArray(body.devices)
          ? [...new Set(body.devices.map((d) => String(d || "").trim().toUpperCase()).filter((d) => allowedDeviceSet.has(d)))]
          : [];
        const fallbackDev = String(body.allowedDevices || "ALL").trim().toUpperCase();
        const devices = rawDevices.length > 0 && rawDevices.length < 3
          ? rawDevices
          : (allowedDeviceSet.has(fallbackDev) ? [fallbackDev] : ["ALL"]);
        const allowedDevices = devices.includes("ALL") ? "ALL" : devices.join(", ");

        const maxPerUserRaw = Number(body.maxPerUser || 0);
        const maxPerUser = Number.isFinite(maxPerUserRaw) && maxPerUserRaw >= 1
          ? Math.min(1000, Math.floor(maxPerUserRaw))
          : (body.allowRepeat ? 99 : 1);
        const allowRepeat = maxPerUser > 1;
        const minSubmitMinutesRaw = Number(body.minSubmitMinutes || 0);
        const minSubmitMinutes = Number.isFinite(minSubmitMinutesRaw) && minSubmitMinutesRaw > 0
          ? Math.min(120, Math.floor(minSubmitMinutesRaw))
          : 0;
        const { proofTypes, proofType } = normalizeProofTypes(body.proofTypes, body.proofType || "SINGLE_IMAGE");
        const needsImageProof = proofTypes.includes("SINGLE_IMAGE") || proofTypes.includes("MULTI_IMAGE");
        const textProofLabel = proofTypes.includes("TEXT") ? String(body.textProofLabel || "").trim().slice(0, 120) : "";
        const imageProofLabel = needsImageProof ? String(body.imageProofLabel || "").trim().slice(0, 120) : "";
        const allowRecheck = false; // Controlled per submission on rejection dialog

        if (name.length < 3) return jsonResponse({ error: "Task name must be at least 3 characters." }, 400);
        if (instructions.length < 5) return jsonResponse({ error: "Task instructions are required." }, 400);
        if (!taskUrl) return jsonResponse({ error: "A valid Task / Referral Link (https://...) is required." }, 400);
        if (proofTypes.includes("TEXT") && textProofLabel.length < 3) {
          return jsonResponse({ error: "Please specify what text proof is required." }, 400);
        }
        if (needsImageProof && imageProofLabel.length < 3) {
          return jsonResponse({ error: "Please specify what screenshot/image proof is required." }, 400);
        }
        if (!Number.isFinite(rewardUsd) || rewardUsd < MP_MIN_REWARD_USD) {
          return jsonResponse({ error: `Minimum reward per task is $${MP_MIN_REWARD_USD.toFixed(2)}.` }, 400);
        }
        if (!Number.isFinite(totalSlots) || totalSlots < 1 || totalSlots > 100000) {
          return jsonResponse({ error: "Total slots must be at least 1." }, 400);
        }
        if (budgetUsd < MP_MIN_BUDGET_USD) {
          return jsonResponse({ error: `Minimum task budget is $${MP_MIN_BUDGET_USD.toFixed(2)} USD.` }, 400);
        }

        const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${auth.uid}`);
        const w = wDoc?.data || defaultAdvWallet(auth.uid);
        if (Number(w.availableUsd || 0) + 0.00001 < budgetUsd) {
          return jsonResponse({ error: `Insufficient Advertiser balance. Need $${budgetUsd.toFixed(2)} USD available.` }, 400);
        }

        const nowMs = Date.now();
        const now = new Date(nowMs);
        const cid = `cmp_${auth.uid.slice(0, 6)}_${nowMs}`;
        const nextAvail = usdRound(Math.max(0, Number(w.availableUsd || 0) - budgetUsd));
        const nextRes = usdRound(Number(w.reservedUsd || 0) + budgetUsd);
        const commissionUsd = usdRound(rewardUsd * MP_COMMISSION_RATE);

        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `advertiserWallets/${auth.uid}`, {
            ...w,
            userId: auth.uid,
            availableUsd: nextAvail,
            reservedUsd: nextRes,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `marketplaceCampaigns/${cid}`, {
            advertiserId: auth.uid,
            name,
            description,
            instructions,
            taskUrl,
            logoUrl,
            videoUrl,
            mediaUrls,
            tags: tags.length > 0 ? tags : ["REFERRAL"],
            rewardUsd,
            commissionUsd,
            workerNetUsd: usdRound(rewardUsd - commissionUsd),
            totalSlots,
            usedSlots: 0,
            activeReservations: 0,
            completedCount: 0,
            approvedCount: 0,
            finalRejectedCount: 0,
            avgApprovalSec: 0,
            budgetUsd,
            dailyLimit,
            todayDate: todayUtcIso(now),
            todayCount: 0,
            countryMode,
            countries,
            allowedCountries,
            devices,
            allowedDevices,
            maxPerUser,
            minSubmitMinutes,
            allowRepeat,
            allowRecheck,
            proofType,
            proofTypes,
            textProofLabel,
            imageProofLabel,
            durationDays,
            expiresAtMs: durationDays > 0 ? nowMs + durationDays * 86_400_000 : 0,
            status: "ACTIVE",
            createdAt: now,
            updatedAt: now,
          }),
          ledgerWrite(cfg, auth.uid, "CAMPAIGN_LOCK", -budgetUsd, {
            campaignId: cid,
            note: `Escrow locked for "${name}" (${totalSlots} slots)`,
            balanceAfterUsd: nextAvail,
          }, now),
        ]);
        return jsonResponse({ ok: true, campaignId: cid, availableUsd: nextAvail, reservedUsd: nextRes });
      }

      if (path === "/api/marketplace/campaign/relaunch") {
        const srcId = String(body.campaignId || "").trim();
        if (!srcId) return jsonResponse({ error: "campaignId required" }, 400);
        const srcDoc = await fsGet(cfg, accessToken, `marketplaceCampaigns/${srcId}`);
        if (!srcDoc) return jsonResponse({ error: "Campaign not found." }, 404);
        const src = srcDoc.data || {};
        if (src.advertiserId !== auth.uid) return jsonResponse({ error: "Not your campaign." }, 403);
        if (src.status !== "CANCELLED" && src.status !== "COMPLETED") {
          return jsonResponse({ error: "Only cancelled or completed campaigns can be relaunched." }, 409);
        }

        // Allow advertiser to edit fields while relaunching (defaulting to previous campaign values)
        const name = (body.name !== undefined ? String(body.name) : String(src.name || "")).trim().slice(0, 80);
        const description = (body.description !== undefined ? String(body.description) : String(src.description || "")).trim().slice(0, 600);
        const instructions = (body.instructions !== undefined ? String(body.instructions) : String(src.instructions || "")).trim().slice(0, 2000);
        const taskUrl = body.taskUrl !== undefined
          ? (body.taskUrl ? safeHttpUrl(body.taskUrl) : "")
          : String(src.taskUrl || "");
        const logoUrl = body.logoUrl !== undefined
          ? (body.logoUrl ? safeHttpUrl(body.logoUrl) : "")
          : String(src.logoUrl || "");
        const videoUrl = body.videoUrl !== undefined
          ? (body.videoUrl ? safeHttpUrl(body.videoUrl) : "")
          : String(src.videoUrl || "");
        const mediaUrls = Array.isArray(body.mediaUrls)
          ? body.mediaUrls.map((u) => safeHttpUrl(u)).filter(Boolean).slice(0, 5)
          : (Array.isArray(src.mediaUrls) ? src.mediaUrls : []);
        const rawTags = Array.isArray(body.tags) ? body.tags : (Array.isArray(src.tags) ? src.tags : ["REFERRAL"]);
        const tags = [...new Set(rawTags.map((t) => String(t).trim().toUpperCase()).filter((t) => MP_ALLOWED_TAGS.has(t)))].slice(0, 5);
        const finalTags = tags.length > 0 ? tags : ["REFERRAL"];

        const rewardUsd = usdRound(Number(body.rewardUsd !== undefined ? body.rewardUsd : src.rewardUsd));
        const totalSlots = Math.floor(Number(body.totalSlots !== undefined ? body.totalSlots : src.totalSlots));
        const budgetUsd = usdRound(rewardUsd * totalSlots);
        const dailyLimit = Math.max(0, Math.floor(Number(body.dailyLimit !== undefined ? body.dailyLimit : (src.dailyLimit || 0))));
        const durDays = Math.max(0, Math.min(365, Math.floor(Number(body.durationDays !== undefined ? body.durationDays : (src.durationDays || 0)))));

        const rawCountryMode = String(body.countryMode !== undefined ? body.countryMode : (src.countryMode || "ALL")).toUpperCase();
        const countryMode = ["ALL", "INCLUDE", "EXCLUDE"].includes(rawCountryMode) ? rawCountryMode : "ALL";
        const srcCountries = Array.isArray(src.countries) ? src.countries : [];
        const countries = countryMode === "ALL"
          ? []
          : (Array.isArray(body.countries) ? body.countries : srcCountries)
              .map((c) => String(c || "").trim().toUpperCase())
              .filter((c) => /^[A-Z]{2}$/.test(c))
              .slice(0, 40);
        if (countryMode !== "ALL" && countries.length === 0) {
          return jsonResponse({ error: "Select at least one country or choose All Countries." }, 400);
        }
        const uniqueCountries = [...new Set(countries)];
        const allowedCountries = countryMode === "ALL"
          ? "ALL"
          : (countryMode === "INCLUDE" ? `ONLY: ${uniqueCountries.join(", ")}` : `EXCEPT: ${uniqueCountries.join(", ")}`);

        const allowedDeviceSet = new Set(["ANDROID", "IOS", "DESKTOP"]);
        const srcDevices = Array.isArray(src.devices) ? src.devices : ["ALL"];
        const rawDevices = [...new Set(
          (Array.isArray(body.devices) ? body.devices : srcDevices)
            .map((d) => String(d || "").trim().toUpperCase())
            .filter((d) => allowedDeviceSet.has(d))
        )];
        const devices = rawDevices.length > 0 && rawDevices.length < 3 ? rawDevices : ["ALL"];
        const allowedDevices = devices.includes("ALL") ? "ALL" : devices.join(", ");

        const maxPerUserRaw = Number(body.maxPerUser !== undefined ? body.maxPerUser : effectiveMaxPerUser(src));
        const maxPerUser = Number.isFinite(maxPerUserRaw) && maxPerUserRaw >= 1
          ? Math.min(1000, Math.floor(maxPerUserRaw))
          : 1;
        const minSubmitMinutesRaw = Number(body.minSubmitMinutes !== undefined ? body.minSubmitMinutes : effectiveMinSubmitMinutes(src));
        const minSubmitMinutes = Number.isFinite(minSubmitMinutesRaw) && minSubmitMinutesRaw > 0
          ? Math.min(120, Math.floor(minSubmitMinutesRaw))
          : 0;
        const pt = normalizeProofTypes(
          body.proofTypes !== undefined ? body.proofTypes : src.proofTypes,
          body.proofType !== undefined ? body.proofType : (src.proofType || "SINGLE_IMAGE")
        );
        const needsImageProof = pt.proofTypes.includes("SINGLE_IMAGE") || pt.proofTypes.includes("MULTI_IMAGE");
        const textProofLabel = pt.proofTypes.includes("TEXT")
          ? String(body.textProofLabel !== undefined ? body.textProofLabel : (src.textProofLabel || "")).trim().slice(0, 120)
          : "";
        const imageProofLabel = needsImageProof
          ? String(body.imageProofLabel !== undefined ? body.imageProofLabel : (src.imageProofLabel || "")).trim().slice(0, 120)
          : "";

        if (name.length < 3) return jsonResponse({ error: "Task name must be at least 3 characters." }, 400);
        if (instructions.length < 5) return jsonResponse({ error: "Task instructions are required." }, 400);
        if (!taskUrl) return jsonResponse({ error: "A valid Task / Referral Link (https://...) is required." }, 400);
        if (pt.proofTypes.includes("TEXT") && textProofLabel.length < 3) {
          return jsonResponse({ error: "Please specify what text proof is required." }, 400);
        }
        if (needsImageProof && imageProofLabel.length < 3) {
          return jsonResponse({ error: "Please specify what screenshot/image proof is required." }, 400);
        }
        if (!Number.isFinite(rewardUsd) || rewardUsd < MP_MIN_REWARD_USD) {
          return jsonResponse({ error: `Minimum reward per task is $${MP_MIN_REWARD_USD.toFixed(2)}.` }, 400);
        }
        if (!Number.isFinite(totalSlots) || totalSlots < 1 || totalSlots > 100000) {
          return jsonResponse({ error: "Total slots must be at least 1." }, 400);
        }
        if (budgetUsd < MP_MIN_BUDGET_USD) {
          return jsonResponse({ error: `Minimum task budget is $${MP_MIN_BUDGET_USD.toFixed(2)} USD.` }, 400);
        }

        const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${auth.uid}`);
        const w = wDoc?.data || defaultAdvWallet(auth.uid);
        if (Number(w.availableUsd || 0) + 0.00001 < budgetUsd) {
          return jsonResponse({ error: `Insufficient Advertiser balance. Need $${budgetUsd.toFixed(2)} USD available.` }, 400);
        }
        const nowMs = Date.now();
        const now = new Date(nowMs);
        const newCid = `cmp_${auth.uid.slice(0, 6)}_${nowMs}`;
        const nextAvail = usdRound(Math.max(0, Number(w.availableUsd || 0) - budgetUsd));
        const nextRes = usdRound(Number(w.reservedUsd || 0) + budgetUsd);
        const commissionUsd = usdRound(rewardUsd * MP_COMMISSION_RATE);
        const workerNetUsd = usdRound(rewardUsd - commissionUsd);
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `advertiserWallets/${auth.uid}`, {
            ...w,
            userId: auth.uid,
            availableUsd: nextAvail,
            reservedUsd: nextRes,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `marketplaceCampaigns/${newCid}`, {
            advertiserId: auth.uid,
            name,
            description,
            instructions,
            taskUrl,
            logoUrl,
            videoUrl,
            mediaUrls,
            tags: finalTags,
            rewardUsd,
            commissionUsd,
            workerNetUsd,
            totalSlots,
            usedSlots: 0,
            activeReservations: 0,
            completedCount: 0,
            approvedCount: 0,
            finalRejectedCount: 0,
            avgApprovalSec: 0,
            budgetUsd,
            dailyLimit,
            todayDate: todayUtcIso(now),
            todayCount: 0,
            countryMode,
            countries: uniqueCountries,
            allowedCountries,
            devices,
            allowedDevices,
            maxPerUser,
            minSubmitMinutes,
            allowRepeat: maxPerUser > 1,
            allowRecheck: false,
            proofType: pt.proofType,
            proofTypes: pt.proofTypes,
            textProofLabel,
            imageProofLabel,
            durationDays: durDays,
            expiresAtMs: durDays > 0 ? nowMs + durDays * 86_400_000 : 0,
            relaunchedFromId: srcId,
            status: "ACTIVE",
            createdAt: now,
            updatedAt: now,
          }),
          ledgerWrite(cfg, auth.uid, "CAMPAIGN_LOCK", -budgetUsd, {
            campaignId: newCid,
            note: `Relaunched "${name || "task"}" (${totalSlots} slots)`,
            balanceAfterUsd: nextAvail,
          }, now),
        ]);
        return jsonResponse({ ok: true, campaignId: newCid, availableUsd: nextAvail, reservedUsd: nextRes });
      }

      if (path === "/api/marketplace/campaign/action") {
        const cid = String(body.campaignId || "").trim();
        const act = String(body.action || "").toUpperCase(); // PAUSE | RESUME | CANCEL
        if (!cid || !["PAUSE", "RESUME", "CANCEL"].includes(act)) {
          return jsonResponse({ error: "Invalid campaign action." }, 400);
        }
        const cDoc = await fsGet(cfg, accessToken, `marketplaceCampaigns/${cid}`);
        if (!cDoc) return jsonResponse({ error: "Campaign not found." }, 404);
        const c = cDoc.data;
        if (c.advertiserId !== auth.uid) return jsonResponse({ error: "Not your campaign." }, 403);
        const now = new Date();
        if (act === "PAUSE" || act === "RESUME") {
          if (c.status === "CANCELLED" || c.status === "COMPLETED") {
            return jsonResponse({ error: "Campaign already ended." }, 400);
          }
          await fsCommit(cfg, accessToken, [
            fsUpdateWrite(cfg, `marketplaceCampaigns/${cid}`, {
              status: act === "PAUSE" ? "PAUSED" : "ACTIVE",
              updatedAt: now,
            }, cDoc.updateTime),
          ]);
          return jsonResponse({ ok: true, status: act === "PAUSE" ? "PAUSED" : "ACTIVE" });
        }
        // CANCEL -> refund unreserved, unused slots immediately
        if (c.status === "CANCELLED" || c.status === "COMPLETED") {
          return jsonResponse({ error: "Campaign already closed." }, 400);
        }
        const unusedSlots = Math.max(0, Number(c.totalSlots || 0) - Number(c.usedSlots || 0) - Number(c.activeReservations || 0));
        const refundUsd = usdRound(unusedSlots * Number(c.rewardUsd || 0));
        const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${auth.uid}`);
        const w = wDoc?.data || defaultAdvWallet(auth.uid);
        const nextAvail = usdRound(Number(w.availableUsd || 0) + refundUsd);
        const nextRes = usdRound(Math.max(0, Number(w.reservedUsd || 0) - refundUsd));
        const writes = [
          fsUpdateWrite(cfg, `marketplaceCampaigns/${cid}`, { status: "CANCELLED", updatedAt: now }, cDoc.updateTime),
          fsSetWrite(cfg, `advertiserWallets/${auth.uid}`, {
            ...w,
            userId: auth.uid,
            availableUsd: nextAvail,
            reservedUsd: nextRes,
            updatedAt: now,
          }),
        ];
        if (refundUsd > 0) {
          writes.push(ledgerWrite(cfg, auth.uid, "CAMPAIGN_REFUND", refundUsd, {
            campaignId: cid,
            note: `Refunded ${unusedSlots} unused slot(s) on cancel`,
            balanceAfterUsd: nextAvail,
          }, now));
        }
        await fsCommit(cfg, accessToken, writes);
        return jsonResponse({ ok: true, status: "CANCELLED", refundUsd });
      }

      if (path === "/api/marketplace/task/reserve") {
        const cid = String(body.campaignId || "").trim();
        if (!cid) return jsonResponse({ error: "campaignId required" }, 400);
        const cDoc = await fsGet(cfg, accessToken, `marketplaceCampaigns/${cid}`);
        if (!cDoc) return jsonResponse({ error: "Campaign not found." }, 404);
        const c = cDoc.data;
        if (c.advertiserId === auth.uid) {
          return jsonResponse({ error: "You cannot complete your own campaign." }, 403);
        }
        const blockDoc = await fsGet(cfg, accessToken, `marketplaceBlocks/${c.advertiserId}_${auth.uid}`);
        if (blockDoc) {
          return jsonResponse({ error: "You are blocked from this advertiser's campaigns." }, 403);
        }
        const nowMs = Date.now();
        const now = new Date(nowMs);
        if (c.status !== "ACTIVE") return jsonResponse({ error: "Campaign is not active." }, 400);
        if (Number(c.expiresAtMs || 0) > 0 && nowMs > Number(c.expiresAtMs)) {
          return jsonResponse({ error: "Campaign has expired." }, 400);
        }
        const today = todayUtcIso(now);
        const todayCnt = c.todayDate === today ? Number(c.todayCount || 0) : 0;
        if (Number(c.dailyLimit || 0) > 0 && todayCnt >= Number(c.dailyLimit)) {
          return jsonResponse({ error: "Daily limit reached for this campaign." }, 429);
        }
        const avail = Number(c.totalSlots || 0) - Number(c.usedSlots || 0) - Number(c.activeReservations || 0);
        if (avail <= 0) return jsonResponse({ error: "No slots available right now." }, 409);

        // Enforce single active started task per worker across all campaigns
        const activeWorkerSubs = await fsQuery(cfg, accessToken, "marketplaceSubmissions", [
          fieldFilterEq("workerId", auth.uid),
          fieldFilterEq("status", "RESERVED"),
        ], 10);
        const otherActive = activeWorkerSubs.find((s) =>
          (Number(s.data.reservedUntilMs || 0) === 0 || Number(s.data.reservedUntilMs) > nowMs)
        );
        if (otherActive) {
          if (otherActive.data.campaignId === cid) {
            return jsonResponse({ ok: true, submission: { id: otherActive.id, ...otherActive.data, campaignStatus: "ACTIVE" } });
          }
          return jsonResponse({ error: "You already have an active started task. Submit or cancel it first." }, 409);
        }

        const existing = await fsQuery(cfg, accessToken, "marketplaceSubmissions", [
          fieldFilterEq("campaignId", cid),
          fieldFilterEq("workerId", auth.uid),
        ], 50);
        // Count ALL submitted attempts including rejected/final-rejected against maxPerUser!
        const maxPer = effectiveMaxPerUser(c);
        const attemptCount = existing.filter((s) => MP_SUBMITTED_STATUSES.has(String(s.data.status || ""))).length;
        if (attemptCount >= maxPer) {
          return jsonResponse({ error: `You have reached the maximum limit (${maxPer}) for this task.` }, 409);
        }

        // Starting a task does NOT reserve a slot — slot is taken only upon Submit.
        const sid = `sub_${cid.slice(-6)}_${auth.uid.slice(0, 6)}_${nowMs}`;
        const minSubmitMinutes = effectiveMinSubmitMinutes(c);
        const submitUnlockAtMs = minSubmitMinutes > 0 ? (nowMs + minSubmitMinutes * 60_000) : 0;
        const reservedUntilMs = Math.max(nowMs + MP_RESERVE_MS, submitUnlockAtMs + 3600_000);
        const workerUserDoc = await fsGet(cfg, accessToken, `users/${auth.uid}`).catch(() => null);
        const pt = normalizeProofTypes(c.proofTypes, c.proofType || "SINGLE_IMAGE");
        const subObj = {
          campaignId: cid,
          campaignName: String(c.name || ""),
          campaignLogoUrl: String(c.logoUrl || ""),
          campaignStatus: String(c.status || "ACTIVE"),
          taskUrl: String(c.taskUrl || ""),
          slotReserved: false,
          advertiserId: c.advertiserId,
          workerId: auth.uid,
          workerName: String(workerUserDoc?.data?.displayName || "Worker").slice(0, 80),
          workerEmail: auth.email || "",
          status: "RESERVED",
          proofType: pt.proofType,
          proofTypes: pt.proofTypes,
          textProofLabel: String(c.textProofLabel || ""),
          imageProofLabel: String(c.imageProofLabel || ""),
          allowRecheck: false,
          allowRecheckOnReject: false,
          proofText: "",
          proofImageUrls: [],
          videoProofUrl: "",
          proofHash: "",
          deviceFingerprint: String(body.deviceFingerprint || "").slice(0, 128),
          rewardUsd: usdRound(c.rewardUsd),
          commissionUsd: usdRound(c.commissionUsd || Number(c.rewardUsd) * MP_COMMISSION_RATE),
          workerNetUsd: usdRound(c.workerNetUsd || Number(c.rewardUsd) * (1 - MP_COMMISSION_RATE)),
          workerLeaves: 0,
          rejectReason: "",
          rejectNote: "",
          recheckUsed: false,
          finalizedByAdmin: false,
          referralPending: false,
          referralPaid: false,
          referralEligibleAtMs: 0,
          minSubmitMinutes,
          startedAtMs: nowMs,
          submitUnlockAtMs,
          reservedUntilMs,
          reviewDeadlineMs: 0,
          disputeDeadlineMs: 0,
          chargebackDeadlineMs: 0,
          chargebackRequested: false,
          chargebackStatus: "",
          submittedAtMs: 0,
          decidedAtMs: 0,
          createdAt: now,
          updatedAt: now,
        };
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `marketplaceSubmissions/${sid}`, subObj),
        ]);
        return jsonResponse({
          ok: true,
          submission: {
            id: sid,
            ...subObj,
            description: String(c.description || ""),
            instructions: String(c.instructions || ""),
            videoUrl: String(c.videoUrl || ""),
            mediaUrls: Array.isArray(c.mediaUrls) ? c.mediaUrls : [],
          },
        });
      }

      if (path === "/api/marketplace/task/cancel") {
        const sid = String(body.submissionId || "").trim();
        if (!sid) return jsonResponse({ error: "submissionId required" }, 400);
        const sDoc = await fsGet(cfg, accessToken, `marketplaceSubmissions/${sid}`);
        if (!sDoc) return jsonResponse({ error: "Submission not found." }, 404);
        const s = sDoc.data;
        if (s.workerId !== auth.uid) return jsonResponse({ error: "Forbidden." }, 403);
        if (s.status !== "RESERVED") {
          return jsonResponse({ error: "Only started tasks that are not yet submitted can be cancelled." }, 409);
        }
        const now = new Date();
        const writes = [
          fsUpdateWrite(cfg, sDoc.path, {
            status: "CANCELLED",
            slotReserved: false,
            updatedAt: now,
          }, sDoc.updateTime),
        ];
        if (s.slotReserved !== false) {
          const cDoc = await fsGet(cfg, accessToken, `marketplaceCampaigns/${s.campaignId}`).catch(() => null);
          if (cDoc) {
            writes.push(fsUpdateWrite(cfg, `marketplaceCampaigns/${s.campaignId}`, {
              activeReservations: Math.max(0, Number(cDoc.data.activeReservations || 0) - 1),
              updatedAt: now,
            }, cDoc.updateTime));
          }
        }
        await fsCommit(cfg, accessToken, writes);
        return jsonResponse({ ok: true, status: "CANCELLED" });
      }

      if (path === "/api/marketplace/task/submit") {
        const sid = String(body.submissionId || "").trim();
        if (!sid) return jsonResponse({ error: "submissionId required" }, 400);
        const sDoc = await fsGet(cfg, accessToken, `marketplaceSubmissions/${sid}`);
        if (!sDoc) return jsonResponse({ error: "Submission not found." }, 404);
        const s = sDoc.data;
        if (s.workerId !== auth.uid) return jsonResponse({ error: "Forbidden." }, 403);
        const nowMs = Date.now();
        const now = new Date(nowMs);
        if (s.status !== "RESERVED") return jsonResponse({ error: "Task already submitted or closed." }, 400);
        if (Number(s.reservedUntilMs || 0) > 0 && nowMs > Number(s.reservedUntilMs)) {
          return jsonResponse({ error: "Task window expired. Please cancel and start again." }, 409);
        }

        const cDoc = await fsGet(cfg, accessToken, `marketplaceCampaigns/${s.campaignId}`);
        if (!cDoc) return jsonResponse({ error: "Campaign no longer exists. Please cancel this task." }, 404);
        const c = cDoc.data;
        if (c.status !== "ACTIVE") {
          return jsonResponse({ error: `Campaign is ${String(c.status || "closed").toLowerCase()}. Submission is disabled — please cancel this task.` }, 409);
        }
        if (Number(c.expiresAtMs || 0) > 0 && nowMs > Number(c.expiresAtMs)) {
          return jsonResponse({ error: "Task has expired. Submission is closed — please cancel this task." }, 409);
        }
        // Enforce advertiser-configured minimum wait time after Start before submitting proof
        const unlockAtMs = Number(s.submitUnlockAtMs || 0)
          || (Number(s.startedAtMs || 0) > 0 && effectiveMinSubmitMinutes(c) > 0
              ? Number(s.startedAtMs) + effectiveMinSubmitMinutes(c) * 60_000
              : 0);
        if (unlockAtMs > nowMs) {
          const waitSec = Math.ceil((unlockAtMs - nowMs) / 1000);
          return jsonResponse({ error: `Please wait ${waitSec}s before submitting proof.` }, 400);
        }

        const proofText = String(body.proofText || "").trim().slice(0, 1500);
        const proofImageUrls = Array.isArray(body.proofImageUrls)
          ? body.proofImageUrls.map((u) => safeHttpUrl(u)).filter(Boolean).slice(0, 5)
          : [];
        const videoProofUrl = body.videoProofUrl ? safeHttpUrl(body.videoProofUrl) : "";
        const deviceFp = String(body.deviceFingerprint || s.deviceFingerprint || "").trim().slice(0, 128);
        const reqProofs = normalizeProofTypes(s.proofTypes || c.proofTypes, s.proofType || c.proofType || "SINGLE_IMAGE").proofTypes;

        if (reqProofs.includes("TEXT") && proofText.length < 3) {
          return jsonResponse({ error: "Please enter proof text." }, 400);
        }
        if ((reqProofs.includes("SINGLE_IMAGE") || reqProofs.includes("MULTI_IMAGE")) && proofImageUrls.length < 1) {
          return jsonResponse({ error: "Please attach at least 1 screenshot proof." }, 400);
        }
        if (reqProofs.includes("VIDEO_LINK") && !videoProofUrl) {
          return jsonResponse({ error: "Please provide a valid video proof URL." }, 400);
        }

        const proofHash = await sha256Hex(`${proofText.toLowerCase()}|${proofImageUrls.slice().sort().join(",")}|${videoProofUrl.toLowerCase()}`);
        const dupProofs = await fsQuery(cfg, accessToken, "marketplaceSubmissions", [
          fieldFilterEq("campaignId", s.campaignId),
          fieldFilterEq("proofHash", proofHash),
        ], 3);
        if (dupProofs.some((d) => d.id !== sid && d.data.status !== "EXPIRED" && d.data.status !== "CANCELLED")) {
          return jsonResponse({ error: "Duplicate proof detected for this task." }, 409);
        }

        const today = todayUtcIso(now);
        const todayCnt = c.todayDate === today ? Number(c.todayCount || 0) : 0;
        if (Number(c.dailyLimit || 0) > 0 && todayCnt >= Number(c.dailyLimit)) {
          return jsonResponse({ error: "Daily limit reached for this task. Please cancel this task." }, 429);
        }
        const wasLegacyReserved = s.slotReserved !== false;
        if (!wasLegacyReserved) {
          const avail = Number(c.totalSlots || 0) - Number(c.usedSlots || 0) - Number(c.activeReservations || 0);
          if (avail <= 0) {
            return jsonResponse({ error: "All slots are now full. Please cancel this task." }, 409);
          }
        }
        const nextTodayCnt = todayCnt + 1;
        const campPatch = {
          usedSlots: Number(c.usedSlots || 0) + 1,
          todayDate: today,
          todayCount: nextTodayCnt,
          updatedAt: now,
        };
        if (wasLegacyReserved) {
          campPatch.activeReservations = Math.max(0, Number(c.activeReservations || 0) - 1);
        }

        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, sDoc.path, {
            status: "PENDING",
            slotReserved: true,
            campaignStatus: String(c.status || "ACTIVE"),
            proofText,
            proofImageUrls,
            videoProofUrl,
            proofHash,
            deviceFingerprint: deviceFp,
            submittedAtMs: nowMs,
            reviewDeadlineMs: nowMs + MP_AUTO_APPROVE_MS,
            updatedAt: now,
          }, sDoc.updateTime),
          fsUpdateWrite(cfg, `marketplaceCampaigns/${s.campaignId}`, campPatch, cDoc.updateTime),
        ]);
        // Notify Advertiser of new proof submission
        await notifyMarketplaceUser(cfg, accessToken, {
          uid: s.advertiserId,
          notifId: `n_mp_sub_${nowMs}`,
          title: "New Task Submission",
          body: `${s.workerName || "A worker"} submitted proof for "${c.name || "your task"}". Review within 48h.`,
          targetScreen: "ADVERTISER_DASHBOARD",
          targetId: sid,
          now,
        });
        return jsonResponse({ ok: true, status: "PENDING", reviewDeadlineMs: nowMs + MP_AUTO_APPROVE_MS });
      }

      if (path === "/api/marketplace/submission/review") {
        const sid = String(body.submissionId || "").trim();
        const decision = String(body.decision || "").toUpperCase(); // APPROVE | REJECT
        if (!sid || !["APPROVE", "REJECT"].includes(decision)) {
          return jsonResponse({ error: "Invalid review request." }, 400);
        }
        const [appCfgDoc, sDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `marketplaceSubmissions/${sid}`),
        ]);
        if (!sDoc) return jsonResponse({ error: "Submission not found." }, 404);
        const s = sDoc.data;
        if (s.advertiserId !== auth.uid) return jsonResponse({ error: "Not authorized to review this submission." }, 403);
        if (s.status !== "PENDING" && s.status !== "RECHECK_PENDING") {
          return jsonResponse({ error: "Submission is not awaiting review." }, 409);
        }
        if (decision === "APPROVE") {
          const out = await approveSubmissionAtomic(cfg, accessToken, sDoc, appCfgDoc?.data || {}, false, false);
          return jsonResponse(out);
        }
        // REJECT -> hold funds in Frozen for 24h; advertiser chooses whether to allow 1x Recheck
        const reason = String(body.rejectReason || "Proof invalid").trim().slice(0, 100);
        const note = String(body.rejectNote || "").trim().slice(0, 400);
        if (note.length < 10) {
          return jsonResponse({ error: "Please provide a full rejection reason (minimum 10 characters)." }, 400);
        }
        const allowRecheckOnReject = !s.recheckUsed && Boolean(body.allowRecheckOnReject);
        const nowMs = Date.now();
        const now = new Date(nowMs);
        const rewardUsd = usdRound(s.rewardUsd || 0);
        const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${auth.uid}`);
        const w = wDoc?.data || defaultAdvWallet(auth.uid);
        const nextRes = usdRound(Math.max(0, Number(w.reservedUsd || 0) - rewardUsd));
        const nextFrozen = usdRound(Number(w.frozenUsd || 0) + rewardUsd);
        const disputeDeadlineMs = nowMs + MP_DISPUTE_WINDOW_MS;

        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, sDoc.path, {
            status: "REJECTED_OPEN",
            rejectReason: reason,
            rejectNote: note,
            allowRecheckOnReject,
            disputeDeadlineMs,
            decidedAtMs: nowMs,
            updatedAt: now,
          }, sDoc.updateTime),
          fsSetWrite(cfg, `advertiserWallets/${auth.uid}`, {
            ...w,
            userId: auth.uid,
            reservedUsd: nextRes,
            frozenUsd: nextFrozen,
            updatedAt: now,
          }),
          ledgerWrite(cfg, auth.uid, "FREEZE_HOLD", rewardUsd, {
            campaignId: s.campaignId,
            submissionId: sid,
            note: `24h freeze after rejection (${reason})`,
            balanceAfterUsd: Number(w.availableUsd || 0),
          }, now),
        ]);
        await closeOpenRecheckDisputes(cfg, accessToken, sid, "ADVERTISER_REJECTED_AGAIN", now);
        await notifyMarketplaceUser(cfg, accessToken, {
          uid: s.workerId,
          notifId: `n_mp_rej_${nowMs}`,
          title: "Submission Rejected",
          body: allowRecheckOnReject
            ? `"${s.campaignName || "Task"}" rejected (${reason}). You have 24h to request a 1x Recheck.`
            : `"${s.campaignName || "Task"}" rejected (${reason}). You have 24h to Appeal to Admin.`,
          targetId: sid,
          now,
        });
        return jsonResponse({ ok: true, status: "REJECTED_OPEN", disputeDeadlineMs, allowRecheckOnReject });
      }

      if (path === "/api/marketplace/submission/dispute") {
        const sid = String(body.submissionId || "").trim();
        const dtype = String(body.type || "").toUpperCase(); // RECHECK | APPEAL
        if (!sid || !["RECHECK", "APPEAL"].includes(dtype)) {
          return jsonResponse({ error: "Invalid dispute type." }, 400);
        }
        const sDoc = await fsGet(cfg, accessToken, `marketplaceSubmissions/${sid}`);
        if (!sDoc) return jsonResponse({ error: "Submission not found." }, 404);
        const s = sDoc.data;
        if (s.workerId !== auth.uid) return jsonResponse({ error: "Forbidden." }, 403);
        const nowMs = Date.now();
        const now = new Date(nowMs);
        if (s.status !== "REJECTED_OPEN") return jsonResponse({ error: "Only rejected submissions can be disputed." }, 409);
        if (Number(s.disputeDeadlineMs || 0) > 0 && nowMs > Number(s.disputeDeadlineMs)) {
          return jsonResponse({ error: "24-hour dispute window has expired." }, 409);
        }
        const canRecheck = s.allowRecheckOnReject === true && !s.recheckUsed;
        const note = String(body.note || "").trim().slice(0, 800);
        const newProofUrls = Array.isArray(body.newProofUrls)
          ? body.newProofUrls.map((u) => safeHttpUrl(u)).filter(Boolean).slice(0, 5)
          : [];
        const dispId = `dsp_${sid.slice(-8)}_${nowMs}`;

        if (dtype === "RECHECK") {
          if (!canRecheck) {
            return jsonResponse({
              error: s.recheckUsed
                ? "Recheck can only be used once. Please Appeal to Admin."
                : "Advertiser did not allow recheck on this rejection. Please Appeal to Admin.",
            }, 400);
          }
          const rewardUsd = usdRound(s.rewardUsd || 0);
          const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${s.advertiserId}`);
          const w = wDoc?.data || defaultAdvWallet(s.advertiserId);
          await fsCommit(cfg, accessToken, [
            fsUpdateWrite(cfg, sDoc.path, {
              status: "RECHECK_PENDING",
              recheckUsed: true,
              proofText: note ? `${s.proofText}\n[Recheck Note]: ${note}` : s.proofText,
              proofImageUrls: newProofUrls.length > 0 ? newProofUrls : s.proofImageUrls,
              reviewDeadlineMs: nowMs + MP_AUTO_APPROVE_MS,
              updatedAt: now,
            }, sDoc.updateTime),
            fsSetWrite(cfg, `advertiserWallets/${s.advertiserId}`, {
              ...w,
              userId: s.advertiserId,
              frozenUsd: usdRound(Math.max(0, Number(w.frozenUsd || 0) - rewardUsd)),
              reservedUsd: usdRound(Number(w.reservedUsd || 0) + rewardUsd),
              updatedAt: now,
            }),
            fsSetWrite(cfg, `marketplaceDisputes/${dispId}`, {
              submissionId: sid,
              campaignId: s.campaignId,
              workerId: auth.uid,
              advertiserId: s.advertiserId,
              type: "RECHECK",
              workerNote: note,
              newProofUrls,
              status: "OPEN",
              lockedFinal: false,
              createdAt: now,
              updatedAt: now,
            }),
          ]);
          await notifyMarketplaceUser(cfg, accessToken, {
            uid: s.advertiserId,
            notifId: `n_mp_rch_${nowMs}`,
            title: "Worker Requested Recheck",
            body: `${s.workerName || "Worker"} requested a recheck on "${s.campaignName || "your task"}".`,
            targetScreen: "ADVERTISER_DASHBOARD",
            targetId: sid,
            now,
          });
          return jsonResponse({ ok: true, status: "RECHECK_PENDING" });
        }

        // APPEAL -> escalates directly to Admin (only when recheck is disabled or already used)
        if (canRecheck) {
          return jsonResponse({ error: "Please use your 1x Recheck option before appealing to Admin." }, 400);
        }
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, sDoc.path, { status: "APPEALED", updatedAt: now }, sDoc.updateTime),
          fsSetWrite(cfg, `marketplaceDisputes/${dispId}`, {
            submissionId: sid,
            campaignId: s.campaignId,
            workerId: auth.uid,
            advertiserId: s.advertiserId,
            type: "APPEAL",
            workerNote: note,
            newProofUrls,
            status: "OPEN",
            lockedFinal: false,
            createdAt: now,
            updatedAt: now,
          }),
        ]);
        await notifyMarketplaceUser(cfg, accessToken, {
          uid: s.advertiserId,
          notifId: `n_mp_apl_${nowMs}`,
          title: "Admin Appeal Filed",
          body: `${s.workerName || "Worker"} appealed the rejection on "${s.campaignName || "your task"}".`,
          targetScreen: "ADVERTISER_DASHBOARD",
          targetId: sid,
          now,
        });
        return jsonResponse({ ok: true, status: "APPEALED", disputeId: dispId });
      }

      if (path === "/api/marketplace/submission/chargeback") {
        const sid = String(body.submissionId || "").trim();
        const reason = String(body.reason || "").trim().slice(0, 500);
        if (!sid) return jsonResponse({ error: "submissionId required" }, 400);
        if (reason.length < 5) return jsonResponse({ error: "Please provide a clear reason (min 5 chars)." }, 400);
        const sDoc = await fsGet(cfg, accessToken, `marketplaceSubmissions/${sid}`);
        if (!sDoc) return jsonResponse({ error: "Submission not found." }, 404);
        const s = sDoc.data;
        if (s.advertiserId !== auth.uid) return jsonResponse({ error: "Not authorized." }, 403);
        if (s.status !== "APPROVED" && s.status !== "AUTO_APPROVED") {
          return jsonResponse({ error: "Chargeback is only available for approved submissions." }, 409);
        }
        if (s.finalizedByAdmin) {
          return jsonResponse({ error: "This decision was finalized by Admin and cannot be charged back." }, 409);
        }
        if (s.chargebackRequested) {
          return jsonResponse({ error: "Chargeback request already submitted." }, 409);
        }
        const nowMs = Date.now();
        const deadlineMs = Number(s.chargebackDeadlineMs || 0)
          || (Number(s.decidedAtMs || 0) > 0 ? Number(s.decidedAtMs) + MP_DISPUTE_WINDOW_MS : 0);
        if (deadlineMs > 0 && nowMs > deadlineMs) {
          return jsonResponse({ error: "The 24-hour chargeback window has expired." }, 409);
        }
        const now = new Date(nowMs);
        const dispId = `cb_${sid.slice(-8)}_${nowMs}`;
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, sDoc.path, {
            chargebackRequested: true,
            chargebackStatus: "OPEN",
            chargebackReason: reason,
            chargebackRequestedAtMs: nowMs,
            updatedAt: now,
          }, sDoc.updateTime),
          fsSetWrite(cfg, `marketplaceDisputes/${dispId}`, {
            submissionId: sid,
            campaignId: s.campaignId,
            workerId: s.workerId,
            advertiserId: auth.uid,
            type: "CHARGEBACK",
            advertiserReason: reason,
            workerLeaves: Number(s.workerLeaves || 0),
            rewardUsd: usdRound(s.rewardUsd || 0),
            status: "OPEN",
            lockedFinal: false,
            createdAt: now,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `ownerNotifications/oa_cb_${nowMs}`, {
            title: "New Chargeback Request",
            body: `Chargeback opened for "${s.campaignName || "task"}" ($${usdRound(s.rewardUsd || 0).toFixed(2)}).`,
            category: "GENERAL",
            read: false,
            targetScreen: "ADMIN_MARKETPLACE",
            targetId: dispId,
            createdAt: now,
          }),
        ]);
        // Only notify the advertiser (do NOT push/notify worker on chargeback request)
        await notifyMarketplaceUser(cfg, accessToken, {
          uid: auth.uid,
          notifId: `n_mp_cb_a_${nowMs}`,
          title: "Chargeback Request Sent",
          body: `Your chargeback request for "${s.campaignName || "your task"}" is under Admin review.`,
          targetScreen: "ADVERTISER_DASHBOARD",
          targetId: sid,
          now,
        }).catch(() => {});
        return jsonResponse({ ok: true, status: "CHARGEBACK_OPEN", disputeId: dispId });
      }

      if (path === "/api/marketplace/block-user") {
        const workerId = String(body.workerId || "").trim();
        if (!workerId || workerId === auth.uid) return jsonResponse({ error: "Invalid workerId." }, 400);
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `marketplaceBlocks/${auth.uid}_${workerId}`, {
            advertiserId: auth.uid,
            workerId,
            reason: String(body.reason || "Blocked by advertiser").slice(0, 200),
            createdAt: new Date(),
          }),
        ]);
        return jsonResponse({ ok: true });
      }

      if (path === "/api/marketplace/report") {
        const targetType = String(body.targetType || "CAMPAIGN").toUpperCase();
        const targetId = String(body.targetId || "").trim();
        const reason = String(body.reason || "").trim().slice(0, 400);
        if (!targetId || reason.length < 3) return jsonResponse({ error: "Target and reason are required." }, 400);
        const rid = `rpt_${auth.uid.slice(0, 6)}_${Date.now()}`;
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `marketplaceReports/${rid}`, {
            reporterId: auth.uid,
            targetType: targetType === "USER" ? "USER" : "CAMPAIGN",
            targetId,
            reason,
            status: "OPEN",
            createdAt: new Date(),
          }),
        ]);
        return jsonResponse({ ok: true, reportId: rid });
      }

      // ================================================================
      // ADMIN MARKETPLACE ANALYTICS & CONTROLS (OWNER ONLY)
      // ================================================================
      if (path === "/api/admin/marketplace/overview") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        await reconcileMarketplace(cfg, accessToken, appCfg).catch(() => {});

        const [wallets, camps, subs, disputes, deposits, reports] = await Promise.all([
          fsQuery(cfg, accessToken, "advertiserWallets", [], 300),
          fsQuery(cfg, accessToken, "marketplaceCampaigns", [], 300),
          fsQuery(cfg, accessToken, "marketplaceSubmissions", [], 500),
          fsQuery(cfg, accessToken, "marketplaceDisputes", [], 200),
          fsQuery(cfg, accessToken, "marketplaceDeposits", [], 200),
          fsQuery(cfg, accessToken, "marketplaceReports", [], 150),
        ]);

        const walletTotals = {
          advertiserCount: wallets.length,
          totalAvailableUsd: 0,
          totalReservedUsd: 0,
          totalFrozenUsd: 0,
          totalSpentUsd: 0,
          totalDepositedUsd: 0,
          totalCommissionUsd: 0,
          totalPurchasedReferrals: 0,
        };
        for (const w of wallets) {
          const d = w.data || {};
          walletTotals.totalAvailableUsd = usdRound(walletTotals.totalAvailableUsd + Number(d.availableUsd || 0));
          walletTotals.totalReservedUsd = usdRound(walletTotals.totalReservedUsd + Number(d.reservedUsd || 0));
          walletTotals.totalFrozenUsd = usdRound(walletTotals.totalFrozenUsd + Number(d.frozenUsd || 0));
          walletTotals.totalSpentUsd = usdRound(walletTotals.totalSpentUsd + Number(d.spentUsd || 0));
          walletTotals.totalDepositedUsd = usdRound(walletTotals.totalDepositedUsd + Number(d.totalDepositedUsd || 0));
          walletTotals.totalPurchasedReferrals += Number(d.totalPurchasedReferrals || 0);
        }

        const campaignCounts = { active: 0, paused: 0, completed: 0, cancelled: 0, total: camps.length };
        const campById = new Map();
        for (const c of camps) {
          campById.set(c.id, c.data || {});
          const st = String(c.data?.status || "").toUpperCase();
          if (st === "ACTIVE") campaignCounts.active++;
          else if (st === "PAUSED") campaignCounts.paused++;
          else if (st === "COMPLETED") campaignCounts.completed++;
          else if (st === "CANCELLED") campaignCounts.cancelled++;
        }

        const submissionCounts = {
          approved: 0,
          autoApproved: 0,
          pending: 0,
          recheckPending: 0,
          rejectedOpen: 0,
          appealed: 0,
          finalRejected: 0,
          chargebackApproved: 0,
          total: 0,
        };
        const subById = new Map();
        const pendingByCamp = new Map();
        const submittedByCamp = new Map();

        // Build 7-day UTC bucket series
        const nowDate = new Date();
        const dayBuckets = [];
        const bucketMap = new Map();
        for (let i = 6; i >= 0; i--) {
          const d = new Date(Date.UTC(nowDate.getUTCFullYear(), nowDate.getUTCMonth(), nowDate.getUTCDate() - i));
          const key = d.toISOString().slice(0, 10);
          const label = d.toLocaleDateString("en-US", { weekday: "short", timeZone: "UTC" });
          const entry = { dateKey: key, label, submissions: 0, approvals: 0, depositsUsd: 0 };
          dayBuckets.push(entry);
          bucketMap.set(key, entry);
        }

        for (const s of subs) {
          const d = s.data || {};
          subById.set(s.id, d);
          const st = String(d.status || "").toUpperCase();
          if (!MP_SUBMITTED_STATUSES.has(st) && st !== "CHARGEBACK_APPROVED") continue;
          submissionCounts.total++;
          const campKey = String(d.campaignId || "");
          submittedByCamp.set(campKey, (submittedByCamp.get(campKey) || 0) + 1);
          const createdKey = String(d.submittedAt || d.createdAt || "").slice(0, 10);
          if (bucketMap.has(createdKey)) bucketMap.get(createdKey).submissions++;
          if (st === "APPROVED") {
            submissionCounts.approved++;
            walletTotals.totalCommissionUsd = usdRound(walletTotals.totalCommissionUsd + Number(d.commissionUsd || Number(d.rewardUsd || 0) * MP_COMMISSION_RATE));
            const decKey = String(d.decidedAt || d.updatedAt || "").slice(0, 10);
            if (bucketMap.has(decKey)) bucketMap.get(decKey).approvals++;
          } else if (st === "AUTO_APPROVED") {
            submissionCounts.autoApproved++;
            walletTotals.totalCommissionUsd = usdRound(walletTotals.totalCommissionUsd + Number(d.commissionUsd || Number(d.rewardUsd || 0) * MP_COMMISSION_RATE));
            const decKey = String(d.decidedAt || d.updatedAt || "").slice(0, 10);
            if (bucketMap.has(decKey)) bucketMap.get(decKey).approvals++;
          } else if (st === "PENDING") {
            submissionCounts.pending++;
            const cid = String(d.campaignId || "");
            pendingByCamp.set(cid, (pendingByCamp.get(cid) || 0) + 1);
          } else if (st === "RECHECK_PENDING") {
            submissionCounts.recheckPending++;
            const cid = String(d.campaignId || "");
            pendingByCamp.set(cid, (pendingByCamp.get(cid) || 0) + 1);
          } else if (st === "REJECTED_OPEN") {
            submissionCounts.rejectedOpen++;
          } else if (st === "APPEALED") {
            submissionCounts.appealed++;
          } else if (st === "FINAL_REJECTED") {
            submissionCounts.finalRejected++;
          } else if (st === "CHARGEBACK_APPROVED") {
            submissionCounts.chargebackApproved++;
          }
        }

        const depositCounts = {
          paidCount: 0,
          paidUsd: 0,
          epsUsd: 0,
          binanceUsd: 0,
          cryptApiUsd: 0,
          cryptApiBep20Usd: 0,
          cryptApiPolygonUsd: 0,
          cryptApiErc20Usd: 0,
          cryptApiLtcUsd: 0,
          pendingCount: 0,
        };
        for (const dep of deposits) {
          const d = dep.data || {};
          const st = String(d.status || "").toUpperCase();
          const amt = Number(d.usdAmount || d.amountUsd || 0);
          if (st === "PAID" || st === "COMPLETED" || st === "CREDITED" || st === "VERIFIED") {
            depositCounts.paidCount++;
            depositCounts.paidUsd = usdRound(depositCounts.paidUsd + amt);
            const gw = String(d.provider || d.gateway || d.method || "").toUpperCase();
            if (gw.includes("CRYPTAPI")) {
              depositCounts.cryptApiUsd = usdRound(depositCounts.cryptApiUsd + amt);
              if (gw.includes("BEP20")) depositCounts.cryptApiBep20Usd = usdRound(depositCounts.cryptApiBep20Usd + amt);
              else if (gw.includes("POLYGON")) depositCounts.cryptApiPolygonUsd = usdRound(depositCounts.cryptApiPolygonUsd + amt);
              else if (gw.includes("ERC20")) depositCounts.cryptApiErc20Usd = usdRound(depositCounts.cryptApiErc20Usd + amt);
              else if (gw.includes("LTC")) depositCounts.cryptApiLtcUsd = usdRound(depositCounts.cryptApiLtcUsd + amt);
            } else if (gw.includes("BINANCE")) {
              depositCounts.binanceUsd = usdRound(depositCounts.binanceUsd + amt);
            } else {
              depositCounts.epsUsd = usdRound(depositCounts.epsUsd + amt);
            }
            const dk = String(d.paidAt || d.verifiedAt || d.createdAt || "").slice(0, 10);
            if (bucketMap.has(dk)) bucketMap.get(dk).depositsUsd = usdRound(bucketMap.get(dk).depositsUsd + amt);
          } else if (st === "PENDING" || st === "DETECTED") {
            depositCounts.pendingCount++;
          }
        }

        const disputeCounts = { openAppeals: 0, openChargebacks: 0, openRechecks: 0, resolved: 0, totalOpen: 0 };
        const enrichedDisputes = disputes.map((dsp) => {
          const d = dsp.data || {};
          const sub = subById.get(String(d.submissionId || "")) || {};
          const camp = campById.get(String(d.campaignId || sub.campaignId || "")) || {};
          const subStatus = String(sub.status || "").toUpperCase();
          let st = String(d.status || "OPEN").toUpperCase();
          const tp = String(d.type || "").toUpperCase();
          // Exclude stale RECHECK disputes whose submission is no longer awaiting recheck
          if (st === "OPEN" && tp === "RECHECK" && subStatus !== "RECHECK_PENDING") {
            st = "RESOLVED";
          }
          if (st === "OPEN") {
            if (tp === "APPEAL") {
              disputeCounts.openAppeals++;
              disputeCounts.totalOpen++;
            } else if (tp === "CHARGEBACK") {
              disputeCounts.openChargebacks++;
              disputeCounts.totalOpen++;
            } else if (tp === "RECHECK") {
              disputeCounts.openRechecks++;
            }
          } else {
            disputeCounts.resolved++;
          }
          return {
            id: dsp.id,
            ...d,
            status: st,
            campaignName: String(d.campaignName || sub.campaignName || camp.name || "Task"),
            workerName: String(sub.workerName || "Worker"),
            advertiserName: String(camp.advertiserName || ""),
            proofText: String(sub.proofText || ""),
            proofImageUrls: Array.isArray(sub.proofImageUrls) ? sub.proofImageUrls : [],
            videoProofUrl: String(sub.videoProofUrl || ""),
            submissionStatus: subStatus,
            rewardUsd: usdRound(d.rewardUsd || sub.rewardUsd || camp.rewardUsd || 0),
            workerLeaves: Number(d.workerLeaves || sub.workerLeaves || 0),
          };
        }).sort((a, b) => {
          const ao = String(a.status || "").toUpperCase() === "OPEN" ? 0 : 1;
          const bo = String(b.status || "").toUpperCase() === "OPEN" ? 0 : 1;
          if (ao !== bo) return ao - bo;
          return String(b.createdAt || "").localeCompare(String(a.createdAt || ""));
        });

        const reportCounts = { open: 0, resolved: 0 };
        const sortedReports = reports.map((r) => {
          const d = r.data || {};
          if (String(d.status || "OPEN").toUpperCase() === "OPEN") reportCounts.open++;
          else reportCounts.resolved++;
          return { id: r.id, ...d };
        }).sort((a, b) => {
          const ao = String(a.status || "").toUpperCase() === "OPEN" ? 0 : 1;
          const bo = String(b.status || "").toUpperCase() === "OPEN" ? 0 : 1;
          if (ao !== bo) return ao - bo;
          return String(b.createdAt || "").localeCompare(String(a.createdAt || ""));
        });

        const enrichedCampaigns = camps.map((c) => {
          const d = c.data || {};
          const totalSlots = Number(d.totalSlots || 0);
          const usedSlots = Number(d.usedSlots || 0);
          return {
            id: c.id,
            ...d,
            taskUrl: String(d.taskUrl || ""),
            textProofLabel: String(d.textProofLabel || ""),
            imageProofLabel: String(d.imageProofLabel || ""),
            remainingSlots: Math.max(0, totalSlots - usedSlots),
            pendingReviewCount: pendingByCamp.get(c.id) || 0,
            submittedCount: submittedByCamp.get(c.id) || 0,
          };
        }).sort((a, b) => String(b.createdAt || "").localeCompare(String(a.createdAt || "")));

        // Only return completed/verified deposits to Admin (pending sessions are shown only in User App)
        const COMPLETED_DEP_STATUSES = new Set(["PAID", "COMPLETED", "CREDITED", "VERIFIED"]);
        const sortedDeposits = deposits
          .map((dep) => {
            const dd = dep.data || {};
            const resolvedGw = String(dd.provider || dd.gateway || dd.method || "EPS").toUpperCase();
            return { id: dep.id, ...dd, provider: resolvedGw, gateway: resolvedGw };
          })
          .filter((dep) => COMPLETED_DEP_STATUSES.has(String(dep.status || "").toUpperCase()))
          .sort((a, b) => String(b.createdAt || "").localeCompare(String(a.createdAt || "")))
          .slice(0, 80);

        const pendingSubmissions = subs
          .map((s) => {
            const d = s.data || {};
            const st = String(d.status || "").toUpperCase();
            if (st !== "PENDING" && st !== "RECHECK_PENDING") return null;
            const camp = campById.get(String(d.campaignId || "")) || {};
            return {
              id: s.id,
              campaignId: String(d.campaignId || ""),
              campaignName: String(d.campaignName || camp.name || "Task"),
              workerId: String(d.workerId || ""),
              workerName: String(d.workerName || "Worker"),
              advertiserId: String(d.advertiserId || ""),
              advertiserName: String(camp.advertiserName || ""),
              status: st,
              proofText: String(d.proofText || ""),
              proofImageUrls: Array.isArray(d.proofImageUrls) ? d.proofImageUrls : [],
              videoProofUrl: String(d.videoProofUrl || ""),
              textProofLabel: String(d.textProofLabel || camp.textProofLabel || ""),
              imageProofLabel: String(d.imageProofLabel || camp.imageProofLabel || ""),
              recheckUsed: Boolean(d.recheckUsed),
              reviewDeadlineMs: Number(d.reviewDeadlineMs || 0),
              rewardUsd: usdRound(d.rewardUsd || camp.rewardUsd || 0),
              workerLeaves: Number(d.workerLeaves || 0),
              submittedAt: String(d.submittedAt || d.createdAt || ""),
            };
          })
          .filter(Boolean)
          .sort((a, b) => String(a.submittedAt || "").localeCompare(String(b.submittedAt || "")));

        return jsonResponse({
          ok: true,
          walletTotals,
          campaignCounts,
          submissionCounts,
          disputeCounts,
          reportCounts,
          depositCounts,
          dailySeries: dayBuckets,
          disputes: enrichedDisputes,
          pendingSubmissions,
          campaigns: enrichedCampaigns,
          deposits: sortedDeposits,
          reports: sortedReports,
        });
      }

      if (path === "/api/admin/marketplace/dispute/resolve") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const disputeId = String(body.disputeId || "").trim();
        const action = String(body.action || "").trim().toUpperCase();
        const adminNote = String(body.adminNote || "").trim().slice(0, 500);
        if (!disputeId || !["APPROVE_WORKER", "UPHOLD_REJECT", "APPROVE_CHARGEBACK", "REJECT_CHARGEBACK"].includes(action)) {
          return jsonResponse({ error: "Invalid disputeId or action." }, 400);
        }

        const dDoc = await fsGet(cfg, accessToken, `marketplaceDisputes/${disputeId}`);
        if (!dDoc) return jsonResponse({ error: "Dispute not found." }, 404);
        const dsp = dDoc.data || {};
        if (String(dsp.status || "").toUpperCase() !== "OPEN") {
          return jsonResponse({ error: "Dispute is already resolved." }, 409);
        }

        const sDoc = await fsGet(cfg, accessToken, `marketplaceSubmissions/${dsp.submissionId}`);
        if (!sDoc) return jsonResponse({ error: "Submission not found." }, 404);
        const s = sDoc.data || {};
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        const nowMs = Date.now();
        const now = new Date(nowMs);
        const rewardUsd = usdRound(s.rewardUsd || dsp.rewardUsd || 0);

        if (dsp.type === "APPEAL" && action === "APPROVE_WORKER") {
          if (s.status !== "APPEALED" && s.status !== "REJECTED_OPEN") {
            return jsonResponse({ error: `Cannot approve submission in status ${s.status}.` }, 409);
          }
          // Shift funds from frozenUsd back to reservedUsd so approveSubmissionAtomic deducts reservedUsd cleanly
          const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${s.advertiserId}`);
          const w = wDoc?.data || defaultAdvWallet(s.advertiserId);
          await fsCommit(cfg, accessToken, [
            fsSetWrite(cfg, `advertiserWallets/${s.advertiserId}`, {
              ...w,
              userId: s.advertiserId,
              frozenUsd: usdRound(Math.max(0, Number(w.frozenUsd || 0) - rewardUsd)),
              reservedUsd: usdRound(Number(w.reservedUsd || 0) + rewardUsd),
              updatedAt: now,
            }),
          ]);
          const freshSub = await fsGet(cfg, accessToken, `marketplaceSubmissions/${dsp.submissionId}`);
          // Admin appeal approval is FINAL: no chargeback window + immediate referral bonus
          const res = await approveSubmissionAtomic(cfg, accessToken, freshSub, appCfg, false, true);
          if (!res?.ok) return jsonResponse({ error: res?.error || "Approve failed." }, 500);
          await fsCommit(cfg, accessToken, [
            fsUpdateWrite(cfg, dDoc.path, {
              status: "RESOLVED",
              resolution: "APPROVE_WORKER",
              adminNote,
              lockedFinal: true,
              resolvedAt: now,
              updatedAt: now,
            }, dDoc.updateTime),
          ]);
          return jsonResponse({ ok: true, resolution: "APPROVE_WORKER" });
        }

        if (dsp.type === "APPEAL" && action === "UPHOLD_REJECT") {
          const [wDoc, cDoc] = await Promise.all([
            fsGet(cfg, accessToken, `advertiserWallets/${s.advertiserId}`),
            fsGet(cfg, accessToken, `marketplaceCampaigns/${s.campaignId}`),
          ]);
          const w = wDoc?.data || defaultAdvWallet(s.advertiserId);
          const campStillOpen = Boolean(cDoc && (cDoc.data.status === "ACTIVE" || cDoc.data.status === "PAUSED"));
          const shouldFreeSlot = campStillOpen && s.slotReserved !== false;
          const nextFrozen = usdRound(Math.max(0, Number(w.frozenUsd || 0) - rewardUsd));
          const nextAvail = shouldFreeSlot ? usdRound(Number(w.availableUsd || 0)) : usdRound(Number(w.availableUsd || 0) + rewardUsd);
          const nextReserved = shouldFreeSlot ? usdRound(Number(w.reservedUsd || 0) + rewardUsd) : usdRound(Number(w.reservedUsd || 0));
          const writes = [
            fsUpdateWrite(cfg, dDoc.path, {
              status: "RESOLVED",
              resolution: "UPHOLD_REJECT",
              adminNote,
              lockedFinal: true,
              resolvedAt: now,
              updatedAt: now,
            }, dDoc.updateTime),
            fsUpdateWrite(cfg, sDoc.path, {
              status: "FINAL_REJECTED",
              slotReserved: false,
              adminNote,
              decidedAtMs: nowMs,
              updatedAt: now,
            }, sDoc.updateTime),
            fsSetWrite(cfg, `advertiserWallets/${s.advertiserId}`, {
              ...w,
              userId: s.advertiserId,
              frozenUsd: nextFrozen,
              reservedUsd: nextReserved,
              availableUsd: nextAvail,
              updatedAt: now,
            }),
            ledgerWrite(cfg, s.advertiserId, shouldFreeSlot ? "FREEZE_TO_RESERVE" : "FREEZE_RELEASE", rewardUsd, {
              campaignId: s.campaignId,
              submissionId: sDoc.id,
              note: adminNote || "Admin upheld rejection",
              balanceAfterUsd: nextAvail,
            }, now),
          ];
          if (cDoc) {
            const campPatch = {
              finalRejectedCount: Number(cDoc.data.finalRejectedCount || 0) + 1,
              updatedAt: now,
            };
            if (shouldFreeSlot) campPatch.usedSlots = Math.max(0, Number(cDoc.data.usedSlots || 0) - 1);
            writes.push(fsUpdateWrite(cfg, `marketplaceCampaigns/${s.campaignId}`, campPatch, cDoc.updateTime));
          }
          await fsCommit(cfg, accessToken, writes);
          await Promise.allSettled([
            notifyMarketplaceUser(cfg, accessToken, {
              uid: s.workerId,
              notifId: `n_mp_admrj_w_${nowMs}`,
              title: "Appeal Final Decision",
              body: `Admin upheld rejection for "${s.campaignName || "task"}"${adminNote ? `: ${adminNote}` : "."}`,
              targetId: sDoc.id,
              now,
            }),
            notifyMarketplaceUser(cfg, accessToken, {
              uid: s.advertiserId,
              notifId: `n_mp_admrj_a_${nowMs}`,
              title: "Appeal Resolved",
              body: shouldFreeSlot
                ? `Admin upheld rejection on "${s.campaignName || "task"}" — 1 slot reopened.`
                : `Admin upheld rejection on "${s.campaignName || "task"}" — $${rewardUsd.toFixed(2)} refunded.`,
              targetScreen: "ADVERTISER_DASHBOARD",
              targetId: sDoc.id,
              now,
            }),
          ]);
          return jsonResponse({ ok: true, resolution: "UPHOLD_REJECT" });
        }

        if (dsp.type === "CHARGEBACK" && action === "APPROVE_CHARGEBACK") {
          const [wDoc, workerDoc, cDoc] = await Promise.all([
            fsGet(cfg, accessToken, `advertiserWallets/${s.advertiserId}`),
            fsGet(cfg, accessToken, `users/${s.workerId}`),
            fsGet(cfg, accessToken, `marketplaceCampaigns/${s.campaignId}`),
          ]);
          const w = wDoc?.data || defaultAdvWallet(s.advertiserId);
          const campCancelled = !cDoc || cDoc.data.status === "CANCELLED";
          const nextAvail = campCancelled
            ? usdRound(Number(w.availableUsd || 0) + rewardUsd)
            : usdRound(Number(w.availableUsd || 0));
          const nextReserved = campCancelled
            ? usdRound(Number(w.reservedUsd || 0))
            : usdRound(Number(w.reservedUsd || 0) + rewardUsd);
          const nextSpent = usdRound(Math.max(0, Number(w.spentUsd || 0) - rewardUsd));
          const nextPurchased = Math.max(0, Number(w.totalPurchasedReferrals || 0) - 1);
          const coinsPerUsd = Math.max(10, Math.min(100000, Number(appCfg.coinsPerUsd ?? 1000) || 1000));
          const deductLeaves = Math.max(
            0,
            Number(s.workerLeaves || dsp.workerLeaves || 0) || Math.round(Number(s.workerNetUsd || rewardUsd * (1 - MP_COMMISSION_RATE)) * coinsPerUsd)
          );
          const writes = [
            fsUpdateWrite(cfg, dDoc.path, {
              status: "RESOLVED",
              resolution: "CHARGEBACK_APPROVED",
              adminNote,
              lockedFinal: true,
              resolvedAt: now,
              updatedAt: now,
            }, dDoc.updateTime),
            fsUpdateWrite(cfg, sDoc.path, {
              status: "CHARGEBACK_APPROVED",
              slotReserved: false,
              lockedFinal: true,
              finalizedByAdmin: true,
              chargebackDeadlineMs: 0,
              chargebackStatus: "APPROVED",
              chargebackDeductedLeaves: deductLeaves,
              referralPending: false,
              referralPaid: false,
              adminNote,
              updatedAt: now,
            }, sDoc.updateTime),
            fsSetWrite(cfg, `advertiserWallets/${s.advertiserId}`, {
              ...w,
              userId: s.advertiserId,
              availableUsd: nextAvail,
              reservedUsd: nextReserved,
              spentUsd: nextSpent,
              totalPurchasedReferrals: nextPurchased,
              updatedAt: now,
            }),
            ledgerWrite(
              cfg,
              s.advertiserId,
              campCancelled ? "CHARGEBACK_REFUND" : "CHARGEBACK_TO_RESERVE",
              rewardUsd,
              {
                campaignId: s.campaignId,
                submissionId: sDoc.id,
                note: campCancelled
                  ? (adminNote || "Admin approved chargeback — refunded to Available")
                  : (adminNote || "Admin approved chargeback — slot reopened & restored to Reserved"),
                balanceAfterUsd: nextAvail,
              },
              now,
            ),
          ];
          if (cDoc && !campCancelled) {
            const c = cDoc.data || {};
            const nextUsed = Math.max(0, Number(c.usedSlots || 0) - 1);
            const nextCompleted = Math.max(0, Number(c.completedCount || 0) - 1);
            const nextApproved = Math.max(0, Number(c.approvedCount || 0) - 1);
            writes.push(fsUpdateWrite(cfg, cDoc.path, {
              usedSlots: nextUsed,
              completedCount: nextCompleted,
              approvedCount: nextApproved,
              status: c.status === "COMPLETED" ? "ACTIVE" : c.status,
              updatedAt: now,
            }, cDoc.updateTime));
          }
          if (workerDoc && deductLeaves > 0) {
            const u = workerDoc.data || {};
            const currentMonth = monthUtcIso(now);
            const prevCoins = Number(u.coins || 0);
            const nextCoins = Math.max(0, round6(prevCoins - deductLeaves));
            const actualDeducted = round6(prevCoins - nextCoins);
            const prevTotalEarned = Number(u.totalEarned || 0);
            const nextTotalEarned = Math.max(0, round6(prevTotalEarned - actualDeducted));
            const prevNonCheckIn = Number(u.nonCheckInEarned || 0);
            const nextNonCheckIn = Math.max(0, round6(prevNonCheckIn - actualDeducted));
            const sameMonth = String(u.earnedMonth || "") === currentMonth;
            const prevMonthly = sameMonth ? Number(u.monthlyEarned || 0) : 0;
            const nextMonthly = sameMonth ? Math.max(0, round6(prevMonthly - actualDeducted)) : Number(u.monthlyEarned || 0);

            const workerPatch = {
              coins: nextCoins,
              totalEarned: nextTotalEarned,
              nonCheckInEarned: nextNonCheckIn,
              updatedAt: now,
            };
            if (sameMonth) {
              workerPatch.monthlyEarned = nextMonthly;
              workerPatch.earnedMonth = currentMonth;
            }
            writes.push(fsUpdateWrite(cfg, `users/${s.workerId}`, workerPatch, workerDoc.updateTime));
            if (sameMonth) {
              writes.push(fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${s.workerId}`, {
                userId: s.workerId,
                maskedName: maskName(u.displayName),
                monthlyCoins: nextMonthly,
                totalEarned: nextTotalEarned,
                month: currentMonth,
                updatedAt: now,
              }));
            }
            writes.push(fsSetWrite(cfg, `users/${s.workerId}/balanceLogs/cb_${nowMs}`, {
              userId: s.workerId,
              type: "CHARGEBACK",
              amount: actualDeducted,
              reason: `Chargeback approved: ${s.campaignName || "Task"}${adminNote ? ` (${adminNote})` : ""}`,
              balanceBefore: prevCoins,
              balanceAfter: nextCoins,
              createdAt: now,
            }));
          }
          await fsCommit(cfg, accessToken, writes);
          await Promise.allSettled([
            notifyMarketplaceUser(cfg, accessToken, {
              uid: s.workerId,
              notifId: `n_mp_cbapp_w_${nowMs}`,
              title: "Chargeback Reversal",
              body: `Admin approved chargeback for "${s.campaignName || "a task"}". -${deductLeaves} leaves adjusted.`,
              targetId: sDoc.id,
              now,
            }),
            notifyMarketplaceUser(cfg, accessToken, {
              uid: s.advertiserId,
              notifId: `n_mp_cbapp_a_${nowMs}`,
              title: "Chargeback Approved!",
              body: campCancelled
                ? `$${rewardUsd.toFixed(2)} refunded to your Available balance for "${s.campaignName || "your task"}".`
                : `$${rewardUsd.toFixed(2)} restored to Escrow & 1 slot reopened for "${s.campaignName || "your task"}".`,
              targetScreen: "ADVERTISER_DASHBOARD",
              targetId: sDoc.id,
              now,
            }),
          ]);
          return jsonResponse({ ok: true, resolution: "CHARGEBACK_APPROVED", refundedUsd: rewardUsd, deductedLeaves: deductLeaves, slotReopened: !campCancelled });
        }

        if (dsp.type === "CHARGEBACK" && action === "REJECT_CHARGEBACK") {
          const writes = [
            fsUpdateWrite(cfg, dDoc.path, {
              status: "RESOLVED",
              resolution: "CHARGEBACK_REJECTED",
              adminNote,
              lockedFinal: true,
              resolvedAt: now,
              updatedAt: now,
            }, dDoc.updateTime),
            fsUpdateWrite(cfg, sDoc.path, {
              lockedFinal: true,
              finalizedByAdmin: true,
              chargebackDeadlineMs: 0,
              chargebackStatus: "REJECTED",
              referralPending: false,
              referralPaid: s.referralPending ? true : Boolean(s.referralPaid),
              referralPaidAtMs: s.referralPending ? nowMs : Number(s.referralPaidAtMs || 0),
              adminNote,
              updatedAt: now,
            }, sDoc.updateTime),
          ];
          // Pay deferred referral bonus now that chargeback was rejected!
          if (s.referralPending && !s.referralPaid && Number(s.workerLeaves || 0) > 0) {
            const workerDoc = await fsGet(cfg, accessToken, `users/${s.workerId}`).catch(() => null);
            if (workerDoc?.data?.referrerUid) {
              await addReferralCommissionWrite(cfg, accessToken, writes, {
                fromUid: s.workerId,
                fromName: workerDoc.data.displayName,
                referrerUid: workerDoc.data.referrerUid,
                sourceTask: "MARKETPLACE",
                earnedCoins: Number(s.workerLeaves || 0),
                commissionPercent: appCfg.referralCommissionPercent ?? 10,
              });
            }
          }
          await fsCommit(cfg, accessToken, writes);
          await notifyMarketplaceUser(cfg, accessToken, {
            uid: s.advertiserId,
            notifId: `n_mp_cbrej_a_${nowMs}`,
            title: "Chargeback Declined",
            body: `Admin reviewed and declined chargeback for "${s.campaignName || "your task"}"${adminNote ? `: ${adminNote}` : "."}`,
            targetScreen: "ADVERTISER_DASHBOARD",
            targetId: sDoc.id,
            now,
          }).catch(() => {});
          return jsonResponse({ ok: true, resolution: "CHARGEBACK_REJECTED" });
        }

        return jsonResponse({ error: `Action ${action} does not match dispute type ${dsp.type}.` }, 400);
      }

      if (path === "/api/admin/marketplace/campaign/action") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const cid = String(body.campaignId || "").trim();
        const action = String(body.action || "").trim().toUpperCase();
        const reason = String(body.reason || "Admin moderation").trim().slice(0, 200);
        if (!cid || !["PAUSE", "RESUME", "CANCEL"].includes(action)) {
          return jsonResponse({ error: "Invalid campaignId or action." }, 400);
        }
        const cDoc = await fsGet(cfg, accessToken, `marketplaceCampaigns/${cid}`);
        if (!cDoc) return jsonResponse({ error: "Campaign not found." }, 404);
        const c = cDoc.data || {};
        const nowMs = Date.now();
        const now = new Date(nowMs);

        if (action === "PAUSE" || action === "RESUME") {
          if (c.status === "CANCELLED" || c.status === "COMPLETED") {
            return jsonResponse({ error: `Cannot ${action.toLowerCase()} a ${c.status} campaign.` }, 409);
          }
          const nextStatus = action === "PAUSE" ? "PAUSED" : "ACTIVE";
          await fsCommit(cfg, accessToken, [
            fsUpdateWrite(cfg, cDoc.path, { status: nextStatus, updatedAt: now }, cDoc.updateTime),
          ]);
          await notifyMarketplaceUser(cfg, accessToken, {
            uid: c.advertiserId,
            notifId: `n_mp_adm_c_${nowMs}`,
            title: nextStatus === "PAUSED" ? "Task Paused by Admin" : "Task Resumed by Admin",
            body: `"${c.name || "Your task"}" was ${nextStatus === "PAUSED" ? "paused" : "resumed"} by Admin.`,
            targetScreen: "ADVERTISER_DASHBOARD",
            targetId: cid,
            now,
          }).catch(() => {});
          return jsonResponse({ ok: true, status: nextStatus });
        }

        // CANCEL -> refund unused escrow slots back to advertiser availableUsd
        if (c.status === "CANCELLED") return jsonResponse({ error: "Campaign is already cancelled." }, 409);
        const totalSlots = Number(c.totalSlots || 0);
        const usedSlots = Number(c.usedSlots || 0);
        const unusedSlots = Math.max(0, totalSlots - usedSlots);
        const refundUsd = usdRound(unusedSlots * Number(c.rewardUsd || 0));
        const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${c.advertiserId}`);
        const w = wDoc?.data || defaultAdvWallet(c.advertiserId);
        const nextReserved = usdRound(Math.max(0, Number(w.reservedUsd || 0) - refundUsd));
        const nextAvail = usdRound(Number(w.availableUsd || 0) + refundUsd);
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, cDoc.path, { status: "CANCELLED", adminReason: reason, updatedAt: now }, cDoc.updateTime),
          fsSetWrite(cfg, `advertiserWallets/${c.advertiserId}`, {
            ...w,
            userId: c.advertiserId,
            reservedUsd: nextReserved,
            availableUsd: nextAvail,
            updatedAt: now,
          }),
          ledgerWrite(cfg, c.advertiserId, "CAMPAIGN_CANCEL_REFUND", refundUsd, {
            campaignId: cid,
            note: `Admin cancelled (${unusedSlots} unused slots): ${reason}`,
            balanceAfterUsd: nextAvail,
          }, now),
        ]);
        await notifyMarketplaceUser(cfg, accessToken, {
          uid: c.advertiserId,
          notifId: `n_mp_adm_cx_${nowMs}`,
          title: "Task Cancelled by Admin",
          body: `"${c.name || "Your task"}" was cancelled. $${refundUsd.toFixed(2)} refunded to Available.`,
          targetScreen: "ADVERTISER_DASHBOARD",
          targetId: cid,
          now,
        }).catch(() => {});
        return jsonResponse({ ok: true, status: "CANCELLED", refundedUsd: refundUsd });
      }

      if (path === "/api/admin/marketplace/report/resolve") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const reportId = String(body.reportId || "").trim();
        const status = String(body.status || "RESOLVED").trim().toUpperCase();
        const adminNote = String(body.adminNote || "").trim().slice(0, 300);
        if (!reportId || !["RESOLVED", "DISMISSED"].includes(status)) {
          return jsonResponse({ error: "Invalid reportId or status." }, 400);
        }
        const rDoc = await fsGet(cfg, accessToken, `marketplaceReports/${reportId}`);
        if (!rDoc) return jsonResponse({ error: "Report not found." }, 404);
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, rDoc.path, { status, adminNote, resolvedAt: new Date(), updatedAt: new Date() }, rDoc.updateTime),
        ]);
        return jsonResponse({ ok: true, status });
      }

      // Admin fetch full submission history for a specific campaign (respects timing reconciliation)
      if (path === "/api/admin/marketplace/campaign/submissions") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const cid = String(body.campaignId || "").trim();
        if (!cid) return jsonResponse({ error: "campaignId required" }, 400);
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        await reconcileMarketplace(cfg, accessToken, appCfg).catch(() => {});

        const [cDoc, subs, disputes] = await Promise.all([
          fsGet(cfg, accessToken, `marketplaceCampaigns/${cid}`),
          fsQuery(cfg, accessToken, "marketplaceSubmissions", [fieldFilterEq("campaignId", cid)], 400),
          fsQuery(cfg, accessToken, "marketplaceDisputes", [fieldFilterEq("campaignId", cid)], 200),
        ]);
        if (!cDoc) return jsonResponse({ error: "Campaign not found." }, 404);
        const camp = cDoc.data || {};
        const openDisputeBySub = new Map();
        for (const dsp of disputes) {
          const dd = dsp.data || {};
          if (String(dd.status || "").toUpperCase() === "OPEN") {
            const tp = String(dd.type || "").toUpperCase();
            if (tp === "APPEAL" || tp === "CHARGEBACK") {
              openDisputeBySub.set(String(dd.submissionId || ""), { id: dsp.id, type: tp, reason: String(dd.advertiserReason || dd.workerNote || "") });
            }
          }
        }
        const items = subs
          .map((s) => {
            const d = s.data || {};
            const st = String(d.status || "").toUpperCase();
            if (!MP_SUBMITTED_STATUSES.has(st) && st !== "CHARGEBACK_APPROVED") return null;
            const openDsp = openDisputeBySub.get(s.id) || null;
            const decidedAtMs = Number(d.decidedAtMs || 0);
            const cbDeadlineMs = d.finalizedByAdmin
              ? 0
              : (Number(d.chargebackDeadlineMs || 0) || (decidedAtMs > 0 ? decidedAtMs + MP_DISPUTE_WINDOW_MS : 0));
            return {
              id: s.id,
              campaignId: cid,
              campaignName: String(d.campaignName || camp.name || "Task"),
              workerId: String(d.workerId || ""),
              workerName: String(d.workerName || "Worker"),
              workerEmail: String(d.workerEmail || ""),
              status: st,
              proofText: String(d.proofText || ""),
              proofImageUrls: Array.isArray(d.proofImageUrls) ? d.proofImageUrls : [],
              videoProofUrl: String(d.videoProofUrl || ""),
              textProofLabel: String(d.textProofLabel || camp.textProofLabel || ""),
              imageProofLabel: String(d.imageProofLabel || camp.imageProofLabel || ""),
              recheckUsed: Boolean(d.recheckUsed),
              allowRecheckOnReject: d.allowRecheckOnReject === true,
              finalizedByAdmin: d.finalizedByAdmin === true,
              rejectReason: String(d.rejectReason || ""),
              rejectNote: String(d.rejectNote || ""),
              adminNote: String(d.adminNote || ""),
              chargebackRequested: Boolean(d.chargebackRequested),
              chargebackStatus: String(d.chargebackStatus || ""),
              chargebackReason: String(d.chargebackReason || ""),
              openDisputeId: openDsp ? openDsp.id : "",
              openDisputeType: openDsp ? openDsp.type : "",
              openDisputeReason: openDsp ? openDsp.reason : "",
              rewardUsd: usdRound(d.rewardUsd || camp.rewardUsd || 0),
              workerLeaves: Number(d.workerLeaves || 0),
              submittedAtMs: Number(d.submittedAtMs || 0),
              decidedAtMs,
              reviewDeadlineMs: Number(d.reviewDeadlineMs || 0),
              disputeDeadlineMs: Number(d.disputeDeadlineMs || 0),
              chargebackDeadlineMs: cbDeadlineMs,
              submittedAt: String(d.submittedAt || d.createdAt || ""),
            };
          })
          .filter(Boolean)
          .sort((a, b) => Number(b.submittedAtMs || 0) - Number(a.submittedAtMs || 0) || String(b.submittedAt || "").localeCompare(String(a.submittedAt || "")));

        return jsonResponse({
          ok: true,
          campaignId: cid,
          serverTimeMs: Date.now(),
          submissions: items,
        });
      }

      // Admin review active marketplace submission (PENDING / RECHECK_PENDING) just like Advertiser
      if (path === "/api/admin/marketplace/submission/review") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const sid = String(body.submissionId || "").trim();
        const decision = String(body.decision || "").toUpperCase(); // APPROVE | REJECT
        if (!sid || !["APPROVE", "REJECT"].includes(decision)) {
          return jsonResponse({ error: "Invalid review request." }, 400);
        }
        const [appCfgDoc, sDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `marketplaceSubmissions/${sid}`),
        ]);
        if (!sDoc) return jsonResponse({ error: "Submission not found." }, 404);
        const s = sDoc.data || {};
        if (s.status !== "PENDING" && s.status !== "RECHECK_PENDING") {
          return jsonResponse({ error: "Submission is not awaiting review." }, 409);
        }
        const nowMs = Date.now();
        if (decision === "APPROVE") {
          const out = await approveSubmissionAtomic(cfg, accessToken, sDoc, appCfgDoc?.data || {}, false, false);
          return jsonResponse(out);
        }
        // Enforce 48-hour review window: expired pending submissions auto-approve instead of being rejected
        if (Number(s.reviewDeadlineMs || 0) > 0 && nowMs > Number(s.reviewDeadlineMs)) {
          return jsonResponse({ error: "The 48-hour review window has expired. This submission is auto-approving." }, 409);
        }
        const reason = String(body.rejectReason || "Proof invalid").trim().slice(0, 100);
        const note = String(body.rejectNote || "").trim().slice(0, 400);
        if (note.length < 10) {
          return jsonResponse({ error: "Please provide a full rejection reason (minimum 10 characters)." }, 400);
        }
        const allowRecheckOnReject = !s.recheckUsed && Boolean(body.allowRecheckOnReject);
        const now = new Date(nowMs);
        const rewardUsd = usdRound(s.rewardUsd || 0);
        const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${s.advertiserId}`);
        const w = wDoc?.data || defaultAdvWallet(s.advertiserId);
        const nextRes = usdRound(Math.max(0, Number(w.reservedUsd || 0) - rewardUsd));
        const nextFrozen = usdRound(Number(w.frozenUsd || 0) + rewardUsd);
        const disputeDeadlineMs = nowMs + MP_DISPUTE_WINDOW_MS;

        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, sDoc.path, {
            status: "REJECTED_OPEN",
            rejectReason: reason,
            rejectNote: note,
            allowRecheckOnReject,
            reviewedByAdmin: true,
            disputeDeadlineMs,
            decidedAtMs: nowMs,
            updatedAt: now,
          }, sDoc.updateTime),
          fsSetWrite(cfg, `advertiserWallets/${s.advertiserId}`, {
            ...w,
            userId: s.advertiserId,
            reservedUsd: nextRes,
            frozenUsd: nextFrozen,
            updatedAt: now,
          }),
          ledgerWrite(cfg, s.advertiserId, "FREEZE_HOLD", rewardUsd, {
            campaignId: s.campaignId,
            submissionId: sid,
            note: `Admin rejection 24h freeze (${reason})`,
            balanceAfterUsd: Number(w.availableUsd || 0),
          }, now),
        ]);
        await closeOpenRecheckDisputes(cfg, accessToken, sid, "ADMIN_REJECTED", now);
        await Promise.allSettled([
          notifyMarketplaceUser(cfg, accessToken, {
            uid: s.workerId,
            notifId: `n_mp_adm_rej_w_${nowMs}`,
            title: "Submission Rejected",
            body: allowRecheckOnReject
              ? `"${s.campaignName || "Task"}" rejected (${reason}). You have 24h to request a 1x Recheck.`
              : `"${s.campaignName || "Task"}" rejected (${reason}). You have 24h to Appeal to Admin.`,
            targetId: sid,
            now,
          }),
          notifyMarketplaceUser(cfg, accessToken, {
            uid: s.advertiserId,
            notifId: `n_mp_adm_rej_a_${nowMs}`,
            title: "Submission Reviewed by Admin",
            body: `Admin rejected a submission for "${s.campaignName || "your task"}" (${reason}).`,
            targetScreen: "ADVERTISER_DASHBOARD",
            targetId: sid,
            now,
          }),
        ]);
        return jsonResponse({ ok: true, status: "REJECTED_OPEN", disputeDeadlineMs, allowRecheckOnReject });
      }

      // ================================================================
      // WATCH & EARN (Config-driven Rewarded Video Ads)
      // ================================================================
      if (path === "/api/ads/watch-status") {
        const [appCfgDoc, stDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `watchAdStates/${auth.uid}`),
        ]);
        const appCfg = appCfgDoc?.data || {};
        const dailyLimit = Math.max(1, Math.min(50, Math.round(Number(appCfg.watchAdDailyLimit ?? 10))));
        const cooldownSeconds = Math.max(0, Math.min(600, Math.round(Number(appCfg.watchAdCooldownSeconds ?? 30))));
        const resetHours = Math.max(1, Math.min(168, Math.round(Number(appCfg.watchAdResetHours ?? 24))));
        const baseCoins = Math.max(1, Math.round(Number(appCfg.watchAdBaseCoins ?? 15)));
        const rewardPct = Math.max(1, Math.min(200, Number(appCfg.watchAdRewardPercent ?? 100)));
        const rewardLeaves = Math.max(1, Math.round((baseCoins * rewardPct) / 100));
        const resetWindowMs = resetHours * 3600 * 1000;
        const nowMs = Date.now();
        const raw = stDoc?.data || {};
        let cycleStartMs = Number(raw.cycleStartMs || 0);
        let watchedCount = Math.max(0, Math.round(Number(raw.watchedCount || 0)));
        const lastWatchMs = Number(raw.lastWatchMs || 0);
        if (!cycleStartMs || (nowMs - cycleStartMs) >= resetWindowMs) {
          cycleStartMs = nowMs;
          watchedCount = 0;
        }
        const cooldownRemainingSec = lastWatchMs > 0
          ? Math.max(0, Math.ceil((lastWatchMs + cooldownSeconds * 1000 - nowMs) / 1000))
          : 0;
        const resetRemainingSec = Math.max(0, Math.ceil((cycleStartMs + resetWindowMs - nowMs) / 1000));
        return jsonResponse({
          ok: true,
          watchedCount,
          dailyLimit,
          cooldownSeconds,
          cooldownRemainingSec,
          resetHours,
          resetRemainingSec,
          rewardLeaves,
          adNetwork: "STARTIO",
          adAppId: String(appCfg.adAppId || "211422730").trim() || "211422730",
          adRewardedUnitId: String(appCfg.adRewardedUnitId || ""),
        });
      }

      if (path === "/api/ads/watch-reward") {
        const adCompleted = body.adCompleted === true;
        const watchDurationSec = Number(body.watchDurationSec || 0);
        if (!adCompleted || watchDurationSec < 5) {
          return jsonResponse({ error: "Please finish watching the full video ad to earn Leaves." }, 400);
        }
        const [appCfgDoc, userDoc, stDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
          fsGet(cfg, accessToken, `watchAdStates/${auth.uid}`),
        ]);
        if (!userDoc) return jsonResponse({ error: "User not found." }, 404);
        const u = userDoc.data || {};
        if (u.banned) return jsonResponse({ error: "Account is suspended." }, 403);

        const appCfg = appCfgDoc?.data || {};
        const dailyLimit = Math.max(1, Math.min(50, Math.round(Number(appCfg.watchAdDailyLimit ?? 10))));
        const cooldownSeconds = Math.max(0, Math.min(600, Math.round(Number(appCfg.watchAdCooldownSeconds ?? 30))));
        const resetHours = Math.max(1, Math.min(168, Math.round(Number(appCfg.watchAdResetHours ?? 24))));
        const baseCoins = Math.max(1, Math.round(Number(appCfg.watchAdBaseCoins ?? 15)));
        const rewardPct = Math.max(1, Math.min(200, Number(appCfg.watchAdRewardPercent ?? 100)));
        const rewardLeaves = Math.max(1, Math.round((baseCoins * rewardPct) / 100));
        const resetWindowMs = resetHours * 3600 * 1000;
        const nowMs = Date.now();
        const now = new Date(nowMs);
        const raw = stDoc?.data || {};
        let cycleStartMs = Number(raw.cycleStartMs || 0);
        let watchedCount = Math.max(0, Math.round(Number(raw.watchedCount || 0)));
        const lastWatchMs = Number(raw.lastWatchMs || 0);
        if (!cycleStartMs || (nowMs - cycleStartMs) >= resetWindowMs) {
          cycleStartMs = nowMs;
          watchedCount = 0;
        }
        if (lastWatchMs > 0 && (nowMs - lastWatchMs) < cooldownSeconds * 1000) {
          const rem = Math.ceil((lastWatchMs + cooldownSeconds * 1000 - nowMs) / 1000);
          return jsonResponse({ error: `Please wait ${rem}s before watching another video.`, cooldownRemainingSec: rem }, 429);
        }
        if (watchedCount >= dailyLimit) {
          return jsonResponse({ error: "Daily video limit reached. Please come back after reset." }, 429);
        }
        const nextCount = watchedCount + 1;
        const nextCoins = Number(u.coins || 0) + rewardLeaves;
        const nextEarned = Number(u.totalEarned || 0) + rewardLeaves;
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `users/${auth.uid}`, {
            coins: nextCoins,
            totalEarned: nextEarned,
            updatedAt: now,
          }, userDoc.updateTime),
          fsSetWrite(cfg, `watchAdStates/${auth.uid}`, {
            userId: auth.uid,
            cycleStartMs,
            watchedCount: nextCount,
            lastWatchMs: nowMs,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `users/${auth.uid}/taskLogs/ad_${nowMs}`, {
            userId: auth.uid,
            taskType: "WATCH_AD",
            referenceId: `ad_${nextCount}_${nowMs}`,
            grossCoins: rewardLeaves,
            ownerMarginPercent: 0,
            ownerProfitCoins: 0,
            userCoins: rewardLeaves,
            adVerified: true,
            createdAt: now,
          }),
        ]);
        return jsonResponse({
          ok: true,
          rewardLeaves,
          watchedCount: nextCount,
          dailyLimit,
          cooldownRemainingSec: cooldownSeconds,
          resetRemainingSec: Math.max(0, Math.ceil((cycleStartMs + resetWindowMs - nowMs) / 1000)),
          newBalance: nextCoins,
        });
      }

      // ================================================================
      // PRODUCT ROADMAP (User Read + Owner CRUD)
      // ================================================================
      if (path === "/api/roadmap") {
        const docs = await fsQuery(cfg, accessToken, "roadmapItems", [], 100);
        const items = docs
          .map((d) => ({
            id: d.id,
            title: String(d.data?.title || ""),
            description: String(d.data?.description || ""),
            status: String(d.data?.status || "UPCOMING").toUpperCase(),
            launchDate: String(d.data?.launchDate || ""),
            imageUrl: safeHttpUrl(String(d.data?.imageUrl || "")),
            order: Number(d.data?.order || 0),
            createdAt: String(d.data?.createdAt || ""),
          }))
          .sort((a, b) => (a.order - b.order) || String(a.createdAt).localeCompare(String(b.createdAt)));
        return jsonResponse({ ok: true, items });
      }

      if (path === "/api/admin/roadmap/save") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const idRaw = String(body.id || "").trim().replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 64);
        const title = String(body.title || "").trim().slice(0, 80);
        const description = String(body.description || "").trim().slice(0, 1200);
        const allowedStatuses = new Set(["LIVE", "UPCOMING", "PLANNED", "UNDER_DEVELOPMENT"]);
        const status = String(body.status || "UPCOMING").trim().toUpperCase();
        const launchDate = String(body.launchDate || "").trim().slice(0, 40);
        const imageUrlRaw = String(body.imageUrl || "").trim();
        const imageUrl = imageUrlRaw ? safeHttpUrl(imageUrlRaw) : "";
        const order = Math.max(-999, Math.min(9999, Math.round(Number(body.order ?? 0))));
        if (!title) return jsonResponse({ error: "Title is required." }, 400);
        if (!allowedStatuses.has(status)) return jsonResponse({ error: "Invalid roadmap status." }, 400);
        if (imageUrlRaw && !imageUrl) return jsonResponse({ error: "Image URL must be a valid http/https URL." }, 400);

        const now = new Date();
        const docId = idRaw || `rm_${Date.now()}`;
        const existing = idRaw ? await fsGet(cfg, accessToken, `roadmapItems/${docId}`) : null;
        const payload = {
          title,
          description,
          status,
          launchDate,
          imageUrl,
          order,
          createdAt: existing?.data?.createdAt || now,
          updatedAt: now,
        };
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `roadmapItems/${docId}`, payload),
        ]);
        return jsonResponse({ ok: true, item: { id: docId, ...payload, createdAt: String(payload.createdAt) } });
      }

      if (path === "/api/admin/roadmap/delete") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const docId = String(body.id || "").trim().replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 64);
        if (!docId) return jsonResponse({ error: "Missing roadmap item id." }, 400);
        await fsCommit(cfg, accessToken, [
          fsDeleteWrite(cfg, `roadmapItems/${docId}`),
        ]);
        return jsonResponse({ ok: true, id: docId });
      }

      // ================================================================
      // BKASH & NAGAD AUTOMATED DEPOSIT + ADMIN SMS MONITORING SYSTEM
      // ================================================================
      const MFS_OFFLINE_MESSAGE_BN =
        "বিকাশ/নগদ সার্ভার বিজি, একটু পর অটো ভেরিফাই না হলে আবার চেষ্টা করুন বা সাপোর্টে যোগাযোগ করুন।";

      const normalizeMfsProvider = (p) => {
        const up = String(p || "").trim().toUpperCase();
        return up === "BKASH" || up === "NAGAD" ? up : "";
      };
      const normalizeTrxId = (raw) => String(raw || "").trim().toUpperCase().replace(/[^A-Z0-9_-]/g, "").slice(0, 40);
      const normalizeRefCode = (raw) => String(raw || "").trim().toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 20);
      const makeMfsRefCode = () => {
        const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        let out = "MX";
        const buf = new Uint8Array(5);
        crypto.getRandomValues(buf);
        for (let i = 0; i < buf.length; i++) out += chars[buf[i] % chars.length];
        return out;
      };
      const mfsTxDocId = (provider, trxId) => sanitizeDocId(`ptx_${provider.toLowerCase()}_${normalizeTrxId(trxId)}`, "ptx_");
      const mfsDepositMirrorId = (provider, trxId) => sanitizeDocId(`mpd_mfs_${provider.toLowerCase()}_${normalizeTrxId(trxId)}`, "mpd_mfs_");
      const makeVerifLogWrite = (cfgRef, data, now) => {
        const id = sanitizeDocId(`vl_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`, "vl_");
        return fsSetWrite(cfgRef, `verificationLogs/${id}`, {
          ...data,
          createdAt: now,
        });
      };
      const sendFcmMfsPing = async (token, payload) => {
        if (!token) return false;
        try {
          const message = {
            token,
            data: Object.fromEntries(Object.entries(payload).map(([k, v]) => [k, String(v ?? "")])),
            android: { priority: "HIGH", ttl: "30s" },
          };
          const r = await fetch(`https://fcm.googleapis.com/v1/projects/${cfg.projectId}/messages:send`, {
            method: "POST",
            headers: {
              Authorization: `Bearer ${accessToken}`,
              "Content-Type": "application/json",
            },
            body: JSON.stringify({ message }),
          });
          return r.ok;
        } catch {
          return false;
        }
      };

      // Atomic credit helper for a matched bKash/Nagad deposit request + transaction
      const executeMfsAtomicCredit = async ({
        depDoc,
        txDocId,
        provider,
        trxId,
        amountBdt,
        amountUsd,
        senderAddress,
        referenceCode,
        verificationMethod,
        source,
        actorLabel,
        notes = "",
        transactionTimeMs = Date.now(),
      }) => {
        const now = new Date();
        const userId = String(depDoc.data.userId || "");
        const wDoc = await fsGet(cfg, accessToken, `advertiserWallets/${userId}`);
        const w = wDoc?.data || defaultAdvWallet(userId);
        const creditUsd = usdRound(Number(amountUsd > 0 ? amountUsd : depDoc.data.amountUsd || 0));
        const nextAvail = usdRound(Number(w.availableUsd || 0) + creditUsd);
        const nextTotalDep = usdRound(Number(w.totalDepositedUsd || 0) + creditUsd);
        const provLabel = provider === "BKASH" ? "bKash" : "Nagad";
        const mirrorId = mfsDepositMirrorId(provider, trxId);

        const writes = [
          fsSetWrite(cfg, `paymentTransactions/${txDocId}`, {
            id: txDocId,
            provider,
            trxId,
            amountBdt: Math.round(Number(amountBdt) * 100) / 100,
            amountUsd: creditUsd,
            referenceCode: referenceCode || String(depDoc.data.referenceCode || ""),
            senderAddress: String(senderAddress || ""),
            transactionTimeMs: Number(transactionTimeMs || Date.now()),
            receivedAtMs: Date.now(),
            source,
            verificationMethod,
            status: "VERIFIED",
            depositRequestId: depDoc.id,
            userId,
            userName: String(depDoc.data.userName || ""),
            notes: String(notes || "").slice(0, 300),
            createdAt: now,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `depositRequests/${depDoc.id}`, {
            ...depDoc.data,
            status: "VERIFIED",
            trxId,
            senderAddress: String(senderAddress || depDoc.data.senderAddress || ""),
            verificationMethod,
            amountBdt: Math.round(Number(amountBdt) * 100) / 100,
            amountUsd: creditUsd,
            verifiedAt: now,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `marketplaceDeposits/${mirrorId}`, {
            orderId: `${provider}_${trxId}`,
            userId,
            provider,
            currency: "BDT",
            amountUsd: creditUsd,
            amountBdt: Math.round(Number(amountBdt) * 100) / 100,
            exchangeRate: Number(depDoc.data.usdToBdtRate || 120),
            status: "VERIFIED",
            gatewayRef: referenceCode || String(depDoc.data.referenceCode || ""),
            gatewayTxId: trxId,
            checkoutUrl: "",
            verifiedAt: now,
            createdAt: now,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `advertiserWallets/${userId}`, {
            ...w,
            userId,
            availableUsd: nextAvail,
            totalDepositedUsd: nextTotalDep,
            updatedAt: now,
          }),
          ledgerWrite(cfg, userId, "DEPOSIT", creditUsd, {
            depositOrderId: mirrorId,
            note: `Verified ${provLabel} deposit ৳${Number(amountBdt).toFixed(2)} (TrxID: ${trxId})`,
            balanceAfterUsd: nextAvail,
          }, now),
          makeVerifLogWrite(cfg, {
            action: "VERIFIED_CREDIT",
            provider,
            trxId,
            depositRequestId: depDoc.id,
            userId,
            amountBdt: Math.round(Number(amountBdt) * 100) / 100,
            amountUsd: creditUsd,
            verificationMethod,
            actor: actorLabel || "SYSTEM",
            details: notes || `Atomic credit via ${verificationMethod}`,
          }, now),
        ];
        await fsCommit(cfg, accessToken, writes);
        await notifyMarketplaceUser(cfg, accessToken, {
          uid: userId,
          notifId: `n_mfs_ok_${Date.now()}`,
          title: `${provLabel} Deposit Verified`,
          body: `৳${Number(amountBdt).toFixed(0)} ($${creditUsd.toFixed(2)}) added to your Advertiser Wallet.`,
          targetScreen: "ADVERTISER_WALLET",
          targetId: mirrorId,
          now,
        });
        return { creditUsd, nextAvail };
      };

      // Public-to-authenticated: bKash/Nagad gateway configuration (never leaks trusted sender IDs!)
      if (path === "/api/marketplace/deposit/mfs-info") {
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        const gw = mpGatewayStatus(env, appCfg);
        const liveRate = await fetchLiveUsdToBdtRate(appCfg);
        const bkConfigured = Boolean(gw.depositBkashNumber);
        const ngConfigured = Boolean(gw.depositNagadNumber);
        return jsonResponse({
          ok: true,
          usdToBdtRate: liveRate.rate,
          rateSource: liveRate.source,
          rateFetchedAtMs: liveRate.fetchedAtMs,
          methods: [
            {
              provider: "BKASH",
              label: "bKash",
              enabled: gw.depositBkashEnabled && bkConfigured,
              configured: bkConfigured,
              adminEnabled: gw.depositBkashEnabled,
              disabledReason: !gw.depositBkashEnabled ? "ADMIN_DISABLED" : (!bkConfigured ? "NUMBER_NOT_SET" : ""),
              receiveNumber: gw.depositBkashNumber,
              minAmountBdt: gw.depositMinBkashBdt,
              minAmountUsd: ceilUsd2(gw.depositMinBkashBdt / liveRate.rate),
              logoUrl: gw.depositLogoBkashUrl,
              priority: gw.depositPriorityBkash,
              etaLabel: "~1–3 min",
              tags: ["~1–3 min", "No Fee", "Lowest Deposit"],
            },
            {
              provider: "NAGAD",
              label: "Nagad",
              enabled: gw.depositNagadEnabled && ngConfigured,
              configured: ngConfigured,
              adminEnabled: gw.depositNagadEnabled,
              disabledReason: !gw.depositNagadEnabled ? "ADMIN_DISABLED" : (!ngConfigured ? "NUMBER_NOT_SET" : ""),
              receiveNumber: gw.depositNagadNumber,
              minAmountBdt: gw.depositMinNagadBdt,
              minAmountUsd: ceilUsd2(gw.depositMinNagadBdt / liveRate.rate),
              logoUrl: gw.depositLogoNagadUrl,
              priority: gw.depositPriorityNagad,
              etaLabel: "~1–3 min",
              tags: ["~1–3 min", "No Fee", "Lowest Deposit"],
            },
          ],
        });
      }

      // Create bKash/Nagad deposit request — accepts amountUsd (CEIL to BDT) OR amountBdt; NO expiry window!
      if (path === "/api/marketplace/deposit/mfs-init") {
        const provider = normalizeMfsProvider(body.provider);
        if (!provider) return jsonResponse({ ok: false, error: "Select bKash or Nagad." }, 400);
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        const gw = mpGatewayStatus(env, appCfg);
        const liveRate = await fetchLiveUsdToBdtRate(appCfg);
        const enabled = provider === "BKASH" ? gw.depositBkashEnabled : gw.depositNagadEnabled;
        const receiveNumber = provider === "BKASH" ? gw.depositBkashNumber : gw.depositNagadNumber;
        const minBdt = provider === "BKASH" ? gw.depositMinBkashBdt : gw.depositMinNagadBdt;
        const minUsd = ceilUsd2(minBdt / liveRate.rate);
        if (!enabled) {
          return jsonResponse({
            ok: false,
            error: `${provider === "BKASH" ? "bKash" : "Nagad"} deposit is turned off by Admin right now.`,
          }, 403);
        }
        if (!receiveNumber) {
          return jsonResponse({
            ok: false,
            error: `${provider === "BKASH" ? "bKash" : "Nagad"} receiving number is not set in Admin Settings yet.`,
          }, 403);
        }

        const rawUsd = Number(body.amountUsd);
        const rawBdt = Number(body.amountBdt);
        let amountUsd = 0;
        let amountBdt = 0;
        if (Number.isFinite(rawUsd) && rawUsd > 0) {
          amountUsd = ceilUsd2(rawUsd);
          amountBdt = ceilBdt(amountUsd * liveRate.rate);
          if (amountUsd + 1e-9 < minUsd || amountBdt < minBdt || amountUsd > 5000) {
            return jsonResponse({
              ok: false,
              error: `Minimum deposit for ${provider === "BKASH" ? "bKash" : "Nagad"} is $${minUsd.toFixed(2)} USD (৳${ceilBdt(minBdt)}).`,
            }, 400);
          }
        } else {
          if (!Number.isFinite(rawBdt) || rawBdt < minBdt || rawBdt > 200000) {
            return jsonResponse({
              ok: false,
              error: `Minimum deposit for ${provider === "BKASH" ? "bKash" : "Nagad"} is ৳${ceilBdt(minBdt)} (≈ $${minUsd.toFixed(2)} USD).`,
            }, 400);
          }
          amountBdt = ceilBdt(rawBdt);
          amountUsd = ceilUsd2(amountBdt / liveRate.rate);
        }

        const userDoc = await fsGet(cfg, accessToken, `users/${auth.uid}`);
        const userName = String(userDoc?.data?.displayName || auth.name || "User").slice(0, 80);
        const userEmail = String(userDoc?.data?.email || auth.email || "").slice(0, 120);

        let refCode = makeMfsRefCode();
        for (let i = 0; i < 4; i++) {
          const dup = await fsQuery(cfg, accessToken, "depositRequests", [fieldFilterEq("referenceCode", refCode)], 1);
          if (!dup.length) break;
          refCode = makeMfsRefCode();
        }

        const reqId = sanitizeDocId(`dr_${provider.toLowerCase()}_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`, "dr_");
        const now = new Date();
        const docData = {
          id: reqId,
          userId: auth.uid,
          userName,
          userEmail,
          provider,
          amountBdt,
          amountUsd,
          usdToBdtRate: liveRate.rate,
          rateSource: liveRate.source,
          receiveNumber,
          referenceCode: refCode,
          status: "WAITING_PAYMENT",
          verificationMethod: "",
          trxId: "",
          senderAddress: "",
          note: "",
          etaLabel: "~1–3 min",
          hasExpiry: false,
          createdAt: now,
          updatedAt: now,
        };
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `depositRequests/${reqId}`, docData),
        ]);
        return jsonResponse({
          ok: true,
          request: { ...docData, createdAtMs: now.getTime(), updatedAtMs: now.getTime() },
        });
      }

      // User fetches own bKash/Nagad deposit requests (no expiry)
      if (path === "/api/marketplace/deposit/mfs-status") {
        const requestId = String(body.requestId || "").trim();
        if (requestId) {
          const d = await fsGet(cfg, accessToken, `depositRequests/${requestId}`);
          if (!d || String(d.data.userId) !== auth.uid) {
            return jsonResponse({ ok: false, error: "Deposit request not found." }, 404);
          }
          return jsonResponse({ ok: true, request: { id: d.id, ...d.data } });
        }
        const docs = await fsQuery(cfg, accessToken, "depositRequests", [fieldFilterEq("userId", auth.uid)], 30);
        const requests = docs
          .map((d) => ({ id: d.id, ...d.data }))
          .sort((a, b) => String(b.updatedAt || b.createdAt || "").localeCompare(String(a.updatedAt || a.createdAt || "")));
        return jsonResponse({ ok: true, requests });
      }

      // User taps "অটো ভেরিফাই হয়নি?" -> submits TrxID -> checks DB -> pings Admin phone if missing!
      if (path === "/api/marketplace/deposit/mfs-verify-trxid") {
        const reqId = String(body.requestId || "").trim();
        const rawTrxId = normalizeTrxId(body.trxId);
        if (!reqId || rawTrxId.length < 5) {
          return jsonResponse({
            ok: false,
            error: "Please enter a valid Transaction ID (TrxID).",
          }, 400);
        }
        const depDoc = await fsGet(cfg, accessToken, `depositRequests/${reqId}`);
        if (!depDoc || String(depDoc.data.userId) !== auth.uid) {
          return jsonResponse({ ok: false, error: "Deposit request not found." }, 404);
        }
        if (depDoc.data.status === "VERIFIED") {
          return jsonResponse({ ok: true, status: "VERIFIED", request: { id: depDoc.id, ...depDoc.data } });
        }
        if (depDoc.data.status === "REJECTED") {
          return jsonResponse({ ok: false, status: "REJECTED", error: "This deposit request was rejected. Please contact support." }, 400);
        }

        const provider = normalizeMfsProvider(depDoc.data.provider);
        const txId = mfsTxDocId(provider, rawTrxId);
        const existingTx = await fsGet(cfg, accessToken, `paymentTransactions/${txId}`);
        const now = new Date();

        if (existingTx) {
          if (existingTx.data.status === "VERIFIED") {
            if (String(existingTx.data.depositRequestId) === depDoc.id && String(existingTx.data.userId) === auth.uid) {
              return jsonResponse({ ok: true, status: "VERIFIED", request: { id: depDoc.id, ...depDoc.data } });
            }
            // Duplicate TrxID claimed by another user/request -> log suspicious audit
            await fsCommit(cfg, accessToken, [
              makeVerifLogWrite(cfg, {
                action: "DUPLICATE_TRXID_ATTEMPT",
                provider,
                trxId: rawTrxId,
                depositRequestId: depDoc.id,
                userId: auth.uid,
                amountBdt: Number(depDoc.data.amountBdt || 0),
                verificationMethod: "MANUAL_TRXID",
                actor: auth.uid,
                details: "User attempted to reuse an already verified TrxID.",
              }, now),
            ]);
            return jsonResponse({
              ok: false,
              status: "DUPLICATE",
              error: "এই Transaction ID টি আগেই ব্যবহৃত হয়েছে।",
            }, 409);
          }

          // Unmatched trusted SMS already exists! Match provider + amount strictly
          const smsAmount = Number(existingTx.data.amountBdt || 0);
          const reqAmount = Number(depDoc.data.amountBdt || 0);
          const sameAmount = Math.abs(smsAmount - reqAmount) <= 0.5;
          const isMatchableSource = existingTx.data.source === "AUTO_SMS" || existingTx.data.source === "MANUAL_SMS";
          if (isMatchableSource && sameAmount) {
            const creditRes = await executeMfsAtomicCredit({
              depDoc,
              txDocId: txId,
              provider,
              trxId: rawTrxId,
              amountBdt: smsAmount,
              amountUsd: Number(depDoc.data.amountUsd || 0),
              senderAddress: existingTx.data.senderAddress || "",
              referenceCode: existingTx.data.referenceCode || depDoc.data.referenceCode || "",
              verificationMethod: existingTx.data.source === "MANUAL_SMS" ? "MANUAL_ADMIN_SMS" : "MANUAL_TRXID",
              source: existingTx.data.source,
              actorLabel: auth.uid,
              notes: existingTx.data.source === "MANUAL_SMS"
                ? "Matched Admin-recorded missing SMS via user TrxID submission."
                : "Matched synced trusted SMS via user TrxID submission.",
              transactionTimeMs: existingTx.data.transactionTimeMs || Date.now(),
            });
            return jsonResponse({
              ok: true,
              status: "VERIFIED",
              amountBdt: smsAmount,
              amountUsd: creditRes.creditUsd,
              availableUsd: creditRes.nextAvail,
              message: "পেমেন্ট সফলভাবে ভেরিফাই হয়েছে এবং ব্যালেন্স যোগ করা হয়েছে!",
            });
          } else if (isMatchableSource && !sameAmount) {
            // Amount mismatch — mark suspicious, never auto-credit!
            await fsCommit(cfg, accessToken, [
              fsSetWrite(cfg, `depositRequests/${depDoc.id}`, {
                ...depDoc.data,
                status: "SUSPICIOUS",
                trxId: rawTrxId,
                verificationMethod: "MANUAL_TRXID",
                note: `Amount mismatch: requested ৳${reqAmount}, SMS ৳${smsAmount}`,
                updatedAt: now,
              }),
              makeVerifLogWrite(cfg, {
                action: "AMOUNT_MISMATCH_SUSPICIOUS",
                provider,
                trxId: rawTrxId,
                depositRequestId: depDoc.id,
                userId: auth.uid,
                amountBdt: reqAmount,
                verificationMethod: "MANUAL_TRXID",
                actor: auth.uid,
                details: `Requested ৳${reqAmount} but SMS had ৳${smsAmount}. Flagged suspicious.`,
              }, now),
            ]);
            return jsonResponse({
              ok: false,
              status: "SUSPICIOUS",
              error: `টাকার পরিমাণ মিলেনি (অনুরোধকৃত ৳${reqAmount.toFixed(0)}, প্রাপ্ত ৳${smsAmount.toFixed(0)})। অনুগ্রহ করে সাপোর্টে যোগাযোগ করুন।`,
            }, 400);
          }
        }

        // Not in synced DB yet -> check device state & ping Admin phone BEFORE deciding PENDING vs NOT_FOUND!
        const pingId = `ping_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`;
        const pingAtMs = Date.now();
        const deviceDoc = await fsGet(cfg, accessToken, "smsSyncLogs/device_state");
        const adminFcmToken = String(deviceDoc?.data?.fcmToken || "").trim();
        const lastHeartbeatMs = Number(deviceDoc?.data?.lastHeartbeatMs || 0);
        const recentlyOnline = lastHeartbeatMs > 0 && (Date.now() - lastHeartbeatMs) < 120_000;

        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, "smsSyncLogs/ping_state", {
            pendingPingId: pingId,
            pendingTrxId: rawTrxId,
            provider,
            depositRequestId: depDoc.id,
            pingAtMs,
            ackPingId: String(deviceDoc?.data?.ackPingId || ""),
            updatedAt: now,
          }),
        ]);

        let pingSent = false;
        if (adminFcmToken) {
          pingSent = await sendFcmMfsPing(adminFcmToken, {
            type: "MFS_SMS_CHECK",
            pingId,
            trxId: rawTrxId,
            provider,
            depositRequestId: depDoc.id,
            ts: pingAtMs,
          });
        }

        // Wait up to ~6 seconds for Admin phone ack OR freshly synced matching SMS!
        let phoneResponded = false;
        if (pingSent) {
          for (let attempt = 0; attempt < 8; attempt++) {
            await new Promise((r) => setTimeout(r, 750));
            const [freshDep, freshTx, freshDevice] = await Promise.all([
              fsGet(cfg, accessToken, `depositRequests/${depDoc.id}`),
              fsGet(cfg, accessToken, `paymentTransactions/${txId}`),
              fsGet(cfg, accessToken, "smsSyncLogs/device_state"),
            ]);
            if (freshDep?.data?.status === "VERIFIED") {
              return jsonResponse({
                ok: true,
                status: "VERIFIED",
                amountBdt: Number(freshDep.data.amountBdt || depDoc.data.amountBdt || 0),
                amountUsd: Number(freshDep.data.amountUsd || depDoc.data.amountUsd || 0),
                message: "পেমেন্ট সফলভাবে ভেরিফাই হয়েছে এবং ব্যালেন্স যোগ করা হয়েছে!",
              });
            }
            if (freshTx && freshTx.data.status !== "VERIFIED" && (freshTx.data.source === "AUTO_SMS" || freshTx.data.source === "MANUAL_SMS")) {
              const smsAmt = Number(freshTx.data.amountBdt || 0);
              const reqAmt = Number(depDoc.data.amountBdt || 0);
              if (Math.abs(smsAmt - reqAmt) <= 0.5) {
                const creditRes = await executeMfsAtomicCredit({
                  depDoc,
                  txDocId: txId,
                  provider,
                  trxId: rawTrxId,
                  amountBdt: smsAmt,
                  amountUsd: Number(depDoc.data.amountUsd || 0),
                  senderAddress: freshTx.data.senderAddress || "",
                  referenceCode: freshTx.data.referenceCode || depDoc.data.referenceCode || "",
                  verificationMethod: "MANUAL_TRXID",
                  source: "MANUAL_TRXID",
                  actorLabel: auth.uid,
                  notes: "Matched after on-demand Admin phone sync ping.",
                  transactionTimeMs: freshTx.data.transactionTimeMs || Date.now(),
                });
                return jsonResponse({
                  ok: true,
                  status: "VERIFIED",
                  amountBdt: smsAmt,
                  amountUsd: creditRes.creditUsd,
                  availableUsd: creditRes.nextAvail,
                  message: "পেমেন্ট সফলভাবে ভেরিফাই হয়েছে এবং ব্যালেন্স যোগ করা হয়েছে!",
                });
              }
            }
            if (freshDevice?.data?.ackPingId === pingId) {
              phoneResponded = true;
              break;
            }
          }
        }

        const isPhoneOnline = phoneResponded || recentlyOnline;
        if (isPhoneOnline) {
          // Admin device IS online & synced, yet no matching SMS exists -> do NOT leave PENDING!
          await fsCommit(cfg, accessToken, [
            fsSetWrite(cfg, `depositRequests/${depDoc.id}`, {
              ...depDoc.data,
              status: "WAITING_PAYMENT",
              trxId: rawTrxId,
              verificationMethod: "MANUAL_TRXID",
              updatedAt: new Date(),
            }),
            makeVerifLogWrite(cfg, {
              action: "TRXID_NOT_FOUND_ONLINE",
              provider,
              trxId: rawTrxId,
              depositRequestId: depDoc.id,
              userId: auth.uid,
              amountBdt: Number(depDoc.data.amountBdt || 0),
              verificationMethod: "MANUAL_TRXID",
              actor: auth.uid,
              details: "Admin device online; TrxID not found in synced trusted SMS.",
            }, new Date()),
          ]);
          return jsonResponse({
            ok: false,
            status: "NOT_FOUND",
            phoneOnline: true,
            error: "সঠিক Transaction ID পাওয়া যায়নি। অনুগ্রহ করে TrxID ও পরিমাণ মিলিয়ে আবার চেষ্টা করুন অথবা সাপোর্টে যোগাযোগ করুন।",
          }, 404);
        }

        // Admin device is genuinely OFFLINE -> save PENDING so SMS arrival auto-verifies later
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `depositRequests/${depDoc.id}`, {
            ...depDoc.data,
            status: "PENDING",
            trxId: rawTrxId,
            verificationMethod: "MANUAL_TRXID",
            updatedAt: new Date(),
          }),
          makeVerifLogWrite(cfg, {
            action: "MANUAL_VERIFY_OFFLINE_PENDING",
            provider,
            trxId: rawTrxId,
            depositRequestId: depDoc.id,
            userId: auth.uid,
            amountBdt: Number(depDoc.data.amountBdt || 0),
            verificationMethod: "MANUAL_TRXID",
            actor: auth.uid,
            details: "Admin device offline; saved PENDING with TrxID.",
          }, new Date()),
        ]);

        const busyMsg = provider === "NAGAD"
          ? "নগদ সার্ভার বিজি, একটু পর অটো ভেরিফাই না হলে আবার চেষ্টা করুন বা সাপোর্টে যোগাযোগ করুন।"
          : (provider === "BKASH"
            ? "বিকাশ সার্ভার বিজি, একটু পর অটো ভেরিফাই না হলে আবার চেষ্টা করুন বা সাপোর্টে যোগাযোগ করুন।"
            : MFS_OFFLINE_MESSAGE_BN);

        return jsonResponse({
          ok: true,
          status: "PENDING",
          phoneOnline: false,
          message: busyMsg,
        });
      }

      // Admin device heartbeat + FCM token registration + ping ack
      if (path === "/api/admin/mfs/heartbeat") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const now = new Date();
        const prev = await fsGet(cfg, accessToken, "smsSyncLogs/device_state");
        const fcmToken = String(body.fcmToken || prev?.data?.fcmToken || "").trim();
        const ackPingId = String(body.pingId || prev?.data?.ackPingId || "").trim();
        const pendingCount = Math.max(0, Number(body.pendingQueueCount ?? prev?.data?.pendingQueueCount ?? 0));
        const syncedCount = Math.max(0, Number(body.syncedQueueCount ?? prev?.data?.syncedQueueCount ?? 0));
        const failedCount = Math.max(0, Number(body.failedQueueCount ?? prev?.data?.failedQueueCount ?? 0));
        const monitoringEnabled = typeof body.monitoringEnabled === "boolean"
          ? body.monitoringEnabled
          : Boolean(prev?.data?.monitoringEnabled ?? false);
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, "smsSyncLogs/device_state", {
            fcmToken,
            lastHeartbeatMs: Date.now(),
            ackPingId,
            pendingQueueCount: pendingCount,
            syncedQueueCount: syncedCount,
            failedQueueCount: failedCount,
            monitoringEnabled,
            updatedAt: now,
          }),
        ]);
        return jsonResponse({ ok: true, serverTimeMs: Date.now() });
      }

      // Admin App SMS Batch Ingest (strict server-side trusted sender check; untrusted SMS IGNORED without storing!)
      if (path === "/api/admin/mfs/sms-ingest") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const events = Array.isArray(body.events) ? body.events.slice(0, 50) : [];
        const pingId = String(body.pingId || "").trim();
        const now = new Date();
        const senderDocs = await fsQuery(cfg, accessToken, "trustedSenders", [], 100);
        const activeSenderMap = new Map(); // provider -> Set(senderId.toUpperCase())
        for (const sd of senderDocs) {
          if (sd.data?.enabled === false) continue;
          const prov = normalizeMfsProvider(sd.data?.provider);
          const sid = String(sd.data?.senderId || "").trim().toUpperCase();
          if (!prov || !sid) continue;
          if (!activeSenderMap.has(prov)) activeSenderMap.set(prov, new Set());
          activeSenderMap.get(prov).add(sid);
        }

        let syncedCount = 0;
        let autoMatchedCount = 0;
        let ignoredUntrustedCount = 0;
        let duplicateCount = 0;

        for (const ev of events) {
          const provider = normalizeMfsProvider(ev?.provider);
          const senderAddress = String(ev?.senderAddress || "").trim();
          const trxId = normalizeTrxId(ev?.trxId);
          const amountBdt = Math.round(Number(ev?.amountBdt || 0) * 100) / 100;
          const referenceCode = normalizeRefCode(ev?.referenceCode);
          const receivedAtMs = Number(ev?.receivedAtMs || Date.now());

          // STRICT trusted sender check: if empty or mismatch -> IGNORE completely, do NOT store!
          const allowedSet = activeSenderMap.get(provider);
          if (!provider || !trxId || amountBdt <= 0 || !allowedSet || !allowedSet.has(senderAddress.toUpperCase())) {
            ignoredUntrustedCount++;
            continue;
          }

          const txId = mfsTxDocId(provider, trxId);
          const existingTx = await fsGet(cfg, accessToken, `paymentTransactions/${txId}`);
          if (existingTx) {
            duplicateCount++;
            continue;
          }

          // Try automatic match against open depositRequests:
          // 1) Exact user-submitted TrxID match on PENDING request
          let matchedDep = null;
          let matchMethod = "AUTO_SMS";
          const byTrx = await fsQuery(cfg, accessToken, "depositRequests", [fieldFilterEq("trxId", trxId)], 5);
          matchedDep = byTrx.find((d) =>
            normalizeMfsProvider(d.data.provider) === provider &&
            (d.data.status === "PENDING" || d.data.status === "WAITING_PAYMENT") &&
            Math.abs(Number(d.data.amountBdt || 0) - amountBdt) <= 0.5
          ) || null;

          if (matchedDep) {
            matchMethod = "MANUAL_TRXID";
          }

          if (matchedDep) {
            await executeMfsAtomicCredit({
              depDoc: matchedDep,
              txDocId: txId,
              provider,
              trxId,
              amountBdt,
              amountUsd: Number(matchedDep.data.amountUsd || 0),
              senderAddress,
              referenceCode: referenceCode || matchedDep.data.referenceCode || "",
              verificationMethod: matchMethod,
              source: "AUTO_SMS",
              actorLabel: "AUTO_SMS_MONITOR",
              notes: "Auto-verified from Admin trusted SMS monitor.",
              transactionTimeMs: receivedAtMs,
            });
            autoMatchedCount++;
            syncedCount++;
          } else {
            // Store valid trusted payment SMS waiting for a user TrxID claim (no unmatched personal SMS ever reaches here!)
            await fsCommit(cfg, accessToken, [
              fsSetWrite(cfg, `paymentTransactions/${txId}`, {
                id: txId,
                provider,
                trxId,
                amountBdt,
                amountUsd: 0,
                referenceCode,
                senderAddress,
                transactionTimeMs: receivedAtMs,
                receivedAtMs: Date.now(),
                source: "AUTO_SMS",
                verificationMethod: "AUTO_SMS",
                status: "WAITING_SYNC",
                depositRequestId: "",
                userId: "",
                userName: "",
                notes: "Trusted SMS received; awaiting matching deposit request or TrxID claim.",
                createdAt: now,
                updatedAt: now,
              }),
            ]);
            syncedCount++;
          }
        }

        const logId = sanitizeDocId(`sl_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`, "sl_");
        const prevDev = await fsGet(cfg, accessToken, "smsSyncLogs/device_state");
        const devWrites = [
          fsSetWrite(cfg, "smsSyncLogs/device_state", {
            ...(prevDev?.data || {}),
            lastHeartbeatMs: Date.now(),
            ackPingId: pingId || String(prevDev?.data?.ackPingId || ""),
            pendingQueueCount: Math.max(0, Number(body.pendingQueueCount ?? prevDev?.data?.pendingQueueCount ?? 0)),
            syncedQueueCount: Math.max(0, Number(body.syncedQueueCount ?? prevDev?.data?.syncedQueueCount ?? 0)),
            failedQueueCount: Math.max(0, Number(body.failedQueueCount ?? prevDev?.data?.failedQueueCount ?? 0)),
            updatedAt: now,
          }),
        ];
        if (events.length > 0 || pingId) {
          devWrites.push(
            fsSetWrite(cfg, `smsSyncLogs/${logId}`, {
              id: logId,
              receivedEvents: events.length,
              syncedCount,
              autoMatchedCount,
              duplicateCount,
              ignoredUntrustedCount,
              pingId,
              createdAt: now,
            })
          );
        }
        await fsCommit(cfg, accessToken, devWrites);

        return jsonResponse({
          ok: true,
          syncedCount,
          autoMatchedCount,
          duplicateCount,
          ignoredUntrustedCount,
        });
      }

      // Admin Payment Verification Overview (all 9 stats + senders + transactions + requests + sync logs)
      if (path === "/api/admin/mfs/overview") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const [senderDocs, txDocs, reqDocs, syncDocs, deviceDoc] = await Promise.all([
          fsQuery(cfg, accessToken, "trustedSenders", [], 100),
          fsQuery(cfg, accessToken, "paymentTransactions", [], 200),
          fsQuery(cfg, accessToken, "depositRequests", [], 150),
          fsQuery(cfg, accessToken, "smsSyncLogs", [], 40),
          fsGet(cfg, accessToken, "smsSyncLogs/device_state"),
        ]);

        const transactions = txDocs
          .map((d) => ({ id: d.id, ...d.data }))
          .sort((a, b) => Number(b.receivedAtMs || b.transactionTimeMs || 0) - Number(a.receivedAtMs || a.transactionTimeMs || 0));
        const depositRequests = reqDocs
          .map((d) => ({ id: d.id, ...d.data }))
          .sort((a, b) => String(b.updatedAt || b.createdAt || "").localeCompare(String(a.updatedAt || a.createdAt || "")));
        const trustedSenders = senderDocs
          .map((d) => ({ id: d.id, ...d.data }))
          .sort((a, b) => String(a.provider || "").localeCompare(String(b.provider || "")));
        const syncLogs = syncDocs
          .filter((d) => d.id !== "device_state" && d.id !== "ping_state")
          .map((d) => ({ id: d.id, ...d.data }))
          .sort((a, b) => String(b.createdAt || "").localeCompare(String(a.createdAt || "")))
          .slice(0, 20);

        const verifiedTxs = transactions.filter((t) => t.status === "VERIFIED");
        const autoVerified = verifiedTxs.filter((t) => t.verificationMethod === "AUTO_SMS").length;
        const manualRequests = depositRequests.filter((r) => r.verificationMethod === "MANUAL_TRXID").length;
        const pending = depositRequests.filter((r) => r.status === "PENDING").length;
        const rejected = transactions.filter((t) => t.status === "REJECTED").length + depositRequests.filter((r) => r.status === "REJECTED").length;
        const suspicious = transactions.filter((t) => t.status === "SUSPICIOUS").length + depositRequests.filter((r) => r.status === "SUSPICIOUS").length;
        const waitingForSync = transactions.filter((t) => t.status === "WAITING_SYNC").length;
        const totalDepositAmountBdt = Math.round(verifiedTxs.reduce((s, t) => s + Number(t.amountBdt || 0), 0) * 100) / 100;
        const totalDepositAmountUsd = usdRound(verifiedTxs.reduce((s, t) => s + Number(t.amountUsd || 0), 0));

        return jsonResponse({
          ok: true,
          stats: {
            totalTransactions: transactions.length,
            verified: verifiedTxs.length,
            pending,
            autoVerified,
            manualRequests,
            rejected,
            suspicious,
            waitingForSync,
            totalDepositAmountBdt,
            totalDepositAmountUsd,
          },
          deviceHealth: deviceDoc?.data || {
            lastHeartbeatMs: 0,
            pendingQueueCount: 0,
            syncedQueueCount: 0,
            failedQueueCount: 0,
            monitoringEnabled: false,
          },
          trustedSenders,
          transactions,
          depositRequests,
          syncLogs,
        });
      }

      if (path === "/api/admin/mfs/senders/save") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const provider = normalizeMfsProvider(body.provider);
        const senderId = String(body.senderId || "").trim().slice(0, 40);
        const label = String(body.label || "").trim().slice(0, 60);
        const enabled = body.enabled !== false;
        if (!provider || senderId.length < 2) {
          return jsonResponse({ error: "Provider and valid Sender ID are required." }, 400);
        }
        const docId = sanitizeDocId(`ts_${provider.toLowerCase()}_${senderId.toLowerCase()}`, "ts_");
        const now = new Date();
        const prev = await fsGet(cfg, accessToken, `trustedSenders/${docId}`);
        const payload = {
          id: docId,
          provider,
          senderId,
          label: label || `${provider === "BKASH" ? "bKash" : "Nagad"} Official`,
          enabled,
          createdAt: prev?.data?.createdAt || now,
          updatedAt: now,
        };
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `trustedSenders/${docId}`, payload),
          makeVerifLogWrite(cfg, {
            action: prev ? "SENDER_UPDATED" : "SENDER_ADDED",
            provider,
            trxId: "",
            depositRequestId: "",
            userId: auth.uid,
            amountBdt: 0,
            verificationMethod: "ADMIN_CONFIG",
            actor: auth.email || "OWNER",
            details: `${enabled ? "Enabled" : "Disabled"} trusted sender: ${senderId}`,
          }, now),
        ]);
        return jsonResponse({ ok: true, sender: payload });
      }

      if (path === "/api/admin/mfs/senders/delete") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const id = String(body.id || "").trim();
        if (!id) return jsonResponse({ error: "Missing sender id." }, 400);
        await fsCommit(cfg, accessToken, [
          fsDeleteWrite(cfg, `trustedSenders/${id}`),
        ]);
        return jsonResponse({ ok: true, id });
      }

      // Admin Approve / Reject / Flag pending or suspicious request/transaction
      if (path === "/api/admin/mfs/transaction/action") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const action = String(body.action || "").trim().toUpperCase();
        const depositRequestId = String(body.depositRequestId || "").trim();
        const note = String(body.note || "").trim().slice(0, 300);
        if (!depositRequestId || !["APPROVE", "REJECT", "SUSPICIOUS"].includes(action)) {
          return jsonResponse({ error: "Invalid request or action." }, 400);
        }
        const depDoc = await fsGet(cfg, accessToken, `depositRequests/${depositRequestId}`);
        if (!depDoc) return jsonResponse({ error: "Deposit request not found." }, 404);
        if (depDoc.data.status === "VERIFIED") {
          return jsonResponse({ error: "Deposit request is already verified." }, 409);
        }
        const now = new Date();
        const provider = normalizeMfsProvider(depDoc.data.provider);
        const trxId = normalizeTrxId(body.trxId || depDoc.data.trxId || `ADM${Date.now()}`);
        if (action === "APPROVE") {
          const txId = mfsTxDocId(provider, trxId);
          const dupTx = await fsGet(cfg, accessToken, `paymentTransactions/${txId}`);
          if (dupTx && dupTx.data.status === "VERIFIED") {
            return jsonResponse({ error: "This TrxID is already verified on another deposit." }, 409);
          }
          const res = await executeMfsAtomicCredit({
            depDoc,
            txDocId: txId,
            provider,
            trxId,
            amountBdt: Number(body.amountBdt || depDoc.data.amountBdt || 0),
            amountUsd: Number(depDoc.data.amountUsd || 0),
            senderAddress: String(depDoc.data.senderAddress || "ADMIN_APPROVED"),
            referenceCode: String(depDoc.data.referenceCode || ""),
            verificationMethod: "ADMIN_MANUAL",
            source: "ADMIN_MANUAL",
            actorLabel: auth.email || "OWNER",
            notes: note || "Approved manually by Admin.",
          });
          return jsonResponse({ ok: true, status: "VERIFIED", amountUsd: res.creditUsd, availableUsd: res.nextAvail });
        }
        const nextStatus = action === "REJECT" ? "REJECTED" : "SUSPICIOUS";
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `depositRequests/${depDoc.id}`, {
            ...depDoc.data,
            status: nextStatus,
            note,
            updatedAt: now,
          }),
          makeVerifLogWrite(cfg, {
            action: `ADMIN_${nextStatus}`,
            provider,
            trxId,
            depositRequestId: depDoc.id,
            userId: String(depDoc.data.userId || ""),
            amountBdt: Number(depDoc.data.amountBdt || 0),
            verificationMethod: "ADMIN_MANUAL",
            actor: auth.email || "OWNER",
            details: note || `Marked ${nextStatus} by Admin.`,
          }, now),
        ]);
        return jsonResponse({ ok: true, status: nextStatus });
      }

      // Admin Missing SMS Entry — records a missed bKash/Nagad SMS as UNMATCHED (NO direct credit!)
      // When the user later enters this TrxID in "অটো ভেরিফাই হয়নি?", it verifies & credits automatically.
      if (path === "/api/admin/mfs/transaction/manual-create") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const provider = normalizeMfsProvider(body.provider);
        const amountBdt = ceilBdt(Number(body.amountBdt || 0));
        const trxId = normalizeTrxId(body.trxId);
        const referenceCode = normalizeRefCode(body.referenceCode);
        const senderAddress = String(body.senderAddress || "").trim().slice(0, 64);
        const notes = String(body.notes || "").trim().slice(0, 300);
        const txTimeMs = Number(body.transactionTimeMs || Date.now()) || Date.now();

        if (!provider || amountBdt <= 0 || trxId.length < 4) {
          return jsonResponse({ error: "Provider, valid Amount (BDT), and TrxID are required." }, 400);
        }
        const txId = mfsTxDocId(provider, trxId);
        const existingTx = await fsGet(cfg, accessToken, `paymentTransactions/${txId}`);
        if (existingTx) {
          const msg = existingTx.data.status === "VERIFIED"
            ? "Duplicate TrxID! This transaction was already verified & credited."
            : "This TrxID is already recorded and waiting for user verification.";
          return jsonResponse({ error: msg }, 409);
        }
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const liveRate = await fetchLiveUsdToBdtRate(appCfgDoc?.data || {});
        const now = new Date();
        const txDoc = {
          id: txId,
          provider,
          trxId,
          amountBdt,
          amountUsd: ceilUsd2(amountBdt / liveRate.rate),
          usdToBdtRate: liveRate.rate,
          referenceCode,
          senderAddress: senderAddress || `${provider}_MANUAL_SMS`,
          userId: "",
          userName: "Unclaimed SMS",
          depositRequestId: "",
          verificationMethod: "MANUAL_ADMIN_SMS",
          source: "MANUAL_SMS",
          status: "UNMATCHED",
          notes: notes || "Missing SMS recorded manually by Admin.",
          transactionTimeMs: txTimeMs,
          receivedAtMs: Date.now(),
          createdAt: now,
          updatedAt: now,
        };
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `paymentTransactions/${txId}`, txDoc),
          makeVerifLogWrite(cfg, {
            action: "ADMIN_SMS_RECORDED",
            provider,
            trxId,
            depositRequestId: "",
            userId: "",
            amountBdt,
            verificationMethod: "MANUAL_ADMIN_SMS",
            actor: auth.email || "OWNER",
            details: notes || `Missing ${provider} SMS (৳${amountBdt}) recorded for TrxID matching.`,
          }, now),
        ]);
        return jsonResponse({ ok: true, txId, status: "UNMATCHED", amountBdt, trxId });
      }

      if (path === "/api/admin/mfs/users/search") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const q = String(body.query || "").trim().toLowerCase();
        const docs = await fsQuery(cfg, accessToken, "users", [], 100);
        const users = docs
          .map((d) => ({
            userId: d.id,
            displayName: String(d.data?.displayName || "User"),
            email: String(d.data?.email || ""),
          }))
          .filter((u) => !q || u.displayName.toLowerCase().includes(q) || u.email.toLowerCase().includes(q) || u.userId.toLowerCase().includes(q))
          .slice(0, 20);
        return jsonResponse({ ok: true, users });
      }

      // ================================================================
      // Device Uniqueness Hard Block (ONLY ANDROID_ID / Widevine DRM ID)
      // NEVER blocks by device model/name or IP/Wi-Fi!
      // ================================================================
      if (path === "/api/device/bind") {
        const rawAndroidId = String(body.androidId || "").trim().toLowerCase();
        const rawDrmId = String(body.drmId || "").trim().toLowerCase();
        const salt = String(env.DEVICE_HASH_SALT || cfg.projectId || "leaf-rewards-dev-salt").trim();
        const validIds = [];
        if (!isDummyDeviceId(rawAndroidId)) {
          validIds.push({ keyType: "ANDROID_ID", hash: await sha256Hex(`${salt}|aid|${rawAndroidId}`) });
        }
        if (!isDummyDeviceId(rawDrmId)) {
          validIds.push({ keyType: "DRM_ID", hash: await sha256Hex(`${salt}|drm|${rawDrmId}`) });
        }

        const userDoc = await fsGet(cfg, accessToken, `users/${auth.uid}`);
        if (!userDoc) return jsonResponse({ error: "Profile not found" }, 404);
        const u = userDoc.data || {};
        const nowMs = Date.now();
        const now = new Date(nowMs);
        const liveCountry = String(request.headers.get("CF-IPCountry") || "").trim().toUpperCase().slice(0, 2);
        const isVpn = Boolean(body.isVpn);

        // If user already hard-blocked by device check, return existing block info immediately
        if (u.deviceBlocked === true) {
          return jsonResponse({
            ok: true,
            blocked: true,
            reason: u.deviceBlockedReason || "DEVICE_ALREADY_REGISTERED",
            maskedEmail: u.deviceBlockedEmailMasked || "***",
            linkedName: u.deviceBlockedName || "Another account",
          });
        }

        const clearedByAdmin = u.deviceBlockClearedByAdmin === true;
        // Check existing bindings for any valid unique ID (skip auto-block only if Admin explicitly cleared this user)
        const matchedConflict = [];
        if (!clearedByAdmin) {
          for (const item of validIds) {
            const linkDoc = await fsGet(cfg, accessToken, `deviceLinks/${item.hash}`).catch(() => null);
            if (linkDoc?.data?.uid && linkDoc.data.uid !== auth.uid) {
              matchedConflict.push({ item, existing: linkDoc.data });
            }
          }
        }

        if (matchedConflict.length > 0 && !isOwner && !clearedByAdmin) {
          const first = matchedConflict[0].existing;
          const maskedEmail = String(first.maskedEmail || maskEmail(first.email || ""));
          const linkedName = String(first.displayName || "Existing account");
          const otherUid = String(first.uid);
          const myLinked = Array.isArray(u.linkedUids) ? [...new Set([...u.linkedUids, otherUid])] : [otherUid];

          const writes = [
            fsUpdateWrite(cfg, `users/${auth.uid}`, {
              deviceBlocked: true,
              deviceBlockedReason: "DEVICE_ALREADY_REGISTERED",
              deviceBlockedEmailMasked: maskedEmail,
              deviceBlockedName: linkedName,
              linkedUids: myLinked,
              riskFlag: true,
              updatedAt: now,
            }),
            recordRiskEventWrite(cfg, {
              userId: auth.uid,
              eventType: "DEVICE_DUPLICATE_BLOCK",
              details: `Blocked duplicate device (${matchedConflict.map((m) => m.item.keyType).join("+")}) linked to ${otherUid}`,
              country: liveCountry,
              now,
            }),
          ];

          const otherDoc = await fsGet(cfg, accessToken, `users/${otherUid}`).catch(() => null);
          if (otherDoc) {
            const otherLinked = Array.isArray(otherDoc.data?.linkedUids)
              ? [...new Set([...otherDoc.data.linkedUids, auth.uid])]
              : [auth.uid];
            writes.push(
              fsUpdateWrite(cfg, `users/${otherUid}`, {
                linkedUids: otherLinked,
                updatedAt: now,
              })
            );
          }
          await fsCommit(cfg, accessToken, writes);
          return jsonResponse({
            ok: true,
            blocked: true,
            reason: "DEVICE_ALREADY_REGISTERED",
            maskedEmail,
            linkedName,
          });
        }

        // Atomically claim each valid unique device ID with exists:false precondition
        // Prevents rapid concurrent signups on the same phone from letting duplicates slip through!
        const raceConflicts = [];
        for (const item of validIds) {
          const linkDoc = await fsGet(cfg, accessToken, `deviceLinks/${item.hash}`).catch(() => null);
          if (linkDoc?.data?.uid) {
            if (linkDoc.data.uid !== auth.uid) {
              raceConflicts.push({ item, existing: linkDoc.data });
            }
            continue;
          }
          try {
            await fsCommit(cfg, accessToken, [
              fsCreateWrite(cfg, `deviceLinks/${item.hash}`, {
                uid: auth.uid,
                email: String(u.email || auth.email || ""),
                maskedEmail: maskEmail(u.email || auth.email || ""),
                displayName: String(u.displayName || "Player"),
                keyType: item.keyType,
                createdAtMs: nowMs,
                createdAt: now,
              }),
            ]);
          } catch {
            // Atomic create failed -> another account raced and claimed this exact hardware ID first!
            const winnerDoc = await fsGet(cfg, accessToken, `deviceLinks/${item.hash}`).catch(() => null);
            if (winnerDoc?.data?.uid && winnerDoc.data.uid !== auth.uid) {
              raceConflicts.push({ item, existing: winnerDoc.data });
            }
          }
        }

        if (raceConflicts.length > 0 && !isOwner && !clearedByAdmin) {
          const first = raceConflicts[0].existing;
          const maskedEmail = String(first.maskedEmail || maskEmail(first.email || ""));
          const linkedName = String(first.displayName || "Existing account");
          const otherUid = String(first.uid);
          const myLinked = Array.isArray(u.linkedUids) ? [...new Set([...u.linkedUids, otherUid])] : [otherUid];
          const blockWrites = [
            fsUpdateWrite(cfg, `users/${auth.uid}`, {
              deviceBlocked: true,
              deviceBlockedReason: "DEVICE_ALREADY_REGISTERED",
              deviceBlockedEmailMasked: maskedEmail,
              deviceBlockedName: linkedName,
              linkedUids: myLinked,
              riskFlag: true,
              updatedAt: now,
            }),
            recordRiskEventWrite(cfg, {
              userId: auth.uid,
              eventType: "DEVICE_DUPLICATE_BLOCK",
              details: `Blocked duplicate device (atomic race ${raceConflicts.map((m) => m.item.keyType).join("+")}) linked to ${otherUid}`,
              country: liveCountry,
              now,
            }),
          ];
          const otherDoc = await fsGet(cfg, accessToken, `users/${otherUid}`).catch(() => null);
          if (otherDoc) {
            const otherLinked = Array.isArray(otherDoc.data?.linkedUids)
              ? [...new Set([...otherDoc.data.linkedUids, auth.uid])]
              : [auth.uid];
            blockWrites.push(
              fsUpdateWrite(cfg, `users/${otherUid}`, {
                linkedUids: otherLinked,
                updatedAt: now,
              })
            );
          }
          await fsCommit(cfg, accessToken, blockWrites);
          return jsonResponse({
            ok: true,
            blocked: true,
            reason: "DEVICE_ALREADY_REGISTERED",
            maskedEmail,
            linkedName,
          });
        }

        const writes = [];
        const userPatch = {};
        if (liveCountry && liveCountry !== "XX" && liveCountry !== "T1") {
          if (isVpn) {
            writes.push(recordRiskEventWrite(cfg, {
              userId: auth.uid,
              eventType: "VPN_DETECTED",
              details: `VPN active during session (edge country: ${liveCountry})`,
              country: liveCountry,
              now,
            }));
          } else {
            const prevCountry = String(u.lastCountry || "").toUpperCase();
            const prevMs = Number(u.lastCountryAtMs || 0);
            if (prevCountry && prevCountry !== liveCountry && prevMs > 0 && (nowMs - prevMs) < 3 * 3600_000) {
              writes.push(recordRiskEventWrite(cfg, {
                userId: auth.uid,
                eventType: "FAST_COUNTRY_HOP",
                details: `Country changed ${prevCountry} -> ${liveCountry} within ${Math.round((nowMs - prevMs) / 60000)}m`,
                country: liveCountry,
                now,
              }));
            }
            if (prevCountry !== liveCountry || (nowMs - prevMs) > 6 * 3600_000) {
              userPatch.lastCountry = liveCountry;
              userPatch.lastCountryAtMs = nowMs;
              userPatch.updatedAt = now;
            }
          }
        }
        if (Object.keys(userPatch).length > 0) {
          writes.push(fsUpdateWrite(cfg, `users/${auth.uid}`, userPatch));
        }
        if (writes.length > 0) {
          await fsCommit(cfg, accessToken, writes).catch(() => {});
        }
        return jsonResponse({ ok: true, blocked: false, country: liveCountry || u.lastCountry || "" });
      }

      // Silent Risk Event Recorder (invisible to user)
      if (path === "/api/risk/event") {
        const eventType = String(body.eventType || "INFO").trim().toUpperCase().slice(0, 40);
        const details = String(body.details || "").trim().slice(0, 400);
        const liveCountry = String(request.headers.get("CF-IPCountry") || "").trim().toUpperCase().slice(0, 2);
        await fsCommit(cfg, accessToken, [
          recordRiskEventWrite(cfg, { userId: auth.uid, eventType, details, country: liveCountry }),
        ]).catch(() => {});
        return jsonResponse({ ok: true });
      }

      // ================================================================
      // One-Time Referral Code Gate (ZERO instant signup bonus!)
      // ================================================================
      if (path === "/api/referral/apply") {
        const code = String(body.code || "").trim().toUpperCase();
        if (code.length < 4 || code.length > 24) {
          return jsonResponse({ error: "Please enter a valid referral code." }, 400);
        }
        const userDoc = await fsGet(cfg, accessToken, `users/${auth.uid}`);
        if (!userDoc) return jsonResponse({ error: "Profile not found" }, 404);
        const u = userDoc.data || {};
        if (u.banned || u.deviceBlocked) return jsonResponse({ error: "Account is suspended." }, 403);
        if (u.referralLocked || u.referralSkipped || (u.referredBy && String(u.referredBy).trim().length > 0)) {
          return jsonResponse({ error: "Referral code can only be set once." }, 409);
        }
        if (String(u.referralCode || "").toUpperCase() === code) {
          return jsonResponse({ error: "You cannot use your own referral code." }, 400);
        }
        const codeDoc = await fsGet(cfg, accessToken, `referralCodes/${code}`);
        const referrerUid = String(codeDoc?.data?.ownerUid || "").trim();
        if (!referrerUid || referrerUid === auth.uid) {
          return jsonResponse({ error: "Referral code not found." }, 404);
        }
        const refUserDoc = await fsGet(cfg, accessToken, `users/${referrerUid}`);
        if (!refUserDoc) return jsonResponse({ error: "Referrer account not found." }, 404);
        const now = new Date();
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `users/${auth.uid}`, {
            referredBy: code,
            referrerUid,
            referralLocked: true,
            referralSkipped: false,
            updatedAt: now,
          }),
          fsUpdateWrite(cfg, `users/${referrerUid}`, {
            referralCount: Number(refUserDoc.data?.referralCount || 0) + 1,
            updatedAt: now,
          }),
        ]);
        return jsonResponse({ ok: true, referredBy: code });
      }

      if (path === "/api/referral/skip") {
        const userDoc = await fsGet(cfg, accessToken, `users/${auth.uid}`);
        if (!userDoc) return jsonResponse({ error: "Profile not found" }, 404);
        const u = userDoc.data || {};
        if (u.referredBy && String(u.referredBy).trim().length > 0) {
          return jsonResponse({ ok: true, alreadyApplied: true });
        }
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `users/${auth.uid}`, {
            referralSkipped: true,
            referralLocked: true,
            updatedAt: new Date(),
          }),
        ]);
        return jsonResponse({ ok: true, skipped: true });
      }

      // Referrals List & Active/Inactive Progress (2 Conditions: Not Blocked + Min Leaves)
      if (path === "/api/referral/my-stats") {
        const [appCfgDoc, invitedDocs] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsQuery(cfg, accessToken, "users", [fieldFilterEq("referrerUid", auth.uid)], 200),
        ]);
        const appCfg = appCfgDoc?.data || {};
        const minEarned = Math.max(1, Number(appCfg.contestActiveRefMinEarned ?? 100) || 100);
        const referrals = invitedDocs.map((d) => {
          const r = d.data || {};
          const earned = Number(r.nonCheckInEarned || r.totalEarned || 0);
          const uniqueOk = !r.deviceBlocked && !r.banned;
          const earnedOk = earned >= minEarned;
          const active = uniqueOk && earnedOk;
          return {
            uid: d.id,
            maskedName: maskName(r.displayName || "User"),
            earnedLeaves: earned,
            minEarnedLeaves: minEarned,
            earnedQualified: earnedOk,
            uniqueQualified: uniqueOk,
            active,
            joinedAtMs: r.createdAt ? new Date(r.createdAt).getTime() : 0,
          };
        }).sort((a, b) => (b.active - a.active) || (b.earnedLeaves - a.earnedLeaves));
        const activeCount = referrals.filter((r) => r.active).length;
        return jsonResponse({
          ok: true,
          totalCount: referrals.length,
          activeCount,
          inactiveCount: referrals.length - activeCount,
          minEarnedLeaves: minEarned,
          referrals,
        });
      }

      // Separated Eligible-Only Contest Leaderboards (excludes ineligible/blocked/banned users!)
      if (path === "/api/contests/leaderboards") {
        const appCfgDoc = await fsGet(cfg, accessToken, "appConfig/public");
        const appCfg = appCfgDoc?.data || {};
        const lbMinLevel = Math.max(1, Math.min(10, Number(appCfg.contestLeaderboardMinLevel ?? 10) || 10));
        const refMinActive = Math.max(1, Number(appCfg.contestReferralMinActive ?? 10) || 10);
        const refMinIncome = Math.max(0, Number(appCfg.contestReferralMinIncome ?? 1000) || 1000);
        const activeRefMinEarned = Math.max(1, Number(appCfg.contestActiveRefMinEarned ?? 100) || 100);
        const currentMonth = monthUtcIso(new Date());

        const allUsers = await fsQuery(cfg, accessToken, "users", [], 300).catch(() => []);
        const validUsers = allUsers.filter((d) => !d.data?.banned && !d.data?.deviceBlocked);

        const activeRefMap = new Map();
        for (const d of validUsers) {
          const ru = String(d.data?.referrerUid || "");
          const earned = Number(d.data?.nonCheckInEarned || d.data?.totalEarned || 0);
          if (ru && earned >= activeRefMinEarned) {
            activeRefMap.set(ru, (activeRefMap.get(ru) || 0) + 1);
          }
        }

        const lbContest = validUsers
          .map((d) => {
            const u = d.data || {};
            const total = Number(u.totalEarned || 0);
            const lvl = leafLevelFromTotalEarned(total);
            const monthly = u.earnedMonth === currentMonth ? Number(u.monthlyEarned || 0) : 0;
            return { userId: d.id, maskedName: maskName(u.displayName), level: lvl, monthlyCoins: monthly, totalEarned: total };
          })
          .filter((e) => e.level >= lbMinLevel)
          .sort((a, b) => (b.monthlyCoins - a.monthlyCoins) || (b.totalEarned - a.totalEarned))
          .slice(0, 50);

        const refContest = validUsers
          .map((d) => {
            const u = d.data || {};
            const activeRefs = Math.max(Number(u.activeReferralCount || 0), activeRefMap.get(d.id) || 0);
            const refIncome = Number(u.referralIncome || 0);
            return { userId: d.id, maskedName: maskName(u.displayName), activeReferrals: activeRefs, referralIncome: refIncome, totalEarned: Number(u.totalEarned || 0) };
          })
          .filter((e) => e.activeReferrals >= refMinActive && e.referralIncome >= refMinIncome)
          .sort((a, b) => (b.activeReferrals - a.activeReferrals) || (b.referralIncome - a.referralIncome))
          .slice(0, 50);

        return jsonResponse({
          ok: true,
          leafboardContest: lbContest,
          referralContest: refContest,
          myActiveReferrals: activeRefMap.get(auth.uid) || 0,
        });
      }

      // ================================================================
      // Unified PR.Social Feed, Submit & History (Zero referral bonus!)
      // ================================================================
      if (path === "/api/social/feed") {
        const apiToken = String(env.PR_SOCIAL_API_TOKEN || "").trim();
        const [appCfgDoc, mySubs, brokenDocs] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsQuery(cfg, accessToken, "socialSubmissions", [fieldFilterEq("userId", auth.uid)], 100).catch(() => []),
          fsQuery(cfg, accessToken, "socialBrokenTasks", [], 200).catch(() => []),
        ]);
        const appCfg = appCfgDoc?.data || {};
        const multiplier = Math.max(1, Math.min(100000, Number(appCfg.prSocialCoinsMultiplier ?? 1000) || 1000));
        const submittedTaskIds = new Set(mySubs.map((d) => String(d.data?.taskId || d.data?.orderId || "")).filter(Boolean));
        const brokenTaskIds = new Set(brokenDocs.map((d) => String(d.data?.taskId || "")).filter(Boolean));

        const history = mySubs
          .map((d) => {
            const s = d.data || {};
            return {
              id: d.id,
              taskId: String(s.taskId || ""),
              orderId: String(s.orderId || ""),
              serviceType: String(s.serviceType || "LIKE"),
              status: String(s.status || "PENDING"),
              rewardLeaves: Number(s.rewardLeaves || 0),
              checkAttempts: Number(s.checkAttempts || 0),
              details: String(s.details || ""),
              url: String(s.url || ""),
              createdAtMs: Number(s.createdAtMs || (s.createdAt ? new Date(s.createdAt).getTime() : 0)),
              nextCheckAtMs: Number(s.nextCheckAtMs || 0),
            };
          })
          .sort((a, b) => b.createdAtMs - a.createdAtMs);

        let tasks = [];
        if (apiToken && appCfg.socialEnabled !== false) {
          const prRes = await prSocialRequest(apiToken, "GET", "/services").catch(() => null);
          const rawList = Array.isArray(prRes)
            ? prRes
            : (Array.isArray(prRes?.response) ? prRes.response : (Array.isArray(prRes?.services) ? prRes.services : (Array.isArray(prRes?.data) ? prRes.data : [])));
          for (const svc of rawList) {
            const kind = classifyInstagramService(svc);
            if (!kind) continue;
            const sid = String(svc.service_id ?? svc.id ?? "").trim();
            if (!sid) continue;
            if (brokenTaskIds.has(sid) || submittedTaskIds.has(sid)) continue;
            const rate = Number(svc.reward ?? svc.rate ?? svc.price ?? svc.pay_rate ?? 0) || 0;
            const rewardLeaves = Math.round(rate * multiplier);
            if (rewardLeaves <= 0) continue; // Genuine price only
            const available = extractServiceAvailableCount(svc);
            if (available <= 0) continue;
            tasks.push({
              taskId: sid,
              serviceId: sid,
              name: String(svc.name || svc.title || `Instagram ${kind === "LIKE" ? "Like" : "Follow"}`),
              serviceType: kind,
              rate,
              rewardLeaves,
              available,
            });
          }
          tasks.sort((a, b) => b.rewardLeaves - a.rewardLeaves);
        }

        return jsonResponse({
          ok: true,
          enabled: appCfg.socialEnabled !== false,
          configured: Boolean(apiToken),
          tasks,
          history,
        });
      }

      if (path === "/api/social/submit") {
        const orderId = String(body.orderId || "").trim();
        const taskId = String(body.taskId || orderId).trim();
        const igUsername = String(body.igUsername || "").trim();
        const serviceType = String(body.serviceType || "LIKE").toUpperCase();
        const taskUrl = safeHttpUrl(String(body.url || ""));
        const rate = Number(body.rate || 0) || 0;
        const rewardLeaves = Math.max(0, Math.round(Number(body.rewardLeaves || 0) || 0));
        if (!orderId || rewardLeaves <= 0) {
          return jsonResponse({ error: "Invalid task submission." }, 400);
        }
        const subId = sanitizeDocId(`${auth.uid.slice(0, 8)}_${orderId}`, "ssub_");
        const existing = await fsGet(cfg, accessToken, `socialSubmissions/${subId}`).catch(() => null);
        if (existing) {
          return jsonResponse({ ok: true, id: subId, status: existing.data?.status || "PENDING", duplicate: true });
        }
        const nowMs = Date.now();
        const now = new Date(nowMs);
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `socialSubmissions/${subId}`, {
            userId: auth.uid,
            taskId,
            orderId,
            igUsername,
            serviceType,
            url: taskUrl,
            rate,
            rewardLeaves,
            status: "PENDING",
            checkAttempts: 0,
            nextCheckAtMs: nowMs + 15 * 60_000,
            details: "Scheduled for automatic verification in 15 min",
            createdAtMs: nowMs,
            createdAt: now,
            updatedAt: now,
          }),
          fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, {
            ...emptyActiveOrderFields(),
            updatedAt: now,
          }),
        ]);
        return jsonResponse({ ok: true, id: subId, status: "PENDING", nextCheckAtMs: nowMs + 15 * 60_000 });
      }

      if (path === "/api/social/mark-broken") {
        const orderId = String(body.orderId || "").trim();
        const taskId = String(body.taskId || orderId).trim();
        if (!taskId) return jsonResponse({ error: "taskId required" }, 400);
        const nowMs = Date.now();
        const now = new Date(nowMs);
        const brokenDocId = sanitizeDocId(taskId, "brk_");
        const subId = sanitizeDocId(`${auth.uid.slice(0, 8)}_${orderId || taskId}`, "ssub_");
        await fsCommit(cfg, accessToken, [
          fsSetWrite(cfg, `socialBrokenTasks/${brokenDocId}`, {
            taskId,
            orderId,
            reason: "USER_REPORTED_BROKEN",
            reportedBy: auth.uid,
            createdAtMs: nowMs,
            createdAt: now,
          }),
          fsSetWrite(cfg, `socialSubmissions/${subId}`, {
            userId: auth.uid,
            taskId,
            orderId,
            serviceType: String(body.serviceType || "LIKE").toUpperCase(),
            rewardLeaves: 0,
            status: "BROKEN",
            checkAttempts: 0,
            details: "Link unavailable / broken",
            createdAtMs: nowMs,
            createdAt: now,
            updatedAt: now,
          }),
        ]);
        return jsonResponse({ ok: true, status: "BROKEN" });
      }

      // Admin: Inspect user linked device accounts & silent risk events
      if (path === "/api/admin/user/security") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const targetUid = String(body.userId || "").trim();
        if (!targetUid) return jsonResponse({ error: "userId required" }, 400);
        const [uDoc, riskDocs, linkDocs] = await Promise.all([
          fsGet(cfg, accessToken, `users/${targetUid}`),
          fsQuery(cfg, accessToken, "riskEvents", [fieldFilterEq("userId", targetUid)], 50).catch(() => []),
          fsQuery(cfg, accessToken, "deviceLinks", [fieldFilterEq("uid", targetUid)], 20).catch(() => []),
        ]);
        const linkedUids = Array.isArray(uDoc?.data?.linkedUids) ? uDoc.data.linkedUids : [];
        const linkedAccounts = [];
        for (const luid of linkedUids.slice(0, 15)) {
          const ld = await fsGet(cfg, accessToken, `users/${luid}`).catch(() => null);
          if (ld) {
            linkedAccounts.push({
              userId: luid,
              displayName: String(ld.data?.displayName || "User"),
              email: String(ld.data?.email || ""),
              deviceBlocked: Boolean(ld.data?.deviceBlocked),
              banned: Boolean(ld.data?.banned),
            });
          }
        }
        return jsonResponse({
          ok: true,
          deviceBlocked: Boolean(uDoc?.data?.deviceBlocked),
          deviceBlockClearedByAdmin: Boolean(uDoc?.data?.deviceBlockClearedByAdmin),
          deviceBlockedEmailMasked: String(uDoc?.data?.deviceBlockedEmailMasked || ""),
          lastCountry: String(uDoc?.data?.lastCountry || ""),
          boundKeysCount: linkDocs.length,
          linkedAccounts,
          riskEvents: riskDocs
            .map((d) => ({
              id: d.id,
              eventType: String(d.data?.eventType || ""),
              details: String(d.data?.details || ""),
              country: String(d.data?.country || ""),
              createdAtMs: Number(d.data?.createdAtMs || 0),
            }))
            .sort((a, b) => b.createdAtMs - a.createdAtMs),
        });
      }

      // Admin: Clear device block & allow user (unlinks any keys owned by targetUid and exempts from auto re-block)
      if (path === "/api/admin/device/unlink") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const targetUid = String(body.userId || "").trim();
        if (!targetUid) return jsonResponse({ error: "userId required" }, 400);
        const nowMs = Date.now();
        const now = new Date(nowMs);
        const linkDocs = await fsQuery(cfg, accessToken, "deviceLinks", [fieldFilterEq("uid", targetUid)], 20).catch(() => []);
        const writes = linkDocs.map((d) => fsDeleteWrite(cfg, `deviceLinks/${d.id}`));
        writes.push(fsUpdateWrite(cfg, `users/${targetUid}`, {
          deviceBlocked: false,
          deviceBlockedReason: "",
          deviceBlockedEmailMasked: "",
          deviceBlockedName: "",
          riskFlag: false,
          deviceBlockClearedByAdmin: true,
          deviceBlockClearedAtMs: nowMs,
          updatedAt: now,
        }));
        writes.push(recordRiskEventWrite(cfg, {
          userId: targetUid,
          eventType: "ADMIN_DEVICE_BLOCK_CLEARED",
          details: `Admin cleared device block and unlinked ${linkDocs.length} key(s)`,
          country: "",
          now,
        }));
        await fsCommit(cfg, accessToken, writes);
        return jsonResponse({ ok: true, unlinkedKeys: linkDocs.length, clearedByAdmin: true });
      }

      // Admin: Ban or unban a user via service account (bypasses stale client Firestore rules)
      if (path === "/api/admin/user/ban") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const targetUid = String(body.userId || "").trim();
        const banned = Boolean(body.banned);
        if (!targetUid) return jsonResponse({ error: "userId required" }, 400);
        const userDoc = await fsGet(cfg, accessToken, `users/${targetUid}`);
        if (!userDoc) return jsonResponse({ error: "User not found" }, 404);
        const now = new Date();
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `users/${targetUid}`, {
            banned,
            updatedAt: now,
          }),
          recordRiskEventWrite(cfg, {
            userId: targetUid,
            eventType: banned ? "ADMIN_USER_BANNED" : "ADMIN_USER_UNBANNED",
            details: banned ? "Admin banned user" : "Admin unbanned user",
            country: "",
            now,
          }),
        ]);
        return jsonResponse({ ok: true, userId: targetUid, banned });
      }

      // Admin: Set or clear user risk flag via service account
      if (path === "/api/admin/user/risk-flag") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const targetUid = String(body.userId || "").trim();
        const flagged = Boolean(body.flagged ?? body.riskFlag);
        if (!targetUid) return jsonResponse({ error: "userId required" }, 400);
        const userDoc = await fsGet(cfg, accessToken, `users/${targetUid}`);
        if (!userDoc) return jsonResponse({ error: "User not found" }, 404);
        const now = new Date();
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `users/${targetUid}`, {
            riskFlag: flagged,
            updatedAt: now,
          }),
          recordRiskEventWrite(cfg, {
            userId: targetUid,
            eventType: flagged ? "ADMIN_RISK_FLAG_SET" : "ADMIN_RISK_FLAG_CLEARED",
            details: flagged ? "Admin set risk flag" : "Admin cleared risk flag",
            country: "",
            now,
          }),
        ]);
        return jsonResponse({ ok: true, userId: targetUid, riskFlag: flagged });
      }

      // Admin: Atomic balance adjustment (+Add / -Deduct) with audit log + notification + FCM push
      if (path === "/api/admin/user/adjust-balance") {
        if (!isOwner) return jsonResponse({ error: "Owner only" }, 403);
        const targetUid = String(body.userId || "").trim();
        const amountRaw = Number(body.amount);
        const isAdd = Boolean(body.isAdd);
        const cleanReason = String(body.reason || "").trim().slice(0, 240);
        if (!targetUid) return jsonResponse({ error: "userId required" }, 400);
        if (!Number.isFinite(amountRaw) || amountRaw <= 0) {
          return jsonResponse({ error: "Amount must be greater than 0 Leaves" }, 400);
        }
        const safeAmount = round6(amountRaw);
        const userDoc = await fsGet(cfg, accessToken, `users/${targetUid}`);
        if (!userDoc) return jsonResponse({ error: "User profile not found" }, 404);
        const u = userDoc.data || {};
        const currentCoins = round6(Number(u.coins || 0));
        const currentEarned = round6(Number(u.totalEarned || 0));
        let nextCoins;
        if (isAdd) {
          nextCoins = round6(Math.min(100_000_000, currentCoins + safeAmount));
        } else {
          if (currentCoins + 1e-9 < safeAmount) {
            return jsonResponse({ error: `User only has ${currentCoins} Leaves` }, 400);
          }
          nextCoins = round6(Math.max(0, currentCoins - safeAmount));
        }
        const nowMs = Date.now();
        const now = new Date(nowMs);
        const logId = `adj_${nowMs}_${Math.random().toString(36).slice(2, 6)}`;
        const notifId = `adjn_${nowMs}_${Math.random().toString(36).slice(2, 6)}`;
        const fmtAmt = safeAmount.toFixed(6).replace(/\.?0+$/, "");
        const fmtBal = nextCoins.toFixed(6).replace(/\.?0+$/, "");
        const title = isAdd ? `+${fmtAmt} Leaves Added` : `-${fmtAmt} Leaves Deducted`;
        const reasonPart = cleanReason ? ` Reason: ${cleanReason}` : "";
        const bodyText = (isAdd
          ? `Admin added ${fmtAmt} Leaves to your balance. New balance: ${fmtBal} Leaves.${reasonPart}`
          : `Admin deducted ${fmtAmt} Leaves from your balance. New balance: ${fmtBal} Leaves.${reasonPart}`).slice(0, 600);

        const userPatch = {
          coins: nextCoins,
          updatedAt: now,
        };
        if (isAdd) {
          userPatch.totalEarned = round6(Math.min(100_000_000, currentEarned + safeAmount));
        }

        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `users/${targetUid}`, userPatch, userDoc.updateTime),
          fsSetWrite(cfg, `users/${targetUid}/balanceLogs/${logId}`, {
            userId: targetUid,
            type: isAdd ? "ADD" : "DEDUCT",
            amount: safeAmount,
            balanceBefore: currentCoins,
            balanceAfter: nextCoins,
            reason: cleanReason,
            createdAt: now,
          }),
          fsSetWrite(cfg, `users/${targetUid}/notifications/${notifId}`, {
            title,
            body: bodyText,
            category: "GENERAL",
            read: false,
            targetScreen: "ACTIVITIES",
            targetId: logId,
            createdAt: now,
          }),
        ]);

        const fcmToken = String(u.fcmToken || "").trim();
        if (fcmToken) {
          await sendFcm(cfg, accessToken, {
            token: fcmToken,
            title,
            body: bodyText,
            category: "GENERAL",
            notifId,
            targetScreen: "ACTIVITIES",
            targetId: logId,
          }).catch(() => {});
        }
        return jsonResponse({ ok: true, newBalance: nextCoins, logId, notifId });
      }

      return jsonResponse({ error: "Not found" }, 404);
    } catch (err) {
      return jsonResponse({ error: err?.message || "Internal server error" }, 500);
    }
  },
};
