/**
 * LOCKED-IN: Pomodoro & Study Timer Engine
 * Handles focus/break cycles, clean study points rewards,
 * victory milestones, Red X punishment strike, and host synchronization.
 */

const TIMER_SNAPSHOT_KEY = 'lockedin_timer_snapshot_v2';

class StudyTimerManager {
  constructor() {
    this.mode = 'FOCUS'; // 'FOCUS' or 'BREAK'
    this.focusDurationMinutes = 25;
    this.breakDurationMinutes = 2;
    this.totalSeconds = 25 * 60;
    this.secondsLeft = 25 * 60;
    this.isRunning = false;
    this.deadlineEpoch = 0;
    this._lastAwardedMinute = 0;
    this.timerInterval = null;
    this.isSyncedWithHost = false;

    // Track zero-distraction focus block & session recap stats
    this.triggersInCurrentBlock = 0;
    this.breakOverstaySeconds = 0;
    this.sessionFocusMinutes = 0;
    this.sessionPomodorosCompleted = 0;
    this.sessionCoinsEarned = 0;
    this._autoStartedMusic = false;
  }

  isFocusMusicEnabled() {
    try { return localStorage.getItem('lockedin_focus_music_auto') === '1'; } catch (e) { return false; }
  }

  syncFocusMusicButtonUI() {
    const btn = document.getElementById('btn-focus-music-toggle');
    if (!btn) return;
    const enabled = this.isFocusMusicEnabled();
    btn.classList.toggle('is-active', enabled);
    btn.setAttribute('aria-pressed', enabled ? 'true' : 'false');
  }

  startFocusMusicIfEnabled() {
    if (this.mode !== 'FOCUS' || !this.isFocusMusicEnabled()) return;
    const noise = window.StudyNoise;
    if (!noise || noise.isPlaying) return;
    let track = 'brown';
    try {
      const saved = localStorage.getItem('lockedin_focus_music_track');
      if (saved) track = saved;
    } catch (e) {}
    if (typeof noise.playSoundscape === 'function') {
      noise.playSoundscape(track);
      this._autoStartedMusic = true;
    }
  }

  stopAutoFocusMusic(fadeMs = 800) {
    if (!this._autoStartedMusic) return;
    this._autoStartedMusic = false;
    const noise = window.StudyNoise;
    if (!noise) return;
    if (typeof noise.fadeOutAndStop === 'function') {
      noise.fadeOutAndStop(fadeMs);
    } else if (typeof noise.clearStudyMusic === 'function') {
      noise.clearStudyMusic();
    }
  }

  resetSessionStats() {
    this.sessionFocusMinutes = 0;
    this.sessionPomodorosCompleted = 0;
    this.sessionCoinsEarned = 0;
  }

  setPreset(focusMins, breakMins) {
    this.focusDurationMinutes = focusMins;
    this.breakDurationMinutes = breakMins;
    if (!this.isRunning) {
      this.resetTimer();
    }
  }

  setCustom(focusMins, breakMins) {
    const f = Math.max(15, Math.min(180, parseInt(focusMins, 10) || 25));
    const b = Math.max(5, Math.min(60, parseInt(breakMins, 10) || 5));
    this.setPreset(f, b);
  }

  syncRoomTimerToFirestore() {
    if (window.WebRTCRoom && window.WebRTCRoom.roomId && window.FirebaseSync && window.FirebaseSync.updateRoomTimer) {
      window.FirebaseSync.updateRoomTimer(window.WebRTCRoom.roomId, {
        timerEndAt: this.isRunning ? (Date.now() + this.secondsLeft * 1000) : null,
        timerMode: this.mode,
        isRunning: this.isRunning,
        secondsLeft: this.secondsLeft
      });
    }
  }

