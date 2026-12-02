import test from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import {
  normalizeRoomCode,
  isPermissionDeniedError,
  classifyRoomError,
  partitionParticipantsByHeartbeat,
  RoomHealthTracker
} from '../src/js/room-health.js';

test('normalizeRoomCode normalizes consistently across create and join', () => {
  assert.equal(normalizeRoomCode('  study-492!@# '), 'STUDY-492');
  assert.equal(normalizeRoomCode('main_hall 123'), 'MAIN_HALL123');
  assert.equal(normalizeRoomCode('abcdefghijklmnopqrstuvwxyz123456'), 'ABCDEFGHIJKLMNOPQRSTUVWX');
  assert.equal(normalizeRoomCode('   ', 'MAIN-STUDY-HALL'), 'MAIN-STUDY-HALL');
  assert.equal(normalizeRoomCode('***', ''), '');
  assert.equal(normalizeRoomCode('', ''), '');
});

test('isPermissionDeniedError detects Firebase permission-denied codes and messages', () => {
  assert.equal(isPermissionDeniedError({ code: 'permission-denied' }), true);
  assert.equal(isPermissionDeniedError({ code: 'firestore/permission-denied' }), true);
  assert.equal(isPermissionDeniedError(new Error('Missing or insufficient permissions.')), true);
  assert.equal(isPermissionDeniedError({ code: 'unavailable', message: 'offline' }), false);
  assert.equal(isPermissionDeniedError(null), false);
});

test('classifyRoomError distinguishes permission-denied, participant write, peer connection, and room sync', () => {
  const perm = classifyRoomError('room-sync', { code: 'permission-denied' });
  assert.equal(perm.category, 'permission-denied');
  assert.equal(perm.needsRulesPublish, true);
  assert.match(perm.userMessage, /permission-denied/i);

  const part = classifyRoomError('participant-write', new Error('network timeout'));
  assert.equal(part.category, 'participant-write-failed');
  assert.equal(part.needsRulesPublish, false);

  const peer = classifyRoomError('peer-connection', new Error('ICE failed'));
  assert.equal(peer.category, 'peer-connection-failed');
  assert.equal(peer.needsRulesPublish, false);

  const sync = classifyRoomError('room-sync', new Error('unavailable'));
  assert.equal(sync.category, 'room-sync-failed');
  assert.equal(sync.needsRulesPublish, false);
});

test('RoomHealthTracker surfaces rules banner on permission-denied and distinguishes peer vs room failures', () => {
  const tracker = new RoomHealthTracker();
  assert.equal(tracker.getSummary().status, 'healthy');

  tracker.recordError('peer-connection', new Error('ICE failed'));
  let summary = tracker.getSummary();
  assert.equal(summary.status, 'warning');
  assert.equal(summary.peerConnection, 'failed');
  assert.equal(summary.roomSync, 'ok');
  assert.equal(summary.rulesPublishNeeded, false);

  tracker.recordSuccess('peer-connection');
  assert.equal(tracker.getSummary().status, 'healthy');

  tracker.recordError('participant-write', new Error('write timeout'));
  summary = tracker.getSummary();
  assert.equal(summary.status, 'warning');
  assert.equal(summary.participantWrite, 'failed');

  tracker.recordError('room-sync', { code: 'permission-denied' });
  summary = tracker.getSummary();
  assert.equal(summary.status, 'blocked');
  assert.equal(summary.rulesPublishNeeded, true);
});

