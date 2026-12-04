import test from 'node:test';
import assert from 'node:assert/strict';
import {
  getLocalDateKey,
  readLocalStreakState,
  recordCompletedStudyStreak,
  groupSubjectMinutes
} from '../src/js/streak-utils.js';

function createMemoryStorage(initial = {}) {
  const store = new Map(Object.entries(initial).map(([k, v]) => [k, String(v)]));
  return {
    getItem(key) {
      return store.has(key) ? store.get(key) : null;
    },
    setItem(key, val) {
      store.set(key, String(val));
    }
  };
}

test('getLocalDateKey formats local calendar YYYY-MM-DD without UTC drift', () => {
  const d = new Date(2026, 11, 4, 0, 15, 0); // Dec 4, 2026 00:15 local time
  assert.equal(getLocalDateKey(d, 0), '2026-12-04');
  assert.equal(getLocalDateKey(d, 1), '2026-12-03');
  assert.equal(getLocalDateKey(d, 4), '2026-11-30');
});

test('readLocalStreakState does not increment streak on app launch', () => {
  const storage = createMemoryStorage({
    lockedin_study_streak: '3',
    lockedin_last_study_date: '2026-12-03'
  });
  const dec4 = new Date(2026, 11, 4, 9, 0, 0);
  const res = readLocalStreakState(storage, dec4);
  assert.equal(res.streak, 3);
  assert.equal(storage.getItem('lockedin_study_streak'), '3');
  assert.equal(storage.getItem('lockedin_last_study_date'), '2026-12-03');
});

test('recordCompletedStudyStreak rolls over on consecutive local days and is idempotent same day', () => {
  const storage = createMemoryStorage();
  const day1 = new Date(2026, 11, 2, 22, 30, 0);
  const day2 = new Date(2026, 11, 3, 8, 0, 0);
  const day2Later = new Date(2026, 11, 3, 21, 0, 0);

  assert.deepEqual(recordCompletedStudyStreak(storage, day1), {
    streak: 1,
    lastStudyDate: '2026-12-02'
  });
  assert.deepEqual(recordCompletedStudyStreak(storage, day2), {
    streak: 2,
    lastStudyDate: '2026-12-03'
  });
  // Second focus block on the same local day must not double-increment
  assert.deepEqual(recordCompletedStudyStreak(storage, day2Later), {
    streak: 2,
    lastStudyDate: '2026-12-03'
  });
});

test('streak resets after a missed local calendar day', () => {
  const storage = createMemoryStorage({
    lockedin_study_streak: '5',
    lockedin_last_study_date: '2026-12-01'
  });
  const dec3 = new Date(2026, 11, 3, 10, 0, 0);

  // Reading on launch after missing Dec 2 returns 0 without mutating storage
  assert.equal(readLocalStreakState(storage, dec3).streak, 0);
  assert.equal(storage.getItem('lockedin_study_streak'), '5');

  // Completing a focus block on Dec 3 resets streak to 1
  assert.deepEqual(recordCompletedStudyStreak(storage, dec3), {
    streak: 1,
    lastStudyDate: '2026-12-03'
  });
});

test('groupSubjectMinutes groups subjects and resists malformed minute values', () => {
  const grouped = groupSubjectMinutes({
    'Physics - Mechanics': 45,
    'Organic Chemistry': '30',
    'Maths Calculus': 60,
    'Computer Science': 25,
    'Broken NaN': NaN,
    'Negative': -15,
    'Infinite': Infinity,
    'Text': 'not-a-number',
    'NullVal': null
  });
  assert.deepEqual(grouped, {
    Physics: 45,
    Chemistry: 30,
    Maths: 60,
    'IP / Other': 25
  });

  assert.deepEqual(groupSubjectMinutes(null), {
    Physics: 0,
    Chemistry: 0,
    Maths: 0,
    'IP / Other': 0
  });
  assert.deepEqual(groupSubjectMinutes(['bad']), {
    Physics: 0,
    Chemistry: 0,
    Maths: 0,
    'IP / Other': 0
  });
});
