// Leaf Rewards Landing Page Configuration
// আপডেট বা নতুন APK লিংক বদলাতে শুধু নিচের APK_DOWNLOAD_URL পরিবর্তন করুন:
// যেমন: GitHub Releases URL, Cloudflare R2 URL, অথবা "./LeafRewards-User-debug.apk"
const APK_CONFIG = {
  downloadUrl: "./LeafRewards-User-debug.apk",
  fileName: "LeafRewards-v1.0.apk",
  version: "1.0",
  sizeLabel: "32 MB",
  sha256: "8ba104a8febc611bb0f921e42c5bff036728c333dbbe973c0ff2b87d0f5941b9",
};

// Exact 10 Leaf Levels matching LeafLevels.kt
const LEAF_LEVELS = [
  { level: 1, req: 0, bn: "কুঁড়ি পাতা", en: "Bud Leaf", c1: "#6B8F71", c2: "#47694D", rim: "#B7CBB9" },
  { level: 2, req: 1000, bn: "চারা পাতা", en: "Sprout Leaf", c1: "#43A86C", c2: "#1F6E43", rim: "#9EE4B8" },
  { level: 3, req: 2000, bn: "সবুজ পাতা", en: "Green Leaf", c1: "#1E9B70", c2: "#0E5E43", rim: "#7BE8BE" },
  { level: 4, req: 3000, bn: "রুপালি পাতা", en: "Silver Leaf", c1: "#64889E", c2: "#334E61", rim: "#E0EDF5" },
  { level: 5, req: 4000, bn: "নীলকান্ত পাতা", en: "Sapphire Leaf", c1: "#1F78D1", c2: "#0F3F7A", rim: "#8CCBFF" },
  { level: 6, req: 5000, bn: "বেগুনি পাতা", en: "Amethyst Leaf", c1: "#8B4CE6", c2: "#4A1E91", rim: "#D9B8FF" },
  { level: 7, req: 6000, bn: "পান্না পাতা", en: "Emerald Leaf", c1: "#06B47B", c2: "#035E42", rim: "#8EFFD2" },
  { level: 8, req: 7000, bn: "স্বর্ণপাতা", en: "Golden Leaf", c1: "#E6A71F", c2: "#9C6005", rim: "#FFEBA8" },
  { level: 9, req: 8000, bn: "হীরক পাতা", en: "Diamond Leaf", c1: "#2AD2E8", c2: "#0B6285", rim: "#E8FDFF" },
  { level: 10, req: 9000, bn: "মুকুট পাতা", en: "Crown Leaf", c1: "#FF8F24", c2: "#9C2034", rim: "#FFF0A6" },
];

