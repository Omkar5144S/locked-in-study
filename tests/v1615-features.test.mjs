import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  getTimelineSubjectColor,
  build24HourTimelineBlocks,
  computeGhostDuelStats
} from '../src/js/calendar-wellbeing.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..');
const read = (rel) => fs.readFileSync(path.join(rootDir, rel), 'utf8');

test('v1.6.1.5 getTimelineSubjectColor maps Physics, Chemistry, Maths, and IP/Other accurately', () => {
  assert.equal(getTimelineSubjectColor('Physics'), '#6366f1');
  assert.equal(getTimelineSubjectColor('Chemistry'), '#10b981');
  assert.equal(getTimelineSubjectColor('Maths'), '#f59e0b');
  assert.equal(getTimelineSubjectColor('Mathematics'), '#f59e0b');
  assert.equal(getTimelineSubjectColor('IP / Other'), '#38bdf8');
  assert.equal(getTimelineSubjectColor('General'), '#38bdf8');
});

test('v1.6.1.5 build24HourTimelineBlocks computes positions, colors, and time labels for a local day', () => {
  const dateKey = '2026-12-05';
  const start1 = new Date('2026-12-05T09:00:00').getTime();
  const end1 = new Date('2026-12-05T09:50:00').getTime();
  const start2 = new Date('2026-12-05T14:15:00').getTime();
  const end2 = new Date('2026-12-05T15:00:00').getTime();
  const otherDayStart = new Date('2026-12-04T20:00:00').getTime();
  const otherDayEnd = new Date('2026-12-04T20:45:00').getTime();

  const blocks = build24HourTimelineBlocks([
    { date: dateKey, startMs: start2, endMs: end2, minutes: 45, subject: 'Maths' },
    { date: dateKey, startMs: start1, endMs: end1, minutes: 50, subject: 'Physics' },
    { date: '2026-12-04', startMs: otherDayStart, endMs: otherDayEnd, minutes: 45, subject: 'Chemistry' },
    { date: dateKey, startMs: start1, endMs: start1, minutes: 0, subject: 'General' }
  ], dateKey);

  assert.equal(blocks.length, 2);
  assert.equal(blocks[0].subject, 'Physics');
  assert.equal(blocks[0].color, '#6366f1');
  assert.equal(blocks[0].startTimeLabel, '9:00 AM');
  assert.equal(blocks[0].endTimeLabel, '9:50 AM');
  assert.equal(blocks[0].leftPct, 37.5);
  assert.equal(blocks[1].subject, 'Maths');
  assert.equal(blocks[1].color, '#f59e0b');
  assert.equal(blocks[1].startTimeLabel, '2:15 PM');
  assert.equal(blocks[1].endTimeLabel, '3:00 PM');
});

test('v1.6.1.5 computeGhostDuelStats compares today against personal best day', () => {
  const empty = computeGhostDuelStats({}, '2026-12-05');
  assert.equal(empty.todayMins, 0);
  assert.equal(empty.bestMins, 0);
  assert.equal(empty.isNewRecord, false);

  const chasing = computeGhostDuelStats({
    '2026-12-01': 210,
    '2026-12-05': 145
  }, '2026-12-05');
  assert.equal(chasing.todayMins, 145);
  assert.equal(chasing.bestMins, 210);
  assert.equal(chasing.remainingMins, 65);
  assert.equal(chasing.isNewRecord, false);
  assert.match(chasing.statusText, /Today: 145m vs\. Best Day: 210m · 65m to beat record/);

  const record = computeGhostDuelStats({
    '2026-12-01': 180,
    '2026-12-05': 225
  }, '2026-12-05');
  assert.equal(record.isNewRecord, true);
  assert.equal(record.pct, 100);
  assert.match(record.statusText, /Personal Best! 🏆/);
});

test('v1.6.1.5 HTML, CSS & JS invariants for Timeline, Ghost Duel & Problem Sprint', () => {
  const html = read('src/index.html');
  const css = read('src/styles/main.css');
  const timer = read('src/js/timer.js');
  const app = read('src/js/app.js');
  const growth = read('src/js/growth-features.js');

  assert.match(html, /id="cw-timeline-card"/);
  assert.match(html, /id="cw-timeline-track"/);
  assert.match(html, /id="cw-timeline-tooltip"/);
  assert.match(html, /12a[\s\S]*6a[\s\S]*12p[\s\S]*6p[\s\S]*11p/);
  assert.match(html, /id="ghost-duel-bar"/);
  assert.match(html, /id="cw-ghost-duel-bar"/);
  assert.match(html, /id="btn-quick-problem-sprint"/);
  assert.match(html, /Problem Sprint \(2m\/Q\)/);
  assert.match(html, /id="problem-sprint-hud"/);
  assert.match(html, /id="btn-sprint-log-trap"/);
  assert.match(html, /Log Trap &amp; Next Q/);

  assert.match(css, /\.cw-timeline-track/);
  assert.match(css, /\.ghost-duel-bar/);
  assert.match(css, /\.problem-sprint-hud\.is-overtime/);

  assert.match(timer, /startProblemSprint/);
  assert.match(timer, /nextSprintQuestion/);
  assert.match(timer, /lockedin_mistake_book/);
  assert.match(timer, /sprintLapLimitSeconds\s*=\s*120/);
  assert.match(app, /btn-quick-problem-sprint/);
  assert.match(growth, /lockedin_session_log/);
});

test('v1.6.1.5 release alignment across web, Android and changelog', () => {
  const html = read('src/index.html');
  const js = read('src/js/app.js');
  const native = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const gradle = read('android-twa/app/build.gradle');
  const pkg = JSON.parse(read('package.json'));
  const changelog = read('CHANGELOG.md');

  assert.match(html, /id="app-version-marker">v1\.6\.6\.1/);
  assert.match(html, /id="about-version-text">v1\.6\.6\.1 \(APK #198\)/);
  assert.match(js, /const displayVer = `v\$\{APP_VERSION\}`/);
  assert.match(native, /"1\.6\.6\.1"/);
  assert.match(gradle, /versionCode 198/);
  assert.match(gradle, /versionName "1\.6\.6\.1"/);
  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(changelog, /^# Changelog\s+## v1\.6\.6\.1/m);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
