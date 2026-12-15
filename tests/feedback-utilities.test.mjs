import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');
const DIR = 'js/feedback';
const FILES = ['sound-haptics.js', 'notifications.js', 'shortcuts.js', 'settings-ui.js', 'index.js'];

test('feedback utility files exist and stay inside the isolated directory', () => {
  for (const file of FILES) {
    assert.ok(fs.existsSync(path.join(ROOT, DIR, file)), `${DIR}/${file} must exist`);
  }
  const actual = fs.readdirSync(path.join(ROOT, DIR)).sort();
  assert.deepEqual(actual, [...FILES].sort(), 'no extra files in the isolated feedback directory');
});

test('sound/haptics service exposes all cues and safe preference persistence', () => {
  const src = read(`${DIR}/sound-haptics.js`);
  for (const cue of ['sessionComplete', 'breakStart', 'taskCheck', 'buttonClick']) {
    assert.match(src, new RegExp(`\\b${cue}\\b`), `missing cue ${cue}`);
  }
  assert.match(src, /window\.SoundHaptics|global\.SoundHaptics/);
  assert.match(src, /lockedin_fb_sound/);
  assert.match(src, /lockedin_fb_haptics/);
  assert.match(src, /lockedin_fb_volume/);
  assert.match(src, /setVolume/);
  assert.match(src, /Haptics|navigator\.vibrate/, 'must have haptic fallback');
  assert.match(src, /AudioContext|webkitAudioContext/, 'must synthesize via Web Audio');
  assert.match(src, /catch \(e\)/, 'storage and audio access must be guarded');
  assert.match(src, /lockedin:feedback/, 'must expose event hook');
});

test('notification helper degrades gracefully without Capacitor or permission', () => {
  const src = read(`${DIR}/notifications.js`);
  assert.match(src, /window\.StudyNotifications|global\.StudyNotifications/);
  assert.match(src, /LocalNotifications/, 'must support Capacitor LocalNotifications when present');
  assert.match(src, /Notification\.requestPermission/);
  assert.match(src, /'unsupported'/, 'must report unsupported status');
  assert.match(src, /'denied'/, 'must report denied status');
  assert.match(src, /\.catch\(function \(\) \{\}\)/, 'async failures must be swallowed');
  assert.match(src, /repeats: true, every: 'day'/, 'daily reminder must repeat');
  assert.match(src, /setDailyTime/);
  assert.match(src, /breakAlert/);
  assert.match(src, /lockedin:reminder/, 'must expose event hook');
});

test('shortcut helper ignores typing contexts and exposes the ? sheet', () => {
  const src = read(`${DIR}/shortcuts.js`);
  assert.match(src, /window\.ShortcutHelper|global\.ShortcutHelper/);
  assert.match(src, /input, textarea, select, \[contenteditable="true"\]/);
  assert.match(src, /e\.ctrlKey \|\| e\.metaKey \|\| e\.altKey/);
  assert.match(src, /keyToken/);
  assert.match(src, /toggleSheet/);
  assert.match(src, /register/);
  assert.match(src, /lockedin:shortcut/);
});

test('preferences UI is self-contained and does not edit core markup', () => {
  const src = read(`${DIR}/settings-ui.js`);
  assert.match(src, /window\.FeedbackPreferences|global\.FeedbackPreferences/);
  assert.match(src, /fb-sound/);
  assert.match(src, /fb-haptics/);
  assert.match(src, /fb-volume/);
  assert.match(src, /fb-daily-time/);
  assert.match(src, /modal-backdrop/); // reuses existing modal classes, no new stylesheet needed
  assert.doesNotMatch(src, /settings-modal-title|admin-studio-modal|ui-sfx-toggle/, 'must not touch existing Settings markup');
});

test('root app loads the feedback bootstrap exactly once and build root is untouched', () => {
  const html = read('index.html');
  assert.equal((html.match(/js\/feedback\/index\.js/g) || []).length, 1);
  const vite = read('vite.config.js');
  assert.match(vite, /root: 'src'/);
});
