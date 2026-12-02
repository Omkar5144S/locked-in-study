# LOCKED-IN Native Android Scaffold (Phases 1–4)

## Overview
This directory contains the Bubblewrap Trusted Web Activity (TWA) Gradle project (`app.omkar.lockedin`, `minSdkVersion 24`, `targetSdkVersion 36`) extended with a gentle, non-punitive native focus guard.

## Phase 4 Architecture Updates
- **Live Hardware Permission Gate (`EntryGateActivity.java` + `OnboardingActivity.java`)**:
  - `EntryGateActivity` is the `MAIN`/`LAUNCHER` entry point and always checks live Android permissions in `onCreate()` (never trusting stale web `localStorage` across launches or reinstalls):
    - Usage Access: `AppOpsManager.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, ...)` (`checkOpNoThrow` fallback).
    - Display Over Other Apps: `Settings.canDrawOverlays(...)`.
    - Battery Optimization (optional Step 3): `PowerManager.isIgnoringBatteryOptimizations(...)`.
  - If Usage Access or Overlay is missing, routes immediately to `OnboardingActivity` (3-step wizard: Usage Access → Display Over Apps → Pick Study Apps & Background Protection) with auto-detection in `onResume()`.
  - Re-openable anytime from **Settings → Focus Guard → 🧭 Run Setup Guide** (`lockedin://focus/onboarding`).
  - `POST_NOTIFICATIONS` is **not** part of the hard launch gate.
- **No-Reload `singleTask` Return Flow**:
  - `LauncherActivity` uses `android:launchMode="singleTask"` and `android:alwaysRetainTaskState="true"`.
  - `FocusOverlayActivity` (`Back to LOCKED-IN`), `FocusBridgeActivity` (`/start`, `/stop`, `/allowlist`), and `AppPickerActivity` (when allowlist is unchanged) bring `LauncherActivity` forward with `FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP` and **no** `setData(...)` so Chrome TWA resumes without reloading or disconnecting the active room.
  - `?fg_...` query params are passed only when `AppPickerActivity` saves an updated allowlist, `/sync-status` runs, or `OnboardingActivity` completes setup.
- **Low-RAM Room & Timer Recovery (`src/js/app.js`, `src/js/timer.js`)**:
  - Persists `lockedin_room_id`, `lockedin_display_name`, `lockedin_timer_state`, `lockedin_timer_deadline` (absolute epoch ms), and `lockedin_focus_session` in `localStorage`.
  - On Android process restart, auto-reconnects to the room and restores remaining countdown from `deadline - Date.now()` (or shows a calm finished message if the deadline elapsed).
- **AI Doubt Solver BYOK Guide (`src/js/config.js`, `src/index.html`, `src/js/app.js`)**:
  - Collapsible `"Need an API Key? Quick 30-Second Setup"` card (auto-expanded when no key is saved, collapsed when saved), keeping keys 100% local in `localStorage`.
  - Single top-level `BYOK_TUTORIAL_VIDEO_URL` constant in `src/js/config.js` wired to `"Watch 1-Min Video Guide"`.

## Phase 4.1 Reliability Fixes
- **Room/Timer Persistence (`src/js/app.js`)**: Fixed `startStudySession()` writing `displayName` instead of undefined `callSign` so `lockedin_focus_session` and `lockedin_resume_session` always persist for process-kill recovery.
- **Protected Packages & Chrome Tradeoff (`FocusConfigStore.java`, `src/js/native-focus-bridge.js`, `AppPickerActivity.java`)**:
  - Always unions essential system & TWA packages (`app.omkar.lockedin`, `com.android.chrome`, `com.android.systemui`, `com.android.settings`, `com.android.permissioncontroller`, `com.google.android.permissioncontroller`, `com.google.android.gms`, `com.android.dialer`, `com.google.android.dialer`, `com.android.camera`, `com.android.deskclock`, `com.google.android.deskclock`) plus the device's default `CATEGORY_HOME` launcher (`PackageManager.resolveActivity`) into every allowlist read/write path.
  - Protected packages are locked (`🔒`) in both the web Settings UI and `AppPickerActivity` and cannot be toggled off.
  - **Chrome tradeoff:** `com.android.chrome` must stay allowed on Android because the TWA itself runs inside Chrome; removing Chrome would cause LOCKED-IN to overlay itself. Distracting Chrome tabs are handled by the web tab-switch shame (when enabled), not native package detection.
