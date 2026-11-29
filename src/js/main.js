/**
 * src/js/main.js
 * Vite Single Entry Point for LOCKED-IN Study
 * Critical-path modules load synchronously; secondary suites & games are code-split dynamically.
 */

import '../styles/main.css';

// Critical-path core (Auth, Leaderboard, Timer, WebRTC, Tab Guard, Core App)
import './firebase-config.js';
import './leaderboard.js';
import './timer.js';
import './webrtc-room.js';
import './trigger-engine.js';
import './app.js';

// Lazy-loaded feature chunks (code-split by Vite into separate hashed bundles)
function loadSecondaryChunks() {
  return Promise.all([
    import('./noise-generator.js'),
    import('./soundboard-admin.js'),
    import('./growth-features.js'),
    import('./study-suite.js'),
    import('./study-hub.js'),
    import('./premium-features.js'),
    import('./ui-feedback.js'),
    import('./games/brain-gym.js')
  ]);
}

if ('requestIdleCallback' in window) {
  window.requestIdleCallback(() => { loadSecondaryChunks(); }, { timeout: 1200 });
} else {
  setTimeout(() => { loadSecondaryChunks(); }, 150);
}

// Ensure on-demand load if user interacts before idle callback fires
document.addEventListener('click', (e) => {
  if (e.target.closest('#btn-open-noise, #btn-open-syllabus, #btn-open-doubts, #btn-open-settings, #btn-open-breathe, #btn-find-study-buddy, [data-roomtab="brain"]')) {
    loadSecondaryChunks();
  }
}, { once: true, passive: true });
