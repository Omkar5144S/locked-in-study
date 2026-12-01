# LOCKED-IN Native Android Scaffold (Phase 1)

## Overview
This directory contains the Bubblewrap Trusted Web Activity (TWA) Gradle project (`app.omkar.lockedin`, `minSdkVersion 24`, `targetSdkVersion 36`) extended with a minimal, non-breaking native focus-blocking scaffold.

## What Was Added
- **`app/src/main/AndroidManifest.xml`**:
  - Permissions: `PACKAGE_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`.
  - Declarations for `FocusMonitorService`, `FocusOverlayActivity`, and `FocusBridgeActivity`.
- **`FocusConfigStore.java`**: `SharedPreferences` store for focus active state, session end timestamp, snooze window, and allowed study packages.
- **`FocusMonitorService.java`**: `ForegroundService` (`specialUse`) using `UsageStatsManager.queryEvents()` polling every 2s to detect distracting foreground apps and gently launch `FocusOverlayActivity` (with a 15s cooldown).
  - *Why `UsageStatsManager` over `AccessibilityService`*: Usage Access is lighter-weight, avoids Play Store Accessibility policy hurdles, and matches the standard Regain-style gentle check-in pattern.
- **`FocusOverlayActivity.java`**: Non-punitive "Gentle Focus Check-In" overlay offering **Back to LOCKED-IN** or **Take a 2-min break** (snooze).
- **`FocusBridgeActivity.java`**: Deep-link trampoline (`lockedin://focus/...`) bridging the PWA (`src/js/native-focus-bridge.js` → `window.LockedInNative`) to native services.

## Permissions the User Must Grant on Android
1. **Notifications** (`POST_NOTIFICATIONS`) — required on Android 13+ for the active focus session foreground notification.
2. **Usage Access** (`PACKAGE_USAGE_STATS`) — Settings → Apps → Special app access → Usage access → **LOCKED-IN**.
3. **Display over other apps** (`SYSTEM_ALERT_WINDOW`) — Settings → Apps → Special app access → Display over other apps → **LOCKED-IN** (needed to show `FocusOverlayActivity` from background).

Trigger `lockedin://focus/permissions` (or `window.LockedInNative.openAndroidPermissions()`) to open those settings screens directly.

## How to Build
```bash
cd android-twa
./gradlew assembleDebug
# Output: android-twa/app/build/outputs/apk/debug/app-debug.apk
```
*(Or push to `main` — `.github/workflows/android-apk.yml` builds and uploads `locked-in-debug-apk` automatically.)*

## Known Limitations (TWA JS Bridge)
- Pure **Trusted Web Activity (TWA)** renders inside Chrome's browser process, so `WebView.addJavascriptInterface(...)` cannot be attached directly to the TWA page.
- Phase 1 bridges Web → Native via the `lockedin://focus/start`, `/stop`, `/allowlist`, and `/permissions` custom URL scheme (`FocusBridgeActivity`).
- **Smallest Migration Path if Synchronous Two-Way JS↔Native Is Needed Later**:
  - **Option A (Recommended — TWA + `TrustedWebActivityService`)**: Keep Chrome TWA for full WebRTC/camera/mic/PWA fidelity and add `extraCommand()` messaging for status sync.
  - **Option B (Hybrid WebView Wrapper / Capacitor)**: Replace `LauncherActivity` with an in-app `WebView` + `@JavascriptInterface` for instant synchronous `getFocusState()`, at the cost of handling WebRTC/file-picker permissions manually in `WebChromeClient`.
