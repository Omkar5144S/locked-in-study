import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  LUMI_MAX_VELOCITY,
  LUMI_MIN_DT_MS,
  clampLumiVelocity,
  computeLumiVelocity,
  sanitizeLumiState
} from '../src/js/lumi-physics.js';
import { MAX_ROOM_CAPACITY, isRoomAtCapacity } from '../src/js/room-join-helpers.js';

const root = path.resolve(import.meta.dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');
const appJs = read('src/js/app.js');
const css = read('src/styles/main.css');
const firebaseJs = read('src/js/firebase-config.js');
const html = read('src/index.html');
const mainActivity = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
const buildGradle = read('android-twa/app/build.gradle');
const changelog = read('CHANGELOG.md');
const pkg = JSON.parse(read('package.json'));

const isFiniteState = (state) =>
  ['x', 'y', 'vx', 'vy', 'scaleX', 'scaleY', 'tiltDeg'].every((key) => Number.isFinite(state[key]));

test('v1.6.1.10 Lumi zero-delta pointer holds never produce NaN/Infinity coordinates', () => {
  assert.equal(LUMI_MIN_DT_MS, 8);

  const hold = { x: 120, y: 240 };
  for (const dt of [0, -16, NaN, Infinity, undefined]) {
    const { vx, vy } = computeLumiVelocity(hold, { ...hold }, dt);
    assert.equal(vx, 0);
    assert.equal(vy, 0);
  }

  // Repeated zero-delta samples while a finger is held down stay finite.
  for (let i = 0; i < 50; i += 1) {
    const { vx, vy } = computeLumiVelocity(hold, hold, 0);
    assert.ok(Number.isFinite(vx) && Number.isFinite(vy));
  }

  // A huge pointer jump is clamped instead of flying off as Infinity.
  const fling = computeLumiVelocity({ x: 0, y: 0 }, { x: 500000, y: -500000 }, 8);
  assert.equal(fling.vx, LUMI_MAX_VELOCITY);
  assert.equal(fling.vy, -LUMI_MAX_VELOCITY);

  // Non-finite samples fall back to rest.
  const bad = computeLumiVelocity({ x: NaN, y: 0 }, { x: 10, y: 10 }, 16);
  assert.equal(bad.vx, 0);
  assert.equal(bad.vy, 0);

  assert.equal(clampLumiVelocity(NaN), 0);
  assert.equal(clampLumiVelocity(Infinity), 0);
  assert.equal(clampLumiVelocity(-Infinity), 0);
  assert.equal(clampLumiVelocity(9999), LUMI_MAX_VELOCITY);
  assert.equal(clampLumiVelocity(-9999), -LUMI_MAX_VELOCITY);

  const bounds = { minX: -320, maxX: 16, minY: -640, maxY: 40 };
  const poisoned = sanitizeLumiState(
    { x: NaN, y: Infinity, vx: NaN, vy: -Infinity, scaleX: NaN, scaleY: Infinity, tiltDeg: NaN },
    bounds
  );
  assert.ok(isFiniteState(poisoned));
  assert.equal(poisoned.vx, 0);
  assert.equal(poisoned.vy, 0);
  assert.ok(poisoned.x >= bounds.minX && poisoned.x <= bounds.maxX);
  assert.ok(poisoned.y >= bounds.minY && poisoned.y <= bounds.maxY);

  const clamped = sanitizeLumiState({ x: 9999, y: -9999, vx: 9999, vy: -9999 }, bounds);
  assert.equal(clamped.x, bounds.maxX);
  assert.equal(clamped.y, bounds.minY);
  assert.equal(clamped.vx, LUMI_MAX_VELOCITY);
  assert.equal(clamped.vy, -LUMI_MAX_VELOCITY);
});

test('v1.6.1.10 Lumi pointer handlers guard dt, capture and CSS touch actions', () => {
  assert.match(appJs, /import \{[\s\S]*?sanitizeLumiState[\s\S]*?\} from '\.\/lumi-physics\.js';/);
  assert.match(appJs, /const dt = Math\.max\(now - lastMoveTime, 8\);/);
  assert.match(appJs, /try \{ lumiOrbBtn\.setPointerCapture\(event\.pointerId\); \} catch \(e\) \{\}/);
  assert.match(appJs, /sanitizePhysicsState\(\);/);
  assert.match(appJs, /Number\.isFinite/);

  assert.match(css, /\.floating-lumi \{[\s\S]*?touch-action: none;[\s\S]*?user-select: none;[\s\S]*?-webkit-user-select: none;[\s\S]*?overflow: visible;/);
  assert.match(css, /\.floating-lumi-orb \{[\s\S]*?-webkit-user-select: none;/);
  // Dragging must keep the fixed anchor; only the transform moves the mascot.
  assert.doesNotMatch(css, /\.floating-lumi\.is-dragging \{[^}]*right: auto !important/);
});

test('v1.6.1.10 sanitizeFirebasePayload strips undefined and completes profileSummary', async () => {
  globalThis.window = globalThis.window || {};
  const { sanitizeFirebasePayload, sanitizeProfileSummary } = await import('../src/js/firebase-config.js');

  const hasUndefined = (value) => {
    if (value === undefined) return true;
    if (Array.isArray(value)) return value.some(hasUndefined);
    if (value && typeof value === 'object' && Object.getPrototypeOf(value) === Object.prototype) {
      return Object.values(value).some(hasUndefined);
    }
    return false;
  };

  const dirty = {
    roomId: 'STUDY-101',
    title: 'Focus Room',
    empty: undefined,
    nested: { keep: 1, drop: undefined },
    list: ['a', undefined, 'b'],
    profileSummary: {
      targetExam: undefined,
      institution: undefined,
      bio: undefined,
      interests: undefined,
      hobbies: undefined,
      streak: undefined,
      petLabel: undefined
    }
  };

  const clean = sanitizeFirebasePayload(dirty);
  assert.equal('empty' in clean, false);
  assert.equal('drop' in clean.nested, false);
  assert.deepEqual(clean.list, ['a', 'b']);
  assert.equal(hasUndefined(clean), false);
  assert.deepEqual(clean.profileSummary, {});

  const summary = sanitizeProfileSummary(dirty.profileSummary);
  assert.deepEqual(summary, {
    targetExam: '',
    institution: '',
    bio: '',
    interests: [],
    hobbies: [],
    streak: 0,
    petLabel: ''
  });
  assert.equal(hasUndefined(summary), false);

  // Known values survive; missing fields get typed defaults.
  const partial = sanitizeProfileSummary({ bio: 'JEE prep', interests: ['Physics'], streak: 5 });
  assert.equal(partial.bio, 'JEE prep');
  assert.deepEqual(partial.interests, ['Physics']);
  assert.equal(partial.streak, 5);
  assert.equal(partial.targetExam, '');
  assert.deepEqual(partial.hobbies, []);
  assert.equal(partial.petLabel, '');

  // Firebase sentinels (FieldValue, Timestamp, ...) pass through untouched.
  const sentinel = { toDate() {} };
  Object.setPrototypeOf(sentinel, { marker: true });
  const withSentinel = sanitizeFirebasePayload({ ts: sentinel, n: NaN });
  assert.equal(withSentinel.ts, sentinel);
  assert.equal(withSentinel.n, 0);

  // Every room/presence write path is wrapped before it reaches Firestore.
  assert.match(firebaseJs, /await roomRef\.set\(sanitizeFirebasePayload\(payload\)\);/);
  assert.match(firebaseJs, /participants'\)\.doc\(peerId\)\.set\(sanitizeFirebasePayload\(payload\)\);/);
  assert.match(firebaseJs, /profileSummary: sanitizeProfileSummary\(data\.profileSummary \|\| readLocalProfileSummary\(\)\)/);
  assert.match(firebaseJs, /await roomRef\.update\(sanitizeFirebasePayload\(updatePayload\)\);/);
});

test('v1.6.1.10 room capacity never blocks a brand-new room or an existing seat', () => {
  assert.equal(MAX_ROOM_CAPACITY, 25);
  const seats = (count) => Object.fromEntries(
    Array.from({ length: count }, (_, i) => [`p_${i}`, { peerId: `p_${i}` }])
  );

  assert.equal(isRoomAtCapacity({ participants: {} }), false);
  assert.equal(isRoomAtCapacity({ participants: seats(24) }), false);
  assert.equal(isRoomAtCapacity({ participants: seats(25) }), true);
  // Re-joining a seat we already hold is always allowed.
  assert.equal(isRoomAtCapacity({ participants: seats(25) }, MAX_ROOM_CAPACITY, 'p_0'), false);
  assert.equal(isRoomAtCapacity({ participants: seats(25) }, MAX_ROOM_CAPACITY, 'p_new'), true);
  // A brand-new room with zero participants and a zero declared count is joinable.
  assert.equal(isRoomAtCapacity({ participants: {}, activeCount: 0, participantCount: 0 }), false);

  // Legacy rooms without a participants map keep the declared-count behavior.
  assert.equal(isRoomAtCapacity({ activeCount: 24 }), false);
  assert.equal(isRoomAtCapacity({ activeCount: 25 }), true);
  assert.equal(isRoomAtCapacity({ participantCount: 30 }), true);
  assert.equal(isRoomAtCapacity({ activeCount: 10, maxCapacity: 10 }), true);
});

test('v1.6.1.10 Create a Room reports offline errors and skips stale capacity checks', () => {
  assert.match(appJs, /You are offline\. Connect to the internet to create a study room\./);
  assert.match(appJs, /Create Room failed: you are offline\./);
  assert.match(appJs, /await startStudySession\(cleanId, isPrivateRoom, passcode \|\| null, \{ createdRoom: true \}\);/);
  assert.match(appJs, /!options\?\.createdRoom/);
  assert.match(appJs, /isRoomAtCapacity\(cachedRoom, MAX_ROOM_CAPACITY, selfPeerId\)/);
  assert.match(appJs, /document\.getElementById\('study-room-view'\)\?\.classList\.remove\('hidden'\)/);
});

test('v1.6.1.10 release alignment across web, Android and changelog', () => {
  assert.equal(pkg.version, '1.6.1.10');
  assert.match(html, /id="app-version-marker">v1\.6\.1\.10</);
  assert.match(html, /id="about-version-text">v1\.6\.1\.10 \(APK #170\)</);
  assert.match(appJs, /const APP_VERSION = '1\.6\.1\.10';/);
  assert.match(appJs, /const APP_VERSION_CODE = 170;/);
  assert.match(appJs, /const displayVer = 'v1\.6\.1\.10';/);
  assert.match(mainActivity, /"1\.6\.1\.10"/);
  assert.match(mainActivity, /\\"versionCode\\":170/);
  assert.match(buildGradle, /versionCode 170/);
  assert.match(buildGradle, /versionName "1\.6\.1\.10"/);
  assert.match(changelog, /^# Changelog\s+## v1\.6\.1\.10/m);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