  // 4.2.2: deadline-based persistence. The browser tab can be frozen or killed
  // while YouTube/another app is in front; a saved absolute deadline lets us
  // restore the exact remaining time instead of restarting at 25:00.
  readSnapshot() {
    try {
      const raw = localStorage.getItem(TIMER_SNAPSHOT_KEY);
      if (!raw) return null;
      const s = JSON.parse(raw);
      if (!s || typeof s !== 'object') return null;
      if (Date.now() - (Number(s.savedAt) || 0) > 24 * 3600 * 1000) return null;
      return s;
    } catch (e) {
      return null;
    }
  }

  persistSnapshot() {
    try {
      const deadline = this.isRunning && this.deadlineEpoch > 0 ? this.deadlineEpoch : 0;
      localStorage.setItem(TIMER_SNAPSHOT_KEY, JSON.stringify({
        mode: this.mode,
        isRunning: this.isRunning,
        totalSeconds: this.totalSeconds,
        secondsLeft: this.secondsLeft,
        deadline,
        focusDurationMinutes: this.focusDurationMinutes,
        breakDurationMinutes: this.breakDurationMinutes,
        savedAt: Date.now(),
        sessionPomodorosCompleted: this.sessionPomodorosCompleted,
        sessionFocusMinutes: this.sessionFocusMinutes,
        sessionCoinsEarned: this.sessionCoinsEarned,
        triggersInCurrentBlock: this.triggersInCurrentBlock
      }));
      // Legacy keys kept so older restore code still understands the state.
      localStorage.setItem('lockedin_timer_state', this.isRunning ? this.mode : 'PAUSED');
      localStorage.setItem('lockedin_timer_deadline', String(deadline));
    } catch (e) {}
  }

  restoreSnapshot() {
    const s = this.readSnapshot();
    if (!s || !s.isRunning || !(Number(s.deadline) > 0)) return false;

    const deadline = Number(s.deadline);
    const remaining = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
    this.mode = s.mode === 'BREAK' ? 'BREAK' : 'FOCUS';
    this.focusDurationMinutes = Math.max(1, Number(s.focusDurationMinutes) || 25);
    this.breakDurationMinutes = Math.max(1, Number(s.breakDurationMinutes) || 2);
    this.totalSeconds = Math.max(
      1,
      Number(s.totalSeconds) || (this.mode === 'BREAK' ? this.breakDurationMinutes * 60 : this.focusDurationMinutes * 60)
    );
    this.secondsLeft = Math.min(this.totalSeconds, remaining);
    this.deadlineEpoch = deadline;
    this.sessionPomodorosCompleted = Number(s.sessionPomodorosCompleted) || 0;
    this.sessionFocusMinutes = Number(s.sessionFocusMinutes) || 0;
    this.sessionCoinsEarned = Number(s.sessionCoinsEarned) || 0;
    this.triggersInCurrentBlock = Number(s.triggersInCurrentBlock) || 0;
    this._lastAwardedMinute = Math.floor((this.totalSeconds - this.secondsLeft) / 60);
    this.isRunning = false;

    this.renderDisplay();
    this.updateModePill();
    this.updateControlsUI();

    if (remaining > 0) {
      this.startTimer(true);
      // startTimer uses the exact remaining seconds; keep the original deadline
      // so time spent in a killed tab is never added back.
      this.deadlineEpoch = deadline;
      this.persistSnapshot();
      if (this.mode === 'BREAK' && window.BreakLoop && typeof window.BreakLoop.open === 'function') {
        window.BreakLoop.open();
      }
    } else {
      this.secondsLeft = 0;
      this.isRunning = false;
      this.deadlineEpoch = 0;
      this.renderDisplay();
      this.persistSnapshot();
      this.handleCycleCompletion();
    }
    return true;
  }

  syncNativeGuard() {
    const native = window.LockedInNative;
    if (this.mode !== 'FOCUS' || !native || typeof native.startFocusSession !== 'function') return;
    if (typeof native.isGuardEnabled === 'function' && !native.isGuardEnabled()) return;
    try {
      native.startFocusSession({
        minutes: this.focusDurationMinutes,
        seconds: this.secondsLeft,
        allowlist: typeof native.getAllowlist === 'function' ? native.getAllowlist() : undefined
      });
      if (typeof native.startPresence === 'function') native.startPresence();
    } catch (e) {}
  }