const I18N = {
  bn: {
    brand_sub: "অফিশিয়াল অ্যান্ড্রয়েড অ্যাপ",
    nav_features: "ফিচার",
    nav_levels: "লেভেল",
    nav_install: "ইনস্টল",
    nav_faq: "FAQ",
    nav_download: "ডাউনলোড",
    hero_pill: "নতুন ভার্সন v1.0 • Android 7.0+",
    hero_title: 'প্রতিদিনের ছোট কাজেই <span class="text-gradient">পাতা (Leaf)</span> জমান, সহজেই রিওয়ার্ড নিন',
    hero_desc: "Leaf Rewards হলো আধুনিক রিওয়ার্ড অ্যাপ যেখানে ক্যাপচা, ম্যাথ কুইজ, স্ক্র্যাচ কার্ড, রেফারেল ও মাসিক কনটেস্টের মাধ্যমে পাতা সংগ্রহ করে সহজেই উইথড্র করতে পারবেন।",
    btn_download_apk: "APK ডাউনলোড করুন",
    btn_how_install: "কীভাবে ইনস্টল করবেন",
    trust_google: "Google Sign-In সুরক্ষিত",
    trust_sync: "রিয়েল-টাইম ক্লাউড ব্যালেন্স",
    trust_free: "সম্পূর্ণ ফ্রি ডাউনলোড",
    mock_hello: "স্বাগতম",
    mock_balance_label: "মোট পাতা ব্যালেন্স",
    mock_chart_label: "গত ৭ দিনের আয়",
    mock_chart_label_30: "গত ৩০ দিনের আয়",
    mock_earn: "আয় করুন",
    mock_withdraw: "উইথড্র",
    mock_card_1: "ক্যাপচা ও কুইজ",
    mock_card_1_sub: "দৈনিক বোনাস",
    mock_card_2: "কনটেস্ট",
    mock_card_2_sub: "মাসিক প্রাইজ",
    chip_levels_title: "১০টি পাতা লেভেল",
    chip_levels_sub: "কুঁড়ি থেকে মুকুট পাতা",
    chip_live_title: "লাইভ Leafboard",
    chip_live_sub: "টপ ১০০ র‍্যাংকিং",
    feat_eyebrow: "অ্যাপের মূল ফিচারসমূহ",
    feat_title: "এক অ্যাপেই আয়ের সব স্মার্ট উপায়",
    feat_subtitle: "সহজ ইন্টারফেস, রিয়েল-টাইম হিসাব এবং দ্রুত সাপোর্ট—সবকিছু আপনার হাতের মুঠোয়।",
    f1_title: "দৈনিক চেক-ইন ও ৪ ধরনের মিনি-গেম",
    f1_desc: "প্রতিদিন চেক-ইন স্ট্রিক ধরে রাখুন এবং ক্যাপচা টাইপিং, ম্যাথ কুইজ, স্ক্র্যাচ কার্ড ও স্পিন খেলে সরাসরি পাতা আয় করুন—কোনো বাড়তি মার্জিন ছাড়াই সঠিক রিওয়ার্ড।",
    f2_title: "মাসিক কনটেস্ট ও Leafboard",
    f2_desc: "Leafboard র‍্যাংকিং, রেফারেল কনটেস্ট ও কন্টেন্ট কনটেস্টে অংশ নিয়ে আকর্ষণীয় পুরস্কার জিতুন।",
    f3_title: "রেফারেল বোনাস ও কমিশন",
    f3_desc: "বন্ধুদের আমন্ত্রণ জানান; সাইন-আপ বোনাস ও আয়ের কমিশন সরাসরি আপনার মোট আয়, চার্ট ও লেভেলে যোগ হবে।",
    f4_title: "লাইভ চার্ট ও অ্যাক্টিভিটি লগ",
    f4_desc: "৭ ও ৩০ দিনের আর্নিং চার্ট, ব্যালেন্স অ্যাডজাস্টমেন্ট ও প্রতিটি ট্রানজেকশন এক নজরে দেখুন।",
    f5_title: "সহজ উইথড্র, নিউজ ও ইন-অ্যাপ সাপোর্ট",
    f5_desc: "এক ক্লিকে Max উইথড্র অপশন, রিয়েল-টাইম নিউজ ও অ্যানাউন্সমেন্ট, এবং যেকোনো প্রয়োজনে সরাসরি অ্যাপের ভেতর সাপোর্ট টিকিট ওপেন করে কথা বলুন।",
    lvl_eyebrow: "প্রোগ্রেশন সিস্টেম",
    lvl_title: "১০টি প্রিমিয়াম পাতা লেভেল আনলক করুন",
    lvl_subtitle: "আপনার মোট অর্জিত পাতা থেকে স্বয়ংক্রিয়ভাবে লেভেল বাড়ে—প্রতিটি লেভেলেই থাকছে আলাদা প্রিমিয়াম ব্যাজ।",
    lvl_unit: "পাতা",
    inst_eyebrow: "ইনস্টল নির্দেশিকা",
    inst_title: "মাত্র ৩টি সহজ ধাপে শুরু করুন",
    s1_title: "APK ফাইল ডাউনলোড করুন",
    s1_desc: "উপরের বা নিচের <strong>APK ডাউনলোড</strong> বাটনে ট্যাপ করে <code>LeafRewards-User.apk</code> ফাইলটি আপনার ফোনে সেভ করুন।",
    s2_title: "ইনস্টল পারমিশন দিন",
    s2_desc: "ডাউনলোড করা ফাইলে ট্যাপ করুন এবং প্রয়োজনে আপনার ব্রাউজারের জন্য <strong>“Allow from this source”</strong> চালু করে দিন।",
    s3_title: "Google দিয়ে সাইন-ইন করুন",
    s3_desc: "অ্যাপটি খুলে এক ট্যাপে Google Sign-In করুন এবং তখন থেকেই পাতা সংগ্রহ ও কনটেস্টে অংশ নেওয়া শুরু করুন।",
    meta_sub: "সর্বশেষ অফিশিয়াল রিলিজ APK",
    spec_version: "ভার্সন",
    spec_size: "সাইজ",
    spec_android: "অ্যান্ড্রয়েড",
    spec_package: "প্যাকেজ আইডি",
    btn_copy: "কপি",
    btn_direct_dl: "ডাইরেক্ট ডাউনলোড (APK)",
    dl_safe_note: "ডাউনলোড করার আগে শুধু অফিশিয়াল লিংক নিশ্চিত করে নিন।",
    faq_title: "সাধারণ প্রশ্নোত্তর",
    q1: "Leaf Rewards APK কি নিরাপদ?",
    a1: "হ্যাঁ, এটি সরাসরি অফিশিয়াল বিল্ড। আপনি উপরের SHA-256 চেকসাম দিয়ে ফাইলটি যাচাই করে নিতে পারবেন। লগইন হয় নিরাপদ Google Sign-In-এর মাধ্যমে, আলাদা কোনো পাসওয়ার্ড লাগে না।",
    q2: "কোন কোন Android ফোনে এই অ্যাপ চলবে?",
    a2: "Android 7.0 (API 24) বা তার পরের যেকোনো ফোনে ও ট্যাবলেটে অ্যাপটি মসৃণভাবে চলবে।",
    q3: "নতুন আপডেট এলে কীভাবে পাব?",
    a3: "নতুন ভার্সন রিলিজ হলে অ্যাপের ভেতরেই নিউজ ও আপডেট নোটিফিকেশন পাবেন এবং এই পেজ থেকে সর্বশেষ APK ডাউনলোড করে আপডেট করতে পারবেন।",
    q4: "উইথড্র বা অ্যাকাউন্ট সংক্রান্ত সাহায্য কীভাবে পাব?",
    a4: "অ্যাপের মেনু থেকে সরাসরি সাপোর্ট টিকিট ওপেন করতে পারবেন এবং আপনার সমস্যার সমাধান অ্যাপের ভেতরেই পেয়ে যাবেন।",
    footer_tag: "প্রতিদিনের রিওয়ার্ড, কনটেস্ট ও পাতা লেভেল—সব এক জায়গায়।",
    toast_copied: "SHA-256 চেকসাম কপি হয়েছে!",
    toast_downloading: "APK ডাউনলোড শুরু হচ্ছে...",
  },
  en: {
    brand_sub: "Official Android App",
    nav_features: "Features",
    nav_levels: "Levels",
    nav_install: "Install",
    nav_faq: "FAQ",
    nav_download: "Download",
    hero_pill: "New Release v1.0 • Android 7.0+",
    hero_title: 'Collect <span class="text-gradient">Leaves</span> daily and redeem rewards effortlessly',
    hero_desc: "Leaf Rewards is a modern Android reward app where you earn Leaves through captcha, math quiz, scratch cards, referrals, and monthly contests.",
    btn_download_apk: "Download APK",
    btn_how_install: "How to install",
    trust_google: "Secured by Google Sign-In",
    trust_sync: "Real-time cloud balance",
    trust_free: "100% free download",
    mock_hello: "Welcome",
    mock_balance_label: "Total Leaf Balance",
    mock_chart_label: "Last 7 days earnings",
    mock_chart_label_30: "Last 30 days earnings",
    mock_earn: "Earn",
    mock_withdraw: "Withdraw",
    mock_card_1: "Captcha & Quiz",
    mock_card_1_sub: "Daily bonus",
    mock_card_2: "Contests",
    mock_card_2_sub: "Monthly prizes",
    chip_levels_title: "10 Leaf Levels",
    chip_levels_sub: "Bud to Crown Leaf",
    chip_live_title: "Live Leafboard",
    chip_live_sub: "Top 100 rankings",
    feat_eyebrow: "Core Features",
    feat_title: "Smart ways to earn in one app",
    feat_subtitle: "Clean interface, live tracking, and built-in support—right in your pocket.",
    f1_title: "Daily Check-In & 4 Mini-Games",
    f1_desc: "Build your check-in streak and earn exact Leaves from Captcha, Math Quiz, Scratch Cards, and Spin—no hidden margin cuts.",
    f2_title: "Monthly Contests & Leafboard",
    f2_desc: "Compete on the Leafboard, Referral Contest, and Content Contest to win monthly rewards.",
    f3_title: "Referral Bonus & Commission",
    f3_desc: "Invite friends—signup bonuses and commissions count toward your total earnings, chart, and Leaf level.",
    f4_title: "Live Chart & Activity Log",
    f4_desc: "Toggle 7-day and 30-day earnings charts and inspect every adjustment, reward, and withdrawal.",
    f5_title: "Fast Withdraw, News & Support",
    f5_desc: "One-tap Max withdraw button, live announcements with unread alerts, and in-app support tickets.",
    lvl_eyebrow: "Progression",
    lvl_title: "Unlock 10 Premium Leaf Levels",
    lvl_subtitle: "Your level grows automatically with total earned Leaves—each tier comes with a richer badge.",
    lvl_unit: "Leaves",
    inst_eyebrow: "Install Guide",
    inst_title: "Get started in 3 easy steps",
    s1_title: "Download the APK",
    s1_desc: "Tap <strong>Download APK</strong> to save <code>LeafRewards-User.apk</code> directly to your Android phone.",
    s2_title: "Allow Unknown Sources",
    s2_desc: "Open the downloaded file and enable <strong>“Allow from this source”</strong> for your browser if prompted.",
    s3_title: "Sign in with Google",
    s3_desc: "Launch Leaf Rewards, sign in securely with Google, and start collecting Leaves right away.",
    meta_sub: "Latest Official Release APK",
    spec_version: "Version",
    spec_size: "Size",
    spec_android: "Android",
    spec_package: "Package ID",
    btn_copy: "Copy",
    btn_direct_dl: "Direct Download (APK)",
    dl_safe_note: "Always make sure you are downloading from the official link.",
    faq_title: "Frequently Asked Questions",
    q1: "Is the Leaf Rewards APK safe?",
    a1: "Yes, this is the official build. You can verify the file using the SHA-256 checksum above, and login uses Google Sign-In with no extra password.",
    q2: "Which Android devices are supported?",
    a2: "Any phone or tablet running Android 7.0 (API 24) or higher.",
    q3: "How do I get future updates?",
    a3: "You will receive update alerts inside the app News section and can download the newest APK right here.",
    q4: "How do I get help with withdrawals or my account?",
    a4: "Open a support ticket directly from the app menu and track replies inside the app.",
    footer_tag: "Daily rewards, contests, and Leaf levels—all in one place.",
    toast_copied: "SHA-256 checksum copied!",
    toast_downloading: "Starting APK download...",
  },
};

