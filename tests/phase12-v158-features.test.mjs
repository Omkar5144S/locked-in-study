import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.5.8 HTML invariants: Floating Lumi, Update Pill, Circular Focus Arc, Study Stamps & Quick 50m', () => {
  const html = read('src/index.html');
  assert.match(html, /id="lumi-companion"\s+class="floating-lumi"/);
  assert.match(html, /id="lumi-bubble"/);
  assert.match(html, /id="btn-lumi-flash-start"/);
  assert.match(html, /id="btn-lumi-flash-skip"/);
  assert.match(html, /id="update-pill-banner"/);
  assert.match(html, /id="focus-arc-progress"/);
  assert.match(html, /id="study-stamp-popover"/);
  assert.match(html, /id="btn-share-stamp-receipt"/);
  assert.match(html, /id="quick-start-label"[^>]*>Quick 50m</);
  assert.match(html, /id="app-version-marker">v1\.6\.1\.11</);
  assert.match(html, /id="about-version-text">v1\.6\.1\.11 \(APK #170\)/);
});

test('v1.5.8 CSS invariants: fixed Lumi bobbing, spring-curve motion, focus arc & study stamps', () => {
  const css = read('src/styles/main.css');
  assert.match(css, /--spring-curve:\s*cubic-bezier\(0\.34,\s*1\.56,\s*0\.64,\s*1\)/);
  assert.match(css, /\.floating-lumi\s*\{[\s\S]*position:\s*fixed;/);
  assert.doesNotMatch(css, /@keyframes lumi-float-(?:bob|focus)/);
  assert.match(css, /\.focus-arc-progress\s*\{/);
  assert.match(css, /\.heatmap-cell\.has-stamp\s*\{/);
});

test('v1.5.8 Android updater & version alignment invariants', () => {
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/GitHubReleaseUpdater.java');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const gradle = read('android-twa/app/build.gradle');
  const pkg = JSON.parse(read('package.json'));

  assert.match(updater, /lockedin:update-available/);
  assert.match(updater, /lockedin:update-progress/);
  assert.match(updater, /startPendingDownload/);
  assert.match(mainAct, /3000L/);
  assert.match(mainAct, /startAppUpdateDownload/);
  assert.match(mainAct, /"1\.6\.1\.10"/);
  assert.match(gradle, /versionCode 170/);
  assert.match(gradle, /versionName "1\.6\.1\.10"/);
  assert.equal(pkg.version, '1.6.1.11');
});

test('v1.5.9 room and YouTube shield regressions', () => {
  const html = read('src/index.html');
  const app = read('src/js/app.js');
  const trigger = read('src/js/trigger-engine.js');
  const native = read('android-twa/app/src/main/java/app/omkar/lockedin/FocusAccessibilityService.java');
  const config = read('android-twa/app/src/main/java/app/omkar/lockedin/FocusConfigStore.java');

  assert.match(html, /yt-silent-shorts-toggle/);
  assert.match(app, /Armed · Focus Only/);
  assert.match(app, /roomInitializationInProgress = true/);
  assert.match(trigger, /document\.visibilityState === 'hidden'/);
  assert.match(native, /TYPE_ACCESSIBILITY_OVERLAY/);
  assert.match(native, /Search Study Video/);
  assert.match(native, /Whitelist Channel/);
  assert.match(native, /matchesNormalizedHandle/);
  assert.match(config, /isSilentShortsAutoBack/);
});