  startTimer(skipSync = false) {
    if (this.isRunning) return;
    if (this.mode === 'FOCUS' && this.secondsLeft === this.totalSeconds) {
      try {
        const ps = JSON.parse(localStorage.getItem('lockedin_pomo_stats') || '{"started":0,"completed":0}');
        ps.started = (Number(ps.started) || 0) + 1;
        localStorage.setItem('lockedin_pomo_stats', JSON.stringify(ps));
      } catch (e) {}
    }
    this.isRunning = true;
    this.deadlineEpoch = Date.now() + this.secondsLeft * 1000;
    this._lastAwardedMinute = Math.floor((this.totalSeconds - this.secondsLeft) / 60);
    this.updateControlsUI();
    this.persistSnapshot();
    this.startFocusMusicIfEnabled();
    this.syncNativeGuard();

    if (this.timerInterval) clearInterval(this.timerInterval);
    this.timerInterval = setInterval(() => {
      this.tick();
    }, 1000);

    this.persistSnapshot();
    if (!skipSync) this.syncRoomTimerToFirestore();
  }

  pauseTimer(skipSync = false) {
    this.isRunning = false;
    this.deadlineEpoch = 0;
    this.persistSnapshot();
    this.stopAutoFocusMusic(600);
    if (window.LockedInNative) {
      try {
        if (typeof window.LockedInNative.stopFocusSession === 'function') window.LockedInNative.stopFocusSession();
        if (typeof window.LockedInNative.stopPresence === 'function') window.LockedInNative.stopPresence();
      } catch (e) {}
    }
    try {
      const saved = JSON.parse(localStorage.getItem('lockedin_resume_session') || 'null');
      if (saved && saved.roomId) {
        saved.timerMode = this.mode;
        saved.secondsLeft = this.secondsLeft;
        saved.ts = Date.now();
        localStorage.setItem('lockedin_resume_session', JSON.stringify(saved));
      }
    } catch (e) {}
    if (this.timerInterval) {
      clearInterval(this.timerInterval);
      this.timerInterval = null;
    }
    if (window.TriggerEngine && window.TriggerEngine.resetAndHideAllOverlays) {
      window.TriggerEngine.resetAndHideAllOverlays();
    }
    this.updateControlsUI();
    if (window.BreakLoop && typeof window.BreakLoop.close === 'function') window.BreakLoop.close();

    if (!skipSync) this.syncRoomTimerToFirestore();
  }

  resetTimer(skipSync = false) {
    this.pauseTimer(true);
    this.mode = 'FOCUS';
    this.totalSeconds = this.focusDurationMinutes * 60;
    this.secondsLeft = this.totalSeconds;
    this.triggersInCurrentBlock = 0;
    this._lastAwardedMinute = 0;
    if (window.TriggerEngine && window.TriggerEngine.resetAndHideAllOverlays) {
      window.TriggerEngine.resetAndHideAllOverlays();
    }
    this.renderDisplay();
    this.updateModePill();
    this.updateControlsUI();
    this.persistSnapshot();

    if (!skipSync) this.syncRoomTimerToFirestore();
  }