- **Allowlist Authority (`FocusConfigStore.java`)**:
  - `FocusConfigStore.startSession(...)` **unions** the web allowlist into the existing native allowlist + protected packages so overlay quick-allows are never wiped on the next focus start.
  - Explicit allowlist edits (`/allowlist` from web settings and `AppPickerActivity` saves) **replace** the native allowlist (then union protected packages).
- **Explicit Allowlist Sync (`lockedin://focus/sync-allowlist`)**:
  - `FocusBridgeActivity` resolves human-readable labels via `PackageManager.getApplicationLabel(...)` and redirects to `LauncherActivity` with `?fg_allowlist=...&fg_allowlist_labels=...`.
  - Wired to **Settings → Focus Guard → 🔄 Sync Allowed Apps** (`LockedInNative.syncAllowlist()`).
- **No Redundant Deep-Link Dispatch on Return (`src/js/native-focus-bridge.js`)**:
  - `LockedInNative.setAllowlist(list, { syncNative: false })` updates local state without re-dispatching `lockedin://focus/allowlist` when `parseAndApplyReturnUrlParams()` runs.
- **Accurate Native Timer Seconds (`src/js/timer.js`, `FocusBridgeActivity.java`, `FocusConfigStore.java`)**:
  - Sends both `minutes` and `seconds` (`secondsLeft`). Native `startSession` uses `seconds` when `> 0` (clamped to `[60s, 240m]`), so restored sessions stop at the true remaining time.
- **Cold-Start Permission Sync (`EntryGateActivity.java`)**:
  - Uses a process-static flag to pass `?fg_usage=1&fg_overlay=1&fg_battery=1|0` on cold launch only; warm returns bring `LauncherActivity` forward without `setData(...)` to avoid reloads.
- **Honest Overlay Snooze Copy (`FocusOverlayActivity.java`)**:
  - Secondary action now reads `"☕ Snooze guard for 2 min"` with `"Want a real break? Open LOCKED-IN."`.

## Stable APK Signing & Updates (`versionCode 2`, `versionName "1.1.0"`)
- **One-time migration note:** Earlier CI builds used an ephemeral runner debug keystore. If you already installed a 4.0 APK signed with an ephemeral key, you may need one uninstall/reinstall to switch to the stable-key 4.1 build. Once installed, all future 4.1+ builds signed with the same stable key can update in-place without uninstalling.
- **Setup (GitHub Actions Secrets):**
  1. Generate a keystore locally (never commit it):
     ```bash
     keytool -genkeypair -v -keystore <keystore-file.jks> -alias <key-alias> \
       -keyalg RSA -keysize 2048 -validity 10000
     ```
  2. Base64-encode the keystore on one line:
     ```bash
     base64 -w0 <keystore-file.jks>
     ```
  3. Add these four repository secrets in **GitHub → Settings → Secrets and variables → Actions**:
     - `ANDROID_KEYSTORE_BASE64`
     - `ANDROID_KEYSTORE_PASSWORD`
     - `ANDROID_KEY_ALIAS`
     - `ANDROID_KEY_PASSWORD`
  - If these secrets are absent, `.github/workflows/android-apk.yml` logs a warning and falls back to the default ephemeral debug keystore.

## Phase 4.2 Native Feel & GitHub Distribution (`versionCode 3`, `versionName "1.2.0"`)
- **Theme & Splash Alignment (`android-twa/app/build.gradle`)**: Aligned `themeColor`, `themeColorDark`, `navigationColor`, `navigationColorDark`, `navigationDividerColor`, and `backgroundColor` to `#0B0C0F` (`--bg-base`) to match the web app seamlessly.
- **CI Signing Fingerprint Output (`.github/workflows/android-apk.yml`)**: Runs `apksigner verify --print-certs` after `assembleDebug` and prints the public SHA-256 fingerprint plus the exact `assetlinks.json` payload.
- **Digital Asset Links (`android-twa/assetlinks.template.json`, `scripts/write-assetlinks.mjs`)**:
  - Generates `assetlinks.json` for `app.omkar.lockedin`.
  - Must be hosted at `https://omkar5144s.github.io/.well-known/assetlinks.json` in `Omkar5144S/Omkar5144S.github.io` (with `.nojekyll` at root), **never** in `public/.well-known/` of this repo.
