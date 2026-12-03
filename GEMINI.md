# LOCKED-IN Study — Gemini Project Guide

## Architecture
- **Frontend**: Vanilla JS + CSS + Vite (`src/`), built to `dist/` and bundled directly into the Android APK.
- **Backend**: Firebase Auth + Firestore (`src/js/firebase-config.js`, `firestore.rules`).
- **Android Native Shell (`android-twa/`)**: Standalone `WebView` (`MainActivity.java`) serving local `dist/` assets via `WebViewAssetLoader` on `https://localhost/locked-in-study/index.html` for 100% offline-first boot, dynamic theme system bars, native `MediaStore` + `FileProvider` Focus Receipt export, hardware back handling, keep-screen-on during active Pomodoro sessions, Focus Guard accessibility/usage monitor, and GitHub Releases APK auto-updater.

## Commands
- `npm test` — Run Node test suite (`tests/*.test.mjs`).
- `npm run build` — Build production bundle to `dist/`.

## Product Roadmap (`v1.5.0 → v2.0.0`)

All future sessions must respect the active milestone:

- **`v1.5.0` *(Current)***: Class 11 JEE Complete + True Native Offline-First APK (Physics, Chemistry, Maths formula vault, desk pin, `+4/-1` timed mini-tests, auto-mistake loop, YouTube study player, Public/Private rooms, Vlog Privacy mask, `9:16` Focus Receipt, native local-bundle Android app).
- **`v1.6.0`**: Class 12 JEE Complete (Physics, Chemistry, Maths).
- **`v1.7.0`**: Class 11 & 12 NEET Complete (Botany & Zoology NCERT recall drills, diagram/formula cards, 720-mark timed mock runner).
- **`v1.8.0`**: Commerce & Humanities Streams (Accountancy, Economics, Business Studies, History, Political Science, custom user templates).
- **`v1.9.0 – v1.9.9`**: Other Competitive Exams & Boards (BITSAT, VITEEE, MHT-CET, WBJEE, CBSE/State Boards + 10–12 iterative polish passes).
- **`v2.0.0`**: Global Flagship Release (100% free, Play Store–grade native stability, international exam tracks like SAT/AP/IB/A-Levels/University, multi-timezone rooms, localized UI).