  tick() {
    if (!this.isRunning) return;

    // 4.2.2: calculate from the original deadline instead of counting interval
    // ticks, so a frozen/throttled background tab cannot lose or gain time.
    if (this.deadlineEpoch > 0) {
      const next = Math.max(0, Math.ceil((this.deadlineEpoch - Date.now()) / 1000));
      if (next !== this.secondsLeft) {
        this.secondsLeft = next;
        this.renderDisplay();
      }
    } else {
      this.secondsLeft = Math.max(0, this.secondsLeft - 1);
      this.renderDisplay();
    }

    if (this.secondsLeft <= 0) {
      this.handleCycleCompletion();
      return;
    }

    if (this.mode === 'FOCUS') {
      if (window.TriggerEngine && window.TriggerEngine.recordCleanSecond) {
        window.TriggerEngine.recordCleanSecond();
      }
      // Award missed clean minutes in one catch-up pass after a background freeze.
      const completedMinutes = Math.floor((this.totalSeconds - this.secondsLeft) / 60);
      while (this._lastAwardedMinute < completedMinutes) {
        this._lastAwardedMinute += 1;
        this.sessionFocusMinutes += 1;
        this.sessionCoinsEarned += 1;
        if (window.Leaderboard) {
          window.Leaderboard.awardCleanStudyMinute();
        }
      }
    }

    if (this.secondsLeft % 5 === 0) {
      this.persistSnapshot();
      try {
        const saved = JSON.parse(localStorage.getItem('lockedin_resume_session') || 'null');
        if (saved && saved.roomId) {
          saved.timerMode = this.mode;
          saved.secondsLeft = this.secondsLeft;
          saved.ts = Date.now();
          localStorage.setItem('lockedin_resume_session', JSON.stringify(saved));
        }
      } catch (e) {}
    }

    if (window.WebRTCRoom && window.WebRTCRoom.isHost) {
      window.WebRTCRoom.broadcastData({
        type: 'TIMER_SYNC',
        mode: this.mode,
        secondsLeft: this.secondsLeft,
        isRunning: this.isRunning
      });
    }
  }

  handleCycleCompletion() {
    if (window.StudySuite && window.StudySuite.onTimerEnd) {
      window.StudySuite.onTimerEnd(this.mode);
    }
    if (this.mode === 'FOCUS') {
      this.sessionPomodorosCompleted += 1;
      const cleanBlock = this.triggersInCurrentBlock === 0;
      let rewardMsg = '+25 bonus points!';
      if (cleanBlock) {
        if (window.Leaderboard && window.Leaderboard.awardPomodoroComplete) {
          const res = window.Leaderboard.awardPomodoroComplete(this.focusDurationMinutes, true);
          this.sessionCoinsEarned += (res.coinsEarned || 0);
          rewardMsg = `+${res.coinsEarned} 🪙 Coins, +${res.xpEarned} XP!`;
          if (res.leveledUp) rewardMsg += ` 🎉 LEVELED UP TO LVL ${res.newLevel}!`;
        } else if (window.Leaderboard) {
          window.Leaderboard.awardBlockVictoryBonus();
        }
        if (window.Soundboard) window.Soundboard.playTrigger('FOCUS_BLOCK_VICTORY', true);
      }

      // Record daily heatmap & settle Focus Duel
      if (window.GrowthFeatures && window.GrowthFeatures.onFocusComplete) {
        window.GrowthFeatures.onFocusComplete(this.focusDurationMinutes, cleanBlock);
      }
      if (window.TriggerEngine && window.TriggerEngine.clearLocalShame) {
        window.TriggerEngine.clearLocalShame('Focus block completed');
      }

      const recap = {
        minutes: this.focusDurationMinutes,
        blocks: this.sessionPomodorosCompleted,
        rescues: this.triggersInCurrentBlock
      };

      this.stopAutoFocusMusic(900);
      if (window.LockedInNative) {
        try {
          if (typeof window.LockedInNative.stopFocusSession === 'function') window.LockedInNative.stopFocusSession();
          if (typeof window.LockedInNative.stopPresence === 'function') window.LockedInNative.stopPresence();
        } catch (e) {}
      }
      this.mode = 'BREAK';
      this.totalSeconds = this.breakDurationMinutes * 60;
      this.secondsLeft = this.totalSeconds;
      this.deadlineEpoch = Date.now() + this.secondsLeft * 1000;
      this._lastAwardedMinute = 0;
      this.updateModePill();

      if (window.WebRTCRoom) window.WebRTCRoom.muteMic(false);

      if (window.BreakLoop && typeof window.BreakLoop.startBlockComplete === 'function') {
        window.BreakLoop.startBlockComplete(recap);
      } else {
        this.showToast(cleanBlock
          ? `✅ Focus block complete — ${rewardMsg} Take a real break.`
          : `✅ Focus block complete — ${this.focusDurationMinutes} min protected. Take a real break.`, 4200);
      }
    } else {
      // Break finished — invite, don't punish.
      if (window.BreakLoop && typeof window.BreakLoop.finish === 'function') {
        window.BreakLoop.finish();
      } else {
        this.showToast('☕ Break finished. Ready when you are.', 4200);
      }
      let lateTimer = 0;
      const lateCheck = setInterval(() => {
        if (this.mode === 'FOCUS') {
          clearInterval(lateCheck);
          return;
        }
        lateTimer += 5;
        if (lateTimer >= 60) {
          clearInterval(lateCheck);
          if (window.TriggerEngine) {
            window.TriggerEngine.triggerCandidate('LATE_BREAK_RETURN', 'Break ran a little long — that is human. Ready to return?');
          }
        }
      }, 5000);
    }
    this.deadlineEpoch = 0;
    this.persistSnapshot();
  }

