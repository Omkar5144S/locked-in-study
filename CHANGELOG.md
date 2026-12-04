# Changelog

## v1.5.1 — Cloud connection and mobile layout fixes (2026-12-04)

- Clear stale Firestore rules warnings after a successful cloud sync and label a healthy connection **Online**.
- Make the cloud access warning compact and collapsible, with retry and rules links.
- Wrap the mobile room actions so the Vlog control remains visible on narrow screens.
- Put the local Study Pet sprite and level badge in a centered row with dedicated spacing.
- Replace the outlined install-help disclosure in the home banner with plain help text.
- Align Android and web versions at `1.5.1` (`versionCode 151`).

## v1.5.0 — Class 11 JEE Complete + True Native Offline-First Android APK (2026-12-03)

### Native Offline-First Android App
- **Local-Asset Bundling (`WebViewAssetLoader`)**: Replaced remote GitHub Pages loading in `MainActivity.java`, `EntryGateActivity.java`, `FocusBridgeActivity.java`, `AppPickerActivity.java`, and `OnboardingActivity.java` with local APK asset serving on `https://localhost/locked-in-study/index.html`. Instant cold boot and full offline functionality (only Firebase sync and YouTube streams require network).
- **CI/CD Asset Bundling**: Updated `.github/workflows/android-apk.yml` and `.github/workflows/android-release.yml` to build `dist/` with Node 20 (`npm ci && npm test && npm run build`) and bundle it into `android-twa/app/src/main/assets/locked-in-study/`.
- **Native `9:16` Focus Receipt Export**: Added `saveAndShareReceipt` in `LockedInNativeBridge` saving `1080×1920` PNG receipts directly to `Pictures/LOCKED-IN` via `MediaStore` and opening the native Android `FileProvider` Share Sheet.
- **Dynamic System Bars & Safe Areas**: Added `setSystemBarTheme` to dynamically match Android status bar and navigation bar colors (and light/dark icon appearance) to all 8 LOCKED-IN themes (`obsidian`, `paper`, `midnight`, `desklamp`, `matcha`, `cyber`, `nord`, `amoled`).
- **Native Back Button & Keep-Screen-On**: Wired `onBackPressed()` to close open modals/menus or confirm leaving a study room before double-back exit, and wired `setKeepScreenOn` to keep the screen awake natively while a Pomodoro timer runs.
- **WebRTC & Media Permissions**: Added `ACCESS_NETWORK_STATE` and preserved `CAMERA`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `INTERNET`, and `REQUEST_INSTALL_PACKAGES` with `onPermissionRequest` handling.
- **Version Alignment**: Bumped `package.json` to `1.5.0` and `android-twa/app/build.gradle` to `versionName "1.5.0"` / `versionCode 150`.

### Class 11 JEE Complete & Performance Hardening
- **Class 11 JEE Suite**: Physics, Chemistry, and Maths Formula Vault with Desk Pinning, `+4/-1` timed Mini-Tests across all 14 chapters, Auto-Mistake logging + Re-Drill mastery loop, YouTube Study Player, Public/Private study rooms, Vlog Privacy mask, and `9:16` Focus Receipt.
- **Performance & Memory Hardening**: Converted Formula Vault (`premium-features.js`), Topic Weightage (`study-hub.js`), and Syllabus Subject Tabs (`study-suite.js`) to `DocumentFragment` batching, event delegation, and debounced search (`120ms`) to eliminate duplicate listeners and redundant DOM reflows.
