import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

const COMPETITOR_NAMES = [
  { label: 'GoodNotes', pattern: /\bgood\s?notes\b/i },
  { label: 'YPT', pattern: /\bypt\b/i },
  { label: 'Yeolpumta', pattern: /\byeolpumta\b/i },
  { label: 'Regain', pattern: /\bregain\b/i },
  { label: 'Notion', pattern: /\bnotion\b/i },
  { label: 'Anki', pattern: /\banki\b/i }
];

test('landing markup and script never name a third-party competitor app', () => {
  const files = {
    'src/index.html': read('src/index.html'),
    'src/js/landing.js': read('src/js/landing.js')
  };

  for (const [file, contents] of Object.entries(files)) {
    for (const { label, pattern } of COMPETITOR_NAMES) {
      assert.doesNotMatch(contents, pattern, `${file} must not mention ${label}`);
    }
  }
});

test('comparison table uses neutral category labels instead of brand columns', () => {
  const html = read('src/index.html');
  const comparisonStart = html.indexOf('<section class="comparison-section"');
  assert.ok(comparisonStart > -1, 'comparison section must exist');
  const comparison = html.slice(comparisonStart, html.indexOf('</section>', comparisonStart));

  assert.match(comparison, /PAID NOTE\s*<br>\s*APPS/);
  assert.match(comparison, /STANDARD\s*<br>\s*FOCUS TIMERS/);
  assert.match(comparison, /OTHER APP\s*<br>\s*BLOCKERS/);
  assert.match(comparison, /<th class="ours">LOCKED-IN<\/th>/);
});

test('hero, header, and closing CTAs keep the direct rate-limit-free latest release link', () => {
  const html = read('src/index.html');
  const latest = 'https://github.com/Omkar5144S/locked-in-study/releases/latest';

  assert.ok(html.includes(`id="apk-download" href="${latest}"`), 'hero APK CTA must stay on /releases/latest');
  assert.ok(html.includes(`class="header-download" href="${latest}"`), 'header CTA must stay on /releases/latest');
  assert.ok(html.includes(`class="button button-primary" href="${latest}"`), 'closing CTA must stay on /releases/latest');

  const js = read('src/js/landing.js');
  assert.match(js, /https:\/\/github\.com\/Omkar5144S\/locked-in-study\/releases\/latest/);
  assert.match(js, /fetchLatestReleaseWithFallback/);
  assert.doesNotMatch(js, /window\.location\.(?:replace|assign)/, 'release CTA must not redirect through JS');
});

test('legacy landing DOM hooks and the v1.6.7.4 version markers are preserved', () => {
  const html = read('src/index.html');

  assert.match(html, /<main id="product-landing" class="landing-page">/);
  assert.match(html, /id="landing-timeline"/);
  assert.match(html, /aria-label="144 ten-minute slots in a 24-hour day"/);
  assert.match(html, /id="release-tag"/);
  assert.match(html, /id="release-status"/);
  assert.match(html, /id="apk-download"/);
  assert.match(html, /id="app-version-marker">v1\.6\.8\.3</);
  assert.match(html, /id="about-version-text">v1\.6\.8\.3 \(APK #213\)</);
});

test('live preview switcher exposes three labelled tabs and accessible tab panels', () => {
  const html = read('src/index.html');
  const js = read('src/js/landing.js');

  assert.match(html, /class="preview-tabs" role="tablist"/);
  assert.match(html, /id="preview-tab-library"[^>]*role="tab"[^>]*aria-selected="true"/);
  assert.match(html, /id="preview-tab-timeline"[^>]*role="tab"/);
  assert.match(html, /id="preview-tab-cbt"[^>]*role="tab"/);
  assert.match(html, /Notebook-Style Library/);
  assert.match(html, /24h · 144-Slot Timeline/);
  assert.match(html, /180-Min CBT Mock/);

  assert.match(html, /id="preview-panel-library"[^>]*role="tabpanel"/);
  assert.match(html, /id="preview-panel-timeline"[^>]*role="tabpanel"/);
  assert.match(html, /id="preview-panel-cbt"[^>]*role="tabpanel"/);
  assert.match(html, /id="preview-timeline"/);

  assert.match(js, /setupPreviewSwitcher/);
  assert.match(js, /data-preview-tab/);
  assert.match(js, /data-preview-panel/);
  assert.match(js, /ArrowRight/);
  assert.match(js, /ArrowLeft/);
  assert.match(js, /aria-selected/);
});

test('preview transitions are smooth, responsive, and respect reduced motion', () => {
  const css = read('src/styles/landing.css');

  assert.match(css, /\.preview-panel\{[^}]*transition:opacity \.38s ease,transform \.38s ease/);
  assert.match(css, /\.preview-panel\.is-active\{[^}]*opacity:1/);
  assert.match(css, /\.preview-tab\{[^}]*transition:background \.25s ease,color \.25s ease/);
  assert.match(css, /@media\(prefers-reduced-motion:reduce\)\{[\s\S]*\.preview-panel\{transition:none\}/);
  assert.match(css, /@media\(max-width:680px\)\{[\s\S]*\.preview-stage\{padding:14px\}/);
});

test('both timelines render 144 slots with study and break classes', () => {
  const js = read('src/js/landing.js');

  assert.match(js, /length: 144/);
  assert.match(js, /#landing-timeline, #preview-timeline/);
  assert.match(js, /classList|className = 'study-slot'/);
  assert.match(js, /break-slot/);
  assert.match(js, /aria-hidden/);
});