- **GitHub Release Automation (`.github/workflows/android-release.yml`)**:
  - Triggered on `v*` tags or `workflow_dispatch`.
  - Enforces all 4 signing secrets (fails fast if missing) and attaches `locked-in-<versionName>.apk` + `locked-in-<versionName>.apk.sha256` to the GitHub Release using `GITHUB_TOKEN`.

## Phase 4.2.2 Web Recovery (no APK)
- Deadline-based timer snapshot (`lockedin_timer_snapshot_v2`) survives tab freeze/kill; returning computes `deadline - Date.now()` instead of restarting at 25:00.
- `visibilitychange`/`pagehide` save state; `pageshow` catches up missed minutes.
- Service-worker updates never reload during an active room/focus.

## Phase 4.2.3 Live Background Presence (`versionCode 4`, `versionName "1.3.0"`)
- **Native presence heartbeat (`PresenceAuth.java`, `PresenceReporter.java`, `FocusMonitorService.java`)**:
  - APK signs in as its own anonymous Firebase user via the public web API key supplied at runtime by the web app; tokens are kept in app-private storage and never logged or committed.
  - Every ~12s while focusing, the foreground service writes `native_presence/{uid}` with `roomId`, `peerId`, `displayName`, `appLabel`, `status` (`IN_ROOM`, `STUDYING`, `AWAY`), `updatedAt`, and `expiresAt`.
  - Only the foreground **app label** is shared — no screen content, URLs, or keystrokes.
- **Keep-alive**: partial wake lock during focus, `START_STICKY` service, ongoing notification, and `PresenceBootReceiver` restore after reboot.
- **Deep links**: `lockedin://focus/presence-start` / `presence-stop` from `LockedInNative.startPresence()` / `stopPresence()`.
- **Web display**: `listenToNativePresence()` shows a `📺 YouTube` badge on the matching participant tile; stale heartbeats (>90s) are hidden automatically.
- **Firestore rules**: publish `docs/FIREBASE-SETUP.md` so `native_presence` is readable by signed-in roommates and `participants` accepts `lastHeartbeat`/`nowPlaying`.

## How to Build
```bash
cd android-twa
./gradlew assembleDebug
# Output: android-twa/app/build/outputs/apk/debug/app-debug.apk
```
*(Or push to `main` — `.github/workflows/android-apk.yml` builds and uploads `locked-in-debug-apk`.)*

## Manual Phone Verification Checklist (Phase 4.1)
1. Fresh install or clear app data: onboarding gate appears.
2. Grant Usage Access and Display Over Other Apps: steps advance automatically.
3. Pick study apps: protected apps show as locked/always allowed.
4. Join a room, start focus: timer runs.
5. Pull down the notification shade: no false overlay.
6. Open Instagram or another non-allowed app: gentle overlay shows the correct app name.
7. Tap `Allow [App] as Study App`: overlay closes, no reload.
8. Start a new focus session: the quick-allowed app is still allowed.
9. Remove that app in web settings: next focus session blocks it again.
10. Return from overlay to LOCKED-IN: no page reload, room stays connected.
11. Kill the app and reopen: room and remaining timer restore.
12. Restore with 5 minutes left: native guard stops near 5 minutes, not 25.
13. Tap `Refresh Status`: permission badges update.
14. Tap `Sync Allowed Apps`: web chips update with native labels.
15. Enable battery protection: state persists.
16. Install the new APK over the previous 4.1 build: update installs without uninstall.

## No-Frequent-APK Release Policy
- **Web-only fixes deploy silently** via GitHub Pages (`main`) — users do not need to reinstall the APK for web/room/timer/UI updates.
- **Group native changes into rare releases:** Only cut a new GitHub Release when `android-twa/` Java, Manifest, or Gradle config changes.
- Release builds use `./gradlew assembleRelease` (with R8 safe shrink via `proguard-rules.pro`), the same `app.omkar.lockedin` package ID, monotonic `versionCode`, and the stable GitHub Actions signing key.
