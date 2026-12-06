import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

import {
  isAccelerometerFlatAndStill,
  calculateFocusPoints
} from '../src/js/phone-down.js';

import {
  createDualBoardState,
  addStrokeToState,
  undoLastStrokeInState,
  clearBoardInState,
  mergeRemoteWhiteboardDocs,
  encodeNormalizedPoints,
  decodeNormalizedPoints,
  StrokeBatchQueue,
  createWhiteboardDeck,
  applyWhiteboardAction,
  WHITEBOARD_TOOLS
} from '../src/js/whiteboard.js';

import {
  getDailyPeriodKey,
  getWeeklyPeriodKey,
  calculateLeaderboardMinutePoints,
  buildRankedLeaderboard
} from '../src/js/leaderboard.js';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('whiteboard deck isolates pages and supports undo/redo with expanded study tools', () => {
  const first = { id: 'one' };
  let deck = createWhiteboardDeck();
  deck = applyWhiteboardAction(deck, { type: 'stroke', stroke: first });
  deck = applyWhiteboardAction(deck, { type: 'undo' });
  assert.deepEqual(deck.pages[0], []);
  deck = applyWhiteboardAction(deck, { type: 'redo' });
  assert.deepEqual(deck.pages[0], [first]);
  deck = applyWhiteboardAction(deck, { type: 'addPage' });
  assert.equal(deck.pageIndex, 1);
  assert.deepEqual(deck.pages[1], []);
  assert.ok(['highlighter', 'rectangle', 'ellipse', 'dashed-line', 'text', 'laser'].every((tool) => WHITEBOARD_TOOLS.includes(tool)));
});

test('Phone-Down detector accepts flat face-up/face-down still readings and rejects tilted or moving phone', () => {
  const flatFaceUp = { x: 0.1, y: -0.05, z: 9.8 };
  const flatFaceUpStill = { x: 0.12, y: -0.04, z: 9.81 };
  const flatFaceDown = { x: -0.08, y: 0.1, z: -9.79 };
  const tiltedInHand = { x: 4.2, y: 6.5, z: 5.8 };
  const suddenMove = { x: 2.5, y: 0.2, z: 9.8 };

  assert.equal(isAccelerometerFlatAndStill(flatFaceUp), true);
  assert.equal(isAccelerometerFlatAndStill(flatFaceUpStill, flatFaceUp), true);
  assert.equal(isAccelerometerFlatAndStill(flatFaceDown), true);
  assert.equal(isAccelerometerFlatAndStill(tiltedInHand), false);
  assert.equal(isAccelerometerFlatAndStill(suddenMove, flatFaceUp), false);
  assert.equal(isAccelerometerFlatAndStill({ x: NaN, y: 0, z: 9.8 }), false);
});

test('Focus leaderboard point calculation awards 1.5x for phone-down minutes', () => {
  assert.equal(calculateLeaderboardMinutePoints(1), 2);
  assert.equal(calculateLeaderboardMinutePoints(1.5), 3);
  assert.equal(calculateFocusPoints(10, 0), 20);
  assert.equal(calculateFocusPoints(0, 10), 30);
  assert.equal(calculateFocusPoints(4, 6), 4 * 2 + 6 * 3);
  assert.equal(calculateFocusPoints(-5, -2), 0);
});

test('Leaderboard period keys and ranking order sort by points then minutes', () => {
  const day = getDailyPeriodKey(new Date('2026-12-06T10:00:00'));
  const week = getWeeklyPeriodKey(new Date('2026-12-06T10:00:00'));
  assert.equal(day, '2026-12-06');
  assert.match(week, /^\d{4}-W\d{2}$/);

  const { ranked, selfRank, selfEntry } = buildRankedLeaderboard([
    { uid: 'u1', displayName: 'Aarav', minutes: 40, points: 95, phoneDownMinutes: 15 },
    { uid: 'u2', displayName: 'Meera', minutes: 50, points: 130, phoneDownMinutes: 30 },
    { uid: 'u1', displayName: 'Aarav', minutes: 30, points: 60 }, // duplicate lower score should be ignored
    { uid: 'u3', displayName: 'Kabir', minutes: 40, points: 95 }
  ], 'u1');

  assert.equal(ranked.length, 3);
  assert.equal(ranked[0].uid, 'u2');
  assert.equal(ranked[1].uid, 'u1');
  assert.equal(ranked[2].uid, 'u3');
  assert.equal(selfRank, 2);
  assert.equal(selfEntry?.points, 95);
});

