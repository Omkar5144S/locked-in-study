# LOCKED-IN Native Android Scaffold (Phases 1–3)

## Overview
This directory contains the Bubblewrap Trusted Web Activity (TWA) Gradle project (`app.omkar.lockedin`, `minSdkVersion 24`, `targetSdkVersion 36`) extended with a gentle, non-punitive native focus guard.

## Architecture & What Was Added
- **`app/src/main/AndroidManifest.xml`**:
  - Permissions: `PACKAGE_USAGE_STATS`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `POST_NOTIFICATIONS`.
  - `<queries>` block for `ACTION_MAIN` + `CATEGORY_LAUNCHER` so `AppPickerActivity` can list user-launchable apps on Android 11+ **without** using `QUERY_ALL_PACKAGES`.
  - Declarations for `FocusMonitorService`, `FocusOverlayActivity`, `FocusBridgeActivity`, and `AppPickerActivity`.
- **`AppPickerActivity.java` (Visual App Picker)**:
  - Launched via `lockedin://focus/pick-apps?selected=...` from **+ Pick Installed Study Apps** in Settings.
  - Lists installed launcher apps with real app icon, human-readable label, package name, live search bar, and CheckBox (`app.omkar.lockedin` locked always-allowed).
  - Saves directly to `FocusConfigStore`, refreshes `FocusMonitorService`'s in-memory allowlist immediately, and returns to the PWA with `?fg_allowlist=...&fg_allowlist_labels=...`.
- **`FocusBridgeActivity.java` (Deep-Link Bridge & Real Permission Sync)**:
  - Handles `lockedin://focus/start`, `/stop`, `/allowlist`, `/pick-apps`, `/sync-status`, and `/permissions?target=usage|overlay|battery|notifications`.
  - `/sync-status` queries `AppOpsManager` (Usage Access), `Settings.canDrawOverlays`, and `PowerManager.isIgnoringBatteryOptimizations`, then redirects back to the PWA with `?fg_usage=1|0&fg_overlay=1|0&fg_battery=1|0`.
- **Battery Optimization Shield**:
  - `lockedin://focus/permissions?target=battery` opens `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (with fallback to `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`) to help prevent aggressive OEMs (iQOO, Vivo, Xiaomi) from killing `FocusMonitorService`.
- **`FocusMonitorService.java` & `FocusOverlayActivity.java` (Quick-Rescue Allow)**:
  - `FocusMonitorService` resolves the foreground app's human-readable label via `PackageManager.getApplicationLabel` and passes both package and label to `FocusOverlayActivity`.
  - `FocusOverlayActivity` displays `Paused: You opened [App]` with **Back to LOCKED-IN**, **✓ Allow [App] as Study App** (updates `FocusConfigStore` + in-memory allowlist immediately and shows a Toast), and **Take a 2-min break** (2-minute snooze).

## Package-Level vs. Content-Level Limitation
- Android's `UsageStatsManager` reports **which app package** is in the foreground (e.g. `com.google.android.youtube`), **not** what video or page is open inside it.
- Allowlisting is therefore **package-level** and user-controlled.
- Pure TWA runs inside Chrome's process, so `Notification.permission` is checked via the Web Notifications API while Usage Access, Overlay, and Battery Exemption are synced via `lockedin://focus/sync-status`.

## How to Build
```bash
cd android-twa
./gradlew assembleDebug
# Output: android-twa/app/build/outputs/apk/debug/app-debug.apk
```
*(Or push to `main` — `.github/workflows/android-apk.yml` builds and uploads `locked-in-debug-apk`.)*

## Manual Verification Steps on a Physical Android Phone
1. Install `locked-in-debug.apk` from the latest `Build Android Debug APK` GitHub Actions artifact.
2. Open **Settings → 🛡️ Focus Guard (Android)**.
3. Tap **Grant Usage Access**, **Grant Overlay**, **Keep Alive in Background / Battery**, and **Allow Notifications**, then tap **🔄 Refresh Status** and verify badges turn green (`Granted`).
4. Tap **+ Pick Installed Study Apps**, search and check a study app (e.g., YouTube or Physics Wallah), tap **Save Selected Apps**, and verify chips appear in the PWA.
5. Start a Focus timer, switch to an un-allowlisted app (e.g., Instagram), confirm `FocusOverlayActivity` appears, and test **Allow [App] as Study App** as well as **Back to LOCKED-IN**.
