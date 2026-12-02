/**
 * 4.3: gentle real-break loop.
 * A focus block ends with a 2-minute recovery window, a breathing cue,
 * one tiny win recap, and a calm "ready when you are" return.
 */
(function () {
  const MODAL_ID = 'break-loop-modal';
  const TIPS = [
    'Inhale slowly… exhale longer.',
    'Sip some water. Unclench your jaw.',
    'Look 20 feet away and relax your eyes.',
    'Stand up, stretch, roll your shoulders.',
    'No phone scrolling. Let your brain breathe.'
  ];

  let uiTimer = null;
  let openedAt = 0;
  let lastTip = -1;
  let finished = false;

  function q(id) {
    return document.getElementById(id);
  }

  function fmt(totalSeconds) {
    const s = Math.max(0, Math.floor(Number(totalSeconds) || 0));
    return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`;
  }

  function showRecap(stats) {
    const row = q('break-recap-row');
    if (!row || !stats) return;
    const minutes = Math.max(0, Number(stats.minutes) || 0);
    const blocks = Math.max(0, Number(stats.blocks) || 0);
    const rescues = Math.max(0, Number(stats.rescues) || 0);
    row.innerHTML = `✨ Protected <strong>${minutes} clean min</strong> · ${blocks} block${blocks === 1 ? '' : 's'} · ${rescues} gentle rescue${rescues === 1 ? '' : 's'}`;
    row.classList.remove('hidden');
  }

  function render() {
    const timer = window.StudyTimer;
    if (!timer) return;
    const timerEl = q('break-loop-timer');
    if (timerEl) timerEl.textContent = finished ? '00:00' : fmt(timer.secondsLeft);

    const tipEl = q('break-loop-tip');
    if (tipEl) {
      const index = Math.floor((Date.now() - openedAt) / 18000) % TIPS.length;
      if (index !== lastTip) {
        lastTip = index;
        tipEl.textContent = TIPS[index];
      }
    }
  }

  function open() {
    const modal = q(MODAL_ID);
    if (!modal) return;
    modal.classList.remove('hidden');
    openedAt = Date.now();
    lastTip = -1;
    render();
    if (uiTimer) clearInterval(uiTimer);
    uiTimer = setInterval(render, 500);
  }

  function close() {
    const modal = q(MODAL_ID);
    if (modal) modal.classList.add('hidden');
    if (uiTimer) {
      clearInterval(uiTimer);
      uiTimer = null;
    }
  }

  function startBlockComplete(stats) {
    finished = false;
    const modal = q(MODAL_ID);
    const title = q('break-loop-title');
    const intro = modal ? modal.querySelector('small') : null;
    const readyBtn = q('btn-break-ready');
    if (title) title.textContent = 'Real Break';
    if (intro) intro.textContent = 'You earned this. Reset before the next block.';
    if (readyBtn) readyBtn.textContent = 'Ready to lock back in →';
    showRecap(stats);
    open();
  }

  function finish() {
    finished = true;
    const modal = q(MODAL_ID);
    const title = q('break-loop-title');
    const intro = modal ? modal.querySelector('small') : null;
    const readyBtn = q('btn-break-ready');
    if (title) title.textContent = 'Break Finished';
    if (intro) intro.textContent = 'Nice reset. Return whenever you feel ready.';
    if (readyBtn) readyBtn.textContent = 'Start next focus block →';
    render();
    open();
  }

  function ready() {
    const timer = window.StudyTimer;
    if (!timer) return;
    if (timer.isRunning) timer.pauseTimer(true);
    timer.mode = 'FOCUS';
    timer.totalSeconds = timer.focusDurationMinutes * 60;
    timer.secondsLeft = timer.totalSeconds;
    timer.deadlineEpoch = 0;
    timer.triggersInCurrentBlock = 0;
    timer._lastAwardedMinute = 0;
    if (timer.updateModePill) timer.updateModePill();
    if (timer.renderDisplay) timer.renderDisplay();
    if (timer.updateControlsUI) timer.updateControlsUI();
    timer.startTimer();
    close();
    if (window.showToast) window.showToast('Welcome back — new focus block started.', 2800);
  }

  function bind() {
    q('btn-break-ready')?.addEventListener('click', ready);
    q('btn-break-brain')?.addEventListener('click', () => {
      document.querySelector('.room-drawer-tab-btn[data-roomtab="brain"]')?.click();
      if (window.showToast) window.showToast('🧠 Quick puzzle opened — your break is still running.', 2600);
    });
    q('btn-break-close')?.addEventListener('click', close);
    q('break-loop-backdrop')?.addEventListener('click', close);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bind, { once: true });
  } else {
    bind();
  }

  window.BreakLoop = { open, close, startBlockComplete, finish, ready, render, showRecap };
})();
