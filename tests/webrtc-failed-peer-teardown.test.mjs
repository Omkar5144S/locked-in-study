import test from 'node:test';
import assert from 'node:assert/strict';
import { teardownFailedPeer } from '../src/js/webrtc-room.js';

test('failed peer teardown closes and unsubscribes its entry so a new negotiation can retry', () => {
  const peers = new Map();
  const calls = [];
  const broken = {
    pc: { close: () => calls.push('close') },
    unsubsConn: () => calls.push('connection'),
    unsubsCand: () => calls.push('candidates')
  };
  peers.set('remote-1', broken);

  teardownFailedPeer(peers, 'remote-1', broken);

  assert.deepEqual(calls, ['connection', 'candidates', 'close']);
  assert.equal(peers.has('remote-1'), false);
  const retry = { pc: { close() {} } };
  peers.set('remote-1', retry);
  assert.equal(peers.get('remote-1'), retry);
});
