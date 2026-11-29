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

document.addEventListener('click', (e) => {
  if (e.target.closest('#btn-open-noise, #btn-open-syllabus, #btn-open-doubts, #btn-open-settings, #btn-open-breathe, #btn-find-study-buddy, [data-roomtab="brain"]')) {
    loadSecondaryChunks();
  }
}, { once: true, passive: true });

// ---- Part B: PWA Install Prompt (after 1 Pomodoro or 5+ min in app) ----
let deferredInstallPrompt = null;
const appStartTs = Date.now();
const INSTALL_DISMISS_KEY = 'lockedin_install_dismissed';

window.checkPwaInstallEligibility = function () {
  if (!deferredInstallPrompt) return;
  const dismissedAt = parseInt(localStorage.getItem(INSTALL_DISMISS_KEY) || '0', 10) || 0;
  if (dismissedAt && (Date.now() - dismissedAt) < 7 * 86400000) return;

  const spent5Min = (Date.now() - appStartTs) >= 5 * 60 * 1000;
  const completedPomo = !!(window.StudyTimer && window.StudyTimer.sessionPomodorosCompleted >= 1);
  if (!spent5Min && !completedPomo) return;

  const banner = document.getElementById('pwa-install-banner');
  if (banner) banner.classList.remove('hidden');
};

window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  deferredInstallPrompt = e;
  window.checkPwaInstallEligibility();
});

window.addEventListener('appinstalled', () => {
  deferredInstallPrompt = null;
  document.getElementById('pwa-install-banner')?.classList.add('hidden');
  if (window.showToast) window.showToast('🎉 LOCKED-IN installed!', 3500);
});

setInterval(() => window.checkPwaInstallEligibility(), 30000);

document.addEventListener('DOMContentLoaded', () => {
  document.getElementById('btn-pwa-install')?.addEventListener('click', async () => {
    if (!deferredInstallPrompt) return;
    deferredInstallPrompt.prompt();
    try { await deferredInstallPrompt.userChoice; } catch (e) {}
    deferredInstallPrompt = null;
    document.getElementById('pwa-install-banner')?.classList.add('hidden');
  });

  document.getElementById('btn-pwa-dismiss')?.addEventListener('click', () => {
    localStorage.setItem(INSTALL_DISMISS_KEY, String(Date.now()));
    document.getElementById('pwa-install-banner')?.classList.add('hidden');
  });

  // ---- Part D: Handle ?offline=brain|mistakes|flashcards deep links ----
  const offlineTarget = new URLSearchParams(window.location.search).get('offline');
  if (offlineTarget) {
    loadSecondaryChunks().then(() => {
      if (offlineTarget === 'mistakes') {
        document.getElementById('btn-open-syllabus')?.click();
        document.querySelector('.hub-tab-btn[data-hubtab="mistakes"]')?.click();
      } else if (offlineTarget === 'flashcards') {
        document.getElementById('btn-open-doubts')?.click();
        document.querySelector('.doubt-tab-btn[data-tab="flashcards"]')?.click();
      } else if (offlineTarget === 'brain') {
        document.getElementById('room-drawer')?.classList.remove('hidden');
        document.querySelector('.room-drawer-tab-btn[data-roomtab="brain"]')?.click();
      }
    });
  }
});
