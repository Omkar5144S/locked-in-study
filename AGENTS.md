# Project guide

## Stack

- Vite serves and builds the client application.
- The UI uses vanilla JavaScript and CSS.
- Firebase provides the backend services.
- Android WebView bridge code connects the app to native Android features.

## Commands

- `npm test` runs the Node test suite.
- `npm run build` creates the production Vite build.

## Key files

- `src/index.html` — application markup and modal structure.
- `src/styles/main.css` — application styles and responsive layouts.
- `src/js/app.js` — primary UI behavior, theme handling, and integrations.
- `src/js/study-ghost.js` — simulated Co-Study Ghost partner.
- `src/js/webrtc-room.js` — room and WebRTC behavior.
- `android-twa/` — native Android WebView shell serving bundled `dist/` locally via `WebViewAssetLoader`.

## Product Roadmap (`v1.5.0 → v2.0.0`)

All future sessions must respect the active milestone:

- **`v1.5.0` *(Current)***: Class 11 JEE Complete + True Native Offline-First APK (Physics, Chemistry, Maths formula vault, desk pin, `+4/-1` timed mini-tests, auto-mistake loop, YouTube study player, Public/Private rooms, Vlog Privacy mask, `9:16` Focus Receipt, native local-bundle Android app).
- **`v1.6.0`**: Class 12 JEE Complete (Physics, Chemistry, Maths).
- **`v1.7.0`**: Class 11 & 12 NEET Complete (Botany & Zoology NCERT recall drills, diagram/formula cards, 720-mark timed mock runner).
- **`v1.8.0`**: Commerce & Humanities Streams (Accountancy, Economics, Business Studies, History, Political Science, custom user templates).
- **`v1.9.0 – v1.9.9`**: Other Competitive Exams & Boards (BITSAT, VITEEE, MHT-CET, WBJEE, CBSE/State Boards + 10–12 iterative polish passes).
- **`v2.0.0`**: Global Flagship Release (100% free, Play Store–grade native stability, international exam tracks like SAT/AP/IB/A-Levels/University, multi-timezone rooms, localized UI).
