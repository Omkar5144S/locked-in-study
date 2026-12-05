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

    // Problem Sprint (2m/Q) state
    this.problemSprintMode = false;
    this.sprintQuestionNum = 1;
    this.sprintLapSeconds = 0;
    this.sprintLapLimitSeconds = 120;
    this.sprintOvertimePulsed = false;
    this._sprintLastTickAt = 0;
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
        triggersInCurrentBlock: this.triggersInCurrentBlock,
        problemSprintMode: this.problemSprintMode,
        sprintQuestionNum: this.sprintQuestionNum,
        sprintLapSeconds: this.sprintLapSeconds,
        sprintLapLimitSeconds: this.sprintLapLimitSeconds,
        sprintOvertimePulsed: this.sprintOvertimePulsed
      }));
      // Legacy keys kept so older restore code still understands the state.
      localStorage.setItem('lockedin_timer_state', this.isRunning ? this.mode : 'PAUSED');
      localStorage.setItem('lockedin_timer_deadline', String(deadline));
    } catch (e) {}
  }

  restoreSnapshot() {
    const s = this.readSnapshot();
    if (s) {
      this.problemSprintMode = !!s.problemSprintMode;
      this.sprintQuestionNum = Math.max(1, Number(s.sprintQuestionNum) || 1);
      this.sprintLapSeconds = Math.max(0, Number(s.sprintLapSeconds) || 0);
      this.sprintLapLimitSeconds = Math.max(1, Number(s.sprintLapLimitSeconds) || 120);
      this.sprintOvertimePulsed = !!s.sprintOvertimePulsed;
    }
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
    if (this.problemSprintMode) this._sprintLastTickAt = Date.now();
    this.updateControlsUI();
    this.persistSnapshot();
    this.startFocusMusicIfEnabled();
    this.syncNativeGuard();
    window.LockedInNative?.setKeepScreenOn?.(true);
    window.triggerHapticFeedback?.(12);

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
        if (typeof window.LockedInNative.setKeepScreenOn === 'function') window.LockedInNative.setKeepScreenOn(false);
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
    this.sprintLapSeconds = 0;
    this.sprintOvertimePulsed = false;
    this._sprintLastTickAt = 0;
    if (window.TriggerEngine && window.TriggerEngine.resetAndHideAllOverlays) {
      window.TriggerEngine.resetAndHideAllOverlays();
    }
    this.renderDisplay();
    this.updateModePill();
    this.updateControlsUI();
    this.updateSprintHUD();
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
      if (this.problemSprintMode) {
        const nowMs = Date.now();
        const deltaSec = this._sprintLastTickAt > 0
          ? Math.max(1, Math.round((nowMs - this._sprintLastTickAt) / 1000))
          : 1;
        this._sprintLastTickAt = nowMs;
        this.sprintLapSeconds += deltaSec;
        if (this.sprintLapSeconds > this.sprintLapLimitSeconds && !this.sprintOvertimePulsed) {
          this.sprintOvertimePulsed = true;
          window.triggerHapticFeedback?.([18, 40, 18]);
        }
        this.updateSprintHUD();
      }
      if (window.TriggerEngine && window.TriggerEngine.recordCleanSecond) {
        window.TriggerEngine.recordCleanSecond();
      }
      // Award missed clean minutes in one catch-up pass after a background freeze.
      const completedMinutes = Math.floor((this.totalSeconds - this.secondsLeft) / 60);
      while (this._lastAwardedMinute < completedMinutes) {
        this._lastAwardedMinute += 1;
        this.sessionFocusMinutes += 1;
        const coinMult = window.__LOCKEDIN_CAM_VERIFIED__ ? 2 : 1;
        const phoneDownMult = window.PhoneDownMonitor?.consumeMinuteMultiplier?.() || 1;
        this.sessionCoinsEarned += coinMult;
        if (window.Leaderboard) {
          window.Leaderboard.awardCleanStudyMinute(phoneDownMult);
          for (let c = 1; c < coinMult; c++) {
            window.Leaderboard.currentUser.coins = (window.Leaderboard.currentUser.coins || 0) + 1;
            window.Leaderboard.saveCurrentUser();
            window.Leaderboard.renderHUD();
          }
        }
        // Camera-Off 25-minute gentle check-in
        if (!window.__LOCKEDIN_CAM_VERIFIED__ && this._lastAwardedMinute > 0 && this._lastAwardedMinute % 25 === 0) {
          this.triggerCamOffCheckIn();
        }
        // Jarvis Study Check-In (15m or 25m if enabled)
        const jarvisMins = parseInt(localStorage.getItem('lockedin_jarvis_checkin_mins') || '0', 10);
        if (jarvisMins > 0 && this._lastAwardedMinute > 0 && this._lastAwardedMinute % jarvisMins === 0) {
          if (typeof window.triggerJarvisCheckIn === 'function') {
            window.triggerJarvisCheckIn(this._lastAwardedMinute);
          }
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
    // Note: Room timer sync uses syncRoomTimerToFirestore() on start/pause/reset rather than per-second event writes.
  }

  handleCycleCompletion() {
    if (window.StudySuite && window.StudySuite.onTimerEnd) {
      window.StudySuite.onTimerEnd(this.mode);
    }
    if (this.mode === 'FOCUS') {
      this.sessionPomodorosCompleted += 1;
      window.triggerHapticFeedback?.([12, 28, 16]);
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
      let blockCoins = 0;
      if (cleanBlock && window.Leaderboard && window.Leaderboard.awardPomodoroComplete) {
        blockCoins = Math.max(25, this.focusDurationMinutes);
      }
      if (typeof window.recordFocusStreak === 'function') {
        window.recordFocusStreak();
      }
      if (window.GrowthFeatures && window.GrowthFeatures.onFocusComplete) {
        window.GrowthFeatures.onFocusComplete(this.focusDurationMinutes, cleanBlock);
      }
      const duelBonus = (window.GrowthFeatures && window.GrowthFeatures.lastDuelBonus) || 0;
      if (window.TriggerEngine && window.TriggerEngine.clearLocalShame) {
        window.TriggerEngine.clearLocalShame('Focus block completed');
      }

      const recap = {
        minutes: this.focusDurationMinutes,
        blocks: this.sessionPomodorosCompleted,
        rescues: this.triggersInCurrentBlock
      };

      // Show End-of-Session Shareable Focus Receipt Card
      if (typeof window.showSessionRecap === 'function') {
        const subjectEl = document.getElementById('local-subject-goal') || document.getElementById('input-subject-goal');
        const deskSel = document.getElementById('local-desk-status-select');
        const subjectVal = (subjectEl?.value || subjectEl?.textContent || '').trim();
        const deskVal = (deskSel?.value || '').trim();
        const goalDisplay = subjectVal || deskVal || 'Deep Focus';
        const nameVal = (document.getElementById('input-display-name')?.value || localStorage.getItem('lockedin_display_name') || 'Scholar').trim();
        let doneTasks = 0;
        try {
          const todos = JSON.parse(localStorage.getItem('lockedin_session_todos') || '[]');
          doneTasks = todos.filter(t => t && t.done).length;
        } catch (e) {}
        window.showSessionRecap({
          name: nameVal,
          goal: goalDisplay,
          cleanMinutes: this.focusDurationMinutes,
          pomodoros: this.sessionPomodorosCompleted,
          tasksDone: doneTasks,
          coins: blockCoins + duelBonus,
          duelBonus,
          streak: window.GrowthFeatures?.getCurrentStreak ? window.GrowthFeatures.getCurrentStreak() : 1,
          fromTimerCompletion: true
        });
      }

      // Offer 1-tap +15m Flow State alongside Start Break
      const flowBar = document.getElementById('flow-overtime-bar');
      if (flowBar) flowBar.classList.remove('hidden');

      this.stopAutoFocusMusic(900);
      if (window.LockedInNative) {
        try {
          if (typeof window.LockedInNative.setKeepScreenOn === 'function') window.LockedInNative.setKeepScreenOn(false);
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

      if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function') {
        window.dispatchEvent(new CustomEvent('lockedin:break-start', {
          detail: { focusMinutes: this.focusDurationMinutes, breakMinutes: this.breakDurationMinutes }
        }));
      }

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
    if (!this.isSyncedWithHost) return;
    if (!roomData || typeof roomData.isRunning !== 'boolean') return;
    const nextMode = String(roomData.timerMode || 'FOCUS').toUpperCase();
    const shouldRun = !!roomData.isRunning;

    if (nextMode !== this.mode) {
      this.mode = nextMode;
      this.updateModePill();
    }

    if (shouldRun) {
      const endAt = Number(roomData.timerEndAt) || 0;
      let remaining = endAt > 0 ? Math.max(0, Math.ceil((endAt - Date.now()) / 1000)) : 0;
      if (remaining <= 0) {
        // Stale (already-elapsed) or missing host deadline: fall back to the
        // host's own secondsLeft, then to a fresh full block. Without this the
        // clock sat at 00:00 while the room still reported "running" and could
        // not be started again, because startTimer() re-anchored a zero deadline.
        const hostSeconds = Math.round(Number(roomData.secondsLeft) || 0);
        remaining = hostSeconds > 0 ? hostSeconds : (this.totalSeconds || this.focusDurationMinutes * 60);
      }
      if (remaining > this.totalSeconds) this.totalSeconds = remaining;
      this.secondsLeft = remaining;
      this.deadlineEpoch = Date.now() + remaining * 1000;
      this.renderDisplay();
      if (!this.isRunning) {
        this.startTimer(true);
      } else {
        this._lastAwardedMinute = Math.floor((this.totalSeconds - this.secondsLeft) / 60);
        this.persistSnapshot();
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

  // Apply the host's mode/remaining time, then drive the state through
  // startTimer()/pauseTimer() so the interval and deadline always match the
  // reported running flag (a bare isRunning assignment used to leave the
  // display frozen while still claiming the session was running).
  syncFromHost(data) {
    if (!this.isSyncedWithHost || !data) return;
    const nextMode = String(data.mode || this.mode).toUpperCase() === 'BREAK' ? 'BREAK' : 'FOCUS';
    const nextSeconds = Math.max(0, Math.round(Number(data.secondsLeft) || 0));
    const shouldRun = !!data.isRunning && nextSeconds > 0;

    this.mode = nextMode;
    this.secondsLeft = nextSeconds;
    if (nextSeconds > this.totalSeconds) this.totalSeconds = nextSeconds;
    this.renderDisplay();
    this.updateModePill();

    if (shouldRun) {
      if (this.isRunning) {
        // Already ticking — re-anchor the deadline to the host's remaining time.
        this.deadlineEpoch = Date.now() + nextSeconds * 1000;
        this._lastAwardedMinute = Math.floor((this.totalSeconds - nextSeconds) / 60);
        this.persistSnapshot();
      } else {
        this.startTimer(true);
      }
    } else if (this.isRunning) {
      this.pauseTimer(true);
    } else {
      this.deadlineEpoch = 0;
      this.updateControlsUI();
    }
  }

  renderDisplay() {
    const mins = Math.floor(this.secondsLeft / 60);
    const secs = this.secondsLeft % 60;
    const formatted = `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;

    const timerDisplay = document.getElementById('local-timer-display');
    if (timerDisplay) {
      timerDisplay.textContent = formatted;
    }

    // Update Circular Boss-Battle Focus Ring & Main Circular Focus Arc
    const total = Math.max(1, this.totalSeconds || (this.focusDurationMinutes * 60));
    const ratio = Math.max(0, Math.min(1, this.secondsLeft / total));
    const ringEl = document.getElementById('boss-ring-progress');
    const hpEl = document.getElementById('boss-ring-hp');
    if (ringEl && hpEl) {
      const circumference = 113.1; // 2 * Math.PI * 18
      ringEl.style.strokeDashoffset = (circumference * (1 - ratio)).toFixed(2);
      const hpPct = Math.round(ratio * 100);
      hpEl.innerHTML = this.mode === 'BREAK' ? (window.iconSvg ? window.iconSvg('coffee') : 'Break') : `${hpPct}%`;
      ringEl.style.stroke = this.mode === 'BREAK' ? '#38bdf8' : 'var(--accent)';
    }
    const focusArcEl = document.getElementById('focus-arc-progress');
    if (focusArcEl) {
      const arcCircumference = 339.29; // 2 * Math.PI * 54
      focusArcEl.style.strokeDashoffset = (arcCircumference * (1 - ratio)).toFixed(2);
      focusArcEl.style.stroke = this.mode === 'BREAK' ? '#38bdf8' : 'var(--accent)';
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
      playBtn.innerHTML = this.isRunning
        ? `${window.iconSvg ? window.iconSvg('pause') : ''} Pause`
        : `${window.iconSvg ? window.iconSvg('play') : ''} Start Focus`;
      playBtn.className = this.isRunning ? 'btn-timer btn-pause' : 'btn-timer btn-play';
    }
    const isFocusing = !!(this.isRunning && this.mode !== 'BREAK');
    document.body.classList.toggle('zen-focus-active', isFocusing);
    window.StudyPets?.renderDeskPet?.();
    const studyView = document.getElementById('study-room-view');
    if (studyView) {
      const glowState = !this.isRunning ? 'idle' : (this.mode === 'BREAK' ? 'break' : 'focus');
      studyView.setAttribute('data-timer-state', glowState);
    }
    window.dispatchEvent(new Event('lockedin:timer-state'));
  }

  triggerCamOffCheckIn() {
    if (this._camOffCheckInTimeout) clearTimeout(this._camOffCheckInTimeout);
    const existing = document.getElementById('cam-off-checkin-toast');
    if (existing) existing.remove();

    const card = document.createElement('div');
    card.id = 'cam-off-checkin-toast';
    card.className = 'jarvis-checkin-card';
    card.innerHTML = `
      <div style="font-weight:700; font-size:0.86rem; margin-bottom:6px;">Quick check-in: Still locked in?</div>
      <div style="display:flex; gap:8px;">
        <button type="button" id="btn-checkin-yes" class="btn-primary-action" style="flex:1; min-height:44px; font-size:0.8rem;">Yes, on track</button>
        <button type="button" id="btn-checkin-break" class="mod-btn" style="flex:1; min-height:44px; font-size:0.8rem;">Taking a break</button>
      </div>
    `;
    document.body.appendChild(card);

    const setTileStatus = (isIdle) => {
      const pill = document.querySelector('#local-user-tile .status-pill');
      if (!pill) return;
      if (isIdle) {
        pill.textContent = 'Away / Idle';
        pill.className = 'status-pill status-idle';
      } else {
        this.updateModePill();
      }
    };

    card.querySelector('#btn-checkin-yes')?.addEventListener('click', () => {
      clearTimeout(this._camOffCheckInTimeout);
      setTileStatus(false);
      card.remove();
      if (window.showToast) window.showToast('✅ Great — stay locked in!');
    });

    card.querySelector('#btn-checkin-break')?.addEventListener('click', () => {
      clearTimeout(this._camOffCheckInTimeout);
      setTileStatus(true);
      this.pauseTimer(true);
      card.remove();
    });

    // If unacknowledged for 3 minutes, shift tile badge to amber Away / Idle
    this._camOffCheckInTimeout = setTimeout(() => {
      setTileStatus(true);
      if (document.body.contains(card)) card.remove();
    }, 180000);
  }

  startProblemSprint(totalMinutes = 30) {
    this.problemSprintMode = true;
    this.sprintQuestionNum = 1;
    this.sprintLapSeconds = 0;
    this.sprintOvertimePulsed = false;
    this._sprintLastTickAt = Date.now();
    const mins = Math.max(10, Math.min(180, parseInt(totalMinutes, 10) || 30));
    const brk = mins >= 45 ? 10 : 5;
    this.setPreset(mins, brk);
    this.updateSprintHUD();
    if (!this.isRunning) this.startTimer(false);
    if (window.showToast) window.showToast('⚡ Problem Sprint (2m/Q) started! Tap Log Trap & Next Q if stuck.', 3200);
  }

  stopProblemSprint() {
    this.problemSprintMode = false;
    this.sprintLapSeconds = 0;
    this.sprintOvertimePulsed = false;
    this._sprintLastTickAt = 0;
    this.updateSprintHUD();
  }

  nextSprintQuestion(logTrap = false) {
    if (!this.problemSprintMode) return;
    const qNum = this.sprintQuestionNum;
    const elapsedSec = Math.max(0, Math.round(this.sprintLapSeconds));
    if (logTrap) {
      try {
        const activeSubj = (
          localStorage.getItem('lockedin_active_subject') ||
          document.getElementById('desk-subject-select')?.value ||
          document.getElementById('quick-start-subject-select')?.value ||
          'General'
        ).trim() || 'General';
        const mm = Math.floor(elapsedSec / 60);
        const ss = elapsedSec % 60;
        const elapsedText = `${mm}:${String(ss).padStart(2, '0')}`;
        const now = new Date();
        const pad = (n) => String(n).padStart(2, '0');
        const localDate = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
        const list = JSON.parse(localStorage.getItem('lockedin_mistake_book') || '[]');
        const nextList = Array.isArray(list) ? list : [];
        nextList.unshift({
          id: `sprint-${Date.now()}`,
          subject: activeSubj,
          chapter: 'Problem Sprint (2m/Q)',
          topic: `Q#${qNum}`,
          q: `${activeSubj} · Problem Sprint Q#${qNum}`,
          explanation: `Skipped at ${elapsedText} (2m/Q sprint) — review concept & speed trap.`,
          trap: `Sprint Q#${qNum} (${elapsedText})`,
          missCount: 1,
          streak: 0,
          mastered: false,
          lastMissedAt: now.toISOString(),
          date: localDate
        });
        localStorage.setItem('lockedin_mistake_book', JSON.stringify(nextList.slice(0, 150)));
        if (typeof window.renderLockdownModeData === 'function') window.renderLockdownModeData();
        if (window.showToast) window.showToast(`🎯 Q#${qNum} logged to Error Bank (${activeSubj})`, 2600);
      } catch (e) {}
    }
    this.sprintQuestionNum += 1;
    this.sprintLapSeconds = 0;
    this.sprintOvertimePulsed = false;
    this._sprintLastTickAt = Date.now();
    window.triggerHapticFeedback?.(12);
    this.updateSprintHUD();
  }

  updateSprintHUD() {
    const hud = document.getElementById('problem-sprint-hud');
    if (!hud) return;
    const active = !!(this.problemSprintMode && this.mode === 'FOCUS');
    hud.classList.toggle('hidden', !active);
    if (!active) return;

    const qLabel = document.getElementById('sprint-question-label');
    const lapTimeEl = document.getElementById('sprint-lap-time');
    const ringEl = document.getElementById('sprint-lap-ring-progress');
    const isOver = this.sprintLapSeconds > this.sprintLapLimitSeconds;
    hud.classList.toggle('is-overtime', isOver);

    if (qLabel) qLabel.textContent = `Q#${this.sprintQuestionNum}`;
    const mm = Math.floor(this.sprintLapSeconds / 60);
    const ss = Math.floor(this.sprintLapSeconds % 60);
    if (lapTimeEl) lapTimeEl.textContent = `${String(mm).padStart(2, '0')}:${String(ss).padStart(2, '0')} / 02:00`;
    if (ringEl) {
      const circumference = 2 * Math.PI * 16; // r = 16 -> ~100.53
      const ratio = Math.min(1, this.sprintLapSeconds / this.sprintLapLimitSeconds);
      ringEl.style.strokeDasharray = `${circumference.toFixed(2)}`;
      ringEl.style.strokeDashoffset = `${(circumference * (1 - ratio)).toFixed(2)}`;
    }
  }

  extendFlowState(extraMinutes = 15) {
    const flowBar = document.getElementById('flow-overtime-bar');
    if (flowBar) flowBar.classList.add('hidden');
    if (window.BreakLoop && typeof window.BreakLoop.close === 'function') window.BreakLoop.close();
    this.mode = 'FOCUS';
    this.totalSeconds = extraMinutes * 60;
    this.secondsLeft = this.totalSeconds;
    this._lastAwardedMinute = 0;
    this.updateModePill();
    this.renderDisplay();
    this.startTimer(false);
    if (window.showToast) window.showToast(`🌊 +${extraMinutes}m Flow State started!`);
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
      window.StudyPets?.renderDeskPet?.();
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
    const syncToggle = document.getElementById('sync-host-timer-toggle');
    if (syncToggle) {
      syncToggle.checked = !!window.StudyTimer.isSyncedWithHost;
      syncToggle.addEventListener('change', () => {
        window.StudyTimer.isSyncedWithHost = !!syncToggle.checked;
        if (window.showToast) {
          window.showToast(syncToggle.checked ? '🔗 Syncing timer with host' : '⏱️ Timer is now independent');
        }
      });
    }

    const customBtn = document.getElementById('btn-custom-timer-preset');
    const customPop = document.getElementById('custom-timer-popover');
    const closeCustomBtn = document.getElementById('btn-close-custom-timer');
    const applyCustomBtn = document.getElementById('btn-apply-custom-timer');
    if (customBtn && customPop) {
      customBtn.addEventListener('click', () => customPop.classList.toggle('hidden'));
    }
    if (closeCustomBtn && customPop) {
      closeCustomBtn.addEventListener('click', () => customPop.classList.add('hidden'));
    }
    if (applyCustomBtn && customPop) {
      applyCustomBtn.addEventListener('click', () => {
        const fInput = document.getElementById('custom-focus-mins');
        const bInput = document.getElementById('custom-break-mins');
        const focusM = Math.max(5, Math.min(180, parseInt(fInput?.value || '40', 10) || 40));
        const breakM = Math.max(1, Math.min(45, parseInt(bInput?.value || '8', 10) || 8));
        document.querySelectorAll('.preset-btn').forEach(b => b.classList.remove('active'));
        customBtn?.classList.add('active');
        window.StudyTimer.setPreset(focusM, breakM);
        customPop.classList.add('hidden');
        if (window.showToast) window.showToast(`⏱️ Custom rhythm set: ${focusM}m focus / ${breakM}m break`);
      });
    }

    const flowBtn = document.getElementById('btn-flow-extend');
    const breakNowBtn = document.getElementById('btn-start-break-now');
    if (flowBtn) {
      flowBtn.addEventListener('click', () => window.StudyTimer.extendFlowState(15));
    }
    if (breakNowBtn) {
      breakNowBtn.addEventListener('click', () => {
        const flowBar = document.getElementById('flow-overtime-bar');
        if (flowBar) flowBar.classList.add('hidden');
        if (!window.StudyTimer.isRunning) window.StudyTimer.startTimer(false);
      });
    }

    document.getElementById('btn-sprint-next-q')?.addEventListener('click', () => {
      window.StudyTimer?.nextSprintQuestion(false);
    });
    document.getElementById('btn-sprint-log-trap')?.addEventListener('click', () => {
      window.StudyTimer?.nextSprintQuestion(true);
    });
    document.getElementById('btn-sprint-preset')?.addEventListener('click', () => {
      document.querySelectorAll('.preset-btn').forEach((b) => b.classList.remove('active'));
      document.getElementById('btn-sprint-preset')?.classList.add('active');
      window.StudyTimer?.startProblemSprint(30);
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
