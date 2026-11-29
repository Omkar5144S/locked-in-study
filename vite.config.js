import { defineConfig } from 'vite';
import legacy from '@vitejs/plugin-legacy';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, URL } from 'node:url';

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
      const base = '/locked-in-study/';
      const urls = new Set([base, `${base}index.html`]);

      function walk(dir) {
        for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
          const full = path.join(dir, entry.name);
          if (entry.isDirectory()) {
            walk(full);
          } else if (/\.(js|css|html|ico|png|svg|json)$/.test(entry.name) && entry.name !== 'sw.js') {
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
        `if('serviceWorker' in navigator){window.addEventListener('load',()=>{navigator.serviceWorker.register('${base}sw.js',{updateViaCache:'none'}).then((reg)=>reg.update().catch(()=>{})).catch(()=>{});});let r=false;navigator.serviceWorker.addEventListener('controllerchange',()=>{if(!r&&!sessionStorage.getItem('lockedin_sw_reloaded')){r=true;sessionStorage.setItem('lockedin_sw_reloaded','1');window.location.reload();}});}\n`
      );
      const htmlPath = path.join(distDir, 'index.html');
      if (fs.existsSync(htmlPath)) {
        let html = fs.readFileSync(htmlPath, 'utf8');
        // Inject preload hint for main entry bundle
        const m = html.match(/src="(\/locked-in-study\/assets\/index-[^"]+\.js)"/);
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

export default defineConfig({
  root: 'src',
  base: '/locked-in-study/',
  publicDir: '../public',
  define: {
    __BUILD_DATE__: JSON.stringify(new Date().toISOString().slice(0, 10))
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
    legacy({
      targets: ['defaults', 'not IE 11']
    }),
    precacheSwPlugin()
  ]
});
