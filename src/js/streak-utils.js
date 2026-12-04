/**
 * Pure local-calendar-date streak and subject-minute grouping helpers.
 * Shared by app.js, growth-features.js, and unit tests.
 */

export function getLocalDateKey(date = new Date(), offsetDays = 0) {
  const d = date instanceof Date ? new Date(date.getTime()) : new Date(date);
  if (offsetDays) {
    d.setDate(d.getDate() - offsetDays);
  }
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

/**
 * Reads current streak state without mutating storage.
 * Returns 0 if no study session was completed today or yesterday (local calendar day).
 */
export function readLocalStreakState(storage, now = new Date()) {
  if (!storage || typeof storage.getItem !== 'function') {
    return { streak: 0, lastStudyDate: null };
  }
  const today = getLocalDateKey(now, 0);
  const yesterday = getLocalDateKey(now, 1);
  const lastStudyDate = storage.getItem('lockedin_last_study_date') || null;
  const rawStreak = parseInt(storage.getItem('lockedin_study_streak') || '0', 10);
  const storedStreak = Number.isFinite(rawStreak) && rawStreak > 0 ? rawStreak : 0;

  if (lastStudyDate === today || lastStudyDate === yesterday) {
    return { streak: storedStreak, lastStudyDate };
  }
  return { streak: 0, lastStudyDate };
}

/**
 * Records a completed focus block or verified study session for the current local calendar day.
 * Increments streak on consecutive local days, stays idempotent within the same local day,
 * and resets to 1 after a missed day.
 */
export function recordCompletedStudyStreak(storage, now = new Date()) {
  const today = getLocalDateKey(now, 0);
  const yesterday = getLocalDateKey(now, 1);
  if (!storage || typeof storage.getItem !== 'function' || typeof storage.setItem !== 'function') {
    return { streak: 1, lastStudyDate: today };
  }

  const lastStudyDate = storage.getItem('lockedin_last_study_date') || null;
  const rawStreak = parseInt(storage.getItem('lockedin_study_streak') || '0', 10);
  const current = Number.isFinite(rawStreak) && rawStreak > 0 ? rawStreak : 0;

  let nextStreak = 1;
  if (lastStudyDate === today) {
    nextStreak = Math.max(1, current);
  } else if (lastStudyDate === yesterday) {
    nextStreak = Math.max(1, current) + 1;
  } else {
    nextStreak = 1;
  }

  storage.setItem('lockedin_study_streak', String(nextStreak));
  storage.setItem('lockedin_last_study_date', today);
  return { streak: nextStreak, lastStudyDate: today };
}

/**
 * Groups raw subject minute maps into canonical dashboard buckets while
 * safely ignoring malformed, negative, NaN, or non-finite values.
 */
export function groupSubjectMinutes(subjMap) {
  const buckets = { Physics: 0, Chemistry: 0, Maths: 0, 'IP / Other': 0 };
  if (!subjMap || typeof subjMap !== 'object' || Array.isArray(subjMap)) {
    return buckets;
  }
  Object.entries(subjMap).forEach(([name, rawMins]) => {
    const parsed = Number(rawMins);
    const mins = Number.isFinite(parsed) && parsed > 0 ? parsed : 0;
    const low = String(name || '').toLowerCase();
    const key = low.includes('phys')
      ? 'Physics'
      : low.includes('chem')
        ? 'Chemistry'
        : low.includes('math')
          ? 'Maths'
          : 'IP / Other';
    buckets[key] += mins;
  });
  return buckets;
}
