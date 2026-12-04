/**
 * src/js/calendar-wellbeing.js
 * Interactive Monthly Study Calendar & Digital Wellbeing Screen-Time Tracker.
 */

import {
  getLocalDateKey,
  readLocalStreakState,
  countActiveDaysLast7,
  computeStreakVelocity
} from './streak-utils.js';

const KEY_HEATMAP = 'lockedin_daily_heatmap';
const KEY_DAILY_SUBJECTS = 'lockedin_daily_subjects';
const KEY_TODOS = 'lockedin_todos';
let cachedUsageSnapshot = null;
let cachedUsageAt = 0;
let cachedUsageDate = '';

const SUBJECT_COLORS = {
  Physics: '#38bdf8',
  Chemistry: '#10b981',
  Mathematics: '#f59e0b',
  Maths: '#f59e0b',
  'IP / Other': '#a855f7',
  'IP / Coding': '#a855f7',
  English: '#ec4899',
  General: '#22c55e'
};

const DISTRACTING_HINTS = [
  'instagram', 'facebook', 'snapchat', 'tiktok', 'musically', 'twitter', 'x.android',
  'reddit', 'whatsapp', 'telegram', 'discord', 'netflix', 'primevideo', 'hotstar',
  'spotify', 'pubg', 'freefire', 'bgmi', 'roblox', 'minecraft', 'supercell',
  'clash', 'youtube', 'shorts', 'twitch', 'pinterest', 'tinder', 'bumble'
];

const STUDY_HINTS = [
  'app.omkar.lockedin', 'physicswala', 'penpencil', 'khanacademy', 'unacademy',
  'byjus', 'vedantu', 'allen', 'doubtnut', 'toppr', 'anki', 'notion', 'quizlet',
  'coursera', 'udemy', 'edx', 'docs', 'drive', 'acrobat', 'pdf', 'forest',
  'desmos', 'wolfram', 'geogebra', 'duolingo', 'solo', 'github'
];

export function getSubjectColor(subj) {
  const s = String(subj || '').trim();
  if (SUBJECT_COLORS[s]) return SUBJECT_COLORS[s];
  const lower = s.toLowerCase();
  if (lower.includes('phys')) return '#38bdf8';
  if (lower.includes('chem')) return '#10b981';
  if (lower.includes('math')) return '#f59e0b';
  if (lower.includes('cod') || lower.includes('ip')) return '#a855f7';
  if (lower.includes('eng')) return '#ec4899';
  return '#22c55e';
}

export function classifyAppUsage(pkg, appName = '', overrides = {}, allowlist = []) {
  const cleanPkg = String(pkg || '').trim();
  if (!cleanPkg) return 'other';
  if (overrides && (overrides[cleanPkg] === 'study' || overrides[cleanPkg] === 'distracting' || overrides[cleanPkg] === 'other')) {
    return overrides[cleanPkg];
  }
  const allowSet = new Set(Array.isArray(allowlist) ? allowlist : []);
  const hay = `${cleanPkg} ${appName}`.toLowerCase();
  if (cleanPkg === 'app.omkar.lockedin') return 'study';
  if (STUDY_HINTS.some((h) => hay.includes(h))) return 'study';
  if (allowSet.has(cleanPkg) && !cleanPkg.startsWith('com.android.') && !cleanPkg.startsWith('com.google.android.gms')) {
    return 'study';
  }
  if (DISTRACTING_HINTS.some((h) => hay.includes(h))) return 'distracting';
  return 'other';
}

export function summarizeUsageBuckets(apps = [], overrides = {}, allowlist = []) {
  const buckets = { study: 0, distracting: 0, other: 0 };
  const items = [];
  for (const app of (Array.isArray(apps) ? apps : [])) {
    const mins = Math.max(0, Math.round(Number(app?.minutes) || 0));
    if (mins <= 0) continue;
    const category = classifyAppUsage(app.packageName, app.appName, overrides, allowlist);
    buckets[category] += mins;
    items.push({
      packageName: String(app.packageName || ''),
      appName: String(app.appName || app.packageName || 'App'),
      minutes: mins,
      category
    });
  }
  const total = buckets.study + buckets.distracting + buckets.other;
  return { buckets, total, items };
}