let currentLang = localStorage.getItem("lr_lang") || "bn";
let currentTheme = localStorage.getItem("lr_theme") || "dark";

const toastEl = document.getElementById("toast");
let toastTimer = null;

function showToast(message) {
  if (!toastEl) return;
  toastEl.textContent = message;
  toastEl.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.remove("show"), 2600);
}

function renderLevels() {
  const grid = document.getElementById("levelsGrid");
  if (!grid) return;
  const dict = I18N[currentLang];
  grid.innerHTML = LEAF_LEVELS.map((lvl) => {
    const name = currentLang === "bn" ? lvl.bn : lvl.en;
    const reqText = lvl.req.toLocaleString(currentLang === "bn" ? "bn-BD" : "en-US");
    return `
      <div class="level-card" style="--lvl-color:${lvl.c1};--lvl-dark:${lvl.c2};--lvl-rim:${lvl.rim};">
        <div class="level-badge">${lvl.level}</div>
        <span class="level-name">${name}</span>
        <span class="level-req">${reqText} ${dict.lvl_unit}</span>
      </div>
    `;
  }).join("");
}

function applyLanguage(lang) {
  currentLang = lang;
  localStorage.setItem("lr_lang", lang);
  document.documentElement.lang = lang;
  const dict = I18N[lang];
  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.getAttribute("data-i18n");
    if (dict[key]) el.innerHTML = dict[key];
  });
  const langLabel = document.getElementById("langLabel");
  if (langLabel) langLabel.textContent = lang === "bn" ? "EN" : "BN";
  renderLevels();
  const activeChartBtn = document.querySelector(".mock-toggle button.active");
  if (activeChartBtn) updateChartLabel(activeChartBtn.dataset.chart);
}

