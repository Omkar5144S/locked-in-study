/**
 * LOCKED-IN: Leaderboard & Points Economy
 * Tracks study points (including Phone-Down 1.5x multiplier), Daily & Weekly
 * rankings, Personal Rank Card, Top Grinders board, and Recovery & Leaks.
 */

export function getDailyPeriodKey(date = new Date()) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function getWeeklyPeriodKey(date = new Date()) {
  const target = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  const dayNr = (target.getDay() + 6) % 7; // Monday = 0
  target.setDate(target.getDate() - dayNr + 3);
  const firstThursday = target.valueOf();
  target.setMonth(0, 1);
  if (target.getDay() !== 4) {
    target.setMonth(0, 1 + ((4 - target.getDay()) + 7) % 7);
  }
  const weekNum = 1 + Math.ceil((firstThursday - target) / 604800000);
  return `${target.getFullYear()}-W${String(weekNum).padStart(2, '0')}`;
}

export function calculateLeaderboardMinutePoints(multiplier = 1) {
  const m = Number(multiplier);
  if (Number.isFinite(m) && m >= 1.5) return 3; // 2 * 1.5
  return 2;
}

export function buildRankedLeaderboard(entries = [], selfUid = null) {
  const byUid = new Map();
  for (const raw of entries) {
    if (!raw) continue;
    const key = raw.uid || raw.id || `name:${String(raw.displayName || '').trim().toLowerCase()}`;
    if (!key) continue;
    const prev = byUid.get(key);
    const pts = Math.max(0, Number(raw.points ?? raw.totalPoints ?? 0) || 0);
    const mins = Math.max(0, Number(raw.minutes ?? raw.cleanStudyMinutes ?? 0) || 0);
    const pdMins = Math.max(0, Number(raw.phoneDownMinutes ?? 0) || 0);
    if (!prev || pts > prev.points || (pts === prev.points && mins > prev.minutes)) {
      byUid.set(key, {
        uid: raw.uid || raw.id || key,
        displayName: String(raw.displayName || 'Scholar').trim() || 'Scholar',
        subjectGoal: String(raw.subjectGoal || 'Deep Focus').trim() || 'Deep Focus',
        minutes: mins,
        points: pts,
        phoneDownMinutes: pdMins,
        streak: Math.max(0, Number(raw.streak ?? raw.dailyStreak ?? 0) || 0)
      });
    }
  }
  const ranked = Array.from(byUid.values()).sort((a, b) => {
    if (b.points !== a.points) return b.points - a.points;
    if (b.minutes !== a.minutes) return b.minutes - a.minutes;
    return a.displayName.localeCompare(b.displayName);
  });
  const selfIdx = selfUid ? ranked.findIndex((e) => e.uid === selfUid) : -1;
  return {
    ranked,
    selfRank: selfIdx >= 0 ? selfIdx + 1 : null,
    selfEntry: selfIdx >= 0 ? ranked[selfIdx] : null
  };
}

