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

## Deployment

Every push to `main` builds `dist/` via Vite and deploys automatically to GitHub Pages (`/locked-in-study/`) via `.github/workflows/deploy.yml`.

## Contributing

Contributions of code, translations, study puzzles, and bug reports are warmly welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and our [Code of Conduct](CODE_OF_CONDUCT.md).

## License

Licensed under the [MIT License](LICENSE).
