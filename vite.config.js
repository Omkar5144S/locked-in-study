import { defineConfig } from 'vite';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, URL } from 'node:url';

const rawBase = process.env.BASE_PATH || '/locked-in-study/';
const BASE = rawBase.endsWith('/') ? rawBase : `${rawBase}/`;

/**
 * Generates a precache Service Worker (sw.js) and registerSW.js directly from Vite's
 * emitted dist/ assets (works cleanly on both Termux/Android and GitHub Actions Linux).
 */
function precacheSwPlugin() {
  return {
    name: 'lockedin-precache-sw',
    apply: 'build',
    closeBundle() {
      const distDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), 'dist');
      const base = BASE;
      const urls = new Set([base, `${base}index.html`]);

      function walk(dir) {
        for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
          const full = path.join(dir, entry.name);
          if (entry.isDirectory()) {
            walk(full);
          } else if (
            /\.(js|css|html|ico|png|svg|json)$/.test(entry.name) &&
            entry.name !== 'sw.js' &&
            !/-legacy-[^/]+\.js$/.test(entry.name)
          ) {
            const rel = path.relative(distDir, full).replace(/\\/g, '/');
            urls.add(base + rel);
          }
        }
      }
      walk(distDir);

      const cacheVersion = 'lockedin-pwa-' + Date.now();
      const swCode = `const CACHE_NAME = '${cacheVersion}';
const OFFLINE_URL = '${base}offline.html';
const PRECACHE_URLS = ${JSON.stringify(Array.from(urls), null, 2)};

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(CACHE_NAME).then((c) => c.addAll(PRECACHE_URLS)).catch(() => {}));
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((ks) => Promise.all(ks.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  if (req.mode === 'navigate') {
    event.respondWith(
      fetch(new Request(req.url, { cache: 'no-store' })).catch(() =>
        caches.match('${base}index.html').then((r) => r || caches.match(OFFLINE_URL))
      )
    );
    return;
  }

  event.respondWith(
    fetch(req).then((res) => {
      if (res && res.status === 200) {
        const copy = res.clone();
        caches.open(CACHE_NAME).then((c) => c.put(req, copy)).catch(() => {});
      }
      return res;
    }).catch(() => caches.match(req, { ignoreSearch: true }))
  );
});
`;
      fs.writeFileSync(path.join(distDir, 'sw.js'), swCode);
      fs.writeFileSync(
        path.join(distDir, 'registerSW.js'),
        `if('serviceWorker' in navigator){(function(){
  var base = '${base}';
  function inActiveSession(){
    var timer = !!(window.StudyTimer && window.StudyTimer.isRunning);
    var room = document.getElementById('study-room-view');
    var inRoom = !!room && !room.classList.contains('hidden');
    var state = (window.LockedInNative && typeof window.LockedInNative.getFocusState === 'function')
      ? window.LockedInNative.getFocusState() : null;
    var inFocus = !!(state && state.isFocusing);
    return timer || inRoom || inFocus;
  }
  function showUpdateBanner(){
    if(document.getElementById('lockedin-update-banner')) return;
    var add = function(){
      if(document.getElementById('lockedin-update-banner')) return;
      var b = document.createElement('div');
      b.id = 'lockedin-update-banner';
      b.setAttribute('role','status');
      b.style.cssText = 'position:fixed;left:50%;bottom:16px;transform:translateX(-50%);z-index:99999;max-width:min(92vw,430px);padding:10px 12px;border-radius:14px;background:#1c1f26;color:#fff;box-shadow:0 10px 32px rgba(0,0,0,.45);font:600 13px/1.4 system-ui;display:flex;gap:10px;align-items:center;';
      var s = document.createElement('span');
      s.textContent = '✨ Update ready — reload when you are free.';
      var btn = document.createElement('button');
      btn.type = 'button'; btn.textContent = 'Reload now';
      btn.style.cssText = 'border:0;border-radius:9px;padding:6px 10px;background:#30d158;color:#06140a;font-weight:700;cursor:pointer;white-space:nowrap;';
      btn.onclick = function(){ location.reload(); };
      b.appendChild(s); b.appendChild(btn);
      (document.body || document.documentElement).appendChild(b);
    };
    if(document.body) add(); else document.addEventListener('DOMContentLoaded', add, { once: true });
  }
  navigator.serviceWorker.addEventListener('controllerchange', function(){
    if(inActiveSession()){ showUpdateBanner(); return; }
    location.reload();
  });
  window.addEventListener('load', function(){
    navigator.serviceWorker.register(base+'sw.js',{updateViaCache:'none'})
      .then(function(reg){ reg.update().catch(function(){}); })
      .catch(function(){});
  });
})();}\n`
      );
      const htmlPath = path.join(distDir, 'index.html');
      if (fs.existsSync(htmlPath)) {
        let html = fs.readFileSync(htmlPath, 'utf8');
        // Inject preload hint for main entry bundle
        const escapedBase = base.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
        const m = html.match(new RegExp(`src="(${escapedBase}assets/index-[^"]+\\.js)"`));
        if (m && !html.includes(`href="${m[1]}"`)) {
          html = html.replace('</head>', `  <link rel="modulepreload" href="${m[1]}">\n</head>`);
        }
        if (!html.includes('registerSW.js')) {
          html = html.replace('</body>', `  <script defer src="${base}registerSW.js"></script>\n</body>`);
        }
        fs.writeFileSync(htmlPath, html);
      }
    }
  };
}

const pkgJson = JSON.parse(fs.readFileSync(path.resolve(path.dirname(fileURLToPath(import.meta.url)), 'package.json'), 'utf8'));

export default defineConfig({
  root: 'src',
  base: BASE,
  publicDir: '../public',
  define: {
    __BUILD_DATE__: JSON.stringify(new Date().toISOString().slice(0, 10)),
    __APP_VERSION__: JSON.stringify(pkgJson.version || '5.0.0')
  },
  server: {
    port: 5173,
    host: true
  },
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  build: {
    outDir: '../dist',
    emptyOutDir: true,
    assetsDir: 'assets',
    minify: 'esbuild'
  },
  plugins: [
    precacheSwPlugin()
  ]
});