class LeaderboardManager {
  constructor() {
    const todayKey = getDailyPeriodKey();
    const weekKey = getWeeklyPeriodKey();
    const savedDailyDate = localStorage.getItem('lockedin_daily_period_key') || todayKey;
    const savedWeekKey = localStorage.getItem('lockedin_weekly_period_key') || weekKey;
    const sameDay = savedDailyDate === todayKey;
    const sameWeek = savedWeekKey === weekKey;

    this.currentUser = {
      uid: localStorage.getItem('lockedin_local_uid') || 'scholar_' + Math.random().toString(36).substring(2, 7),
      displayName: localStorage.getItem('lockedin_display_name') || 'FocusScholar',
      subjectGoal: localStorage.getItem('lockedin_subject_goal') || 'Deep Focus',
      totalPoints: parseInt(localStorage.getItem('lockedin_total_points') || '150', 10),
      cleanStudyMinutes: parseInt(localStorage.getItem('lockedin_clean_minutes') || '45', 10),
      dailyMinutes: sameDay ? parseInt(localStorage.getItem('lockedin_daily_minutes') || '0', 10) : 0,
      dailyPoints: sameDay ? parseInt(localStorage.getItem('lockedin_daily_points') || '0', 10) : 0,
      dailyDateKey: todayKey,
      weeklyMinutes: sameWeek ? parseInt(localStorage.getItem('lockedin_weekly_minutes') || '0', 10) : 0,
      weeklyPoints: sameWeek ? parseInt(localStorage.getItem('lockedin_weekly_points') || '0', 10) : 0,
      weeklyKey: weekKey,
      phoneDownMinutes: sameDay ? parseInt(localStorage.getItem('lockedin_phonedown_minutes') || '0', 10) : 0,
      phoneDownPoints: sameDay ? parseInt(localStorage.getItem('lockedin_phonedown_points') || '0', 10) : 0,
      shameCount: parseInt(localStorage.getItem('lockedin_shame_count') || '0', 10),
      topTrigger: localStorage.getItem('lockedin_top_trigger') || 'None',
      pointsLost: parseInt(localStorage.getItem('lockedin_points_lost') || '0', 10),
      xp: parseInt(localStorage.getItem('lockedin_xp') || '0', 10),
      coins: parseInt(localStorage.getItem('lockedin_coins') || '50', 10),
      dailyStreak: parseInt(localStorage.getItem('lockedin_daily_streak') || '1', 10),
      lastStudyDate: localStorage.getItem('lockedin_last_study_date') || todayKey,
      activePet: localStorage.getItem('lockedin_active_pet') || 'cat',
      equippedPet: localStorage.getItem('lockedin_active_pet') || 'cat',
      equippedTheme: localStorage.getItem('lockedin_theme') || 'obsidian',
      unlockedBadges: JSON.parse(localStorage.getItem('lockedin_unlocked_badges') || '["FOUNDING_SCHOLAR"]'),
      inventory: JSON.parse(localStorage.getItem('lockedin_inventory') || '{"pets":["cat"],"frames":[],"themes":["obsidian","paper"]}')
    };
    if (!this.currentUser.inventory.themes || !this.currentUser.inventory.themes.length) {
      this.currentUser.inventory.themes = ['obsidian', 'paper'];
    }
    if (!this.currentUser.inventory.pets || !this.currentUser.inventory.pets.length) {
      this.currentUser.inventory.pets = ['cat'];
    }
    this.currentUser.unlockedThemes = this.currentUser.inventory.themes;
    this.currentUser.unlockedPets = this.currentUser.inventory.pets;
    this.currentUser.level = Math.floor(this.currentUser.xp / 500) + 1;
    this.activePeriod = 'daily';
    this.cloudEntries = { daily: [], weekly: [] };
    this._boardsDirty = true;
    this._lastCloudSyncAt = 0;
    this._cloudSyncTimeout = null;
    this.applyTheme(this.currentUser.equippedTheme);

    this.defaultSeedData = [];
    this.initStorage();
  }

  _rolloverPeriodsIfNeeded() {
    const todayKey = getDailyPeriodKey();
    const weekKey = getWeeklyPeriodKey();
    if (this.currentUser.dailyDateKey !== todayKey) {
      this.currentUser.dailyDateKey = todayKey;
      this.currentUser.dailyMinutes = 0;
      this.currentUser.dailyPoints = 0;
      this.currentUser.phoneDownMinutes = 0;
      this.currentUser.phoneDownPoints = 0;
    }
    if (this.currentUser.weeklyKey !== weekKey) {
      this.currentUser.weeklyKey = weekKey;
      this.currentUser.weeklyMinutes = 0;
      this.currentUser.weeklyPoints = 0;
    }
  }

  initStorage() {
    try {
      const existing = JSON.parse(localStorage.getItem('lockedin_leaderboard_users') || '[]');
      const realUsers = existing.filter(u => u && !u.uid?.startsWith('user_') && u.uid !== 'mock');
      localStorage.setItem('lockedin_leaderboard_users', JSON.stringify(realUsers));
    } catch (e) {
      localStorage.setItem('lockedin_leaderboard_users', '[]');
    }
  }