/**
 * Computes Focus Efficiency % = Deep Study Time / (Deep Study + Distracting App Time).
 */
export function computeFocusEfficiencyScore(studyMinutes, distractingMinutes) {
  const study = Math.max(0, Math.round(Number(studyMinutes) || 0));
  const distracting = Math.max(0, Math.round(Number(distractingMinutes) || 0));
  const denom = study + distracting;
  if (denom <= 0) {
    return { pct: null, study, distracting, hasData: false, tier: 'emerald' };
  }
  const pct = Math.round((study / denom) * 100);
  const tier = pct >= 75 ? 'emerald' : (pct >= 50 ? 'gold' : 'crimson');
  return { pct, study, distracting, hasData: true, tier };
}

export function buildCalendarMonthGrid(year, monthIndex, heatmap = {}, dailySubjects = {}, streakDaysSet = new Set()) {
  const firstDay = new Date(year, monthIndex, 1);
  const startWeekday = firstDay.getDay();
  const daysInMonth = new Date(year, monthIndex + 1, 0).getDate();
  const todayKey = getLocalDateKey(new Date(), 0);
  const cells = [];

  for (let i = 0; i < startWeekday; i++) {
    cells.push({ empty: true });
  }
  for (let day = 1; day <= daysInMonth; day++) {
    const dt = new Date(year, monthIndex, day);
    const dateKey = getLocalDateKey(dt, 0);
    const mins = Math.max(0, Number(heatmap[dateKey]) || 0);
    const subjects = dailySubjects[dateKey] && typeof dailySubjects[dateKey] === 'object' ? dailySubjects[dateKey] : {};
    const subjectEntries = Object.entries(subjects).filter(([, m]) => Number(m) > 0).sort((a, b) => b[1] - a[1]);
    cells.push({
      empty: false,
      day,
      dateKey,
      mins,
      subjects,
      topSubject: subjectEntries[0]?.[0] || (mins > 0 ? 'General' : ''),
      subjectDots: subjectEntries.slice(0, 3).map(([name]) => getSubjectColor(name)),
      isToday: dateKey === todayKey,
      isStreakDay: mins > 0 || streakDaysSet.has(dateKey)
    });
  }
  return cells;
}

function safeJsonParse(key, fallback) {
  try {
    const val = JSON.parse(localStorage.getItem(key) || 'null');
    return val ?? fallback;
  } catch (e) {
    return fallback;
  }
}

function getCompletedTasksForDate(dateKey) {
  const todos = safeJsonParse(KEY_TODOS, []);
  if (!Array.isArray(todos)) return [];
  const todayKey = getLocalDateKey(new Date(), 0);
  return todos.filter((t) => {
    if (!t || !t.done) return false;
    if (t.completedDate) return t.completedDate === dateKey;
    return dateKey === todayKey;
  });
}

function formatMins(mins) {
  const m = Math.max(0, Math.round(Number(mins) || 0));
  if (m >= 60) {
    const h = Math.floor(m / 60);
    const rem = m % 60;
    return rem ? `${h}h ${rem}m` : `${h}h`;
  }
  return `${m}m`;
}

