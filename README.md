# LOCKED-IN Study

**Study OS for competitive exam aspirants**

A native, offline-first Jetpack Compose Android study companion built for JEE and competitive exam prep. Local-first by design: no account is required for core study tools.

## Installation

1. Download the latest APK from [GitHub Releases](https://github.com/Omkar5144S/locked-in-study/releases) (per-ABI splits for `arm64-v8a` and `armeabi-v7a`, plus a universal APK).
2. Install on Android 8.0+ (API 26+). Enable "Install unknown apps" for your browser or file manager if prompted.
3. Launch LOCKED-IN Study. Your notes, focus sessions, PYQ practice and preferences work offline immediately.
4. Optionally sign in from **Settings → Account** to enable encrypted cloud sync, or add your own AI key in **Settings → AI Key**.

For developers:

```bash
cd android-twa
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

## Features

- **Focus Timer** — Pomodoro, Deep Work, CBT 180m, question lap counter, phone-down 1.5x bonus, Strict Focus Guard, non-destructive Focus Mode chrome fade.
- **Today Command Center** — Unified streak state, exam countdown, daily missions, expandable daily quests, burnout check-in.
- **Study Toolkit** — PYQ Bank (practice & challenge mode), Mistake Log, Revision Decks (spaced repetition), Formula & Definition Banks.
- **Notes & Rough Work** — Offline `.json.gz` notebooks with stylus drawing, templates, PDF export, text recognition, audio transcripts, extra blocks, and custom paper hex. Locked notes encrypt sensitive artifacts at rest; thumbnails, covers and search snippets are redacted.
- **AI Study Tools (BYOK)** — Optional AI Doubt Solver, syllabus gap checks and Sensei local AI hints using your own API key or an on-device model.
- **Insights** — Overview, Calendar (24h timeline), App Usage (`Best Time of Day` gated at 5+ sessions), Constellation Map.
- **Rooms & Leaderboard** — Study pods, async check-ins, focus leaderboards, ambient soundscapes.
- **Backup, Export & Sync** — Full JSON backup/export of study history, decks, profile and appearance. Optional account sync uses Firebase Auth + Firestore with per-field HLC conflict merging so two devices converge after offline edits.
- **Accessibility** — Screen-reader labels on interactive icons, WCAG AA contrast across light and dark themes, and actionable empty/error states.

## Privacy

LOCKED-IN Study is local-first. Notes, recordings, transcripts, study history and preferences are stored on your device first. Core features work without an account.

- **Optional account sync:** if you enable sync, study data is transmitted over HTTPS/TLS to Firebase (Auth + Firestore) under your user ID with rules scoping access to you. You can disable sync, sign out, export data, or delete your account at any time in Settings.
- **BYOK API keys:** stored only in Android Keystore-backed encrypted storage on-device. Keys are never uploaded to us and never included in exports, logs, crash reports, or cloud backups.
- **Locked notes:** transcripts, audio paths, recognized text and note content are encrypted at rest; thumbnails, covers, search index entries and version snapshots are suppressed or redacted.
- **AI features:** opt-in. When you use a third-party AI provider with your own key, the request goes directly from your device to that provider under their privacy policy. On-device models never leave the device.
- **No selling, no ads:** we do not sell your data or use it for advertising.

Full details: [Privacy Policy](privacy_policy.md) · [Terms of Service](terms_of_service.md). Both are also available in-app under **Settings → About** and **Settings → Privacy → Data & Storage**.

## BYOK Setup

LOCKED-IN Study is `$0` backend and offline-first. To enable AI Doubt Solver and syllabus gap checks:

1. Open **Settings → AI Key**.
2. Choose a provider (Gemini, OpenRouter, DeepSeek, or OpenAI-compatible).
3. Select a model preset (`flash = fast/cheap · pro = smart/slow`).
4. Paste your API key, tap **Save Key**, then **Test Key**.

Keys are stored locally on-device only.

## Requirements

- Android 8.0+ (API 26+)
- No account required for offline study, timer, notes, or PYQ practice.

## Known Issues

Track active issues and device-verification items on [GitHub Issues](https://github.com/Omkar5144S/locked-in-study/issues).

## License

The application source and contents in this repository are provided for study and personal use. Third-party libraries, fonts and assets remain under their respective open-source licenses. YouTube content belongs to its creators and is subject to Google's terms. You may not redistribute or resell the app or its assets without permission.

## Contact

Maintained by Omkar (`@Omkar5144S`). See repository releases for APK builds and changelogs. Questions: omkarpatel082010@gmail.com.