  saveCurrentUser(immediateCloudSync = false) {
    this._rolloverPeriodsIfNeeded();
    localStorage.setItem('lockedin_total_points', this.currentUser.totalPoints.toString());
    localStorage.setItem('lockedin_clean_minutes', this.currentUser.cleanStudyMinutes.toString());
    localStorage.setItem('lockedin_daily_minutes', (this.currentUser.dailyMinutes || 0).toString());
    localStorage.setItem('lockedin_daily_points', (this.currentUser.dailyPoints || 0).toString());
    localStorage.setItem('lockedin_daily_period_key', this.currentUser.dailyDateKey || getDailyPeriodKey());
    localStorage.setItem('lockedin_weekly_minutes', (this.currentUser.weeklyMinutes || 0).toString());
    localStorage.setItem('lockedin_weekly_points', (this.currentUser.weeklyPoints || 0).toString());
    localStorage.setItem('lockedin_weekly_period_key', this.currentUser.weeklyKey || getWeeklyPeriodKey());
    localStorage.setItem('lockedin_phonedown_minutes', (this.currentUser.phoneDownMinutes || 0).toString());
    localStorage.setItem('lockedin_phonedown_points', (this.currentUser.phoneDownPoints || 0).toString());
    localStorage.setItem('lockedin_shame_count', this.currentUser.shameCount.toString());
    localStorage.setItem('lockedin_top_trigger', this.currentUser.topTrigger);
    localStorage.setItem('lockedin_points_lost', this.currentUser.pointsLost.toString());
    localStorage.setItem('lockedin_xp', (this.currentUser.xp || 0).toString());
    localStorage.setItem('lockedin_coins', (this.currentUser.coins || 0).toString());
    localStorage.setItem('lockedin_daily_streak', (this.currentUser.dailyStreak || 1).toString());
    localStorage.setItem('lockedin_last_study_date', this.currentUser.lastStudyDate || '');
    localStorage.setItem('lockedin_active_pet', this.currentUser.equippedPet || this.currentUser.activePet || 'cat');
    localStorage.setItem('lockedin_theme', this.currentUser.equippedTheme || 'obsidian');
    this.currentUser.unlockedThemes = (this.currentUser.inventory && this.currentUser.inventory.themes) || ['obsidian', 'paper'];
    this.currentUser.unlockedPets = (this.currentUser.inventory && this.currentUser.inventory.pets) || ['cat'];
    localStorage.setItem('lockedin_inventory', JSON.stringify(this.currentUser.inventory || { pets: ['cat'], frames: [], themes: ['obsidian', 'paper'] }));

    const users = this.getAllUsers();
    const idx = users.findIndex(u => u.uid === this.currentUser.uid);
    if (idx >= 0) {
      users[idx] = { ...users[idx], ...this.currentUser };
    } else {
      users.push({ ...this.currentUser });
    }
    localStorage.setItem('lockedin_leaderboard_users', JSON.stringify(users));

    this._scheduleCloudSync(immediateCloudSync);
  }

  _scheduleCloudSync(immediate = false) {
    if (!window.FirebaseSync) return;
    const now = Date.now();
    const elapsed = now - this._lastCloudSyncAt;
    if (immediate || elapsed >= 25000) {
      if (this._cloudSyncTimeout) {
        clearTimeout(this._cloudSyncTimeout);
        this._cloudSyncTimeout = null;
      }
      this._flushCloudSync();
      return;
    }
    if (!this._cloudSyncTimeout) {
      this._cloudSyncTimeout = setTimeout(() => {
        this._cloudSyncTimeout = null;
        this._flushCloudSync();
      }, 25000 - elapsed);
    }
  }

  _flushCloudSync() {
    this._lastCloudSyncAt = Date.now();
    if (!window.FirebaseSync) return;
    window.FirebaseSync.updateUserProfile?.(this.currentUser);
    const initials = (this.currentUser.displayName || 'ST').slice(0, 2).toUpperCase();
    window.FirebaseSync.syncLeaderboardEntry?.('daily', {
      uid: this.currentUser.uid,
      displayName: this.currentUser.displayName,
      initials,
      subjectGoal: this.currentUser.subjectGoal,
      minutes: this.currentUser.dailyMinutes || 0,
      points: this.currentUser.dailyPoints || 0,
      phoneDownMinutes: this.currentUser.phoneDownMinutes || 0,
      streak: this.currentUser.dailyStreak || 1,
      periodKey: this.currentUser.dailyDateKey || getDailyPeriodKey()
    });
    window.FirebaseSync.syncLeaderboardEntry?.('weekly', {
      uid: this.currentUser.uid,
      displayName: this.currentUser.displayName,
      initials,
      subjectGoal: this.currentUser.subjectGoal,
      minutes: this.currentUser.weeklyMinutes || 0,
      points: this.currentUser.weeklyPoints || 0,
      phoneDownMinutes: this.currentUser.phoneDownMinutes || 0,
      streak: this.currentUser.dailyStreak || 1,
      periodKey: this.currentUser.weeklyKey || getWeeklyPeriodKey()
    });
  }

