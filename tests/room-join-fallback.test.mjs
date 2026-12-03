import test from 'node:test';
import assert from 'node:assert/strict';
import { joinWithLocalFallback, requestMediaStream } from '../src/js/room-join-helpers.js';

test('room join continues in local mode when Firestore denies room access', async () => {
  let localJoinCalls = 0;
  const result = await joinWithLocalFallback(
    async () => { throw Object.assign(new Error('Missing or insufficient permissions.'), { code: 'permission-denied' }); },
    async () => { localJoinCalls += 1; return { mode: 'local', joined: true }; }
  );

  assert.deepEqual(result, { mode: 'local', joined: true });
  assert.equal(localJoinCalls, 1);
});

test('media initialization safely reports unavailable navigator.mediaDevices', async () => {
  const result = await requestMediaStream(undefined, { audio: true, video: false });
  assert.equal(result.stream, null);
  assert.match(result.error.message, /MediaDevices unavailable/);
});

test('media permission/device errors are returned instead of escaping', async () => {
  const error = Object.assign(new Error('Permission denied'), { name: 'NotAllowedError' });
  const result = await requestMediaStream({ getUserMedia: async () => { throw error; } }, { audio: true });
  assert.equal(result.stream, null);
  assert.equal(result.error, error);
});