function applyTheme(theme) {
  currentTheme = theme;
  localStorage.setItem("lr_theme", theme);
  document.documentElement.setAttribute("data-theme", theme);
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) metaTheme.setAttribute("content", theme === "dark" ? "#0E1411" : "#F6F7F3");
}

function updateChartLabel(range) {
  const lbl = document.querySelector('[data-i18n="mock_chart_label"]');
  if (!lbl) return;
  lbl.textContent = range === "30" ? I18N[currentLang].mock_chart_label_30 : I18N[currentLang].mock_chart_label;
}

// Init download links
document.querySelectorAll("[data-download-link]").forEach((link) => {
  link.setAttribute("href", APK_CONFIG.downloadUrl);
  link.setAttribute("download", APK_CONFIG.fileName);
  link.addEventListener("click", () => {
    showToast(I18N[currentLang].toast_downloading);
  });
});

// Init metadata
const shaHashEl = document.getElementById("shaHash");
if (shaHashEl) shaHashEl.textContent = APK_CONFIG.sha256;
const apkMetaLine = document.getElementById("apkMetaLine");
if (apkMetaLine) apkMetaLine.textContent = `v${APK_CONFIG.version} • ${APK_CONFIG.sizeLabel} • Android`;
const yearNow = document.getElementById("yearNow");
if (yearNow) yearNow.textContent = String(new Date().getFullYear());