  // Distraction Strike: Bold Red X across timer & reset current block progress
  punishAndReset() {
    this.triggersInCurrentBlock++;
    if (window.GrowthFeatures && window.GrowthFeatures.onDuelStrike) {
      window.GrowthFeatures.onDuelStrike();
    }
    const timerDisplay = document.getElementById('local-timer-display');
    if (timerDisplay) {
      timerDisplay.classList.add('timer-struck-red-x');
      setTimeout(() => {
        timerDisplay.classList.remove('timer-struck-red-x');
      }, 4000);
    }

    // Reset current focus block
    this.secondsLeft = this.focusDurationMinutes * 60;
    this.totalSeconds = this.focusDurationMinutes * 60;
    this._lastAwardedMinute = 0;
    if (this.isRunning) this.deadlineEpoch = Date.now() + this.secondsLeft * 1000;
    this.renderDisplay();
    this.persistSnapshot();
  }

  syncFromRoomDoc(roomData) {
    if (!roomData || typeof roomData.isRunning !== 'boolean') return;
    const nextMode = String(roomData.timerMode || 'FOCUS').toUpperCase();
    const shouldRun = !!roomData.isRunning;

    if (nextMode !== this.mode) {
      this.mode = nextMode;
      this.updateModePill();
    }

    if (shouldRun && roomData.timerEndAt) {
      const remaining = Math.max(0, Math.round((roomData.timerEndAt - Date.now()) / 1000));
      this.secondsLeft = remaining;
      this.deadlineEpoch = Number(roomData.timerEndAt) || this.deadlineEpoch;
      this.renderDisplay();
      if (!this.isRunning) {
        this.startTimer(true);
      }
    } else {
      if (typeof roomData.secondsLeft === 'number') {
        this.secondsLeft = Math.max(0, roomData.secondsLeft);
      }
      this.renderDisplay();
      if (this.isRunning) {
        this.pauseTimer(true);
      } else {
        this.updateControlsUI();
      }
    }
  }

  syncFromHost(data) {
    if (!this.isSyncedWithHost) return;
    this.mode = data.mode;
    this.secondsLeft = data.secondsLeft;
    this.isRunning = data.isRunning;
    this.renderDisplay();
    this.updateModePill();
  }

