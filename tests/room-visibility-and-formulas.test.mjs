import test from 'node:test';
import assert from 'node:assert/strict';

import {
  normalizeRoomVisibility,
  filterDirectoryRooms,
  canDirectJoinRoom,
  validatePrivateRoomCodeEntry
} from '../src/js/room-join-helpers.js';

import {
  JEE_CHAPTERS,
  JEE_FORMULAS,
  getFormulaChapters,
  searchFormulas,
  addCustomFormula,
  deleteCustomFormula,
  loadPinnedFormulaIds,
  togglePinnedFormula,
  getPinnedFormulas
} from '../src/js/formula-vault.js';

function createMemoryStorage() {
  const map = new Map();
  return {
    getItem(k) {
      return map.has(k) ? map.get(k) : null;
    },
    setItem(k, v) {
      map.set(k, String(v));
    },
    removeItem(k) {
      map.delete(k);
    }
  };
}

test('Public vs Private room directory shows all active rooms and gates private joins', () => {
  const rooms = [
    { roomId: 'MAIN-STUDY-HALL', sector: 'all', visibility: 'public', activeCount: 5 },
    { roomId: 'PHY-401', sector: 'stem', visibility: 'public', activeCount: 2 },
    { roomId: 'JEE-999', sector: 'stem', visibility: 'private', isPrivate: true, activeCount: 3 },
    { roomId: 'CODE-101', sector: 'code', isPrivate: true, activeCount: 1 }
  ];

  // Directory shows both public and private rooms
  const all = filterDirectoryRooms(rooms, 'all');
  assert.equal(all.length, 4);

  const stemOnly = filterDirectoryRooms(rooms, 'stem');
  assert.equal(stemOnly.length, 2);
  assert.deepEqual(stemOnly.map((r) => r.roomId), ['PHY-401', 'JEE-999']);

  // Visibility normalization & direct-join gating
  assert.equal(normalizeRoomVisibility(rooms[0]), 'public');
  assert.equal(normalizeRoomVisibility(rooms[2]), 'private');
  assert.equal(normalizeRoomVisibility(rooms[3]), 'private');

  assert.equal(canDirectJoinRoom(rooms[1]), true);
  assert.equal(canDirectJoinRoom(rooms[2]), false);
  assert.equal(canDirectJoinRoom(rooms[3]), false);

  // Private room code entry validation (case-insensitive, trimmed)
  assert.equal(validatePrivateRoomCodeEntry('JEE-999', ' jee-999 '), true);
  assert.equal(validatePrivateRoomCodeEntry('JEE-999', 'WRONG-1'), false);
  assert.equal(validatePrivateRoomCodeEntry('JEE-999', ''), false);
});

test('Class 11 JEE Formula Vault organizes chapters and filters by subject, chapter, and query', () => {
  assert.deepEqual(Object.keys(JEE_CHAPTERS), ['Physics', 'Chemistry', 'Mathematics']);
  assert.equal(getFormulaChapters(JEE_FORMULAS, 'Physics').length, 5);
  assert.equal(getFormulaChapters(JEE_FORMULAS, 'Chemistry').length, 5);
  assert.equal(getFormulaChapters(JEE_FORMULAS, 'Mathematics').length, 5);

  const physRot = searchFormulas(JEE_FORMULAS, {
    subject: 'Physics',
    chapter: 'Rotational Motion',
    query: 'incline'
  });
  assert.equal(physRot.length, 1);
  assert.equal(physRot[0].id, 'phys-rot-2');

  const chemBohr = searchFormulas(JEE_FORMULAS, {
    subject: 'Chemistry',
    query: 'bohr'
  });
  assert.equal(chemBohr.length, 1);
  assert.equal(chemBohr[0].chapter, 'Atomic Structure');

  const mathVieta = searchFormulas(JEE_FORMULAS, {
    subject: 'Mathematics',
    query: 'vieta'
  });
  assert.equal(mathVieta.length, 1);
  assert.equal(mathVieta[0].chapter, 'Quadratic Equations');
});

test('Formula Vault supports custom formulas and Pin to Desk persistence', () => {
  const storage = createMemoryStorage();

  // Pin built-in formulas
  let pinned = togglePinnedFormula('phys-kin-1', storage);
  assert.deepEqual(pinned, ['phys-kin-1']);

  // Add a custom formula and pin it
  const custom = addCustomFormula({
    subj: 'Physics',
    chapter: 'Kinematics',
    title: 'Relative Velocity',
    eq: 'v_AB = v_A - v_B',
    note: 'Vector subtraction'
  }, storage);
  assert.ok(custom && custom.id.startsWith('custom-'));

  pinned = togglePinnedFormula(custom.id, storage);
  assert.deepEqual(pinned, [custom.id, 'phys-kin-1']);

  const resolved = getPinnedFormulas(storage);
  assert.equal(resolved.length, 2);
  assert.equal(resolved[0].title, 'Relative Velocity');
  assert.equal(resolved[1].id, 'phys-kin-1');

  // Unpinning removes from desk
  togglePinnedFormula('phys-kin-1', storage);
  assert.deepEqual(loadPinnedFormulaIds(storage), [custom.id]);

  // Deleting custom formula removes it from custom store
  const remaining = deleteCustomFormula(custom.id, storage);
  assert.equal(remaining.length, 0);
});
