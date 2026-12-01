# LOCKED-IN Native Android Scaffold (Phase 1 & Phase 2)

## Overview
This directory contains the Bubblewrap Trusted Web Activity (TWA) Gradle project (`app.omkar.lockedin`, `minSdkVersion 24`, `targetSdkVersion 36`) extended with a non-breaking native focus-blocking scaffold and Phase 2 timer + allowlist integration.

## What Was Added
- **`app/src/main/AndroidManifest.xml`**:
  - Permissions: `PACKAGE_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`.
  - Declarations for `FocusMonitorService`, `FocusOverlayActivity`, and `FocusBridgeActivity`.
- **`FocusConfigStore.java`**: `SharedPreferences` store for focus active state, session end timestamp, snooze window, and allowed study packages (`app.omkar.lockedin` is always protected/allowlisted).
- **`FocusMonitorService.java`**: `ForegroundService` (`specialUse`) using `UsageStatsManager.queryEvents()` polling every 2s to detect distracting foreground apps and gently launch `FocusOverlayActivity` (with a 15s cooldown).
  - *Why `UsageStatsManager` over `AccessibilityService`*: Usage Access is lighter-weight, avoids Play Store Accessibility policy hurdles, and matches the standard Regain-style gentle check-in pattern.
- **`FocusOverlayActivity.java`**: Non-punitive "Gentle Focus Check-In" overlay offering **Back to LOCKED-IN** or **Take a 2-min break** (snooze).
- **`FocusBridgeActivity.java`**: Deep-link trampoline (`lockedin://focus/...`) bridging the PWA (`src/js/native-focus-bridge.js` → `window.LockedInNative`) to native services:
  - `lockedin://focus/start?minutes=25&allow=...`
  - `lockedin://focus/stop`
  - `lockedin://focus/allowlist?packages=...`
  - `lockedin://focus/permissions?target=usage|overlay|notifications`

## Phase 2 App & Allowlist Behavior
- **Timer Integration (`src/js/timer.js`)**:
  - Starting a `FOCUS` session calls `LockedInNative.startFocusSession({ minutes, allowlist })`.
  - Pausing, resetting, or transitioning from `FOCUS` → `BREAK` calls `LockedInNative.stopFocusSession()`.
- **Settings UI (`⚙️ Settings → Focus Guard (Android)`)**:
  - Guided permission buttons for **Usage Access**, **Display over other apps**, and **Notifications** (`Notification.requestPermission()` + Android Settings deep link fallback).
  - User-controlled app allowlist with presets (YouTube, Chrome, YouTube Music, Google Meet, Zoom, Physics Wallah, Notion, Google Docs) plus custom package input.
- **Fairer Distraction Handling (`src/js/trigger-engine.js`)**:
  - Includes a **Strict tab/app switch shame (web)** toggle (default **OFF** on Android, **ON** on desktop web) so switching to an allowlisted study app on Android does not immediately trigger web `TAB_SWITCH_HIDDEN` shame.

## Permissions the User Must Grant on Android
1. **Notifications** (`POST_NOTIFICATIONS`) — required on Android 13+ for the active focus session foreground notification.
2. **Usage Access** (`PACKAGE_USAGE_STATS`) — Settings → Apps → Special app access → Usage access → **LOCKED-IN**.
3. **Display over other apps** (`SYSTEM_ALERT_WINDOW`) — Settings → Apps → Special app access → Display over other apps → **LOCKED-IN** (needed to show `FocusOverlayActivity` from background).

## Package-Level vs. Content-Level Limitation
- Android's `UsageStatsManager` reports **which app package** is in the foreground (for example, `com.google.android.youtube`), **not** what video or page is open inside that app.
- Therefore, allowlisting is **package-level**: if you allow YouTube for lectures, YouTube won't be blocked during focus sessions.
- Pure TWA also runs in Chrome's process, so `POST_NOTIFICATIONS` / Usage Access / Overlay status cannot be queried synchronously from JS; the Settings UI uses honest user confirmation flags alongside `Notification.permission`.

## How to Build
```bash
cd android-twa
./gradlew assembleDebug
# Output: android-twa/app/build/outputs/apk/debug/app-debug.apk
```
*(Or push to `main` — `.github/workflows/android-apk.yml` builds and uploads `locked-in-debug-apk` automatically.)*