  renderDisplay() {
    const mins = Math.floor(this.secondsLeft / 60);
    const secs = this.secondsLeft % 60;
    const formatted = `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;

    const timerDisplay = document.getElementById('local-timer-display');
    if (timerDisplay) {
      timerDisplay.textContent = formatted;
    }

    // Update Circular Boss-Battle Focus Ring (Boss HP drains 100% -> 0%)
    const ringEl = document.getElementById('boss-ring-progress');
    const hpEl = document.getElementById('boss-ring-hp');
    if (ringEl && hpEl) {
      const total = Math.max(1, this.totalSeconds || (this.focusDurationMinutes * 60));
      const ratio = Math.max(0, Math.min(1, this.secondsLeft / total));
      const circumference = 113.1; // 2 * Math.PI * 18
      ringEl.style.strokeDashoffset = (circumference * (1 - ratio)).toFixed(2);
      const hpPct = Math.round(ratio * 100);
      hpEl.textContent = this.mode === 'BREAK' ? '☕' : `${hpPct}%`;
      ringEl.style.stroke = this.mode === 'BREAK' ? '#38bdf8' : 'var(--accent)';
    }

    // Update document title for background visibility
    document.title = `(${formatted}) LOCKED-IN Study`;
  }

  updateModePill() {
    const pill = document.querySelector('#local-user-tile .status-pill');
    if (pill) {
      if (this.mode === 'BREAK') {
        pill.textContent = 'ON BREAK';
        pill.className = 'status-pill status-break';
      } else {
        pill.textContent = 'LOCKED IN';
        pill.className = 'status-pill status-locked';
      }
    }
  }

  updateControlsUI() {
    const playBtn = document.getElementById('timer-start-btn');
    if (playBtn) {
      playBtn.textContent = this.isRunning ? '⏸️ Pause' : '▶️ Start Focus';
      playBtn.className = this.isRunning ? 'btn-timer btn-pause' : 'btn-timer btn-play';
    }
    const studyView = document.getElementById('study-room-view');
    if (studyView) {
      const glowState = !this.isRunning ? 'idle' : (this.mode === 'BREAK' ? 'break' : 'focus');
      studyView.setAttribute('data-timer-state', glowState);
    }
  }

  showToast(msg) {
    if (window.TriggerEngine) {
      window.TriggerEngine.showShameToast(msg);
    } else {
      if (window.showToast) window.showToast(msg, 3500);
      else console.log('[StudyTimer]', msg);
    }
  }
}

window.StudyTimer = new StudyTimerManager();

(function bindFocusMusicToggle() {
  const attach = () => {
    const btn = document.getElementById('btn-focus-music-toggle');
    if (!btn || !window.StudyTimer) return;
    window.StudyTimer.syncFocusMusicButtonUI();
    btn.addEventListener('click', () => {
      const next = !window.StudyTimer.isFocusMusicEnabled();
      try { localStorage.setItem('lockedin_focus_music_auto', next ? '1' : '0'); } catch (e) {}
      window.StudyTimer.syncFocusMusicButtonUI();
      if (next) {
        if (window.StudyTimer.isRunning && window.StudyTimer.mode === 'FOCUS') {
          window.StudyTimer.startFocusMusicIfEnabled();
        }
        if (window.showToast) window.showToast('🎵 Focus Music Auto-Start ON (plays on Focus start)');
      } else {
        window.StudyTimer.stopAutoFocusMusic(500);
        if (window.showToast) window.showToast('🔇 Focus Music Auto-Start OFF');
      }
    });
  };
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', attach, { once: true });
  } else {
    attach();
  }
})();

// 4.2.2: save on hide, catch up on return. This is what makes a killed TWA tab
// come back with the real remaining time instead of a fresh 25:00 block.
(function bindTimerLifecycle() {
  const save = () => {
    if (window.StudyTimer) window.StudyTimer.persistSnapshot();
  };
  const catchUp = () => {
    const timer = window.StudyTimer;
    if (!timer || !timer.isRunning || !(timer.deadlineEpoch > 0)) return;
    const remaining = Math.max(0, Math.ceil((timer.deadlineEpoch - Date.now()) / 1000));
    const wasAboveZero = timer.secondsLeft > 0;
    if (remaining !== timer.secondsLeft) {
      timer.secondsLeft = remaining;
      timer.renderDisplay();
    }
    if (wasAboveZero && remaining <= 0) {
      timer.handleCycleCompletion();
      return;
    }
    timer.persistSnapshot();
  };
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) save(); else catchUp();
  }, { passive: true });
  window.addEventListener('pagehide', save, { passive: true });
  window.addEventListener('pageshow', catchUp, { passive: true });
})();
