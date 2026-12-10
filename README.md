# LOCKED-IN Study

**Free, offline-first Android study OS for JEE & NEET aspirants.** The product is the signed Android APK (GitHub Releases); `src/index.html` is the public landing page only — the web app was retired in `v1.6.9.1`.

LOCKED-IN helps students stay focused with native Focus, Rooms, Notes, AI, Usage and Calendar tabs, working 100% offline by default with optional Google Drive appDataFolder backup.

![LOCKED-IN Preview](public/assets/og-preview.png)

## Features

- **Focus tab**: Pomodoro/focus timer with lockdown, co-instrumented pet companion, streak and coin economy.
- **Study Rooms**: persistent halls with peer presence, whiteboard, chat and timer sync (offline-first, daily cloud budget guard).
- **Notes**: infinite notebook canvas with smart ink, folders/decks/pages, PDF export.
- **AI Tutor**: Gemini BYOK doubt solver with revision-deck save and TTS.
- **Usage & Calendar**: app limits, device-calendar export, study-time totals.
- **Profile & Store**: themes, pets, revision decks, sign-in (Google / email) and Drive backup.

## Tech Stack

- **Client**: Native Jetpack Compose (`android-twa/`), served as a release APK.
- **Backend**: Firebase Auth + Cloud Firestore via REST (no Firebase SDK in the APK).
- **Landing page**: Vanilla HTML/CSS + ES Modules, built with Vite 6 (`src/`), deployed to GitHub Pages.
- **AI (optional)**: User-supplied Gemini API key.

## Local Setup

```bash
# 1. Clone the repository
git clone https://github.com/Omkar5144S/locked-in-study.git
cd locked-in-study

# 2. Install dependencies & build the landing page
npm install
npm run build          # outputs to dist/

# 3. Preview the landing page
npm run preview
```

## Release & Install

- **Android APK**: Download the signed APK from [GitHub Releases](https://github.com/Omkar5144S/locked-in-study/releases/latest), then install (enable "Install unknown apps" if prompted). Grant Usage Access and Display over other apps for the Focus Guard.
- Every push of a `v*` tag (e.g. `git tag v1.6.9.1 && git push origin v1.6.9.1`) triggers **Release Android APK** (`.github/workflows/android-release.yml`), which builds the signed APK and publishes `locked-in-<versionName>.apk` + `.sha256` to GitHub Releases.
- Release builds require all 4 signing secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) in **Settings → Secrets and variables → Actions** and will fail if any secret is missing.
- **Keystore safety:** keep an offline backup of your `.jks` keystore and passwords. Never commit keystores or passwords to git. If you lose the keystore, future APK updates will not install over existing installations without uninstalling first.

## Android GitHub Releases & Digital Asset Links

The native app is a TWA-shell successor; full-screen native mode and asset links are configured per the workflow steps. Do **not** add `assetlinks.json` to `public/.well-known/` — Android checks Asset Links only at the origin root (`https://omkar5144s.github.io/.well-known/assetlinks.json`), served from the separate `Omkar5144S/Omkar5144S.github.io` Pages site.

## Contributing

Contributions of code, translations, study puzzles, and bug reports are warmly welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and our [Code of Conduct](CODE_OF_CONDUCT.md).

## License

Licensed under the [MIT License](LICENSE).
