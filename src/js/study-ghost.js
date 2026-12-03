/**
 * Co-Study Ghost Mode for Solo Late-Night Sessions
 * Pairs solo scholars (activePeers === 1) with a simulated top-grinder study partner card
 * featuring a live synced countdown ring, quiet desk status updates, and milestone check-ins.
 */

const GHOST_PROFILES = [
  { name: 'Aarav_JEE', initials: 'AJ', subject: '50m Deep Focus', statuses: ['Solving Problems', 'Reviewing Derivations', 'Timed PYQ Sprint'] },
  { name: 'Meera_STEM', initials: 'MS', subject: 'Organic & Calculus', statuses: ['Solving Problems', 'Reading / Notes', 'Active Recall'] }
];

let ghostActive = false;
let ghostProfileIdx = 0;
let ghostTickId = null;
let lastMilestoneMin = -1;

function formatTimer(sec) {
  const s = Math.max(0, parseInt(sec, 10) || 0);
  const m = String(Math.floor(s / 60)).padStart(2, '0');
  const rem = String(s % 60).padStart(2, '0');
  return `${m}:${rem}`;
}

function getActiveProfile() {
  return GHOST_PROFILES[ghostProfileIdx % GHOST_PROFILES.length];
}

function updateToggleButtons() {
  document.querySelectorAll('.study-ghost-toggle-btn').forEach((btn) => {
    const isMobile = btn.id === 'btn-mobile-study-ghost';
    if (ghostActive) {
      btn.classList.add('is-active');
      btn.innerHTML = isMobile
        ? 'Ghost: ON'
        : `<span>${window.iconSvg ? window.iconSvg('users') : ''} Study Ghost: ON</span>`;
    } else {
      btn.classList.remove('is-active');
      btn.innerHTML = isMobile
        ? '+ Ghost'
        : `<span>${window.iconSvg ? window.iconSvg('users') : ''} + Add Study Ghost</span>`;
    }
  });
}

function syncGhostTile() {
  const tile = document.getElementById('tile-study-ghost');
  if (!tile) return;
  const timer = window.StudyTimer;
  const secondsLeft = timer ? timer.secondsLeft : 1500;
  const totalSeconds = timer ? Math.max(1, timer.totalSeconds) : 1500;
  const pct = Math.max(0, Math.min(100, Math.round((secondsLeft / totalSeconds) * 100)));

  const timerEl = tile.querySelector('.ghost-timer-display');
  if (timerEl) timerEl.textContent = formatTimer(secondsLeft);

  const ringEl = tile.querySelector('.ghost-ring-progress');
  const pctEl = tile.querySelector('.ghost-ring-percent');
  if (pctEl) pctEl.textContent = `${pct}%`;
  if (ringEl) {
    const circ = 2 * Math.PI * 18;
    ringEl.style.strokeDasharray = String(circ);
    ringEl.style.strokeDashoffset = String(circ * (1 - pct / 100));
  }

  const profile = getActiveProfile();
  const statusEl = tile.querySelector('.ghost-desk-status');
  if (statusEl && timer) {
    const elapsedMins = Math.floor((totalSeconds - secondsLeft) / 60);
    const idx = Math.floor(elapsedMins / 10) % profile.statuses.length;
    statusEl.textContent = profile.statuses[idx];

    if (timer.isRunning && elapsedMins > 0 && elapsedMins !== lastMilestoneMin && elapsedMins % 15 === 0) {
      lastMilestoneMin = elapsedMins;
      window.showToast?.(`${profile.name} hit ${elapsedMins}m locked in — keep going!`, 2800);
    }
  }
}

function mountGhostTile() {
  const grid = document.getElementById('study-grid');
  if (!grid || document.getElementById('tile-study-ghost')) return;

  const profile = getActiveProfile();
  const tile = document.createElement('div');
  tile.id = 'tile-study-ghost';
  tile.className = 'study-tile remote-tile study-ghost-tile';
  tile.innerHTML = `
    <div class="video-container">
      <div class="tile-avatar-card">
        <div class="avatar-circle ghost-avatar-circle">${profile.initials}</div>
        <span class="avatar-title">${profile.name}</span>
        <span class="avatar-status ghost-desk-status">${profile.statuses[0]}</span>
      </div>
    </div>
    <div class="tile-hud">
      <div class="hud-top">
        <span class="user-badge">${profile.name}</span>
        <span class="subject-badge">${profile.subject}</span>
        <span class="points-pill">Co-Study Ghost</span>
      </div>
      <div class="hud-bottom">
        <div class="boss-timer-wrap" title="Synced Study Ghost countdown">
          <div class="boss-ring-box">
            <svg class="boss-ring-svg" viewBox="0 0 44 44">
              <circle class="boss-ring-bg" cx="22" cy="22" r="18"></circle>
              <circle class="boss-ring-progress ghost-ring-progress" cx="22" cy="22" r="18"></circle>
            </svg>
            <span class="ghost-ring-percent" aria-label="Remaining time percentage">100%</span>
          </div>
          <div class="timer-display ghost-timer-display">25:00</div>
        </div>
        <span class="status-pill status-locked">LOCKED IN</span>
      </div>
    </div>
  `;
  grid.appendChild(tile);
  syncGhostTile();

  clearInterval(ghostTickId);
  ghostTickId = setInterval(() => {
    if (!document.hidden) syncGhostTile();
  }, 1000);
}

function unmountGhostTile() {
  clearInterval(ghostTickId);
  ghostTickId = null;
  document.getElementById('tile-study-ghost')?.remove();
}

export function toggleStudyGhost(forceState) {
  ghostActive = typeof forceState === 'boolean' ? forceState : !ghostActive;
  if (ghostActive) {
    ghostProfileIdx = (ghostProfileIdx + 1) % GHOST_PROFILES.length;
    lastMilestoneMin = -1;
    mountGhostTile();
    window.showToast?.(`Co-Study Ghost active: ${getActiveProfile().name} joined your desk`, 2600);
  } else {
    unmountGhostTile();
    window.showToast?.('Co-Study Ghost dismissed', 2000);
  }
  updateToggleButtons();
}

export function updateSoloVisibility(activeCount = 1) {
  const isSolo = activeCount <= 1;
  document.querySelectorAll('.study-ghost-toggle-btn').forEach((btn) => {
    btn.classList.toggle('hidden', !isSolo);
  });
  if (!isSolo && ghostActive) {
    ghostActive = false;
    unmountGhostTile();
    updateToggleButtons();
  }
}

function initStudyGhost() {
  document.querySelectorAll('.study-ghost-toggle-btn').forEach((btn) => {
    btn.addEventListener('click', () => toggleStudyGhost());
  });
  updateSoloVisibility(1);
  updateToggleButtons();
}

if (typeof document !== 'undefined') {
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initStudyGhost);
  } else {
    initStudyGhost();
  }
}

if (typeof window !== 'undefined') {
  window.StudyGhost = {
    toggle: toggleStudyGhost,
    updateSoloVisibility
  };
}
