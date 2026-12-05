/**
 * src/js/main.js
 * Vite Single Entry Point for LOCKED-IN Study
 * Critical-path modules load synchronously; secondary suites & games are code-split dynamically.
 */

import '../styles/main.css';
import '../i18n/index.js';

// Critical-path core (Icons, Pets, Room Health, Auth, Leaderboard, Timer, WebRTC, Tab Guard, Core App)
import './icons.js';
import './pets.js';
import './study-ghost.js';
import './formula-vault.js';
import './room-health.js';
import './firebase-config.js';
import './leaderboard.js';
import './phone-down.js';
import './whiteboard.js';
import './timer.js';
import './break-loop.js';
import './webrtc-room.js';
import './trigger-engine.js';
import './native-focus-bridge.js';
import './app.js';
import './calendar-wellbeing.js';

// Lazy-loaded feature chunks with error boundaries (code-split by Vite)
function safeImport(loader, featureName) {
  return loader().catch((err) => {
    console.error(`[ErrorBoundary] Failed to load ${featureName}:`, err);
    if (window.showToast && !window.__chunkWarnShown) {
      window.__chunkWarnShown = true;
      window.showToast('This feature is temporarily unavailable', 3500);
    }
    return null;
  });
}

function loadSecondaryChunks() {
  return Promise.all([
    safeImport(() => import('./growth-features.js'), 'Growth Features'),
    safeImport(() => import('./study-suite.js'), 'Study Suite'),
    safeImport(() => import('./ui-feedback.js'), 'UI Feedback'),
    safeImport(() => import('./onboarding-tour.js'), 'Quick Tour'),
    safeImport(() => import('./welcome-setup.js'), 'Welcome Setup')
  ]);
}

let optionalChunksPromise = null;
function loadOptionalFeatureChunks() {
  if (optionalChunksPromise) return optionalChunksPromise;
  optionalChunksPromise = Promise.all([
    safeImport(() => import('./noise-generator.js'), 'Focus Audio'),
    safeImport(() => import('./soundboard-admin.js'), 'Soundboard'),
    safeImport(() => import('./study-hub.js'), 'Study Hub'),
    safeImport(() => import('./premium-features.js'), 'Premium Features'),
    safeImport(() => import('./games/brain-gym.js'), 'Brain Gym')
  ]);
  return optionalChunksPromise;
}

// ---- Part D2: Minimal Custom Web Vitals Observer (LCP, FID/INP, CLS, FCP, TTFB) ----
(function initWebVitals() {
  if (typeof window === 'undefined' || !('PerformanceObserver' in window)) return;
  const vitals = (window.__WEB_VITALS__ = {});
  const report = (name, value) => {
    const rounded = name === 'CLS' ? Number(value.toFixed(4)) : Math.round(value);
    vitals[name] = rounded;
    if (import.meta.env.DEV) {
      console.log(`[WebVitals] ${name}:`, rounded);
    } else if (typeof window.LOCKEDIN_ANALYTICS_HOOK === 'function') {
      try { window.LOCKEDIN_ANALYTICS_HOOK({ name, value: rounded }); } catch (e) {}
    }
  };
  try {
    const nav = performance.getEntriesByType('navigation')[0];
    if (nav) report('TTFB', nav.responseStart);
  } catch (e) {}
  try {
    new PerformanceObserver((list) => {
      for (const e of list.getEntries()) {
        if (e.name === 'first-contentful-paint') report('FCP', e.startTime);
      }
    }).observe({ type: 'paint', buffered: true });
  } catch (e) {}
  try {
    new PerformanceObserver((list) => {
      const entries = list.getEntries();
      const last = entries[entries.length - 1];
      if (last) report('LCP', last.startTime);
    }).observe({ type: 'largest-contentful-paint', buffered: true });
  } catch (e) {}
  try {
    let clsScore = 0;
    new PerformanceObserver((list) => {
      for (const e of list.getEntries()) {
        if (!e.hadRecentInput) clsScore += e.value;
      }
      report('CLS', clsScore);
    }).observe({ type: 'layout-shift', buffered: true });
  } catch (e) {}
  try {
    new PerformanceObserver((list) => {
      for (const e of list.getEntries()) {
        report('FID', e.processingStart - e.startTime);
      }
    }).observe({ type: 'first-input', buffered: true });
  } catch (e) {}
})();

if ('requestIdleCallback' in window) {
  window.requestIdleCallback(() => { loadSecondaryChunks(); }, { timeout: 1500 });
  if (!navigator.connection?.saveData) {
    window.requestIdleCallback(() => { loadOptionalFeatureChunks(); }, { timeout: 6000 });
  }
} else {
  setTimeout(() => { loadSecondaryChunks(); }, 200);
  setTimeout(() => { loadOptionalFeatureChunks(); }, 4000);
}

document.addEventListener('click', (e) => {
  if (e.target.closest('#btn-open-noise, #btn-open-syllabus, #btn-open-doubts, #btn-open-settings, #btn-open-breathe, #btn-find-study-buddy, [data-roomtab="brain"], #btn-join-private, #btn-create-host-room')) {
    loadSecondaryChunks();
    loadOptionalFeatureChunks();
  }
}, { once: true, passive: true });

// ---- Part B: PWA Install Prompt (after 1 Pomodoro or 5+ min in app) ----
let deferredInstallPrompt = null;
const appStartTs = Date.now();
const INSTALL_DISMISS_KEY = 'lockedin_install_dismissed';

window.checkPwaInstallEligibility = function () {
  // 4.2.1: never nag inside the installed TWA/PWA or ask the user to install what they are already using.
  if (window.__LOCKEDIN_APP_CONTEXT__ || Boolean(window.LockedInNative) ||
      window.matchMedia?.('(display-mode: standalone)').matches ||
      document.documentElement.classList.contains('app-context')) {
    document.getElementById('pwa-install-banner')?.remove();
    return;
  }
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
  window.I18N?.initI18n();
  const langSelect = document.getElementById('settings-language-select');
  if (langSelect && window.I18N) {
    langSelect.innerHTML = window.I18N.SUPPORTED_LANGUAGES.map(
      (l) => `<option value="${l.code}">${l.label}</option>`
    ).join('');
    langSelect.value = window.I18N.getLanguage();
    langSelect.addEventListener('change', async (e) => {
      await window.I18N.setLanguage(e.target.value);
      window.showToast?.(`🌐 Language updated`, 2500);
    });
  }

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
        const rd = document.getElementById('room-drawer');
        if (rd) {
          rd.classList.remove('hidden');
          if (window.innerWidth <= 768) rd.classList.add('open');
        }
        document.querySelector('.room-drawer-tab-btn[data-roomtab="brain"]')?.click();
      }
    });
  }
});
