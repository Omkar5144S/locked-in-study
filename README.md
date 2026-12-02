# LOCKED-IN Study

**Real-time live video & Pomodoro accountability rooms — built as a zero-backend static web app.**

LOCKED-IN helps students, language learners, professionals, and independent learners stay focused together via dual-camera study rooms, synchronized Pomodoro timers, Tab Guard accountability, Practice Questions, Flashcards, Brain Gym break puzzles, and AI tutoring.

![LOCKED-IN Preview](public/assets/og-preview.png)

## Features

- **Dual-Feed Video Accountability**: WebRTC peer rooms supporting desk/screen + face cameras, push-to-talk, status tags, and focus nudges.
- **Synced Pomodoro & Tab Guard**: Customizable focus/break timers (`25/5`, `50/10`, `60/15`, `90/15`) with gentle chimes and optional distraction detection.
- **Universal Study Hub**: User-defined subjects & syllabus tracker, Practice Questions bank + Gemini Flash parser, Custom Timed Test Builder, Mistake Book, Formulas Vault, Timetable, and Analytics.
- **Doubt Board, AI Tutor & Flashcards**: Peer Q&A bounty board, Gemini AI Tutor with photo upload, and flip flashcards with shareable deck links.
- **Brain Gym Break Games**: Daily Challenge + Sudoku, Chess Puzzle, Memory Match, Nonogram, and Word Search.
- **Audio & Themes**: Built-in Web Audio soundscapes (White/Pink/Brown/Green noise, binaural beats, rain, wind), Spotify/YouTube embeds, and 8+ visual themes.
- **PWA & Offline Support**: Installable app with precached assets, offline Brain Gym / Mistakes / Flashcards access, and RTL language scaffolding (`src/i18n/`).

## Screenshots

| Desktop View | Mobile View |
| --- | --- |
| ![Desktop Screenshot](public/assets/screenshot-wide.png) | ![Mobile Screenshot](public/assets/screenshot-narrow.png) |

## Tech Stack

- **Frontend**: Vanilla HTML5, CSS3 (Design Token System), ES Modules
- **Bundler & PWA**: Vite 6, `@vitejs/plugin-legacy`, Terser, custom Service Worker precache
- **Realtime & Auth**: Firebase Auth + Cloud Firestore + WebRTC (`STUN/TURN`)
- **AI Integration (Optional)**: User-supplied Gemini API key (`localStorage`)

## Local Setup

```bash
# 1. Clone the repository
git clone https://github.com/Omkar5144S/locked-in-study.git
cd locked-in-study

# 2. Install dependencies
npm install

# 3. Start local dev server
npm run dev

# 4. Build production bundle (outputs to dist/)
npm run build

# 5. Preview production build
npm run preview
```

## Deployment & Platforms

Every push to `main` builds `dist/` via Vite and deploys automatically to GitHub Pages (`/locked-in-study/`) via `.github/workflows/deploy.yml`.

### Platform Install Notes
- **Android**: Download the signed APK from [GitHub Releases](https://github.com/Omkar5144S/locked-in-study/releases/latest):
  1. Download `locked-in-<version>.apk`.
  2. Allow **Install unknown apps** for your browser/file manager if prompted.
  3. Install **LOCKED-IN**.
  4. Open the app and grant **Usage Access** and **Display over other apps** in the Focus Guard setup guide.
- **Windows / macOS / Linux**: Open the live site in Chrome or Edge and click **Install app** in the address bar.
- **iOS**: Open the live site in Safari → **Share** → **Add to Home Screen** *(native iOS app deferred)*.

### Removing the Chrome URL Bar (Digital Asset Links)
The Android TWA (`app.omkar.lockedin`) already has `android:autoVerify="true"` for `https://omkar5144s.github.io/locked-in-study/`. Android checks Asset Links **only at the origin root**:
`https://omkar5144s.github.io/.well-known/assetlinks.json`

> **Important:** Do **not** add `assetlinks.json` to `public/.well-known/` in this repository — `/locked-in-study/.well-known/assetlinks.json` is the wrong origin path and Android will ignore it.

To enable full-screen native mode:
1. Check the **Print signing fingerprint** step in `.github/workflows/android-apk.yml` (or `.github/workflows/android-release.yml`) for your public `SHA-256` certificate fingerprint.
2. Generate the JSON locally:
   ```bash
   node scripts/write-assetlinks.mjs <SHA256_FINGERPRINT> assetlinks.json
   ```
   *(Or use `android-twa/assetlinks.template.json` as a reference.)*
3. Create the separate user-site repository `Omkar5144S/Omkar5144S.github.io` on GitHub:
   - Add an empty `.nojekyll` file at the repository root (required so GitHub Pages serves the `.well-known` dot-folder).
   - Add `.well-known/assetlinks.json` with the generated JSON.
   - Enable **Settings → Pages → Deploy from a branch (`main` / `/ (root)`)**.
4. Verify with Google's Digital Asset Links API:
   `https://digitalassetlinks.googleapis.com/v1/statements:list?source.web.site=https://omkar5144s.github.io&relation=delegate_permission/common.handle_all_urls`

### Android GitHub Releases & Keystore Safety
- Pushing a `v*` tag (e.g. `git tag v1.2.0 && git push origin v1.2.0`) or manually triggering **Release Android APK** (`.github/workflows/android-release.yml`) builds the signed APK and publishes `locked-in-<versionName>.apk` + `.sha256` to GitHub Releases.
- Release builds **require** all 4 signing secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) in **Settings → Secrets and variables → Actions** and will fail if any secret is missing.
- **Keystore backup warning:** Keep an offline backup of your `.jks` keystore and passwords. Never commit keystores or passwords to git. If you lose the keystore, future APK updates will not install over existing installations without uninstalling first.

## Contributing

Contributions of code, translations, study puzzles, and bug reports are warmly welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and our [Code of Conduct](CODE_OF_CONDUCT.md).

## License

## Release & Update Policy

- **Web-only fixes deploy silently:** Changes in `src/` (UI, timer, room reliability, WebRTC, PWA) deploy automatically from `main` to GitHub Pages. Users receive updates on next load without reinstalling the APK.
- **No-frequent-APK policy:** Native Android changes (`android-twa/`) are grouped into rare, batched releases using `assembleRelease` (R8 shrink + stable signing, same `app.omkar.lockedin` package ID, monotonic `versionCode`).

Licensed under the [MIT License](LICENSE).
