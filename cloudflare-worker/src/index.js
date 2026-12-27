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
  return { data: fromFsFields(json.fields || {}), updateTime: json.updateTime, name: json.name };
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

async function addReferralCommissionWrite(cfg, accessToken, writes, {
  fromUid, fromName, referrerUid, sourceTask, earnedCoins, commissionPercent,
}) {
  const safePct = Math.min(50, Math.max(0, Math.floor(Number(commissionPercent) || 0)));
  if (!referrerUid || referrerUid === fromUid || safePct <= 0 || earnedCoins <= 0) return;
  const rewardCoins = Math.min(5000, Math.floor((earnedCoins * safePct) / 100));
  if (rewardCoins < 1) return;

  const refDoc = await fsGet(cfg, accessToken, `users/${referrerUid}`);
  if (!refDoc) return;
  const r = refDoc.data;
  const now = new Date();
  const currentMonth = monthUtcIso(now);
  const nextTotalEarned = (r.totalEarned || 0) + rewardCoins;
  const nextMonthly = r.earnedMonth === currentMonth
    ? (r.monthlyEarned || 0) + rewardCoins
    : rewardCoins;
  writes.push(
    fsUpdateWrite(cfg, `users/${referrerUid}`, {
      coins: (r.coins || 0) + rewardCoins,
      totalEarned: nextTotalEarned,
      monthlyEarned: nextMonthly,
      earnedMonth: currentMonth,
      referralIncome: (r.referralIncome || 0) + rewardCoins,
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

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    const cfg = getEnvConfig(env);

    if (request.method === "GET" && path === "/health") {
      return jsonResponse({ ok: true, service: "coinmint-backend", time: new Date().toISOString() });
    }

    if (request.method === "GET" && path === "/") {
      const landingUrl = String(env.LANDING_PAGE_URL || "https://c35903305-ctrl.github.io/leafrewards/").trim();
      return Response.redirect(landingUrl, 302);
    }

    // Public S2S Postback from Offerwall.me (accepts GET & POST, verified by MD5 signature)
    if ((path === "/api/postback/offerwallme" || path === "/postback") && (request.method === "GET" || request.method === "POST")) {
      const secretKey = String(env.OFFERWALL_ME_SECRET_KEY || "").trim();
      if (!secretKey) {
        return textResponse("ERROR: Postback secret not configured", 500);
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

      const subId = String(params.get("subId") || "").trim();
      const transId = String(params.get("transId") || "").trim();
      const rewardRaw = String(params.get("reward") || "").trim();
      const status = String(params.get("status") || "1").trim();
      const signature = String(params.get("signature") || "").trim().toLowerCase();

      if (!subId || !transId || !rewardRaw || !signature) {
        return textResponse("ERROR: Missing parameters", 400);
      }

      const expectedSig = md5Hex(`${subId}${transId}${rewardRaw}${secretKey}`).toLowerCase();
      if (!timingSafeEqualStr(expectedSig, signature)) {
        return textResponse("ERROR: Signature doesn't match", 403);
      }

      const rawRewardAbs = Math.abs(parseFloat(rewardRaw) || 0);
      if (rawRewardAbs <= 0 || !Number.isFinite(rawRewardAbs)) {
        return textResponse("ERROR: Invalid reward", 400);
      }

      try {
        const accessToken = await getGoogleAccessToken(env);
        const txDocId = sanitizeDocId(transId, "ow_");
        const existingTx = await fsGet(cfg, accessToken, `offerwallLogs/${txDocId}`);
        if (existingTx) {
          // Idempotent success — never double credit/debit on retries
          return textResponse("ok", 200);
        }

        const [appCfgDoc, userDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${subId}`),
        ]);
        if (!userDoc) {
          return textResponse("ERROR: User not found", 404);
        }
        const appCfg = appCfgDoc?.data || {};
        const user = userDoc.data;
        const multiplier = Math.max(0.01, Math.min(100000, Number(appCfg.offerwallCoinsMultiplier ?? 1) || 1));
        const coinsDelta = Math.max(1, Math.round(rawRewardAbs * multiplier));
        const now = new Date();
        const currentMonth = monthUtcIso(now);
        const isReversal = status === "2";

        if (isReversal) {
          const prevCoins = Number(user.coins || 0);
          const nextCoins = Math.max(0, prevCoins - coinsDelta);
          const notifId = `n_ow_rev_${Date.now()}`;
          await fsCommit(cfg, accessToken, [
            fsUpdateWrite(cfg, `users/${subId}`, {
              coins: nextCoins,
              updatedAt: now,
            }, userDoc.updateTime),
            fsSetWrite(cfg, `offerwallLogs/${txDocId}`, {
              userId: subId,
              transId: transId.slice(0, 128),
              provider: "OFFERWALL_ME",
              type: "REVERSAL",
              status,
              rawReward: rawRewardAbs,
              multiplier,
              coins: coinsDelta,
              createdAt: now,
            }),
            fsSetWrite(cfg, `users/${subId}/notifications/${notifId}`, {
              title: "Offerwall Adjustment",
              body: `-${coinsDelta} leaves reversed by advertiser.`,
              category: "GENERAL",
              read: false,
              targetScreen: "ACTIVITIES",
              targetId: txDocId,
              createdAt: now,
            }),
          ]);
          return textResponse("ok", 200);
        }

        const nextCoins = Number(user.coins || 0) + coinsDelta;
        const nextTotalEarned = Number(user.totalEarned || 0) + coinsDelta;
        const nextNonCheckIn = Number(user.nonCheckInEarned || 0) + coinsDelta;
        const nextMonthly = user.earnedMonth === currentMonth
          ? Number(user.monthlyEarned || 0) + coinsDelta
          : coinsDelta;
        const notifId = `n_ow_${Date.now()}`;

        const writes = [
          fsUpdateWrite(cfg, `users/${subId}`, {
            coins: nextCoins,
            totalEarned: nextTotalEarned,
            nonCheckInEarned: nextNonCheckIn,
            monthlyEarned: nextMonthly,
            earnedMonth: currentMonth,
            updatedAt: now,
          }, userDoc.updateTime),
          fsSetWrite(cfg, `offerwallLogs/${txDocId}`, {
            userId: subId,
            transId: transId.slice(0, 128),
            provider: "OFFERWALL_ME",
            type: "CREDIT",
            status,
            rawReward: rawRewardAbs,
            multiplier,
            coins: coinsDelta,
            createdAt: now,
          }),
          fsSetWrite(cfg, `users/${subId}/taskLogs/${txDocId}`, {
            userId: subId,
            taskType: "OFFERWALL",
            referenceId: txDocId,
            grossCoins: coinsDelta,
            ownerMarginPercent: 0,
            ownerProfitCoins: 0,
            userCoins: coinsDelta,
            adVerified: true,
            createdAt: now,
          }),
          fsSetWrite(cfg, `leaderboard/${currentMonth}/entries/${subId}`, {
            userId: subId,
            maskedName: maskName(user.displayName),
            monthlyCoins: nextMonthly,
            totalEarned: nextTotalEarned,
            month: currentMonth,
            updatedAt: now,
          }),
          fsSetWrite(cfg, `users/${subId}/notifications/${notifId}`, {
            title: "Offerwall Reward Credited!",
            body: `You earned +${coinsDelta} leaves from Offerwall.`,
            category: "GENERAL",
            read: false,
            targetScreen: "ACTIVITIES",
            targetId: txDocId,
            createdAt: now,
          }),
        ];

        await addReferralCommissionWrite(cfg, accessToken, writes, {
          fromUid: subId,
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
            body: `You earned +${coinsDelta} leaves from Offerwall.`,
            category: "GENERAL",
            notifId,
            targetScreen: "ACTIVITIES",
            targetId: txDocId,
          }).catch(() => {});
        }
        return textResponse("ok", 200);
      } catch (err) {
        return textResponse(`ERROR: ${err?.message || "Server error"}`, 500);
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
        if (user.banned) return jsonResponse({ error: "Account is suspended" }, 403);

        const options = Array.isArray(appCfg.withdrawOptions) ? appCfg.withdrawOptions : [];
        const option = options.find((o) => o && o.id === optionId && o.enabled !== false);
        if (!option) return jsonResponse({ error: "Invalid withdraw option" }, 400);
        if (accountDetails.length < 6) return jsonResponse({ error: "Invalid account details" }, 400);
        const isFirstWithdraw = (Number(user.withdrawCount || 0)) === 0;
        const effectiveMin = Math.max(
          10,
          Number(isFirstWithdraw ? (appCfg.firstWithdrawMinCoins ?? 500) : (appCfg.subsequentWithdrawMinCoins ?? 1000))
        );
        if (coins < effectiveMin) {
          return jsonResponse({ error: `Minimum withdraw is ${effectiveMin} leaves` }, 400);
        }
        if ((user.coins || 0) < coins) {
          return jsonResponse({ error: "Insufficient balance" }, 400);
        }

        const now = new Date();
        const today = todayUtcIso(now);
        const maxPerDay = Math.min(20, Math.max(1, Number(appCfg.maxWithdrawPerDay ?? 3)));
        const usedToday = user.withdrawTodayDate === today ? (user.withdrawToday || 0) : 0;
        if (usedToday >= maxPerDay) {
          return jsonResponse({ error: `Daily withdraw limit reached (${usedToday}/${maxPerDay}).` }, 429);
        }

        const coinsPerUsd = Math.max(10, Number(appCfg.coinsPerUsd ?? 1000));
        const isBdt = String(option.currency || "").toUpperCase() === "BDT";
        const fiatAmount = Math.max(
          0.01,
          isBdt ? round((coins / coinsPerUsd) * usdtToBdtRate, 2) : round(coins / coinsPerUsd, 4)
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

      // 8) Generate Signed Offerwall.me WebView URL (No separate user login needed)
      if (path === "/api/offerwall/signed-url") {
        const apiKey = String(env.OFFERWALL_ME_API_KEY || "").trim();
        const secretKey = String(env.OFFERWALL_ME_SECRET_KEY || "").trim();
        if (!apiKey || !secretKey) {
          return jsonResponse({ error: "Offerwall.me secrets not configured on Cloudflare Worker." }, 503);
        }

        const [appCfgDoc, userDoc] = await Promise.all([
          fsGet(cfg, accessToken, "appConfig/public"),
          fsGet(cfg, accessToken, `users/${auth.uid}`),
        ]);
        const appCfg = appCfgDoc?.data || {};
        if (appCfg.offerwallEnabled === false) {
          return jsonResponse({ error: "Offerwall is currently disabled." }, 403);
        }
        if (userDoc?.data?.banned) {
          return jsonResponse({ error: "Account is suspended." }, 403);
        }

        const expires = String(Math.floor(Date.now() / 1000) + 3600); // 1 hour validity
        const message = `offerwall-user-v1\n${apiKey}\n${auth.uid}\n${expires}`;
        const signature = await hmacSha256Hex(message, secretKey);
        const signedUrl = `https://offerwall.me/offerwall/${encodeURIComponent(apiKey)}/${encodeURIComponent(auth.uid)}?identityExpires=${encodeURIComponent(expires)}&identitySignature=${encodeURIComponent(signature)}`;

        return jsonResponse({
          ok: true,
          url: signedUrl,
          expiresAt: Number(expires),
        });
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
          return jsonResponse({ error: "PR.Social API token not configured on Cloudflare Worker." }, 503);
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
          return jsonResponse({ error: "PR.Social API token not configured on Cloudflare Worker." }, 503);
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
          return jsonResponse({ error: "PR.Social API token not configured on Cloudflare Worker." }, 503);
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
          return jsonResponse({ error: "PR.Social API token not configured on Cloudflare Worker." }, 503);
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
            lastError: "",
            updatedAt: now,
          };
          await fsCommit(cfg, accessToken, [fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, patch)]);
          return jsonResponse({
            ok: true,
            state: "CONFIRMED_EXAM",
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
            body: `You earned +${leaves} leaves from Instagram task.`,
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
            body: `You earned +${leaves} leaves from Instagram task.`,
            category: "GENERAL",
            notifId,
            targetScreen: "ACTIVITIES",
            targetId: txDocId,
          }).catch(() => {});
        }

        return jsonResponse({
          ok: true,
          state: "PAID",
          leaves,
          message: `Confirmed! +${leaves} leaves credited to your balance.`,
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
        const cleared = { ...emptyActiveOrderFields(), lastError: "", updatedAt: now };
        await fsCommit(cfg, accessToken, [
          fsUpdateWrite(cfg, `socialAccounts/${auth.uid}`, cleared),
        ]);
        return jsonResponse({
          ok: true,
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

      return jsonResponse({ error: "Not found" }, 404);
    } catch (err) {
      return jsonResponse({ error: err?.message || "Internal server error" }, 500);
    }
  },
};
