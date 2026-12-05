import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const read = (path) => readFileSync(new URL(path, import.meta.url), 'utf8');

test('v1.6.5.3 web and native peers share participant ids, room fields, and WebRTC wire aliases', () => {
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
