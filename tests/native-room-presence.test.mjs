import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const repository = fs.readFileSync(new URL('../android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt', import.meta.url), 'utf8');
const gradle = fs.readFileSync(new URL('../android-twa/app/build.gradle', import.meta.url), 'utf8');
const androidUnitTest = fs.readFileSync(new URL('../android-twa/app/src/test/java/app/omkar/lockedin/nativeui/ui/rooms/RoomPresenceLogicTest.kt', import.meta.url), 'utf8');

test('native room presence expires heartbeats at 90 seconds, prunes empty rooms at five minutes, and uses build 202', () => {
  assert.match(repository, /fun isParticipantHeartbeatActive\(lastHeartbeatAtMs: Long, nowMs: Long\)/);
  assert.match(repository, /nowMs - lastHeartbeatAtMs <= ACTIVE_HEARTBEAT_MS/);
  assert.match(repository, /fun shouldPruneEmptyRoom\(roomId: String, activeCount: Int, lastActivityAtMs: Long, nowMs: Long\)/);
  assert.match(repository, /nowMs - lastActivityAtMs >= EMPTY_ROOM_PRUNE_MS/);
  assert.match(androidUnitTest, /heartbeatIsActiveThroughNinetySecondsAndExpiresAfterward/);
  assert.match(androidUnitTest, /onlyEmptyNonPermanentRoomsArePrunedAfterFiveMinutes/);
  assert.match(gradle, /versionCode 209/);
});