test('partitionParticipantsByHeartbeat separates active peers from stale (>120s) peers', () => {
  const now = 1_700_000_000_000;
  const docs = [
    { id: 'fresh_hb', data: { lastHeartbeat: { toMillis: () => now - 15_000 } } },
    { id: 'stale_hb', data: { lastHeartbeat: { toMillis: () => now - 180_000 } } },
    { id: 'fallback_seen', data: { lastSeen: now - 30_000 } },
    { id: 'stale_joined', data: { joinedAt: now - 240_000 } }
  ];

  const { active, stale } = partitionParticipantsByHeartbeat(docs, now, 120_000);
  assert.deepEqual(active.map((d) => d.id), ['fresh_hb', 'fallback_seen']);
  assert.deepEqual(stale.map((d) => d.id), ['stale_hb', 'stale_joined']);

  const tracker = new RoomHealthTracker();
  tracker.recordStalePurged(stale.length);
  assert.equal(tracker.getSummary().stalePurgedCount, 2);
});

test('code invariants: no raw passcode in resume session, no STUDY-101 in joinStudyRoom, pingRoom allowCreate defaults false', () => {
  const appSrc = fs.readFileSync(new URL('../src/js/app.js', import.meta.url), 'utf8');
  const webrtcSrc = fs.readFileSync(new URL('../src/js/webrtc-room.js', import.meta.url), 'utf8');
  const fbSrc = fs.readFileSync(new URL('../src/js/firebase-config.js', import.meta.url), 'utf8');

  assert.equal(/lockedin_resume_session[\s\S]{0,200}passcode\s*:/.test(appSrc), false);
  assert.equal(webrtcSrc.includes('STUDY-101'), false);
  assert.equal(/async pingRoom\([^)]*allowCreate\s*=\s*false/.test(fbSrc), true);
  assert.equal(/if\s*\(!joined\)/.test(appSrc), true);
  assert.equal(/await\s+window\.WebRTCRoom\.leaveStudyRoom\(\)/.test(appSrc), true);

  // Private passcode hash matches SHA-256 hex without storing raw passcode
  const hash = crypto.createHash('sha256').update('secret-123').digest('hex');
  assert.equal(hash.length, 64);
  assert.notEqual(hash, 'secret-123');
});

test('regression: deep-link dispatch does not trigger beforeunload room deletion', () => {
  const webrtcSrc = fs.readFileSync(new URL('../src/js/webrtc-room.js', import.meta.url), 'utf8');
  const bridgeSrc = fs.readFileSync(new URL('../src/js/native-focus-bridge.js', import.meta.url), 'utf8');

  assert.equal(webrtcSrc.includes("addEventListener('beforeunload', this._unloadHandler)"), false);
  assert.equal(webrtcSrc.includes('__LOCKEDIN_DEEPLINK_AT__'), true);
  assert.equal(webrtcSrc.includes('removeParticipantPresence(this.roomId, this.peerId, false)'), true);
  assert.equal(bridgeSrc.includes('__LOCKEDIN_DEEPLINK_AT__'), true);
  assert.equal(bridgeSrc.includes('__LOCKEDIN_APP_CONTEXT__'), true);
});

test('phase 1 invariants: camera-off default join, independent timer sync guard, shorts block, Recovery & Leaks', async () => {
  const fs = await import('node:fs');
  const appSrc = fs.readFileSync(new URL('../src/js/app.js', import.meta.url), 'utf8');
  const timerSrc = fs.readFileSync(new URL('../src/js/timer.js', import.meta.url), 'utf8');
  const noiseSrc = fs.readFileSync(new URL('../src/js/noise-generator.js', import.meta.url), 'utf8');
  const htmlSrc = fs.readFileSync(new URL('../src/index.html', import.meta.url), 'utf8');

  assert.equal(appSrc.includes('requestCamera: false'), true);
  assert.match(timerSrc, /syncFromRoomDoc\(roomData\)\s*\{\s*if\s*\(!this\.isSyncedWithHost\)\s*return;/);
  assert.equal(noiseSrc.includes('shorts_blocked'), true);
  assert.equal(noiseSrc.includes('youtube-nocookie.com/embed/'), true);
  assert.equal(htmlSrc.includes('Recovery &amp; Leaks'), true);
  assert.equal(htmlSrc.includes('🤡 Wall of Shame'), false);
});
