import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (file) => fs.readFileSync(file, 'utf8');

test('v1.6.1.3 mobile header and stable lobby layout invariants', () => {
  const html = read('src/index.html');
  const css = read('src/styles/main.css');
  const app = read('src/js/app.js');

  assert.match(html, /id="btn-header-more"[^>]*>[\s\S]*?<svg class="li-icon"[^>]*>[\s\S]*?More<\/span>/);
  assert.match(css, /\.app-header,[\s\S]*?width:\s*100%;[\s\S]*?max-width:\s*100vw;[\s\S]*?overflow:\s*hidden;/);
  assert.match(css, /@media \(max-width:\s*430px\)[\s\S]*?exam-lockdown-label[\s\S]*?display:\s*none/);
  assert.match(css, /#lobby-view,[\s\S]*?overflow-anchor:\s*none/);
  assert.match(css, /\.floating-lumi\s*\{[\s\S]*?width:\s*54px;[\s\S]*?height:\s*54px;[\s\S]*?contain:\s*layout style;/);
  assert.match(app, /homeSquadCard\?\.addEventListener\('click',[\s\S]*?switchLobbyNavTab\?\.\('hub'\)/);
  assert.match(app, /silent-library-subject-pill/);
});

test('v1.6.1.3 usage accounting uses event sessions, clamps and caches', () => {
  const native = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const calc = read('android-twa/app/src/main/java/app/omkar/lockedin/UsageStatsCalculator.java');
  const wellbeing = read('src/js/calendar-wellbeing.js');

  assert.match(native, /queryEvents\(queryStartMs, endMs\)/);
  assert.match(native, /UsageEvents\.Event\.ACTIVITY_RESUMED/);
  assert.match(native, /UsageEvents\.Event\.MOVE_TO_FOREGROUND/);
  assert.match(native, /UsageEvents\.Event\.ACTIVITY_PAUSED/);
  assert.match(native, /UsageEvents\.Event\.MOVE_TO_BACKGROUND/);
  assert.match(calc, /Math\.min\(twentyFourHours, Math\.max\(0L, endMs - todayStartMs\)\)/);
  assert.match(native, /requestNow - cachedUsageAtMs < 45000L/);
  assert.match(wellbeing, /Date\.now\(\) - cachedUsageAt >= 45000/);
  assert.match(wellbeing, /!cachedUsageSnapshot\?\.granted/);
});

test('v1.6.1.3 web and Android release versions align', () => {
  const html = read('src/index.html');
  const js = read('src/js/app.js');
  const native = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const gradle = read('android-twa/app/build.gradle');
  const pkg = JSON.parse(read('package.json'));
  assert.match(html, /id="app-version-marker">v1\.6\.8\.0/);
  assert.match(js, /const displayVer = `v\$\{APP_VERSION\}`/);
  assert.match(native, /"1\.6\.8\.0"/);
  assert.match(gradle, /versionCode 210/);
  assert.match(gradle, /versionName "1\.6\.8\.0"/);
  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
});