  getAllUsers() {
    try {
      const raw = JSON.parse(localStorage.getItem('lockedin_leaderboard_users') || '[]');
      const byKey = new Map();
      const upsertDeduped = (u) => {
        if (!u) return;
        const nameKey = String(u.displayName || '').trim().toLowerCase();
        const key = u.uid || (nameKey ? `name:${nameKey}` : '');
        if (!key) return;
        const existingByName = nameKey
          ? Array.from(byKey.values()).find(x => String(x.displayName || '').trim().toLowerCase() === nameKey && (x.uid === this.currentUser.uid || u.uid === this.currentUser.uid || String(x.uid || '').startsWith('guest_') || String(u.uid || '').startsWith('guest_')))
          : null;
        const targetKey = existingByName ? (existingByName.uid || `name:${nameKey}`) : key;
        const prev = byKey.get(targetKey);
        if (!prev) {
          byKey.set(targetKey, { ...u });
        } else {
          const preferNew = u.uid === this.currentUser.uid;
          byKey.set(targetKey, {
            ...prev,
            ...(preferNew ? u : {}),
            uid: preferNew ? u.uid : prev.uid,
            totalPoints: Math.max(prev.totalPoints || 0, u.totalPoints || 0),
            cleanStudyMinutes: Math.max(prev.cleanStudyMinutes || 0, u.cleanStudyMinutes || 0),
            shameCount: Math.max(prev.shameCount || 0, u.shameCount || 0),
            pointsLost: Math.max(prev.pointsLost || 0, u.pointsLost || 0)
          });
        }
      };
      raw.forEach(upsertDeduped);
      upsertDeduped({ ...this.currentUser });
      return Array.from(byKey.values());
    } catch (e) {
      return this.defaultSeedData;
    }
  }

  // Points & Currency Modifications (+1 Coin per verified focus minute, 1.5x points when Phone Down)
  awardCleanStudyMinute(multiplier = 1) {
    this._rolloverPeriodsIfNeeded();
    const pts = calculateLeaderboardMinutePoints(multiplier);
    const isPhoneDown = Number(multiplier) >= 1.5;
    this.currentUser.totalPoints += pts;
    this.currentUser.cleanStudyMinutes += 1;
    this.currentUser.dailyMinutes = (this.currentUser.dailyMinutes || 0) + 1;
    this.currentUser.dailyPoints = (this.currentUser.dailyPoints || 0) + pts;
    this.currentUser.weeklyMinutes = (this.currentUser.weeklyMinutes || 0) + 1;
    this.currentUser.weeklyPoints = (this.currentUser.weeklyPoints || 0) + pts;
    if (isPhoneDown) {
      this.currentUser.phoneDownMinutes = (this.currentUser.phoneDownMinutes || 0) + 1;
      this.currentUser.phoneDownPoints = (this.currentUser.phoneDownPoints || 0) + pts;
    }
    this.currentUser.coins = (this.currentUser.coins || 0) + 1;
    this.saveCurrentUser();
    this.renderHUD();
  }

  awardBlockVictoryBonus() {
    this._rolloverPeriodsIfNeeded();
    this.currentUser.totalPoints += 25;
    this.currentUser.dailyPoints = (this.currentUser.dailyPoints || 0) + 25;
    this.currentUser.weeklyPoints = (this.currentUser.weeklyPoints || 0) + 25;
    this.saveCurrentUser(true);
    this.renderHUD();
  }

  awardSnitchBounty() {
    this._rolloverPeriodsIfNeeded();
    this.currentUser.totalPoints += 15;
    this.currentUser.dailyPoints = (this.currentUser.dailyPoints || 0) + 15;
    this.currentUser.weeklyPoints = (this.currentUser.weeklyPoints || 0) + 15;
    this.saveCurrentUser();
    this.renderHUD();
  }

