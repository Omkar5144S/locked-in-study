import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { classifyAppUsage, summarizeUsageBuckets, buildCalendarMonthGrid } from '../src/js/calendar-wellbeing.js';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.0 Native Android bridge & UsageStatsManager invariants', () => {
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const bridge = read('src/js/native-focus-bridge.js');

  const ifaceIdx = mainAct.indexOf('addJavascriptInterface(new LockedInNativeBridge(), "LockedInAndroid")');
  const loadIdx = mainAct.indexOf('webView.loadUrl(');
  assert.ok(ifaceIdx > 0 && loadIdx > ifaceIdx, 'LockedInAndroid must be registered before webView.loadUrl');

  assert.match(mainAct, /window\.__LOCKEDIN_NATIVE_STATE__/);
  assert.match(mainAct, /onPageStarted/);
  assert.match(mainAct, /getApplicationLabel/);
  assert.match(mainAct, /getDailyUsageStats/);
  assert.match(bridge, /window\.LockedInAndroid/);
  assert.match(bridge, /getDailyUsageStats/);
});

test('v1.6.0 Floating Lumi CSS decoupling and study room docking', () => {
  const css = read('src/styles/main.css');
  assert.doesNotMatch(css, /animation:\s*lumi-float-(?:bob|focus)/);
  assert.match(css, /\.floating-lumi\s*\{[\s\S]*?position:\s*fixed\s*!important;[\s\S]*?right:\s*16px\s*!important;[\s\S]*?bottom:\s*86px\s*!important/);
  assert.match(css, /font-variant-numeric:\s*tabular-nums/);
});

test('v1.6.0 Calendar & Digital Wellbeing HTML invariants', () => {
  const html = read('src/index.html');
  assert.match(html, /id="btn-open-calendar-wellbeing"/);
  assert.match(html, /id="calendar-wellbeing-section"/);
  assert.match(html, /id="tab-cw-calendar"/);
  assert.match(html, /id="tab-cw-wellbeing"/);
  assert.match(html, /id="cal-month-grid"/);
  assert.match(html, /id="dw-usage-bar"/);
  assert.match(html, /id="dw-apps-list"/);
});

test('classifyAppUsage and summarizeUsageBuckets categorize study vs distracting apps', () => {
  const apps = [
    { packageName: 'app.omkar.lockedin', appName: 'LOCKED-IN', minutes: 45 },
    { packageName: 'xyz.penpencil.physicswala', appName: 'Physics Wallah', minutes: 30 },
    { packageName: 'com.instagram.android', appName: 'Instagram', minutes: 20 },
    { packageName: 'com.android.settings', appName: 'Settings', minutes: 5 }
  ];
  const summary = summarizeUsageBuckets(apps, {}, ['app.omkar.lockedin']);
  assert.equal(summary.buckets.study, 75);
  assert.equal(summary.buckets.distracting, 20);
  assert.equal(summary.buckets.other, 5);
  assert.equal(summary.total, 100);

  assert.equal(classifyAppUsage('com.instagram.android', 'Instagram', { 'com.instagram.android': 'study' }), 'study');
});

test('buildCalendarMonthGrid produces aligned month cells with study stamps and dots', () => {
  const cells = buildCalendarMonthGrid(2026, 11, { '2026-12-04': 50 }, { '2026-12-04': { Physics: 30, Chemistry: 20 } });
  const dec4 = cells.find((c) => !c.empty && c.dateKey === '2026-12-04');
  assert.ok(dec4);
  assert.equal(dec4.mins, 50);
  assert.equal(dec4.topSubject, 'Physics');
  assert.equal(dec4.subjectDots.length, 2);
  assert.equal(dec4.isStreakDay, true);
});
