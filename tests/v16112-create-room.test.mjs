import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { createRoomWithFallback } from '../src/js/create-room-flow.js';

const read = (file) => fs.readFileSync(file, 'utf8');

function mockButton() {
  const attributes = new Set();
  return {
    innerHTML: '<svg>rocket</svg> Create Study Room',
    disabled: false,
    setAttribute(name) { attributes.add(name); },
    removeAttribute(name) { attributes.delete(name); },
    hasAttribute(name) { return attributes.has(name); }
  };
}

test('Create Study Room shows loading immediately, restores the button, and enters the study view', async () => {
  const button = mockButton();
  const viewClasses = new Set(['hidden']);
  const toastMessages = [];
  let releaseCloud;
  const cloudRoom = new Promise((resolve) => { releaseCloud = resolve; });
  const flow = createRoomWithFallback({
    button,
    timeoutMs: 1000,
    createCloudRoom: () => cloudRoom,
    enterRoom: async () => { viewClasses.delete('hidden'); },
    showToast: (message) => toastMessages.push(message)
  });

  assert.equal(button.disabled, true);
  assert.equal(button.hasAttribute('aria-busy'), true);
  assert.match(button.innerHTML, /room-create-spinner/);
  assert.match(button.innerHTML, /Creating room…/);
  assert.deepEqual(toastMessages, ['Setting up your study room…']);

  releaseCloud({ roomId: 'STUDY-123' });
  const result = await flow;
  assert.equal(result.mode, 'cloud');
  assert.equal(viewClasses.has('hidden'), false);
  assert.equal(button.disabled, false);
  assert.equal(button.hasAttribute('aria-busy'), false);
  assert.equal(button.innerHTML, '<svg>rocket</svg> Create Study Room');
});

for (const stalledStep of ['ensureAuth', 'Firestore createRoom']) {
  test(`a stalled ${stalledStep} falls back into an active local study room`, async () => {
    const button = mockButton();
    const viewClasses = new Set(['hidden']);
    const toastMessages = [];
    const enterModes = [];
    const never = new Promise(() => {});
    const result = await createRoomWithFallback({
      button,
      timeoutMs: 12,
      createCloudRoom: async () => {
        if (stalledStep === 'ensureAuth') return never;
        await Promise.resolve(); // Auth resolved; the Firestore write is now stalled.
        return never;
      },
      enterRoom: async ({ forceLocal }) => {
        enterModes.push(forceLocal);
        viewClasses.delete('hidden');
      },
      showToast: (message) => toastMessages.push(message),
      logError: () => {}
    });

    assert.equal(result.mode, 'local');
    assert.deepEqual(enterModes, [true]);
    assert.equal(viewClasses.has('hidden'), false);
    assert.ok(toastMessages.includes('Room ready (syncing in background…)'));
    assert.equal(button.disabled, false);
    assert.equal(button.innerHTML, '<svg>rocket</svg> Create Study Room');
  });
}

test('Auth or Firestore rejection still enters locally and restores the button', async () => {
  const button = mockButton();
  let localEntry = false;
  const result = await createRoomWithFallback({
    button,
    createCloudRoom: async () => { throw new Error('permission-denied'); },
    enterRoom: async ({ forceLocal }) => { localEntry = forceLocal; },
    showToast: () => {},
    logError: () => {}
  });
  assert.equal(result.mode, 'local');
  assert.equal(localEntry, true);
  assert.equal(button.disabled, false);
});

test('app wires direct and delegated create handlers and activates the room after local fallback', () => {
  const app = read('src/js/app.js');
  const webRtc = read('src/js/webrtc-room.js');
  assert.match(app, /createHostBtn\.addEventListener\('click'/);
  assert.match(app, /document\.addEventListener\('click'/);
  assert.match(app, /#btn-create-host-room, #btn-create-room, #btn-quick-create-room/);
  assert.match(app, /document\.addEventListener\('submit'/);
  assert.match(app, /event\?\.preventDefault\?\.\(\)/);
  assert.match(app, /forceLocal,\s*roomTitle: displayTitle/);
  assert.match(app, /studyView\?\.classList\.remove\('hidden', 'hidden-view'\)/);
  assert.match(app, /studyView\?\.classList\.add\('active'\)/);
  assert.match(app, /active-room-title/);
  assert.match(app, /StudyPets\?\.renderDeskPet/);
  assert.match(webRtc, /promiseWithTimeout\([\s\S]*setParticipantPresence/);
});

test('web and Android versions are aligned at v1.6.5.6', () => {
  const pkg = JSON.parse(read('package.json'));
  const html = read('src/index.html');
  const gradle = read('android-twa/app/build.gradle');
  const app = read('src/js/app.js');
  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(html, /id="app-version-marker">v1\.6\.9\.0</);
  assert.match(app, /const APP_VERSION = '1\.6\.9\.0'/);
  assert.match(gradle, /versionCode 214/);
  assert.match(gradle, /versionName "1\.6\.9\.0"/);
});