  penalizeTrigger(triggerId, customPenalty = null) {
    let penalty = 20;
    if (customPenalty !== null) {
      penalty = customPenalty;
    } else {
      const def = (window.TRIGGER_DEFINITIONS || []).find(t => t.id === triggerId);
      if (def) penalty = def.penalty;
    }

    if (penalty > 0) {
      this.currentUser.totalPoints = Math.max(0, this.currentUser.totalPoints - penalty);
      this.currentUser.pointsLost += penalty;
      this.currentUser.shameCount += 1;
      this.currentUser.topTrigger = triggerId;
      this.saveCurrentUser(true);
      this.renderHUD();
    }
  }

  penalizeFalseReport() {
    this.currentUser.totalPoints = Math.max(0, this.currentUser.totalPoints - 10);
    this.currentUser.pointsLost += 10;
    this.saveCurrentUser();
    this.renderHUD();
  }

  _animateNumber(from, to, duration, onStep) {
    if (from === to) { onStep(to); return; }
    const start = performance.now();
    const tick = (now) => {
      const t = Math.min(1, (now - start) / duration);
      const eased = 1 - Math.pow(1 - t, 3);
      onStep(Math.round(from + (to - from) * eased));
      if (t < 1) requestAnimationFrame(tick);
    };
    requestAnimationFrame(tick);
  }

  renderHUD() {
    const pointsBadge = document.getElementById('user-points-badge');
    const targetPts = this.currentUser.totalPoints || 0;
    const prevPts = this._lastHudPts;
    if (pointsBadge && prevPts !== targetPts) {
      this._lastHudPts = targetPts;
      this._animateNumber(prevPts ?? targetPts, targetPts, 300, (v) => {
        pointsBadge.textContent = `${v} pts`;
      });
    }
    const cleanTimeEl = document.getElementById('user-clean-time');
    if (cleanTimeEl && this._lastHudCleanMins !== this.currentUser.cleanStudyMinutes) {
      this._lastHudCleanMins = this.currentUser.cleanStudyMinutes;
      const hrs = Math.floor(this.currentUser.cleanStudyMinutes / 60);
      const mins = this.currentUser.cleanStudyMinutes % 60;
      cleanTimeEl.textContent = `${hrs}h ${mins}m`;
    }
    const streakBadge = document.getElementById('user-streak-badge');
    if (streakBadge && this._lastHudStreak !== this.currentUser.dailyStreak) {
      this._lastHudStreak = this.currentUser.dailyStreak;
      streakBadge.innerHTML = `${window.iconSvg ? window.iconSvg('flame') : ''} ${this.currentUser.dailyStreak || 1} Day`;
    }
    const gamificationPill = document.getElementById('user-gamification-pill');
    const targetCoins = this.currentUser.coins || 0;
    const lvl = this.currentUser.level || 1;
    const stk = this.currentUser.dailyStreak || 1;
    if (gamificationPill && (this._lastHudCoins !== targetCoins || this._lastHudLevel !== lvl || this._lastHudPillStreak !== stk)) {
      const prevCoins = this._lastHudCoins ?? targetCoins;
      this._lastHudCoins = targetCoins;
      this._lastHudLevel = lvl;
      this._lastHudPillStreak = stk;
      this._animateNumber(prevCoins, targetCoins, 300, (c) => {
        gamificationPill.innerHTML = `${window.iconSvg ? window.iconSvg('star') : ''} Lvl ${lvl} | ${window.iconSvg ? window.iconSvg('flame') : ''} ${stk}d | ${window.iconSvg ? window.iconSvg('coins') : ''} ${c}`;
      });
    }
    if (window.StudyPets?.renderDeskPet && this._lastPetRenderCoins !== targetCoins) {
      this._lastPetRenderCoins = targetCoins;
      window.StudyPets.renderDeskPet();
    }
  }

