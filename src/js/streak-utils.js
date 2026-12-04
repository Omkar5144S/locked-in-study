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

/**
 * Counts how many of the last 7 local calendar days (including today) have > 0 study minutes.
 */
export function countActiveDaysLast7(heatmap = {}, now = new Date()) {
  if (!heatmap || typeof heatmap !== 'object') return 0;
  let active = 0;
  for (let i = 0; i < 7; i++) {
    const key = getLocalDateKey(now, i);
    if ((Number(heatmap[key]) || 0) > 0) active += 1;
  }
  return active;
}

/**
 * Computes Streak Velocity percentage (0-100) and color tier ('emerald' | 'gold' | 'crimson')
 * based on today's target completion and 7-day consistency.
 */
export function computeStreakVelocity({ todayMins = 0, dailyGoalMins = 120, streakDays = 0, activeDaysLast7 = 0 } = {}) {
  const safeGoal = Math.max(15, Number(dailyGoalMins) || 120);
  const safeToday = Math.max(0, Number(todayMins) || 0);
  const safeActive = Math.max(0, Math.min(7, Number(activeDaysLast7) || 0));
  const targetRatio = Math.min(1, safeToday / safeGoal);
  const consistencyRatio = Math.min(1, safeActive / 7);
  const rawPct = Math.round((targetRatio * 0.65 + consistencyRatio * 0.35) * 100);
  const pct = Math.max(0, Math.min(100, rawPct));
  const fillPct = (Number(streakDays) || 0) > 0 ? Math.max(12, pct) : pct;
  const tier = pct >= 70 ? 'emerald' : (pct >= 35 ? 'gold' : 'crimson');
  return { pct, fillPct, tier, targetRatio, consistencyRatio };
}
