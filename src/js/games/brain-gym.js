/**
 * js/games/brain-gym.js
 * Shell for Brain Gym (structured Pomodoro break mind games) + Daily Challenge.
 */
(function () {
  window.Games = window.Games || {};

  const DAILY_KEY = 'lockedin_brain_daily';
  const DAILY_STREAK_KEY = 'lockedin_brain_daily_streak';
  const DAY_GAMES = ['memory', 'sudoku', 'memory', 'chess', 'nonogram', 'wordsearch', 'sudoku'];

  let activeGameKey = null;
  let activeModule = null;

  const GAME_MAP = {
    sudoku: { label: '🔢 Sudoku', key: 'sudoku', load: () => import('./sudoku.js') },
    chess: { label: '♟️ Chess', key: 'chessPuzzle', load: () => import('./chess-puzzle.js') },
    memory: { label: '🃏 Memory', key: 'memoryMatch', load: () => import('./memory-match.js') },
    nonogram: { label: '⬛ Nonogram', key: 'nonogram', load: () => import('./nonogram.js') },
    wordsearch: { label: '🔤 Word Search', key: 'wordSearch', load: () => import('./word-search.js') }
  };

  window.Games.seededRandom = function (seed) {
    let s = parseInt(seed, 10) || 12345;
    return function () {
      s = (s * 1664525 + 1013904223) % 4294967296;
      return s / 4294967296;
    };
  };

  function getTodayStr() {
    return new Date().toISOString().slice(0, 10);
  }

  function ensureDailyChallenge() {
    const today = getTodayStr();
    let stored = null;
    try { stored = JSON.parse(localStorage.getItem(DAILY_KEY) || 'null'); } catch (e) {}
    if (!stored || stored.date !== today) {
      const dow = new Date().getDay(); // 0=Sun..6=Sat
      const game = DAY_GAMES[dow] || 'sudoku';
      const seed = parseInt(today.replace(/-/g, ''), 10);
      stored = { date: today, game, seed, completed: false };
      localStorage.setItem(DAILY_KEY, JSON.stringify(stored));
    }
    return stored;
  }

  window.Games.completeDaily = function () {
    const daily = ensureDailyChallenge();
    if (!daily.completed) {
      daily.completed = true;
      localStorage.setItem(DAILY_KEY, JSON.stringify(daily));

      let streak = { count: 0, lastDate: '' };
      try { streak = JSON.parse(localStorage.getItem(DAILY_STREAK_KEY) || 'null') || streak; } catch (e) {}
      const yesterday = new Date(Date.now() - 86400000).toISOString().slice(0, 10);
      streak.count = (streak.lastDate === yesterday) ? streak.count + 1 : 1;
      streak.lastDate = daily.date;
      localStorage.setItem(DAILY_STREAK_KEY, JSON.stringify(streak));

      if (window.showToast) {
        window.showToast(`🌟 Daily Challenge Complete! (${streak.count}d streak)`, 4200);
      }
    } else {
      window.Games.notifySolved?.('Daily Challenge');
    }
  };

  async function mountGame(slug) {
    const stage = document.getElementById('brain-gym-stage');
    if (!stage) return;

    if (activeModule && typeof activeModule.unmount === 'function') {
      try { activeModule.unmount(); } catch (e) {}
    }
    activeModule = null;
    activeGameKey = slug;

    document.querySelectorAll('.brain-game-chip').forEach((btn) => {
      const isAct = btn.getAttribute('data-game') === slug;
      btn.classList.toggle('active', isAct);
      btn.setAttribute('aria-pressed', isAct ? 'true' : 'false');
    });

    if (slug === 'daily') {
      const daily = ensureDailyChallenge();
      const entry = GAME_MAP[daily.game];
      if (!entry) return;
      if (!window.Games[entry.key] && entry.load) {
        stage.innerHTML = '<div class="empty-state">Loading Daily Challenge...</div>';
        await entry.load();
      }
      const mod = window.Games[entry.key];
      if (!mod) return;
      activeModule = mod;
      mod.mount(stage, { seed: daily.seed, isDaily: true });
      return;
    }

    const entry = GAME_MAP[slug];
    if (!entry) {
      stage.innerHTML = '<div class="empty-state"><div class="empty-state-art brain-float-art">🧠✨</div><p>Pick a game to give your brain a break.</p></div>';
      return;
    }
    try {
      if (!window.Games[entry.key] && entry.load) {
        stage.innerHTML = '<div class="empty-state">Loading puzzle...</div>';
        await entry.load();
      }
      const mod = entry.module || window.Games[entry.key];
      if (!mod || typeof mod.mount !== 'function') {
        stage.innerHTML = '<div class="empty-state"><p>This feature is temporarily unavailable.</p></div>';
        return;
      }

      activeModule = mod;
      mod.mount(stage, {});
    } catch (err) {
      console.error('[BrainGym] Failed to load/mount game:', err);
      stage.innerHTML = '<div class="empty-state"><p>This feature is temporarily unavailable.</p></div>';
      window.showToast?.('⚠️ Game failed to load. Check your connection.');
    }
  }

  window.Games.registerPluginGame = function (gameDef) {
    if (!gameDef || !gameDef.slug || typeof gameDef.mount !== 'function') return;
    const slug = String(gameDef.slug).replace(/[^a-z0-9_-]/gi, '');
    if (!slug) return;
    GAME_MAP[slug] = { label: gameDef.label || slug, key: slug, module: gameDef };
    const row = document.querySelector('.brain-selector-row');
    if (row && !row.querySelector(`.brain-game-chip[data-game="${slug}"]`)) {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'filter-chip brain-game-chip';
      btn.setAttribute('data-game', slug);
      btn.setAttribute('aria-pressed', 'false');
      btn.textContent = gameDef.label || slug;
      btn.addEventListener('click', () => mountGame(slug));
      row.appendChild(btn);
    }
  };

  window.Games.notifySolved = function (gameName) {
    const isBreak = window.StudyTimer && String(window.StudyTimer.mode).toUpperCase() === 'BREAK';
    if (window.showToast) {
      window.showToast(
        isBreak
          ? `🎉 ${gameName} solved! Back to focus when ready.`
          : `🎉 ${gameName} solved!`,
        4000
      );
    }
  };

  window.Games.initBrainGym = function () {
    ensureDailyChallenge();

    const chips = document.querySelectorAll('.brain-game-chip');
    chips.forEach((btn) => {
      btn.addEventListener('click', () => {
        mountGame(btn.getAttribute('data-game'));
      });
    });

    const breakBtn = document.getElementById('btn-brain-quick-break');
    if (breakBtn) {
      breakBtn.addEventListener('click', () => {
        if (window.StudyTimer) {
          window.StudyTimer.mode = 'BREAK';
          window.StudyTimer.totalSeconds = 2 * 60;
          window.StudyTimer.secondsLeft = 2 * 60;
          window.StudyTimer.deadlineEpoch = 0;
          if (window.StudyTimer.updateModePill) window.StudyTimer.updateModePill();
          if (window.StudyTimer.renderDisplay) window.StudyTimer.renderDisplay();
          if (window.BreakLoop && typeof window.BreakLoop.startBlockComplete === 'function') {
            window.BreakLoop.startBlockComplete({
              minutes: window.StudyTimer.sessionFocusMinutes || 0,
              blocks: window.StudyTimer.sessionPomodorosCompleted || 0,
              rescues: window.StudyTimer.triggersInCurrentBlock || 0
            });
          }
          if (!window.StudyTimer.isRunning && window.StudyTimer.startTimer) {
            window.StudyTimer.startTimer();
          }
        }
        if (!activeGameKey) mountGame('sudoku');
        if (window.showToast) window.showToast('☕ 2-min break started! Enjoy a quick puzzle.', 3200);
      });
    }

    const suggestToggle = document.getElementById('brain-suggest-toggle');
    if (suggestToggle) {
      suggestToggle.checked = localStorage.getItem('lockedin_brain_suggest') !== 'false';
      suggestToggle.addEventListener('change', () => {
        localStorage.setItem('lockedin_brain_suggest', suggestToggle.checked ? 'true' : 'false');
      });
    }
  };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => window.Games.initBrainGym());
  } else {
    window.Games.initBrainGym();
  }
})();