  awardPomodoroComplete(focusMinutes = 25, zeroStrikes = true) {
    this._rolloverPeriodsIfNeeded();
    let coinsEarned = zeroStrikes ? 15 : 5;
    let xpEarned = Math.max(50, focusMinutes * 4);

    this.currentUser.totalPoints += 25;
    this.currentUser.dailyPoints = (this.currentUser.dailyPoints || 0) + 25;
    this.currentUser.weeklyPoints = (this.currentUser.weeklyPoints || 0) + 25;
    this.currentUser.coins = (this.currentUser.coins || 0) + coinsEarned;
    this.currentUser.xp = (this.currentUser.xp || 0) + xpEarned;

    const today = getDailyPeriodKey();
    if (this.currentUser.lastStudyDate !== today) {
      const yesterday = getDailyPeriodKey(new Date(Date.now() - 86400000));
      if (this.currentUser.lastStudyDate === yesterday) {
        this.currentUser.dailyStreak = (this.currentUser.dailyStreak || 0) + 1;
      } else if (!this.currentUser.lastStudyDate) {
        this.currentUser.dailyStreak = 1;
      }
      this.currentUser.lastStudyDate = today;
    }

    const oldLevel = this.currentUser.level || 1;
    this.currentUser.level = Math.floor(this.currentUser.xp / 500) + 1;
    const leveledUp = this.currentUser.level > oldLevel;

    this.saveCurrentUser(true);
    this.renderHUD();
    this.triggerPetCelebration();

    return { coinsEarned, xpEarned, leveledUp, newLevel: this.currentUser.level };
  }

  awardDoubtSolved(solverUid) {
    if (solverUid === this.currentUser.uid) {
      this.currentUser.coins = (this.currentUser.coins || 0) + 50;
      this.currentUser.xp = (this.currentUser.xp || 0) + 100;
      this.currentUser.level = Math.floor(this.currentUser.xp / 500) + 1;
      this.saveCurrentUser(true);
      this.renderHUD();
      this.triggerPetCelebration();
    }
  }

  spendCoins(amount) {
    if ((this.currentUser.coins || 0) < amount) return false;
    this.currentUser.coins -= amount;
    this.saveCurrentUser();
    this.renderHUD();
    return true;
  }

  buyItem(type, itemId, cost) {
    if (!this.spendCoins(cost)) return false;
    if (!this.currentUser.inventory) this.currentUser.inventory = { pets: ['cat'], frames: [], themes: [] };
    if (!this.currentUser.inventory[type]) this.currentUser.inventory[type] = [];
    if (!this.currentUser.inventory[type].includes(itemId)) {
      this.currentUser.inventory[type].push(itemId);
    }
    this.saveCurrentUser(true);
    return true;
  }

  setActivePet(petId) {
    this.currentUser.activePet = petId;
    this.currentUser.equippedPet = petId;
    localStorage.setItem('lockedin_active_pet', petId);
    this.saveCurrentUser();
    this.renderHUD();
  }

  applyTheme(themeId) {
    const aliases = {
      dark: 'obsidian',
      vibrant: 'paper',
      'midnight-rain': 'midnight',
      'warm-lamp': 'desklamp',
      'matcha-zen': 'matcha',
      'cyber-glass': 'cyber',
      'nordic-frost': 'nord',
      'crimson-night': 'amoled'
    };
    const id = aliases[themeId] || themeId || 'obsidian';
    if (typeof window.applyLockedInTheme === 'function') {
      window.applyLockedInTheme(id);
      return;
    }
    document.documentElement.classList.add('theme-transitioning');
    document.documentElement.setAttribute('data-theme', id);
    document.body.setAttribute('data-theme', id);
    document.documentElement.style.colorScheme = (id === 'paper' || id === 'vibrant') ? 'light' : 'dark';
    localStorage.setItem('lockedin_theme', id);
    setTimeout(() => document.documentElement.classList.remove('theme-transitioning'), 220);
  }

  setActiveTheme(themeId) {
    const aliases = {
      dark: 'obsidian',
      vibrant: 'paper',
      'midnight-rain': 'midnight',
      'warm-lamp': 'desklamp',
      'matcha-zen': 'matcha',
      'cyber-glass': 'cyber',
      'nordic-frost': 'nord',
      'crimson-night': 'amoled'
    };
    this.currentUser.equippedTheme = aliases[themeId] || themeId || 'obsidian';
    this.applyTheme(this.currentUser.equippedTheme);
    this.saveCurrentUser();
  }

