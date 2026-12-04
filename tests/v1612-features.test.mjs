import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.1.2 3-Tab Bottom Navigation Dock HTML, CSS & JS invariants', () => {
  const html = read('src/index.html');
  const css = read('src/styles/main.css');
  const app = read('src/js/app.js');
  const cw = read('src/js/calendar-wellbeing.js');

  assert.match(html, /id="bottom-nav-dock"/);
  assert.match(html, /id="nav-btn-focus"[^>]*data-nav-target="focus"/);
  assert.match(html, /id="nav-btn-calendar"[^>]*data-nav-target="calendar"/);
  assert.match(html, /id="nav-btn-hub"[^>]*data-nav-target="hub"/);
  assert.match(html, /id="nav-panel-focus"/);
  assert.match(html, /id="nav-panel-calendar"/);
  assert.match(html, /id="nav-panel-hub"/);

  assert.match(html, /id="btn-hub-tab-formulas"/);
  assert.match(html, /id="btn-hub-tab-mistakes"/);
  assert.match(html, /id="btn-hub-tab-revision"/);
  assert.match(html, /id="btn-hub-tab-settings"/);

  assert.match(css, /body\.in-study-room #bottom-nav-dock/);
  assert.match(css, /body\.exam-lockdown-mode #bottom-nav-dock/);
  assert.match(app, /switchLobbyNavTab/);
  assert.match(cw, /switchLobbyNavTab\?\.\('calendar'\)/);
});

test('v1.6.1.2 Passive Silent Library & 1-Tap Co-Study invariants', () => {
  const html = read('src/index.html');
  const css = read('src/styles/main.css');
  const app = read('src/js/app.js');

  assert.match(html, /id="silent-library-pill"/);
  assert.match(html, /id="silent-library-status-text"/);
  assert.match(html, /id="btn-join-silent-library"/);
  assert.match(html, /id="silent-library-room-banner"/);

  assert.match(css, /body\.silent-library-mode #toggle-cam-btn/);
  assert.match(css, /body\.silent-library-mode #toggle-mic-btn/);
  assert.match(css, /body\.silent-library-mode #toggle-screen-btn/);

  assert.match(app, /updateSilentLibraryPill/);
  assert.match(app, /silentLibrary:\s*true/);
  assert.match(app, /silent-library-mode/);
});
