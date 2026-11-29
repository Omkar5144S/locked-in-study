// Service Worker for LOCKED-IN Study PWA (cache-first app shell, skip cross-origin APIs)
const CACHE_NAME = 'lockedin-shell-v2';
const APP_SHELL = [
  '/locked-in-study/',
  '/locked-in-study/index.html',
  '/locked-in-study/styles.css',
  '/locked-in-study/manifest.json',
  '/locked-in-study/assets/icon.svg',
  '/locked-in-study/data/pyq-bank.json',
  '/locked-in-study/js/soundboard-admin.js',
  '/locked-in-study/js/noise-generator.js',
  '/locked-in-study/js/firebase-config.js',
  '/locked-in-study/js/leaderboard.js',
  '/locked-in-study/js/timer.js',
  '/locked-in-study/js/webrtc-room.js',
  '/locked-in-study/js/trigger-engine.js',
  '/locked-in-study/js/growth-features.js',
  '/locked-in-study/js/study-suite.js',
  '/locked-in-study/js/study-hub.js',
  '/locked-in-study/js/premium-features.js',
  '/locked-in-study/js/ui-feedback.js',
  '/locked-in-study/js/app.js'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(APP_SHELL)).catch(() => {})
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    ).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);

  // Skip caching cross-origin API calls (Firestore, Firebase Auth, Google Fonts/APIs)
  if (url.origin !== self.location.origin) return;

  // Cache-first for same-origin static assets, updating cache in background
  event.respondWith(
    caches.match(req, { ignoreSearch: true }).then((cached) => {
      const networkFetch = fetch(req).then((res) => {
        if (res && res.status === 200) {
          const copy = res.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(req, copy)).catch(() => {});
        }
        return res;
      }).catch(() => cached);

      return cached || networkFetch;
    })
  );
});
