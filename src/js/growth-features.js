/**
 * growth-features.js
 * Implements:
 * 1. Daily Study Heatmap (84-day GitHub-style grid) + Streak Freeze
 * 2. Exam Countdown & Daily Focus Target Widget
 * 3. 1v1 Accountability Focus Duels (Coin Wagers)
 * 4. Smart AI Study Coach (Gemini 3.8 Flash Session Recap & Quiz)
 * 5. Referral & Invite Coin Rewards (?ref=CODE)
 */

import { getLocalDateKey, groupSubjectMinutes } from './streak-utils.js';

(function () {
  const KEY_HEATMAP = 'lockedin_daily_heatmap';
  const KEY_DAILY_SUBJECTS = 'lockedin_daily_subjects';
  const KEY_EXAM = 'lockedin_exam_target';
  const KEY_FREEZES = 'lockedin_streak_freezes';
  const KEY_DUEL = 'lockedin_active_duel';
  const KEY_REF_CLAIMED = 'lockedin_ref_claimed';
  const KEY_DAILY_QUESTS = 'lockedin_daily_quests';
  const KEY_SESSION_LOG = 'lockedin_session_log';

  const SUBJECT_STAMP_COLORS = {
    Physics: '#38bdf8',
    Chemistry: '#10b981',
    Mathematics: '#f59e0b',
    'IP / Coding': '#a855f7',
    English: '#ec4899',
    General: '#22c55e'
  };

  function getSubjectStampColor(subj) {
    const s = String(subj || '').trim();
    if (SUBJECT_STAMP_COLORS[s]) return SUBJECT_STAMP_COLORS[s];
    const lower = s.toLowerCase();
    if (lower.includes('phys')) return '#38bdf8';
    if (lower.includes('chem')) return '#10b981';
    if (lower.includes('math')) return '#f59e0b';
    if (lower.includes('cod') || lower.includes('ip')) return '#a855f7';
    if (lower.includes('eng')) return '#ec4899';
    return '#22c55e';
  }

  function getDailySubjects() {
    try {
      const parsed = JSON.parse(localStorage.getItem(KEY_DAILY_SUBJECTS) || '{}');
      return parsed && typeof parsed === 'object' ? parsed : {};
    } catch (e) {
      return {};
    }
  }

  function saveDailySubjects(map) {
    try {
      localStorage.setItem(KEY_DAILY_SUBJECTS, JSON.stringify(map));
    } catch (e) {}
  }

  let activeStampData = null;

  function openStudyStampPopover(dateLabel, mins, subjectsObj) {
    const popover = document.getElementById('study-stamp-popover');
    if (!popover) return;
    const dateEl = document.getElementById('study-stamp-date');
    const totalEl = document.getElementById('study-stamp-total');
    const subjEl = document.getElementById('study-stamp-subjects');

    const entries = Object.entries(subjectsObj || {}).filter(([, m]) => Number(m) > 0);
    if (!entries.length && mins > 0) {
      entries.push(['Deep Focus', mins]);
    }
    entries.sort((a, b) => b[1] - a[1]);

    if (dateEl) dateEl.textContent = dateLabel;
    if (totalEl) totalEl.textContent = `${mins}m`;
    if (subjEl) {
      subjEl.innerHTML = entries.map(([name, m]) => {
        const color = getSubjectStampColor(name);
        return `<span class="study-stamp-chip"><i class="study-stamp-dot" style="background:${color};"></i>${name} <b>${m}m</b></span>`;
      }).join('');
    }
    activeStampData = {
      dateLabel,
      mins,
      topSubject: entries[0] ? entries[0][0] : 'Deep Focus'
    };
    popover.classList.remove('hidden');
  }

  function getTodayKey(offsetDays = 0) {
    return getLocalDateKey(new Date(), offsetDays);
  }

  function getHeatmap() {
    try {
      return JSON.parse(localStorage.getItem(KEY_HEATMAP) || '{}');
    } catch (e) {
      return {};
    }
  }

  function saveHeatmap(map) {
    try {
      localStorage.setItem(KEY_HEATMAP, JSON.stringify(map));
    } catch (e) {}
  }

  function getExamConfig() {
    try {
      const saved = JSON.parse(localStorage.getItem(KEY_EXAM) || 'null');
      if (saved && saved.name) return saved;
    } catch (e) {}
    const defaultDate = new Date();
    defaultDate.setDate(defaultDate.getDate() + 45);
    return {
      name: 'Study Goal',
      date: defaultDate.toISOString().slice(0, 10),
      dailyGoalMins: 120
    };
  }

  function saveExamConfig(cfg) {
    try {
      localStorage.setItem(KEY_EXAM, JSON.stringify(cfg));
    } catch (e) {}
  }

  function getFreezeCount() {
    return Math.max(0, parseInt(localStorage.getItem(KEY_FREEZES) || '0', 10) || 0);
  }

  function setFreezeCount(n) {
    localStorage.setItem(KEY_FREEZES, String(Math.max(0, n)));
  }

  function getCoins() {
    if (window.Leaderboard && typeof window.Leaderboard.coins === 'number') {
      return window.Leaderboard.coins;
    }
    return parseInt(localStorage.getItem('lockedin_coins') || '50', 10) || 0;
  }

  function addCoins(delta) {
    if (window.Leaderboard) {
      window.Leaderboard.coins = Math.max(0, (window.Leaderboard.coins || 0) + delta);
      if (window.Leaderboard.saveLocalState) window.Leaderboard.saveLocalState();
      if (window.Leaderboard.renderHUD) window.Leaderboard.renderHUD();
      if (window.FirebaseSync && window.FirebaseSync.saveUserEconomy) {
        window.FirebaseSync.saveUserEconomy(window.Leaderboard.getEconomyState());
      }
    } else {
      const next = Math.max(0, getCoins() + delta);
      localStorage.setItem('lockedin_coins', String(next));
    }
  }

  function toast(msg) {
    if (window.showToast) window.showToast(msg, 3500);
    else if (window.StudyTimer && window.StudyTimer.showToast) window.StudyTimer.showToast(msg);
  }

  function renderExamAndHeatmap() {
    const cfg = getExamConfig();
    const map = getHeatmap();
    const todayMins = map[getTodayKey(0)] || 0;
    const goal = Math.max(15, parseInt(cfg.dailyGoalMins, 10) || 120);
    const pct = Math.min(100, Math.round((todayMins / goal) * 100));

    const targetMs = new Date(cfg.date + 'T00:00:00').getTime();
    const daysLeft = Math.max(0, Math.ceil((targetMs - Date.now()) / 86400000));

    const titleEl = document.getElementById('growth-exam-title');
    const daysEl = document.getElementById('growth-exam-days');
    const progTextEl = document.getElementById('growth-daily-text');
    const progFillEl = document.getElementById('growth-daily-fill');
    const freezeEl = document.getElementById('growth-freeze-count');

    if (titleEl) titleEl.innerHTML = `${window.iconSvg ? window.iconSvg('target') : ''} ${cfg.name}`;
    if (daysEl) daysEl.textContent = daysLeft === 0 ? 'Today!' : `${daysLeft}d left`;
    if (progTextEl) progTextEl.textContent = `${todayMins}m / ${goal}m today (${pct}%)`;
    if (progFillEl) progFillEl.style.width = `${pct}%`;
    if (freezeEl) freezeEl.innerHTML = `${getFreezeCount()} ${window.iconSvg ? window.iconSvg('snowflake') : ''}`;

    const grid = document.getElementById('growth-heatmap-grid');
    if (grid) {
      grid.innerHTML = '';
      const dailySubjMap = getDailySubjects();
      // 30-day Study Stamps Calendar
      for (let i = 29; i >= 0; i--) {
        const key = getTodayKey(i);
        const mins = map[key] || 0;
        const daySubjects = dailySubjMap[key] || {};
        const d = new Date(Date.now() - i * 86400000);
        const niceDate = i === 0 ? 'Today' : d.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
        const label = `${niceDate}: ${mins}m focused`;
        const cell = document.createElement('button');
        cell.type = 'button';
        cell.className = 'heatmap-cell';
        if (i === 0) cell.classList.add('is-today');
        if (mins >= 120) cell.classList.add('lvl-4');
        else if (mins >= 60) cell.classList.add('lvl-3');
        else if (mins >= 25) cell.classList.add('lvl-2');
        else if (mins > 0) cell.classList.add('lvl-1');
        if (mins > 0) {
          const topEntry = Object.entries(daySubjects).sort((a, b) => b[1] - a[1])[0];
          const stampColor = getSubjectStampColor(topEntry ? topEntry[0] : 'General');
          cell.classList.add('has-stamp');
          cell.style.setProperty('--stamp-color', stampColor);
        }
        cell.title = label;
        cell.setAttribute('aria-label', label);
        cell.addEventListener('click', () => {
          if (mins > 0) {
            openStudyStampPopover(niceDate, mins, daySubjects);
          } else {
            document.getElementById('study-stamp-popover')?.classList.add('hidden');
            if (window.showToast) window.showToast(`${niceDate}: No sessions yet`, 1800);
          }
        });
        grid.appendChild(cell);
      }
    }

    const closeStampBtn = document.getElementById('btn-close-study-stamp');
    if (closeStampBtn && !closeStampBtn.dataset.bound) {
      closeStampBtn.dataset.bound = '1';
      closeStampBtn.addEventListener('click', () => {
        document.getElementById('study-stamp-popover')?.classList.add('hidden');
      });
    }
    const shareStampBtn = document.getElementById('btn-share-stamp-receipt');
    if (shareStampBtn && !shareStampBtn.dataset.bound) {
      shareStampBtn.dataset.bound = '1';
      shareStampBtn.addEventListener('click', () => {
        if (!activeStampData || typeof window.showSessionRecap !== 'function') return;
        const nameVal = (document.getElementById('input-display-name')?.value || localStorage.getItem('lockedin_display_name') || 'Scholar').trim();
        window.showSessionRecap({
          name: nameVal,
          goal: activeStampData.topSubject || 'Deep Focus',
          cleanMinutes: activeStampData.mins,
          pomodoros: Math.max(1, Math.round(activeStampData.mins / 25)),
          tasksDone: 0,
          coins: activeStampData.mins,
          streak: window.GrowthFeatures?.getCurrentStreak ? window.GrowthFeatures.getCurrentStreak() : 1,
          fromTimerCompletion: false
        });
      });
    }
    renderHomeSubjectBalance();
  }

  const SUBJECT_COLORS = ['#38bdf8', '#10b981', '#f59e0b', '#a855f7'];
  function renderHomeSubjectBalance() {
    const box = document.getElementById('home-subject-balance');
    if (!box) return;
    let subjMap = {};
    try {
      subjMap = JSON.parse(localStorage.getItem('lockedin_subject_minutes') || '{}');
    } catch (e) {}
    const buckets = groupSubjectMinutes(subjMap);
    const entries = Object.entries(buckets);
    const total = entries.reduce((sum, [, mins]) => sum + mins, 0);
    const circumference = 238.76;
    let offset = 0;
    const arcs = entries.map(([name, mins], idx) => {
      const length = total ? circumference * mins / total : 0;
      const dash = total ? `${length} ${circumference - length}` : '0 238.76';
      const arc = `<circle class="subject-donut-arc" cx="50" cy="50" r="38" fill="none" stroke="${SUBJECT_COLORS[idx]}" stroke-width="10" stroke-dasharray="${dash}" stroke-dashoffset="${-offset}"/>`;
      offset += length;
      return arc;
    }).join('');
    const labels = entries.map(([name, mins], idx) => {
      const pct = total ? Math.round((mins / total) * 100) : 0;
      return `<span class="subject-balance-item"><i style="background:${SUBJECT_COLORS[idx]};"></i>${name} <b>${total ? `${pct}%` : '—'}</b></span>`;
    }).join('');
    box.innerHTML = `<div class="subject-balance-content"><div class="subject-donut-wrap"><svg class="subject-donut" viewBox="0 0 100 100" role="img" aria-label="Subject balance: ${total ? `${total} minutes focused` : 'ready for your first focus block'}"><circle class="subject-donut-track" cx="50" cy="50" r="38" fill="none" stroke-width="10"/>${arcs}</svg><span class="subject-donut-center"><b>${total || '0'}</b><small>mins</small></span></div><div class="subject-balance-copy"><strong>Subject Balance</strong><span>${total ? `${total} focused minutes` : 'Your first block starts your ring'}</span><div class="subject-balance-legend">${labels}</div></div></div>`;
  }

  function renderDuelUI() {
    const statusBox = document.getElementById('duel-active-box');
    const setupBox = document.getElementById('duel-setup-box');
    const wagerLabel = document.getElementById('duel-active-wager');
    const strikeLabel = document.getElementById('duel-strike-status');
    let duel = null;
    try {
      duel = JSON.parse(localStorage.getItem(KEY_DUEL) || 'null');
    } catch (e) {}

    const isActive = Boolean(duel && duel.wager > 0);
    document.querySelectorAll('.btn-start-duel').forEach((btn) => {
      btn.disabled = isActive;
      btn.style.opacity = isActive ? '0.45' : '';
      btn.style.pointerEvents = isActive ? 'none' : '';
    });

    if (isActive) {
      if (statusBox) statusBox.classList.remove('hidden');
      if (setupBox) setupBox.classList.add('hidden');
      if (wagerLabel) wagerLabel.textContent = `Active Duel: ${duel.wager} Coins Wagered • Win ${duel.wager * 2} Coins`;
      const strikes = window.StudyTimer ? (window.StudyTimer.triggersInCurrentBlock || 0) : (duel.strikes || 0);
      if (strikeLabel) {
        strikeLabel.textContent = strikes === 0
          ? '0 Tab Guard Strikes — Clean Streak'
          : `${strikes} Tab Guard Strike${strikes === 1 ? '' : 's'} Recorded`;
      }
    } else {
      if (statusBox) statusBox.classList.add('hidden');
      if (setupBox) setupBox.classList.remove('hidden');
    }
  }

  function getDailyQuestState() {
    const today = getLocalDateKey();
    try {
      const saved = JSON.parse(localStorage.getItem(KEY_DAILY_QUESTS) || 'null');
      if (saved && saved.date === today) return saved;
    } catch (e) {}
    return {
      date: today,
      sessions: 0,
      tasks: 0,
      cleanBlocks: 0,
      claimed: {}
    };
  }

  function saveDailyQuestState(state) {
    try {
      localStorage.setItem(KEY_DAILY_QUESTS, JSON.stringify(state));
    } catch (e) {}
  }

  function renderDailyQuests() {
    const listEl = document.getElementById('daily-quests-list');
    const summaryEl = document.getElementById('daily-quests-summary');
    if (!listEl) return;

    const st = getDailyQuestState();
    const quests = [
      { id: 'first_spark', title: 'First Spark', desc: 'Complete 1 focus session', progress: Math.min(1, st.sessions), target: 1, reward: 15 },
      { id: 'task_finisher', title: 'Task Finisher', desc: 'Check off 2 study tasks', progress: Math.min(2, st.tasks), target: 2, reward: 15 },
      { id: 'clean_streak', title: 'Clean Streak', desc: 'Finish a block or Duel with 0 distractions', progress: Math.min(1, st.cleanBlocks), target: 1, reward: 25 }
    ];

    const claimedCount = quests.filter(q => st.claimed[q.id]).length;
    if (summaryEl) summaryEl.textContent = `${claimedCount} / 3`;

    let questProgress = document.getElementById('daily-quest-progress-pills');
    if (!questProgress) {
      questProgress = document.createElement('div');
      questProgress.id = 'daily-quest-progress-pills';
      questProgress.className = 'daily-quest-progress-pills';
      listEl.parentElement?.insertBefore(questProgress, listEl);
    }
    questProgress.innerHTML = quests.map((q, idx) => {
      const ratio = Math.min(100, Math.round((q.progress / q.target) * 100));
      return `<button type="button" class="quest-progress-pill quest-progress-${idx}${q.progress >= q.target ? ' is-complete' : ''}" aria-label="${q.title}: ${q.progress} of ${q.target}; open quest" data-quest="${q.id}"><span><i style="width:${ratio}%"></i></span><small>${q.title}</small></button>`;
    }).join('');
    questProgress.querySelectorAll('.quest-progress-pill').forEach((pill) => pill.addEventListener('click', () => {
      const row = listEl.querySelectorAll('.daily-quest-row')[quests.findIndex(q => q.id === pill.dataset.quest)];
      row?.click();
    }));

    listEl.innerHTML = '';
    quests.forEach((q) => {
      const isDone = q.progress >= q.target;
      const isClaimed = Boolean(st.claimed[q.id]);
      const row = document.createElement('div');
      row.className = `daily-quest-row${isDone ? ' is-ready' : ''}${isClaimed ? ' is-claimed' : ''}`;
      row.innerHTML = `
        <div class="daily-quest-info">
          <div class="daily-quest-title">${q.title} <span class="daily-quest-progress">(${q.progress}/${q.target})</span></div>
          <div class="daily-quest-desc">${q.desc}</div>
        </div>
        <button type="button" class="daily-quest-btn${isClaimed ? ' claimed' : (isDone ? ' claimable' : '')}" ${(!isDone || isClaimed) ? 'disabled' : ''}>
          ${isClaimed ? 'Claimed ✓' : (isDone ? `Claim +${q.reward}c` : `+${q.reward}c`)}
        </button>
      `;
      const btn = row.querySelector('.daily-quest-btn');
      if (btn && isDone && !isClaimed) {
        btn.addEventListener('click', (e) => {
          e.stopPropagation();
          const latest = getDailyQuestState();
          if (latest.claimed[q.id]) return;
          latest.claimed[q.id] = true;
          saveDailyQuestState(latest);
          addCoins(q.reward);
          try { navigator.vibrate?.(18); } catch (err) {}
          toast(`🎯 Quest "${q.title}" claimed! +${q.reward} Coins`);
          renderDailyQuests();
        });
      }
      if (!isDone) {
        row.classList.add('is-tappable');
        row.setAttribute('role', 'button');
        row.setAttribute('tabindex', '0');
        const handleQuestTap = async () => {
          if (q.id === 'first_spark') {
            document.getElementById('btn-quick-start-focus')?.click();
            return;
          }
          const inRoom = !document.getElementById('study-room-view')?.classList.contains('hidden');
          if (!inRoom) {
            document.getElementById('btn-quick-start-focus')?.click();
          }
          setTimeout(() => {
            document.getElementById('dock-room-btn')?.click();
            const targetTab = q.id === 'task_finisher' ? 'todo' : 'duel';
            document.querySelector(`.drawer-tab-btn[data-tab="${targetTab}"]`)?.click();
          }, inRoom ? 0 : 450);
        };
        row.addEventListener('click', handleQuestTap);
        row.addEventListener('keydown', (e) => {
          if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault();
            handleQuestTap();
          }
        });
      }
      listEl.appendChild(row);
    });
  }

  function getOrCreateMyRefCode() {
    let code = '';
    try { code = localStorage.getItem('lockedin_my_ref_code') || ''; } catch (e) {}
    if (!code) {
      const prefix = ((localStorage.getItem('lockedin_display_name') || 'SCHOLAR').replace(/[^a-zA-Z0-9]/g, '').toUpperCase() || 'SCH').slice(0, 4);
      const rand = Math.random().toString(36).slice(2, 6).toUpperCase();
      code = `${prefix}-${rand}`;
      try { localStorage.setItem('lockedin_my_ref_code', code); } catch (e) {}
    }
    return code;
  }

  async function checkReferralOnLoad() {
    try {
      const myCode = getOrCreateMyRefCode();
      const params = new URLSearchParams(window.location.search);
      const ref = (params.get('ref') || '').trim().toUpperCase();
      const myName = (localStorage.getItem('lockedin_display_name') || '').trim().toUpperCase();
      if (ref && !localStorage.getItem(KEY_REF_CLAIMED) && ref !== myCode && ref !== myName) {
        localStorage.setItem(KEY_REF_CLAIMED, ref);
        setTimeout(async () => {
          addCoins(50);
          toast(`🎁 Referral bonus! +50 🪙 Coins awarded via ${ref}'s invite!`);
          if (window.FirebaseSync?.db && window.firebase) {
            try {
              await window.FirebaseSync.db.collection('referrals').doc(ref).set({
                code: ref,
                signups: window.firebase.firestore.FieldValue.increment(1),
                pendingBonus: window.firebase.firestore.FieldValue.increment(50),
                updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
              }, { merge: true });
            } catch (e) {}
          }
        }, 1200);
      }

      // Award referrer any pending coins accumulated in Firestore
      if (window.FirebaseSync?.db) {
        try {
          const docRef = window.FirebaseSync.db.collection('referrals').doc(myCode);
          const snap = await docRef.get();
          const data = snap.exists ? snap.data() : null;
          if (data && (data.pendingBonus || 0) > 0) {
            const reward = parseInt(data.pendingBonus, 10) || 0;
            if (reward > 0) {
              await docRef.set({ pendingBonus: 0, totalClaimed: window.firebase.firestore.FieldValue.increment(reward) }, { merge: true });
              addCoins(reward);
              toast(`🎉 Your invite brought a study buddy! +${reward} 🪙 Bonus credited!`, 4200);
            }
          }
        } catch (e) {}
      }
    } catch (e) {}
  }

  function launchConfettiBurst() {
    const colors = ['#30d158', '#38bdf8', '#f59e0b', '#a855f7', '#ff453a'];
    for (let i = 0; i < 36; i++) {
      const el = document.createElement('div');
      el.className = 'confetti-piece';
      el.style.left = `${Math.random() * 100}vw`;
      el.style.background = colors[i % colors.length];
      el.style.animationDelay = `${(Math.random() * 0.45).toFixed(2)}s`;
      document.body.appendChild(el);
      setTimeout(() => el.remove(), 3000);
    }
  }

  const GrowthFeatures = {
    init() {
      renderExamAndHeatmap();
      renderDailyQuests();
      renderDuelUI();
      checkReferralOnLoad();

      // Edit Exam Target
      const editBtn = document.getElementById('btn-edit-exam-target');
      const editorBox = document.getElementById('growth-exam-editor');
      const saveExamBtn = document.getElementById('btn-save-exam-target');
      if (editBtn && editorBox) {
        editBtn.addEventListener('click', () => {
          const cfg = getExamConfig();
          const n = document.getElementById('input-exam-name');
          const d = document.getElementById('input-exam-date');
          const g = document.getElementById('input-exam-goal');
          if (n) n.value = cfg.name;
          if (d) d.value = cfg.date;
          if (g) g.value = cfg.dailyGoalMins;
          editorBox.classList.toggle('hidden');
        });
      }
      if (saveExamBtn) {
        saveExamBtn.addEventListener('click', () => {
          const name = (document.getElementById('input-exam-name')?.value || 'Study Goal').trim().slice(0, 28);
          const date = document.getElementById('input-exam-date')?.value || getTodayKey(-30);
          const dailyGoalMins = Math.max(15, Math.min(720, parseInt(document.getElementById('input-exam-goal')?.value || '120', 10) || 120));
          saveExamConfig({ name, date, dailyGoalMins });
          if (editorBox) editorBox.classList.add('hidden');
          renderExamAndHeatmap();
          toast(`🎯 Updated goal: ${name} (${dailyGoalMins}m/day)`);
        });
      }

      // Buy Streak Freeze (100c)
      const buyFreezeBtn = document.getElementById('btn-buy-streak-freeze');
      if (buyFreezeBtn) {
        buyFreezeBtn.addEventListener('click', () => {
          if (getCoins() < 100) {
            toast('⚠️ Need 100 🪙 Coins for a Streak Freeze!');
            return;
          }
          addCoins(-100);
          setFreezeCount(getFreezeCount() + 1);
          renderExamAndHeatmap();
          toast('❄️ Streak Freeze equipped! Protects 1 missed day.');
        });
      }

      // Copy Unique Referral Link (+50c for both referrer & referee)
      const refBtn = document.getElementById('btn-copy-referral-link');
      if (refBtn) {
        refBtn.addEventListener('click', () => {
          const code = getOrCreateMyRefCode();
          const url = `${window.location.origin}${window.location.pathname}?ref=${encodeURIComponent(code)}`;
          if (window.FirebaseSync?.db && window.firebase) {
            window.FirebaseSync.db.collection('referrals').doc(code).set({
              code,
              ownerName: (localStorage.getItem('lockedin_display_name') || 'Scholar').slice(0, 28),
              clicks: window.firebase.firestore.FieldValue.increment(1)
            }, { merge: true }).catch(() => {});
          }
          navigator.clipboard?.writeText(url).then(() => {
            toast('🎁 Referral link copied! Both you & your friend get +50 🪙.');
          }).catch(() => {
            toast(`🎁 Share link: ?ref=${code}`);
          });
        });
      }

      // Focus Duel Wager Buttons
      document.querySelectorAll('.btn-start-duel').forEach(btn => {
        btn.addEventListener('click', () => {
          const wager = parseInt(btn.getAttribute('data-wager') || '25', 10);
          if (getCoins() < wager) {
            toast(`⚠️ You need ${wager} 🪙 Coins to start this duel.`);
            return;
          }
          addCoins(-wager);
          localStorage.setItem(KEY_DUEL, JSON.stringify({ wager, startedAt: Date.now() }));
          renderDuelUI();
          // Broadcast challenge in Room Chat if available
          const chatInput = document.getElementById('room-chat-input');
          const sendBtn = document.getElementById('btn-send-room-chat');
          if (chatInput && sendBtn) {
            chatInput.value = `⚔️ I wagered ${wager} 🪙 to finish this Pomodoro with 0 distractions! Who's joining?`;
            sendBtn.click();
          }
          toast(`⚔️ ${wager} 🪙 Duel Active! Finish this Pomodoro clean to win ${wager * 2} 🪙!`);
        });
      });

      const cancelDuelBtn = document.getElementById('btn-forfeit-duel');
      if (cancelDuelBtn) {
        cancelDuelBtn.addEventListener('click', () => {
          localStorage.removeItem(KEY_DUEL);
          renderDuelUI();
          toast('🏳️ Duel forfeited.');
        });
      }

      // Smart AI Study Coach (Gemini 3.8 Flash Session Recap & Quiz)
      const coachBtn = document.getElementById('btn-ai-session-coach');
      if (coachBtn) {
        coachBtn.addEventListener('click', () => {
          const goal = document.getElementById('input-subject-goal')?.value || document.getElementById('local-subject-goal')?.textContent || 'General Study';
          const todoEls = Array.from(document.querySelectorAll('#todo-list li'));
          const tasks = todoEls.slice(0, 8).map(li => li.textContent.replace(/[✕✓]/g, '').trim()).filter(Boolean);
          const promptEl = document.getElementById('ai-tutor-question');
          if (promptEl) {
            promptEl.value = `Summarize my study topic "${goal}" into 3 ultra-crisp revision bullets, then give me 2 quick active-recall quiz questions (with answers hidden at the bottom).${tasks.length ? '\n\nMy tasks:\n- ' + tasks.join('\n- ') : ''}`;
          }
          document.getElementById('btn-ask-gemini')?.click();
        });
      }
    },

    onFocusComplete(minutes, isClean) {
      const mins = Math.max(1, parseInt(minutes, 10) || 25);
      const map = getHeatmap();
      const today = getTodayKey(0);
      map[today] = (map[today] || 0) + mins;
      saveHeatmap(map);
      renderExamAndHeatmap();

      // Track Analytics metrics (subject breakdown, productive hour, completed pomodoros, streak milestones)
      try {
        const activeSubj = (
          localStorage.getItem('lockedin_active_subject') ||
          document.getElementById('desk-subject-select')?.value ||
          document.getElementById('quick-start-subject-select')?.value ||
          document.getElementById('input-subject-goal')?.value ||
          'General'
        ).trim().slice(0, 28) || 'General';
        const subjMap = JSON.parse(localStorage.getItem('lockedin_subject_minutes') || '{}');
        subjMap[activeSubj] = (subjMap[activeSubj] || 0) + mins;
        localStorage.setItem('lockedin_subject_minutes', JSON.stringify(subjMap));

        const dailySubjMap = getDailySubjects();
        if (!dailySubjMap[today] || typeof dailySubjMap[today] !== 'object') dailySubjMap[today] = {};
        dailySubjMap[today][activeSubj] = (dailySubjMap[today][activeSubj] || 0) + mins;
        saveDailySubjects(dailySubjMap);
        renderExamAndHeatmap();
        renderHomeSubjectBalance();
        if (window.Leaderboard?.currentUser) {
          window.Leaderboard.currentUser.subjectMinutes = subjMap;
          if (window.FirebaseSync?.saveUserEconomy && window.Leaderboard.getEconomyState) {
            window.FirebaseSync.saveUserEconomy(window.Leaderboard.getEconomyState());
          }
        }

        const hr = new Date().getHours();
        const hrMap = JSON.parse(localStorage.getItem('lockedin_hour_buckets') || '{}');
        hrMap[hr] = (hrMap[hr] || 0) + mins;
        localStorage.setItem('lockedin_hour_buckets', JSON.stringify(hrMap));

        const endMs = Date.now();
        const startMs = endMs - (mins * 60000);
        const sessionLog = JSON.parse(localStorage.getItem(KEY_SESSION_LOG) || '[]');
        const nextLog = Array.isArray(sessionLog) ? sessionLog : [];
        nextLog.push({
          date: today,
          startMs,
          endMs,
          minutes: mins,
          subject: activeSubj
        });
        localStorage.setItem(KEY_SESSION_LOG, JSON.stringify(nextLog.slice(-200)));
        if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function') {
          window.dispatchEvent(new CustomEvent('lockedin:focus-logged', {
            detail: { date: today, minutes: mins, subject: activeSubj }
          }));
        }

        const pomoStats = JSON.parse(localStorage.getItem('lockedin_pomo_stats') || '{"started":0,"completed":0}');
        pomoStats.completed = (pomoStats.completed || 0) + 1;
        pomoStats.started = Math.max(pomoStats.completed, pomoStats.started || 0);
        localStorage.setItem('lockedin_pomo_stats', JSON.stringify(pomoStats));

        // Compute consecutive daily streak + celebrate 7 / 30 / 100 milestones
        let streak = 0;
        for (let i = 0; i < 365; i++) {
          if ((map[getTodayKey(i)] || 0) > 0) streak++;
          else break;
        }
        const bestStreak = Math.max(streak, parseInt(localStorage.getItem('lockedin_best_streak') || '0', 10) || 0);
        localStorage.setItem('lockedin_best_streak', String(bestStreak));
        const milestones = JSON.parse(localStorage.getItem('lockedin_milestones') || localStorage.getItem('lockedin_streak_badges') || '[]');
        [7, 30, 100].forEach((m) => {
          if (streak >= m && !milestones.includes(m)) {
            milestones.push(m);
            localStorage.setItem('lockedin_milestones', JSON.stringify(milestones));
            localStorage.setItem('lockedin_streak_badges', JSON.stringify(milestones));
            launchConfettiBurst();
            toast(`🔥 ${m}-Day Study Streak Milestone! Champion Badge Unlocked! 🎉`, 4500);
          }
        });
      } catch (e) {}

      if (window.checkPwaInstallEligibility) window.checkPwaInstallEligibility();

      // Update pet cumulative focus minutes & re-render pet evolution
      if (window.StudyPets?.addPetFocusMinutes) {
        window.StudyPets.addPetFocusMinutes(mins);
        window.StudyPets.renderDeskPet?.();
      }

      // Update Today's Focus Quests
      try {
        const q = getDailyQuestState();
        q.sessions += 1;
        if (isClean) q.cleanBlocks += 1;
        saveDailyQuestState(q);
        renderDailyQuests();
      } catch (e) {}

      // Settle active Focus Duel
      let duelBonus = 0;
      try {
        const duel = JSON.parse(localStorage.getItem(KEY_DUEL) || 'null');
        if (duel && duel.wager > 0) {
          localStorage.removeItem(KEY_DUEL);
          if (isClean) {
            duelBonus = duel.wager * 2;
            addCoins(duelBonus);
            toast(`🏆 DUEL WON! +${duelBonus} 🪙 Coins credited!`);
          } else {
            toast('💥 Duel lost due to distraction strike.');
          }
          renderDuelUI();
        }
      } catch (e) {}
      this.lastDuelBonus = duelBonus;
    },

    onTaskCompleted() {
      try {
        const q = getDailyQuestState();
        q.tasks += 1;
        saveDailyQuestState(q);
        renderDailyQuests();
      } catch (e) {}
    },

    getCurrentStreak() {
      const map = getHeatmap();
      let streak = 0;
      for (let i = 0; i < 365; i++) {
        if ((map[getTodayKey(i)] || 0) > 0) streak++;
        else break;
      }
      return Math.max(1, streak);
    },

    onDuelStrike() {
      try {
        const duel = JSON.parse(localStorage.getItem(KEY_DUEL) || 'null');
        if (duel && duel.wager > 0) {
          localStorage.removeItem(KEY_DUEL);
          renderDuelUI();
          toast(`💥 Tab Guard strike! Lost your ${duel.wager} 🪙 duel wager.`);
        }
      } catch (e) {}
    }
  };

  window.GrowthFeatures = GrowthFeatures;
  const runInit = () => {
    try { GrowthFeatures.init(); } catch (err) {
      console.error('[ErrorBoundary] GrowthFeatures.init failed:', err);
      window.showToast?.('This feature is temporarily unavailable', 3000);
    }
  };
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', runInit);
  } else {
    runInit();
  }
})();