test('Dual whiteboard strictly isolates Personal Scratchpad from Shared Room Board', () => {
  let state = createDualBoardState();
  const personalStroke = {
    id: 'p-1',
    authorUid: 'me',
    color: '#f8fafc',
    thickness: 3,
    isEraser: false,
    epoch: 0,
    createdAt: 1000,
    points: [{ x: 0.1, y: 0.2 }, { x: 0.5, y: 0.6 }]
  };
  const sharedStroke = {
    id: 's-1',
    authorUid: 'me',
    color: '#fbbf24',
    thickness: 4,
    isEraser: false,
    epoch: 0,
    createdAt: 1001,
    points: [{ x: 0.2, y: 0.3 }, { x: 0.8, y: 0.9 }],
    pendingLocal: true
  };

  state = addStrokeToState(state, personalStroke, 'personal');
  assert.equal(state.personalStrokes.length, 1);
  assert.equal(state.sharedStrokes.length, 0);

  state = addStrokeToState(state, sharedStroke, 'shared');
  assert.equal(state.personalStrokes.length, 1);
  assert.equal(state.sharedStrokes.length, 1);

  // Remote merge updates shared board without touching personal scratchpad
  state = mergeRemoteWhiteboardDocs(state, [
    {
      type: 'stroke',
      id: 'remote-2',
      authorUid: 'peer',
      color: '#38bdf8',
      thickness: 3,
      isEraser: false,
      pointsEncoded: '0.1000,0.1000;0.9000,0.9000',
      epoch: 0,
      createdAt: 1002
    }
  ], 0);
  assert.equal(state.personalStrokes.length, 1);
  assert.equal(state.sharedStrokes.length, 2);

  // Clearing shared board increments clearEpoch and leaves personal strokes intact
  state = clearBoardInState(state, 'shared');
  assert.equal(state.sharedStrokes.length, 0);
  assert.equal(state.clearEpoch, 1);
  assert.equal(state.personalStrokes.length, 1);

  // Undo on personal removes personal stroke without affecting shared epoch
  const undoRes = undoLastStrokeInState(state, null, 'personal');
  assert.equal(undoRes.nextState.personalStrokes.length, 0);
  assert.equal(undoRes.removedStroke?.id, 'p-1');
});

test('Whiteboard point encoding/decoding and StrokeBatchQueue batching behave cleanly', async () => {
  const encoded = encodeNormalizedPoints([
    { x: 0.1, y: 0.1 },
    { x: 0.1001, y: 0.1001 }, // decimated
    { x: 0.5, y: 0.5 },
    { x: 1.5, y: -0.2 } // clamped
  ]);
  const decoded = decodeNormalizedPoints(encoded);
  assert.equal(decoded.length, 3);
  assert.equal(decoded[2].x, 1);
  assert.equal(decoded[2].y, 0);

  const flushed = [];
  const queue = new StrokeBatchQueue(async (batch) => {
    flushed.push(batch);
  }, 20);
  queue.enqueue({ id: 'a' });
  queue.enqueue({ id: 'b' });
  await queue.flush();
  assert.equal(flushed.length, 1);
  assert.deepEqual(flushed[0].map((s) => s.id), ['a', 'b']);
});

test('Performance, UI, and Firestore rules invariants for rooms, leaderboard, and whiteboard', () => {
  const timerJs = read('src/js/timer.js');
  const html = read('src/index.html');
  const rules = read('firestore.rules');

  assert.doesNotMatch(timerJs, /type:\s*'TIMER_SYNC'/);
  assert.match(html, /id="room-whiteboard-panel"/);
  assert.match(html, /Personal Scratchpad/);
  assert.match(html, /Shared Room Board/);
  assert.match(html, /id="phone-down-badge"/);
  assert.match(html, /id="leaderboard-personal-rank-card"/);

  assert.match(rules, /match \/whiteboard\/\{docId\}/);
  assert.match(rules, /isRoomMember\(roomId\)/);
  assert.match(rules, /match \/entries\/\{userId\}/);
  assert.match(rules, /'dailyMinutes', 'dailyPoints', 'dailyDateKey'/);
});