// Copy SHA-256
document.getElementById("copyHashBtn")?.addEventListener("click", async () => {
  try {
    await navigator.clipboard.writeText(APK_CONFIG.sha256);
    showToast(I18N[currentLang].toast_copied);
  } catch {
    showToast(APK_CONFIG.sha256.slice(0, 20) + "...");
  }
});

// Theme & Language toggles
document.getElementById("themeToggle")?.addEventListener("click", () => {
  applyTheme(currentTheme === "dark" ? "light" : "dark");
});
document.getElementById("langToggle")?.addEventListener("click", () => {
  applyLanguage(currentLang === "bn" ? "en" : "bn");
});

// Interactive mockup chart toggle (7d / 30d)
const chartPaths = {
  "7": {
    line: "M0,74 C35,66 55,48 85,54 C118,60 138,24 176,34 C212,44 235,14 280,22",
    area: "M0,74 C35,66 55,48 85,54 C118,60 138,24 176,34 C212,44 235,14 280,22 L280,92 L0,92 Z",
    dotY: "22",
  },
  "30": {
    line: "M0,78 C24,78 40,58 64,62 C90,66 105,40 132,46 C158,52 178,18 205,28 C232,38 250,12 280,14",
    area: "M0,78 C24,78 40,58 64,62 C90,66 105,40 132,46 C158,52 178,18 205,28 C232,38 250,12 280,14 L280,92 L0,92 Z",
    dotY: "14",
  },
};

document.querySelectorAll(".mock-toggle button").forEach((btn) => {
  btn.addEventListener("click", () => {
    document.querySelectorAll(".mock-toggle button").forEach((b) => b.classList.remove("active"));
    btn.classList.add("active");
    const data = chartPaths[btn.dataset.chart];
    if (!data) return;
    document.getElementById("mockChartLine")?.setAttribute("d", data.line);
    document.getElementById("mockChartArea")?.setAttribute("d", data.area);
    document.getElementById("mockChartDot")?.setAttribute("cy", data.dotY);
    updateChartLabel(btn.dataset.chart);
  });
});

// Scroll Reveal
const observer = new IntersectionObserver(
  (entries) => {
    entries.forEach((entry) => {
      if (entry.isIntersecting) {
        entry.target.classList.add("visible");
        observer.unobserve(entry.target);
      }
    });
  },
  { threshold: 0.12 }
);
document.querySelectorAll(".reveal").forEach((el) => observer.observe(el));

// Apply initial theme & language
applyTheme(currentTheme);
applyLanguage(currentLang);
