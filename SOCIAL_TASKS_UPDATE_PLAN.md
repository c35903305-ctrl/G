# Leaf Rewards — Social Tasks (PR.Social) Update Plan

Saved on: 2026-12-27  
Status: **Pending implementation** (requirements captured cleanly — no code modified yet)

---

## 1. Social Page Structure
- Inside the **Social** page, show **two clear sections**: **Follow** and **Like**.
- Tapping **Like** opens the dedicated **Like Tasks Page**.
- Tapping **Follow** opens the dedicated **Follow Tasks Page**.

## 2. Real Individual Available Tasks List (Cards)
- Each page (**Like** / **Follow**) must display **individual available tasks** as cards (NOT just aggregated service categories).
- Each task card must show:
  - **Task ID** (`#XXXX`)
  - **Price / Reward** (USD + Leaves)
  - **Spots remaining** = specifically **how many more users can still complete THAT exact `#XXXX` task** (as reported by PR.Social), NOT the total number of tasks in the service queue.
- Let users choose any available task card they want to complete.

## 3. Global 5-Second Cooldown (Remove Unknown 15s Delay)
- Remove the confusing `15s` delay/cooldown display.
- After submitting a task, apply a **single global 5-second cooldown** shared across **both Follow and Like**.
- Once the 5-second cooldown finishes, the user can immediately take a new task.

## 4. Asynchronous Verification & Fixing the False "10 min expired" Error
- Right now, tapping **Verify** often shows a 10-minute assignment expired error (`order_not_taken`), even though **all correctly completed tasks actually get approved on PR.Social shortly afterward**!
- PR.Social checks tasks asynchronously via their bot after some time — **NOT instantly**.
- Therefore:
  - Stop treating delayed verification as an instant failure / "10 min expired" error.
  - Handle async bot verification properly (keep submitted tasks in a **Pending / Verifying** state and reconcile/sync their real approval status from PR.Social, crediting Leaves automatically once approved).
  - *Implementation note:* Verify exact PR.Social API v1 endpoints/payloads (e.g., `/getOrders` batch pool vs `/getOrder`, `/report`, `/check`, `/stats`, or `/accounts/*` status) using the owner-only live debug JSON before finalizing the exact mapping.

## 5. Completed / History Task List ("কি কি টাস্ক করেছে")
- Show users a clear **My Social Tasks / History** section listing all tasks they have submitted:
  - Task ID (`#XXXX`), type (**Like** / **Follow**), target URL/handle, reward amount, timestamp, and live status (**Pending / Verifying**, **Approved / Paid**, **Rejected / Failed**).

---

## Current Baseline Reference
- Latest User APK built & synced to landing page: **`v1.4`** (`versionCode = 5`, `30 MB`, SHA-256 `f805460dc9ab...`)
- Cloudflare Worker root redirect (`GET /` → `https://c35903305-ctrl.github.io/leafrewards/`) added in `/cloudflare-worker/src/index.js` (needs redeploy if not done yet).
