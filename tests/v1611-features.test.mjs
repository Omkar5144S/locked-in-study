import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { computeFocusEfficiencyScore } from '../src/js/calendar-wellbeing.js';
import { computeStreakVelocity, countActiveDaysLast7, getLocalDateKey } from '../src/js/streak-utils.js';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.1.1 Pre-Exam Lockdown Mode HTML, CSS & JS invariants', () => {
  const html = read('src/index.html');
  const css = read('src/styles/main.css');
  const app = read('src/js/app.js');

  assert.match(html, /id="btn-exam-lockdown-toggle"/);
  assert.match(html, /id="exam-lockdown-panel"/);
  assert.match(html, /id="lockdown-shield-status"/);
  assert.match(html, /id="lockdown-timer-display"/);
  assert.match(html, /id="lockdown-tasks-list"/);
  assert.match(html, /id="lockdown-errors-list"/);

  assert.match(css, /body\.exam-lockdown-mode/);
  assert.match(css, /\.exam-lockdown-panel\s*\{/);
  assert.match(app, /setExamLockdownMode/);
  assert.match(app, /lockedin_exam_lockdown/);
});

test('v1.6.1.1 Focus Efficiency Score & Streak Velocity Bar invariants', () => {
  const html = read('src/index.html');
  assert.match(html, /id="dw-efficiency-badge"/);
  assert.match(html, /id="streak-velocity-bar-fill"/);
  assert.match(html, /id="cw-streak-velocity-fill"/);

  const high = computeFocusEfficiencyScore(90, 10);
  assert.equal(high.hasData, true);
  assert.equal(high.pct, 90);
  assert.equal(high.tier, 'emerald');

  const mid = computeFocusEfficiencyScore(60, 40);
  assert.equal(mid.pct, 60);
  assert.equal(mid.tier, 'gold');

  const low = computeFocusEfficiencyScore(20, 80);
  assert.equal(low.pct, 20);
  assert.equal(low.tier, 'crimson');

  const empty = computeFocusEfficiencyScore(0, 0);
  assert.equal(empty.hasData, false);
  assert.equal(empty.pct, null);
});

test('computeStreakVelocity & countActiveDaysLast7 compute emerald/gold/crimson tiers', () => {
  const now = new Date('2026-12-04T12:00:00');
  const heatmap = {};
  for (let i = 0; i < 6; i++) {
    heatmap[getLocalDateKey(now, i)] = 60;
  }
  assert.equal(countActiveDaysLast7(heatmap, now), 6);

  const strong = computeStreakVelocity({ todayMins: 120, dailyGoalMins: 120, streakDays: 6, activeDaysLast7: 6 });
  assert.equal(strong.tier, 'emerald');
  assert.ok(strong.pct >= 70);

  const mid = computeStreakVelocity({ todayMins: 45, dailyGoalMins: 120, streakDays: 3, activeDaysLast7: 3 });
  assert.equal(mid.tier, 'gold');

  const risk = computeStreakVelocity({ todayMins: 0, dailyGoalMins: 120, streakDays: 1, activeDaysLast7: 1 });
  assert.equal(risk.tier, 'crimson');
  assert.ok(risk.fillPct >= 12);
});

test('v1.6.1.1 3-Option Break Recall Trigger & Knowledge-Linked 9:16 Receipt invariants', () => {
  const html = read('src/index.html');
  const app = read('src/js/app.js');

  assert.match(html, /id="btn-lumi-flash-start"[^>]*>⚡ Formula Drill</);
  assert.match(html, /id="btn-lumi-scratchpad"[^>]*>✏️ 30s Scratchpad</);
  assert.match(html, /id="btn-lumi-error-check"[^>]*>🎯 Last Error Check</);
  assert.match(html, /id="lumi-scratchpad-canvas"/);
  assert.match(html, /id="lumi-break-error-card"/);
  assert.match(html, /id="recap-concept-badge"/);
  assert.match(html, /id="recap-concept-text"/);

  assert.match(app, /resolveRecapKeyConcept/);
  assert.match(app, /KEY CONCEPT \/ FORMULA REVIEWED/);
});
