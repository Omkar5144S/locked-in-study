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

## Release Workflow

- **Android Release Rule**: Whenever Android (`android-twa/`) code is modified, always bump the patch version + `versionCode`, update `CHANGELOG.md`, and push a new `v*` release tag so an installable APK is automatically published on GitHub Releases.
- **Permanent Rules & Skills Pack**:
  - `.agents/rules/complete-and-verify.md` (`trigger: always_on`) — Zero midway truncation, zero-cost & offline-first invariants, 120Hz Compose physics & adaptive window-width breakpoints.
  - `.agents/skills/jee-product-architect/SKILL.md` (`jee-product-architect`) — Competitive UX deconstruction, WCAG AA themes, 120Hz Compose physics, and zero-cost JEE blueprints.
  - `.agents/skills/release-builder/SKILL.md` (`release-builder`) — Full version alignment, `npm test`, `npm run build`, tagging, and GitHub Actions `Release Android APK` verification.

### Post-Release Continuous Improvement Rule (Mandatory for All Agents)
At the end of every release or feature commit, include a brief **"Next-Release Recommendations"** section in your final response (do NOT modify extra files outside the current release scope):
1. List 2–3 specific, high-impact improvements, edge-case fixes, or performance wins spotted in the files you just inspected or touched (with exact file paths and line numbers).
2. Classify each item as **Code-Verifiable** (agent can implement and unit-test autonomously) or **Device-Verification Needed** (requires live testing across the iQOO 15 and Vivo Y33s).

## Product Roadmap (`v1.5.x → v2.0.0`)

All future sessions must respect the active milestone:

- **`v1.5.x` iterative polish ladder**: Stay on `v1.5.2` → `v1.5.9` (and `v1.5.9.1+` if needed) until all Class 11 JEE tools, two-person room connections, audio player, and mobile UI polish are 100% verified. Start `v1.6.0` (Class 12 JEE) only after that verification is complete. Keep the UI focused strictly on core student utility; do not add niche creator or vlogging toggles to the main interface.
- **`v1.6.0`**: Class 12 JEE Complete (Physics, Chemistry, Maths).
- **`v1.7.0`**: Class 11 & 12 NEET Complete (Botany & Zoology NCERT recall drills, diagram/formula cards, 720-mark timed mock runner).
- **`v1.8.0`**: Commerce & Humanities Streams (Accountancy, Economics, Business Studies, History, Political Science, custom user templates).
- **`v1.9.0 – v1.9.9`**: Other Competitive Exams & Boards (BITSAT, VITEEE, MHT-CET, WBJEE, CBSE/State Boards + 10–12 iterative polish passes).
- **`v2.0.0`**: Global Flagship Release (100% free, Play Store–grade native stability, international exam tracks like SAT/AP/IB/A-Levels/University, multi-timezone rooms, localized UI).
