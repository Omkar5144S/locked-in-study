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
