/**
 * js/games/brain-gym.js
 * Shell for Brain Gym (structured Pomodoro break mind games).
 * No streaks, no leaderboards, no notifications beyond optional break toast.
 */
(function () {
  window.Games = window.Games || {};

  let activeGameKey = null;
  let activeModule = null;

  const GAME_MAP = {
    sudoku: { label: '🔢 Sudoku', key: 'sudoku' },
    chess: { label: '♟️ Chess', key: 'chessPuzzle' },
    memory: { label: '🃏 Memory', key: 'memoryMatch' },
    nonogram: { label: '⬛ Nonogram', key: 'nonogram' }
  };

  function mountGame(slug) {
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

    const entry = GAME_MAP[slug];
    const mod = entry ? window.Games[entry.key] : null;
    if (!mod || typeof mod.mount !== 'function') {
      stage.innerHTML = '<div class="empty-state">Pick a game to give your brain a break. 🧠</div>';
      return;
    }

    activeModule = mod;
    mod.mount(stage);
  }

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
          window.StudyTimer.totalSeconds = 5 * 60;
          window.StudyTimer.secondsLeft = 5 * 60;
          if (window.StudyTimer.updateModePill) window.StudyTimer.updateModePill();
          if (window.StudyTimer.renderDisplay) window.StudyTimer.renderDisplay();
          if (!window.StudyTimer.isRunning && window.StudyTimer.startTimer) {
            window.StudyTimer.startTimer();
          }
        }
        if (!activeGameKey) mountGame('sudoku');
        if (window.showToast) window.showToast('☕ 5-min break started! Enjoy a quick puzzle.', 3200);
      });
    }

    // Bind Settings toggle for break suggestion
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
