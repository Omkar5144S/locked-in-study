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

## How to Build
```bash
cd android-twa
./gradlew assembleDebug
# Output: android-twa/app/build/outputs/apk/debug/app-debug.apk
```
*(Or push to `main` — `.github/workflows/android-apk.yml` builds and uploads `locked-in-debug-apk`.)*

## Manual Verification Steps on Physical Android Device
1. Install `locked-in-debug.apk` on a fresh device (or clear app data) and launch **LOCKED-IN**: confirm `EntryGateActivity` opens `OnboardingActivity` Step 1.
2. Grant Usage Access and return: confirm `onResume()` advances to Step 2 with a green checkmark.
3. Grant Display Over Other Apps and return: confirm Step 3 enables **Enter LOCKED-IN** and syncs `?fg_usage=1&fg_overlay=1`.
4. Join a study room, start a Focus timer, open a distracting app, tap **Back to LOCKED-IN** on `FocusOverlayActivity`: confirm the TWA resumes instantly with zero page reload.
5. Open **Doubts → Ask Gemini AI Tutor**: confirm the BYOK guide is expanded when no key is saved, collapses when saved, and **Watch 1-Min Video Guide** shows the calm fallback message.