  triggerPetCelebration() {
    const petEl = document.getElementById('study-pet-hud');
    const stageEl = document.getElementById('local-desk-pet-stage');
    [petEl, stageEl].forEach((el) => {
      if (!el) return;
      el.classList.remove('studying', 'idle');
      el.classList.add('celebrating');
      setTimeout(() => {
        el.classList.remove('celebrating');
        el.classList.add('studying');
      }, 4000);
    });
  }

  // Register or update remote peer in the live leaderboard without clobbering existing points
  upsertPeer(peerData) {
    if (!peerData || !peerData.uid) return;
    const users = this.getAllUsers();
    const idx = users.findIndex(u => u.uid === peerData.uid);
    const existing = idx >= 0 ? users[idx] : {};
    const entry = {
      uid: peerData.uid,
      displayName: peerData.displayName || existing.displayName || 'Peer',
      subjectGoal: peerData.subject || existing.subjectGoal || 'Deep Focus',
      totalPoints: peerData.points !== undefined ? peerData.points : (existing.totalPoints ?? 150),
      cleanStudyMinutes: peerData.cleanStudyMinutes !== undefined ? peerData.cleanStudyMinutes : (existing.cleanStudyMinutes || 0),
      shameCount: peerData.shameCount !== undefined ? peerData.shameCount : (existing.shameCount || 0),
      topTrigger: peerData.topTrigger || existing.topTrigger || 'None',
      pointsLost: peerData.pointsLost !== undefined ? peerData.pointsLost : (existing.pointsLost || 0)
    };
    if (idx >= 0) {
      users[idx] = { ...existing, ...entry };
    } else {
      users.push(entry);
    }
    try {
      localStorage.setItem('lockedin_leaderboard_users', JSON.stringify(users));
    } catch (e) {}
    this.renderBoards();
  }

  setPeriod(period) {
    this.activePeriod = period === 'weekly' ? 'weekly' : 'daily';
    this.renderBoards(true);
    this.refreshFromCloud();
  }

  async refreshFromCloud() {
    if (!window.FirebaseSync?.fetchLeaderboardEntries) return;
    this._rolloverPeriodsIfNeeded();
    const period = this.activePeriod || 'daily';
    const key = period === 'weekly' ? this.currentUser.weeklyKey : this.currentUser.dailyDateKey;
    try {
      const entries = await window.FirebaseSync.fetchLeaderboardEntries(period, key, 50);
      this.cloudEntries[period] = entries;
      this.renderBoards(true);
    } catch {}
  }

  _buildPeriodEntries(period) {
    this._rolloverPeriodsIfNeeded();
    const selfEntry = {
      uid: this.currentUser.uid,
      displayName: this.currentUser.displayName,
      subjectGoal: this.currentUser.subjectGoal || 'Deep Focus',
      minutes: period === 'weekly' ? (this.currentUser.weeklyMinutes || 0) : (this.currentUser.dailyMinutes || 0),
      points: period === 'weekly' ? (this.currentUser.weeklyPoints || 0) : (this.currentUser.dailyPoints || 0),
      phoneDownMinutes: this.currentUser.phoneDownMinutes || 0,
      streak: this.currentUser.dailyStreak || 1
    };
    const remote = this.cloudEntries[period] || [];
    const localPeers = this.getAllUsers()
      .filter((u) => u.uid !== this.currentUser.uid)
      .map((u) => ({
        uid: u.uid,
        displayName: u.displayName,
        subjectGoal: u.subjectGoal,
        minutes: u.cleanStudyMinutes || 0,
        points: u.totalPoints || 0,
        phoneDownMinutes: u.phoneDownMinutes || 0,
        streak: u.dailyStreak || 1
      }));
    return buildRankedLeaderboard([...remote, ...localPeers, selfEntry], this.currentUser.uid);
  }

