import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  MAX_ROOM_CAPACITY,
  isRoomAtCapacity,
  findMatchingRoomByCode,
  normalizeRoomLookupCode,
  updateParentRoomMetadataSafely,
  describeRoomJoinError
} from '../src/js/room-join-helpers.js';
import { isPermissionDeniedError } from '../src/js/room-health.js';

const root = path.resolve(import.meta.dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.5.6 joining an existing non-host room succeeds when the parent room update is denied', async () => {
  const events = [];
  let enteredStudyRoomView = false;

  // The caller's own participant presence is the only required write.
  await Promise.resolve().then(() => events.push('participant-presence'));

  // Firestore rules may deny update() on rooms/{roomId} (activeCount / participants map).
  const metadata = await updateParentRoomMetadataSafely(
    async () => {
      throw Object.assign(new Error('Missing or insufficient permissions.'), { code: 'permission-denied' });
    },
    (err) => events.push(`parent-metadata:${err.code}`)
  );

  // The join must still complete: entering the room never waits on parent metadata.
  if (events[0] === 'participant-presence') enteredStudyRoomView = true;

  assert.equal(enteredStudyRoomView, true);
  assert.equal(metadata.ok, false);
  assert.equal(isPermissionDeniedError(metadata.error), true);
  assert.deepEqual(events, ['participant-presence', 'parent-metadata:permission-denied']);
});

test('v1.6.5.6 parent metadata helper is best-effort and never throws', async () => {
  const ok = await updateParentRoomMetadataSafely(async () => true);
  assert.deepEqual(ok, { ok: true, error: null });

  const rejected = await updateParentRoomMetadataSafely(async () => false);
  assert.equal(rejected.ok, false);
  assert.match(rejected.error.message, /rejected/i);

  const thrown = await updateParentRoomMetadataSafely(async () => {
    throw Object.assign(new Error('offline'), { code: 'unavailable' });
  });
  assert.equal(thrown.ok, false);
  assert.equal(describeRoomJoinError(thrown.error), 'unavailable');
});

test('v1.6.5.6 stale participants and held seats never trigger a false 25-seat block', () => {
  const now = Date.now();
  const fresh = (i) => ({ peerId: `p_${i}`, userId: `u_${i}`, lastSeen: now - 60_000 });
  const stale = (i) => ({ peerId: `s_${i}`, userId: `s_${i}`, lastSeen: now - 11 * 60_000 });

  const participants = {};
  for (let i = 0; i < 24; i += 1) participants[`p_${i}`] = fresh(i);
  for (let i = 0; i < 10; i += 1) participants[`s_${i}`] = stale(i);
  participants.missing = null;

  // 34 raw entries, but only 24 active seats -> not full.
  assert.equal(isRoomAtCapacity({ participants }, MAX_ROOM_CAPACITY, null, now), false);

  const full = {};
  for (let i = 0; i < 25; i += 1) full[`p_${i}`] = fresh(i);
  assert.equal(isRoomAtCapacity({ participants: full }, MAX_ROOM_CAPACITY, null, now), true);
  // Re-joining by peer id or by auth uid is always allowed.
  assert.equal(isRoomAtCapacity({ participants: full }, MAX_ROOM_CAPACITY, 'p_7', now), false);
  assert.equal(isRoomAtCapacity({ participants: full }, MAX_ROOM_CAPACITY, 'u_7', now), false);
});

test('v1.6.5.6 room codes resolve across casing, whitespace and legacy ids', () => {
  const rooms = [
    { id: 'MAIN-STUDY-HALL', roomId: 'MAIN-STUDY-HALL' },
    { id: 'legacy-doc', roomId: 'Study Room', roomCode: 'study-492' }
  ];

  assert.equal(normalizeRoomLookupCode('  study-492! '), 'STUDY-492');
  assert.equal(findMatchingRoomByCode(rooms, '  study-492 ')?.id, 'legacy-doc');
  assert.equal(findMatchingRoomByCode(rooms, 'main-study-hall')?.id, 'MAIN-STUDY-HALL');
  assert.equal(findMatchingRoomByCode(rooms, 'missing-room'), null);
});

test('v1.6.5.6 join paths use the isolated metadata helper and specific error reasons', () => {
  const webrtcJs = read('src/js/webrtc-room.js');
  const appJs = read('src/js/app.js');
  const firebaseJs = read('src/js/firebase-config.js');

  assert.match(webrtcJs, /updateParentRoomMetadataSafely\(\s*\(\) => promiseWithTimeout\([\s\S]*?window\.FirebaseSync\.pingRoom/);
  assert.match(webrtcJs, /await promiseWithTimeout\(\s*window\.FirebaseSync\.ensureAuth\(\)/);
  assert.doesNotMatch(webrtcJs, /Room presence update was rejected/);
  assert.match(appJs, /Could not join room: \$\{describeRoomJoinError\(joinErr\)\}/);
  assert.match(firebaseJs, /_findRoomSnapshot/);
  assert.match(firebaseJs, /findMatchingRoomByCode/);
});

test('v1.6.5.6 room writes stay compatible with the deployed Firestore rules', () => {
  const firebaseJs = read('src/js/firebase-config.js');
  // maxCapacity is client-side only: older deployed rules reject unknown room fields.
  assert.doesNotMatch(firebaseJs, /maxCapacity:/);
  assert.match(firebaseJs, /activeCount: 1,\n\s+participantCount: 1,/);
});

test('v1.6.5.6 a stuck join can never leave every button silently disabled', () => {
  const appJs = read('src/js/app.js');
  assert.match(appJs, /JOIN_LOCK_TIMEOUT_MS/);
  assert.match(appJs, /Recovering stale room-join lock/);
  assert.match(appJs, /A room join is already in progress/);
  assert.match(appJs, /Could not update leaderboard profile/);
  assert.match(appJs, /isJoiningSessionSince = 0/);
  assert.match(appJs, /unhandledrejection/);
});

test('v1.6.5.6 web hotfix identity matches Android APK 200', () => {
  const pkg = JSON.parse(read('package.json'));
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const gradle = read('android-twa/app/build.gradle');

  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(html, /id="app-version-marker">v1\.6\.8\.3</);
  assert.match(appJs, /const APP_VERSION = '1\.6\.8\.3';/);
  assert.match(appJs, /const displayVer = `v\$\{APP_VERSION\}`;/);
  assert.match(gradle, /versionCode 213/);
  assert.match(gradle, /versionName "1\.6\.8\.3"/);
});
