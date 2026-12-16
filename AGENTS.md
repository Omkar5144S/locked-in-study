# Project guide

## Stack

- Vite builds the public landing page (`src/`).
- The product is the native Android app (`android-twa/`, Jetpack Compose).
- Firebase provides backend services via REST (Auth + Firestore), no Firebase SDK in the APK.

## Commands

- `npm test` runs the Node test suite (landing page behaviour).
- `npm run build` creates the production Vite build of the landing page.

## Version Policy

- Patch (2.2.x): fixes, performance, polish. No new user-facing features.
- Minor (2.x.0): a new feature area. Requires a plan file.
- Major (3.0.0): a redesign or a breaking change.
- Never skip a minor. Never jump from 2.0.x to 2.2.x.
- **No new themes until 3.0.0.**

## Key files

- `src/index.html` — public landing page only (the web app was retired in `v1.6.9.1`).
- `src/styles/main.css` — landing page styles and design tokens.
- `src/js/landing.js` — landing page behaviour (tabs, preview switcher, timelines).
- `android-twa/` — native Jetpack Compose Android app (Focus, Rooms, Notes, AI, Usage, Calendar).
- `android-twa/app/src/main/java/app/omkar/lockedin/PresenceAuth.java` — Firebase presence heartbeat.
- `android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/AccountMigrationManager.kt` — auth, sign-in, sign-out, password reset, Drive backup.
- `firestore.rules` — Firestore security rules.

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

## Product Roadmap

See the release plan in `/data/user/0/ai.antigem/files/home/.opencode/plan/locked-in-study/ROADMAP.md` (releases R0–R6). The active milestone is `v1.5.x → v1.8.0` polish; content tracks (Class 12 JEE, NEET, Commerce, Humanities, etc.) are deferred until the foundation releases ship.