  // Render Top Grinders, Daily/Weekly Personal Rank Card, & Recovery & Leaks
  renderBoards(force = false) {
    const drawer = document.getElementById('leaderboard-drawer');
    if (!force && drawer && drawer.classList.contains('hidden')) {
      this._boardsDirty = true;
      return;
    }
    this._boardsDirty = false;
    const period = this.activePeriod || 'daily';
    const { ranked, selfRank, selfEntry } = this._buildPeriodEntries(period);

    const rankCardEl = document.getElementById('leaderboard-personal-rank-card');
    if (rankCardEl && selfEntry) {
      const pdMins = selfEntry.phoneDownMinutes || 0;
      rankCardEl.innerHTML = `
        <div class="personal-rank-row">
          <div>
            <span class="personal-rank-label">${period === 'weekly' ? 'Weekly' : 'Daily'} Rank</span>
            <strong class="personal-rank-num">#${selfRank || 1}</strong>
          </div>
          <div class="personal-rank-metrics">
            <span><strong>${selfEntry.minutes}m</strong> focus</span>
            <span><strong>${selfEntry.points}</strong> pts</span>
            <span>📵 <strong>${pdMins}m</strong> 1.5x</span>
          </div>
        </div>
      `;
    }

    document.querySelectorAll('.board-period-btn').forEach((btn) => {
      const active = btn.dataset.period === period;
      btn.classList.toggle('active', active);
      btn.setAttribute('aria-pressed', active ? 'true' : 'false');
    });

    const grindersTbody = document.getElementById('grinders-list-body');
    if (grindersTbody) {
      grindersTbody.innerHTML = '';
      if (ranked.length === 0) {
        grindersTbody.innerHTML = `<tr><td colspan="4" class="empty-state">No other students active today. Study cleanly to claim #1!</td></tr>`;
      } else {
        ranked.forEach((u, index) => {
          const tr = document.createElement('tr');
          tr.className = u.uid === this.currentUser.uid ? 'current-user-row' : '';

          let rankBadge = `${index + 1}`;
          if (index === 0) rankBadge = '🥇';
          else if (index === 1) rankBadge = '🥈';
          else if (index === 2) rankBadge = '🥉';

          const hours = (u.minutes / 60).toFixed(1);
          const pdTag = u.phoneDownMinutes > 0 ? ` · 📵 ${u.phoneDownMinutes}m` : '';

          tr.innerHTML = `
            <td class="rank-col">${rankBadge}</td>
            <td class="user-col">
              <span class="user-name">${this.escapeHtml(u.displayName)}</span>
              <span class="user-sub">${this.escapeHtml(u.subjectGoal || 'Deep Focus')}${this.escapeHtml(pdTag)}</span>
            </td>
            <td class="hours-col">${hours} hrs</td>
            <td class="points-col"><strong>${u.points}</strong></td>
          `;
          grindersTbody.appendChild(tr);
        });
      }
    }

    const users = this.getAllUsers();
    const shameList = [...users]
      .filter(u => (u.shameCount || 0) > 0)
      .sort((a, b) => (b.shameCount * 50 + b.pointsLost) - (a.shameCount * 50 + a.pointsLost));

    const shameTbody = document.getElementById('shame-list-body');
    if (shameTbody) {
      shameTbody.innerHTML = '';
      if (shameList.length === 0) {
        shameTbody.innerHTML = `<tr><td colspan="4" class="empty-state">Zero focus leaks recorded. Keep up the steady flow!</td></tr>`;
      } else {
        shameList.forEach((u, index) => {
          const tr = document.createElement('tr');
          tr.className = u.uid === this.currentUser.uid ? 'current-user-shame-row' : '';

          let rankBadge = `${index + 1}`;
          if (index === 0) rankBadge = '🧭 #1 Focus Leak';

          const readableTrigger = (u.topTrigger || 'None')
            .replace(/_/g, ' ')
            .toLowerCase()
            .replace(/\b\w/g, c => c.toUpperCase());

          tr.innerHTML = `
            <td class="rank-col">${rankBadge}</td>
            <td class="user-col">
              <span class="user-name shame-text">${this.escapeHtml(u.displayName)}</span>
              <span class="shame-reason">Top: ${this.escapeHtml(readableTrigger)}</span>
            </td>
            <td class="shame-count-col">🚨 ${u.shameCount}x</td>
            <td class="penalty-col"><span class="minus-points">-${u.pointsLost || u.shameCount * 20}</span></td>
          `;
          shameTbody.appendChild(tr);
        });
      }
    }
  }

  escapeHtml(str) {
    if (!str) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }
}

if (typeof window !== 'undefined' && typeof localStorage !== 'undefined') {
  window.Leaderboard = new LeaderboardManager();
}
