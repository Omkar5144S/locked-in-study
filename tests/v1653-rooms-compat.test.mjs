import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const read = (path) => readFileSync(new URL(path, import.meta.url), 'utf8');

test('v1.6.5.4 web and native peers share participant ids, room fields, and WebRTC wire aliases', () => {
  const webRtc = read('../src/js/webrtc-room.js');
  const firebase = read('../src/js/firebase-config.js');
  const native = read('../android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const rules = read('../firestore.rules');

  assert.match(webRtc, /callerId:\s*this\.peerId/);
  assert.match(webRtc, /calleeId:\s*remotePeerId/);
  assert.match(firebase, /isPublic:\s*!isPrivate/);
  assert.match(firebase, /maxParticipants:\s*8/);
  assert.match(firebase, /trackTag,/);
  assert.match(native, /connectionDocumentId\(fromUid, toUid\)/);
  assert.match(native, /put\("callerId", str\(fromUid\)\)/);
  assert.match(native, /put\("offer", JSONObject\(\)\.put\("mapValue"/);
  assert.match(native, /callerCandidates/);
  assert.match(rules, /'fromUid', 'toUid', 'offerSdp', 'answerSdp'/);
  assert.match(rules, /'callerId', 'calleeId', 'offer', 'answer'/);
});

test('connection reads require a fresh room participant membership and cleanup removes both ICE collections first', () => {
  const firebase = read('../src/js/firebase-config.js');
  const rules = read('../firestore.rules');
  const presenceWrite = firebase.slice(firebase.indexOf('async setParticipantPresence'), firebase.indexOf('async updateParticipantHeartbeat'));
  const cleanupStart = firebase.indexOf('async cleanupConnection');
  const cleanup = firebase.slice(cleanupStart, firebase.indexOf('getChannel(name)', cleanupStart));
  const connectionRules = rules.slice(rules.indexOf('match /connections/{connectionId}'), rules.indexOf('match /events/{eventId}'));

  assert.match(presenceWrite, /collection\('members'\)\.doc\(uid\)/);
  assert.match(presenceWrite, /peerId:/);
  assert.match(rules, /function isRoomMemberRecordCurrent/);
  assert.match(rules, /get\(memberPath\)\.data\.updatedAt > request\.time - duration\.value\(2, 'm'\)/);
  assert.match(connectionRules, /allow read: if isRoomMember\(roomId\)/);
  assert.match(connectionRules, /match \/callerCandidates/);
  assert.match(connectionRules, /match \/calleeCandidates/);
  assert.ok(cleanup.indexOf("['callerCandidates', 'calleeCandidates']") < cleanup.indexOf('connectionRef.delete()'));
  assert.match(cleanup, /batch\.delete\(candidateDoc\.ref\)/);
});