function initCalendarAndWellbeing() {
  if (typeof document === 'undefined') return;
  const section = document.getElementById('calendar-wellbeing-section');
  if (!section) return;

  const tabCal = document.getElementById('tab-cw-calendar');
  const tabDw = document.getElementById('tab-cw-wellbeing');
  const panelCal = document.getElementById('panel-cw-calendar');
  const panelDw = document.getElementById('panel-cw-wellbeing');
  const quickOpenBtn = document.getElementById('btn-open-calendar-wellbeing');

  const monthLabel = document.getElementById('cal-month-label');
  const monthGrid = document.getElementById('cal-month-grid');
  const prevBtn = document.getElementById('btn-cal-prev');
  const nextBtn = document.getElementById('btn-cal-next');
  const breakdownBox = document.getElementById('cal-day-breakdown');
  const selDateLabel = document.getElementById('cal-selected-date-label');
  const selStreakTag = document.getElementById('cal-selected-streak-tag');
  const selTotalMins = document.getElementById('cal-selected-total-mins');
  const selSubjects = document.getElementById('cal-selected-subjects');
  const selTasks = document.getElementById('cal-selected-tasks');
  const shareBtn = document.getElementById('btn-cal-share-receipt');

  const dwGrantBtn = document.getElementById('btn-dw-grant-usage');
  const dwRefreshBtn = document.getElementById('btn-dw-refresh');
  const dwSubtitle = document.getElementById('dw-summary-subtitle');
  const dwBarStudy = document.getElementById('dw-bar-study');
  const dwBarDistracting = document.getElementById('dw-bar-distracting');
  const dwBarOther = document.getElementById('dw-bar-other');
  const dwStudyMins = document.getElementById('dw-study-mins');
  const dwDistractingMins = document.getElementById('dw-distracting-mins');
  const dwOtherMins = document.getElementById('dw-other-mins');
  const dwAppsList = document.getElementById('dw-apps-list');
  const dwEfficiencyBadge = document.getElementById('dw-efficiency-badge');
  const headerVelocityFill = document.getElementById('streak-velocity-bar-fill');
  const cwVelocityFill = document.getElementById('cw-streak-velocity-fill');
  const cwVelocityLabel = document.getElementById('cw-streak-velocity-label');

  const renderStreakVelocity = () => {
    const heatmap = safeJsonParse(KEY_HEATMAP, {});
    const todayKey = getLocalDateKey(new Date(), 0);
    const todayMins = Math.max(0, Number(heatmap[todayKey]) || 0);
    const dailyGoalMins = parseInt(localStorage.getItem('lockedin_daily_goal') || '120', 10) || 120;
    const streakInfo = readLocalStreakState(localStorage);
    const activeDaysLast7 = countActiveDaysLast7(heatmap, new Date());
    const vel = computeStreakVelocity({
      todayMins,
      dailyGoalMins,
      streakDays: streakInfo.streak,
      activeDaysLast7
    });

    [headerVelocityFill, cwVelocityFill].forEach((el) => {
      if (!el) return;
      el.style.width = `${vel.fillPct}%`;
      el.classList.remove('tier-emerald', 'tier-gold', 'tier-crimson');
      el.classList.add(`tier-${vel.tier}`);
    });
    if (cwVelocityLabel) {
      const statusText = vel.tier === 'emerald'
        ? 'On Pace'
        : (vel.tier === 'gold' ? 'Building' : 'At Risk');
      cwVelocityLabel.textContent = `Velocity ${vel.pct}% · ${statusText}`;
      cwVelocityLabel.classList.remove('tier-emerald', 'tier-gold', 'tier-crimson');
      cwVelocityLabel.classList.add(`tier-${vel.tier}`);
    }
  };

  const now = new Date();
  let viewYear = now.getFullYear();
  let viewMonth = now.getMonth();
  let selectedDateKey = getLocalDateKey(now, 0);
  let selectedDayPayload = null;

  const switchTab = (mode) => {
    const isCal = mode === 'calendar';
    tabCal?.classList.toggle('is-active', isCal);
    tabDw?.classList.toggle('is-active', !isCal);
    tabCal?.setAttribute('aria-selected', isCal ? 'true' : 'false');
    tabDw?.setAttribute('aria-selected', isCal ? 'false' : 'true');
    panelCal?.classList.toggle('hidden', !isCal);
    panelDw?.classList.toggle('hidden', isCal);
    if (!isCal) renderWellbeing();
  };

  const renderSelectedDayBreakdown = (cell) => {
    if (!breakdownBox || !cell) return;
    selectedDateKey = cell.dateKey;
    const dt = new Date(`${cell.dateKey}T00:00:00`);
    const niceDate = cell.isToday
      ? 'Today'
      : dt.toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric' });
    if (selDateLabel) selDateLabel.textContent = niceDate;
    if (selTotalMins) selTotalMins.textContent = formatMins(cell.mins);
    if (selStreakTag) selStreakTag.classList.toggle('hidden', !cell.isStreakDay);

    const entries = Object.entries(cell.subjects || {}).filter(([, m]) => Number(m) > 0).sort((a, b) => b[1] - a[1]);
    if (!entries.length && cell.mins > 0) entries.push(['Deep Focus', cell.mins]);
    if (selSubjects) {
      selSubjects.innerHTML = entries.length
        ? entries.map(([name, m]) => `<span class="study-stamp-chip"><i class="study-stamp-dot" style="background:${getSubjectColor(name)};"></i>${name} <b>${m}m</b></span>`).join('')
        : '<span class="study-stamp-chip">No focus blocks logged yet</span>';
    }
    const doneTasks = getCompletedTasksForDate(cell.dateKey);
    if (selTasks) {
      selTasks.textContent = doneTasks.length
        ? `✓ ${doneTasks.length} task${doneTasks.length === 1 ? '' : 's'} completed`
        : 'Tasks completed: 0';
    }
    selectedDayPayload = {
      dateLabel: niceDate,
      mins: cell.mins,
      topSubject: entries[0]?.[0] || 'Deep Focus',
      tasksDone: doneTasks.length
    };
    if (shareBtn) shareBtn.disabled = cell.mins <= 0;
    breakdownBox.classList.remove('hidden');
  };

  const renderCalendar = () => {
    if (!monthGrid) return;
    const heatmap = safeJsonParse(KEY_HEATMAP, {});
    const dailySubjects = safeJsonParse(KEY_DAILY_SUBJECTS, {});
    const streakInfo = readLocalStreakState(localStorage);
    const streakDays = new Set();
    if (streakInfo.lastStudyDate) streakDays.add(streakInfo.lastStudyDate);

    if (monthLabel) {
      const titleDate = new Date(viewYear, viewMonth, 1);
      monthLabel.textContent = titleDate.toLocaleDateString('en-US', { month: 'long', year: 'numeric' });
    }

    const cells = buildCalendarMonthGrid(viewYear, viewMonth, heatmap, dailySubjects, streakDays);
    monthGrid.innerHTML = '';
    let selectedCellObj = null;

    cells.forEach((cell) => {
      if (cell.empty) {
        const spacer = document.createElement('div');
        spacer.className = 'cal-day-cell is-empty';
        monthGrid.appendChild(spacer);
        return;
      }
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'cal-day-cell';
      if (cell.isToday) btn.classList.add('is-today');
      if (cell.dateKey === selectedDateKey) {
        btn.classList.add('is-selected');
        selectedCellObj = cell;
      }
      if (cell.mins > 0) {
        btn.classList.add('has-study');
        btn.style.setProperty('--stamp-color', getSubjectColor(cell.topSubject));
      }
      const dotsHtml = cell.subjectDots.map((c) => `<i class="cal-subj-dot" style="background:${c};"></i>`).join('');
      btn.innerHTML = `
        <span class="cal-day-top">
          <span class="cal-day-num">${cell.day}</span>
          ${cell.isStreakDay ? '<span class="cal-streak-flame" aria-hidden="true">🔥</span>' : ''}
        </span>
        <span class="cal-dots-row" aria-hidden="true">${dotsHtml}</span>
      `;
      btn.setAttribute('aria-label', `${cell.dateKey}: ${cell.mins} minutes studied`);
      btn.addEventListener('click', () => {
        selectedDateKey = cell.dateKey;
        renderCalendar();
        renderSelectedDayBreakdown(cell);
      });
      monthGrid.appendChild(btn);
    });

    if (selectedCellObj) renderSelectedDayBreakdown(selectedCellObj);
  };

  const updateEfficiencyBadge = (studyMins, distractingMins) => {
    if (!dwEfficiencyBadge) return;
    const score = computeFocusEfficiencyScore(studyMins, distractingMins);
    dwEfficiencyBadge.classList.remove('tier-emerald', 'tier-gold', 'tier-crimson');
    dwEfficiencyBadge.classList.add(`tier-${score.tier}`);
    dwEfficiencyBadge.textContent = score.hasData
      ? `⚡ ${score.pct}% Focus Efficiency`
      : '⚡ —% Focus Efficiency';
  };

  const renderWellbeing = () => {
    const native = window.LockedInNative;
    const usageDate = getLocalDateKey(new Date(), 0);
    if (!cachedUsageSnapshot?.granted || usageDate !== cachedUsageDate || Date.now() - cachedUsageAt >= 45000) {
      cachedUsageSnapshot = native?.getDailyUsageStats ? native.getDailyUsageStats(1) : null;
      cachedUsageAt = Date.now();
      cachedUsageDate = usageDate;
    }
    const stats = cachedUsageSnapshot;
    const isNative = !!(native?.isNativeShell?.());
    const heatmap = safeJsonParse(KEY_HEATMAP, {});
    const todayLoggedMins = Math.max(0, Number(heatmap[getLocalDateKey(new Date(), 0)]) || 0);

    if (!stats || !stats.granted) {
      updateEfficiencyBadge(todayLoggedMins, 0);
      if (dwGrantBtn) dwGrantBtn.classList.toggle('hidden', !isNative);
      if (dwSubtitle) {
        dwSubtitle.textContent = isNative
          ? 'Grant Usage Access to see real-time app screen time'
          : 'Install the Android APK for live UsageStatsManager tracking';
      }
      if (dwBarStudy) dwBarStudy.style.width = '0%';
      if (dwBarDistracting) dwBarDistracting.style.width = '0%';
      if (dwBarOther) dwBarOther.style.width = '0%';
      if (dwStudyMins) dwStudyMins.textContent = formatMins(todayLoggedMins);
      if (dwDistractingMins) dwDistractingMins.textContent = '0m';
      if (dwOtherMins) dwOtherMins.textContent = '0m';
      if (dwAppsList) {
        dwAppsList.innerHTML = `<div class="dw-empty-state">${
          isNative
            ? 'Tap <b>Grant Access</b> above to enable Android Usage Access and track Productive vs. Distracting apps.'
            : 'Phone app usage tracking uses Android <code>UsageStatsManager</code> inside the LOCKED-IN APK.'
        }</div>`;
      }
      return;
    }

    if (dwGrantBtn) dwGrantBtn.classList.add('hidden');
    const overrides = native.getUsageCategoryOverrides ? native.getUsageCategoryOverrides() : {};
    const allowlist = native.getAllowlist ? native.getAllowlist() : [];
    const { buckets, total, items } = summarizeUsageBuckets(stats.apps || [], overrides, allowlist);
    const deepStudyMins = Math.max(buckets.study, todayLoggedMins);
    updateEfficiencyBadge(deepStudyMins, buckets.distracting);

    const studyPct = total ? Math.round((buckets.study / total) * 100) : 0;
    const distPct = total ? Math.round((buckets.distracting / total) * 100) : 0;
    const otherPct = Math.max(0, 100 - studyPct - distPct);

    if (dwSubtitle) dwSubtitle.textContent = `Total today: ${formatMins(total)} · ${studyPct}% productive`;
    if (dwBarStudy) dwBarStudy.style.width = `${studyPct}%`;
    if (dwBarDistracting) dwBarDistracting.style.width = `${distPct}%`;
    if (dwBarOther) dwBarOther.style.width = `${otherPct}%`;
    if (dwStudyMins) dwStudyMins.textContent = formatMins(buckets.study);
    if (dwDistractingMins) dwDistractingMins.textContent = formatMins(buckets.distracting);
    if (dwOtherMins) dwOtherMins.textContent = formatMins(buckets.other);

    if (!dwAppsList) return;
    if (!items.length) {
      dwAppsList.innerHTML = '<div class="dw-empty-state">No app foreground activity recorded yet today.</div>';
      return;
    }

    dwAppsList.innerHTML = '';
    items.slice(0, 12).forEach((item) => {
      const row = document.createElement('div');
      row.className = 'dw-app-row';
      const initial = (item.appName || 'A').charAt(0).toUpperCase();
      const isStudy = item.category === 'study';
      const isOwn = item.packageName === native.OWN_PACKAGE;
      const catLabel = isStudy ? 'Productive Study' : (item.category === 'distracting' ? 'Distracting' : 'Other');
      const toggleLabel = isStudy ? 'Block App' : 'Mark as Study App';

      row.innerHTML = `
        <div class="dw-app-left">
          <span class="dw-app-avatar cat-${item.category}">${initial}</span>
          <div class="dw-app-meta">
            <span class="dw-app-name"></span>
            <span class="dw-app-cat">${catLabel}</span>
          </div>
        </div>
        <div class="dw-app-right">
          <span class="dw-app-mins">${formatMins(item.minutes)}</span>
          ${isOwn ? '' : `<button type="button" class="mod-btn dw-toggle-btn">${toggleLabel}</button>`}
        </div>
      `;
      row.querySelector('.dw-app-name').textContent = item.appName;
      const toggleBtn = row.querySelector('.dw-toggle-btn');
      if (toggleBtn) {
        toggleBtn.addEventListener('click', () => {
          const curAllow = new Set(native.getAllowlist());
          if (isStudy) {
            native.setUsageCategoryOverride?.(item.packageName, 'distracting');
            curAllow.delete(item.packageName);
            native.setAllowlist?.(Array.from(curAllow));
            window.showToast?.(`🚫 ${item.appName} marked distracting & blocked during focus`);
          } else {
            native.setUsageCategoryOverride?.(item.packageName, 'study');
            curAllow.add(item.packageName);
            native.setAllowlist?.(Array.from(curAllow));
            window.showToast?.(`✅ ${item.appName} marked as Study App`);
          }
          renderWellbeing();
        });
      }
      dwAppsList.appendChild(row);
    });
  };

  tabCal?.addEventListener('click', () => switchTab('calendar'));
  tabDw?.addEventListener('click', () => switchTab('wellbeing'));

  prevBtn?.addEventListener('click', () => {
    viewMonth -= 1;
    if (viewMonth < 0) { viewMonth = 11; viewYear -= 1; }
    renderCalendar();
  });
  nextBtn?.addEventListener('click', () => {
    viewMonth += 1;
    if (viewMonth > 11) { viewMonth = 0; viewYear += 1; }
    renderCalendar();
  });

  shareBtn?.addEventListener('click', () => {
    if (!selectedDayPayload || selectedDayPayload.mins <= 0 || typeof window.showSessionRecap !== 'function') return;
    const nameVal = (document.getElementById('input-display-name')?.value || localStorage.getItem('lockedin_display_name') || 'Scholar').trim();
    window.showSessionRecap({
      name: nameVal,
      goal: selectedDayPayload.topSubject || 'Deep Focus',
      cleanMinutes: selectedDayPayload.mins,
      pomodoros: Math.max(1, Math.round(selectedDayPayload.mins / 25)),
      tasksDone: selectedDayPayload.tasksDone || 0,
      coins: selectedDayPayload.mins,
      streak: readLocalStreakState(localStorage).streak,
      fromTimerCompletion: false
    });
  });

  dwGrantBtn?.addEventListener('click', () => {
    if (!window.LockedInNative?.openNativeSystemSettings?.('usage')) {
      window.LockedInNative?.openAndroidPermissions?.('usage');
    }
  });
  dwRefreshBtn?.addEventListener('click', renderWellbeing);

  quickOpenBtn?.addEventListener('click', () => {
    document.querySelectorAll('.modal-overlay').forEach((m) => m.classList.add('hidden'));
    window.switchLobbyNavTab?.('calendar');
    switchTab('calendar');
    section.scrollIntoView({ behavior: 'smooth', block: 'start' });
  });

  window.addEventListener('lockedin:native-sync', () => {
    renderStreakVelocity();
    if (!panelDw?.classList.contains('hidden')) renderWellbeing();
  });
  window.addEventListener('lockedin:focus-logged', () => {
    renderCalendar();
    renderStreakVelocity();
    if (!panelDw?.classList.contains('hidden')) renderWellbeing();
  });

  renderCalendar();
  renderStreakVelocity();
}

if (typeof document !== 'undefined') {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCalendarAndWellbeing);
  } else {
    initCalendarAndWellbeing();
  }
}
