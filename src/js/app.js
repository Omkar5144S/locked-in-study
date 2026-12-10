/**
 * LOCKED-IN: Main Application Coordinator
 * Binds UI controls, lobby flow, grid rendering, Admin Studio,
 * drawers, Push-to-Talk keyboard handlers, and room lifecycle.
 */

import { BYOK_TUTORIAL_VIDEO_URL } from './config.js';
import {
  readLocalStreakState,
  recordCompletedStudyStreak
} from './streak-utils.js';
import {
  joinWithLocalFallback,
  normalizeRoomVisibility,
  filterDirectoryRooms,
  canDirectJoinRoom,
  validatePrivateRoomCodeEntry,
  MAX_ROOM_CAPACITY,
  isRoomAtCapacity,
  describeRoomJoinError
} from './room-join-helpers.js';
import {
  STUDENT_PROFILE_KEY,
  DEFAULT_STUDENT_PROFILE,
  normalizeStudentProfile,
  initialsFromName,
  buildProfileSummary,
  computeFocusEfficiencyPct,
  isNewerVersion
} from './student-profile.js';
import {
  clampLumiVelocity,
  computeLumiVelocity,
  sanitizeLumiState
} from './lumi-physics.js';
import { createRoomWithFallback } from './create-room-flow.js';

// Keep a handle on recurring work so a real page exit cannot leave callbacks running.
const activeIntervals = new Set();
const nativeSetInterval = window.setInterval.bind(window);
const nativeClearInterval = window.clearInterval.bind(window);
window.setInterval = (handler, delay, ...args) => {
  const id = nativeSetInterval(handler, delay, ...args);
  activeIntervals.add(id);
  return id;
};
window.clearInterval = (id) => {
  activeIntervals.delete(id);
  return nativeClearInterval(id);
};
let pageExitCleaned = false;
function cleanupForPageExit(event) {
  if (event?.type === 'pagehide' && event.persisted) return;
  if (pageExitCleaned) return;
  pageExitCleaned = true;
  activeIntervals.forEach((id) => nativeClearInterval(id));
  activeIntervals.clear();
  try { window.StudyNoise?.shutdown?.(); } catch (e) {}
  try { window.WebRTCRoom?.shutdownForPageExit?.(); } catch (e) {}
}
window.addEventListener('pagehide', cleanupForPageExit);
window.addEventListener('beforeunload', cleanupForPageExit);

// v1.6.1.9: in-app streaming APK updater callbacks (no external browser fallback).
const APP_VERSION = '1.6.9.0';
const APP_VERSION_CODE = 214;
const GITHUB_RELEASES_API_URL = 'https://api.github.com/repos/Omkar5144S/locked-in-study/releases/latest';
const GITHUB_RELEASES_WEB_URL = 'https://github.com/Omkar5144S/locked-in-study/releases/latest';
const GITHUB_RELEASES_DOWNLOAD_BASE = 'https://github.com/Omkar5144S/locked-in-study/releases/latest/download/';
const UPDATE_SESSION_KEY = 'lockedin_update_checked_session';
let pendingUpdateInfo = null;
let manualUpdateRequested = false;

function parseReleaseTagFromWebUrl(urlOrHtml) {
  const match = String(urlOrHtml || '').match(/\/releases\/tag\/(v?[0-9]+(?:\.[0-9]+)+)/i);
  if (!match) return null;
  const rawTag = match[1];
  const tag = /^[vV]/.test(rawTag) ? rawTag : `v${rawTag}`;
  const version = tag.replace(/^[vV]/, '');
  return {
    tag_name: tag,
    version,
    apkUrl: `${GITHUB_RELEASES_DOWNLOAD_BASE}locked-in-${version}.apk`,
    body: 'Latest GitHub Release (rate-limit-free mirror)'
  };
}

async function fetchLatestReleaseWithFallback(fetchImpl = globalThis.fetch) {
  if (typeof fetchImpl !== 'function') return null;
  const apiRes = await fetchImpl(GITHUB_RELEASES_API_URL, {
    headers: { Accept: 'application/vnd.github+json' }
  });
  if (apiRes && apiRes.ok) {
    const json = await apiRes.json();
    const tag = String(json?.tag_name || '').trim();
    const version = tag.replace(/^[vV]/, '');
    const assets = Array.isArray(json?.assets) ? json.assets : [];
    const apkAsset = assets.find((a) => String(a?.name || '').toLowerCase().endsWith('.apk'));
    return {
      tag_name: tag,
      version,
      apkUrl: String(apkAsset?.browser_download_url || `${GITHUB_RELEASES_DOWNLOAD_BASE}locked-in-${version}.apk`),
      body: String(json?.body || '').trim(),
      fallback: false
    };
  }
  if (apiRes && (apiRes.status === 403 || apiRes.status === 429)) {
    const webRes = await fetchImpl(GITHUB_RELEASES_WEB_URL, { redirect: 'follow' });
    const locationHeader = webRes?.headers?.get?.('location') || '';
    const fromLocation = parseReleaseTagFromWebUrl(locationHeader) || parseReleaseTagFromWebUrl(webRes?.url || '');
    if (fromLocation) return { ...fromLocation, fallback: true };
    if (webRes && typeof webRes.text === 'function') {
      const html = await webRes.text();
      const fromHtml = parseReleaseTagFromWebUrl(html);
      if (fromHtml) return { ...fromHtml, fallback: true };
    }
  }
  throw new Error(`GitHub release check failed (HTTP ${apiRes?.status || 'network'})`);
}

function getNativeUpdateBridge() {
  if (typeof window === 'undefined') return null;
  const bridge = window.LockedInNative;
  if (bridge && typeof bridge.checkLatestReleaseNative === 'function') return bridge;
  const raw = window.LockedInAndroid || window.AndroidBridge || window.NativeFocus;
  if (raw && typeof raw.checkLatestReleaseNative === 'function') return raw;
  return null;
}

function setUpdateBannerVisible(visible) {
  const banner = document.getElementById('update-available-banner');
  if (!banner) return;
  banner.classList.toggle('hidden', !visible);
  banner.setAttribute('aria-hidden', visible ? 'false' : 'true');
}

function showUpdateBanner(version, notes, apkUrl) {
  pendingUpdateInfo = { version, notes, apkUrl };
  const banner = document.getElementById('update-available-banner');
  if (!banner) return;
  const versionEl = document.getElementById('update-available-version');
  const notesEl = document.getElementById('update-available-notes');
  const progressText = document.getElementById('update-progress-text');
  const progressFill = document.getElementById('update-progress-fill');
  if (versionEl) versionEl.textContent = `v${version}`;
  if (notesEl) notesEl.textContent = notes || 'Performance, reliability, and focus shield improvements.';
  if (progressText) progressText.textContent = '';
  if (progressFill) progressFill.style.width = '0%';
  setUpdateBannerVisible(true);
}

function requestNativeUpdateCheck(manual = false) {
  manualUpdateRequested = !!manual;
  const bridge = getNativeUpdateBridge();
  if (!bridge) {
    if (manual && window.showToast) {
      window.showToast(`Update checks run inside the Android APK. This build is v${APP_VERSION}.`, 3400);
    }
    return false;
  }
  try {
    if (typeof bridge.checkLatestReleaseNative === 'function') {
      bridge.checkLatestReleaseNative();
      return true;
    }
  } catch (e) {}
  return false;
}

window.onNativeUpdateProgress = function onNativeUpdateProgress(pct, status) {
  const banner = document.getElementById('update-available-banner');
  const textEl = document.getElementById('update-progress-text');
  const fillEl = document.getElementById('update-progress-fill');
  const rawPct = Number(pct);
  const safePct = Number.isFinite(rawPct) ? Math.max(0, Math.min(100, Math.round(rawPct))) : -1;
  const safeStatus = String(status || 'downloading');
  if (banner) banner.classList.remove('hidden');
  if (fillEl) fillEl.style.width = `${safePct >= 0 ? safePct : 0}%`;
  if (textEl) {
    if (safeStatus === 'completed') textEl.textContent = 'Download complete — opening installer…';
    else if (safeStatus === 'failed') textEl.textContent = 'Update failed — tap Install Now to retry.';
    else textEl.textContent = safePct >= 0 ? `Downloading update… ${safePct}%` : 'Downloading update…';
  }
};

window.onNativeUpdateError = function onNativeUpdateError(message) {
  const textEl = document.getElementById('update-progress-text');
  const fillEl = document.getElementById('update-progress-fill');
  if (fillEl) fillEl.style.width = '0%';
  if (textEl) textEl.textContent = `Update failed: ${String(message || 'unknown error')}`;
  setUpdateBannerVisible(true);
  if (window.showToast) window.showToast(`⚠️ Update failed: ${String(message || 'unknown error')}`, 4200);
};

window.onNativeReleaseChecked = function onNativeReleaseChecked(payload) {
  let data = payload;
  if (typeof payload === 'string') {
    try { data = JSON.parse(payload); } catch (e) { data = null; }
  }
  if (!data || typeof data !== 'object') {
    if (manualUpdateRequested && window.showToast) {
      window.showToast('Could not read the latest release information.', 3000);
    }
    manualUpdateRequested = false;
    return;
  }
  if (data.error) {
    const errText = String(data.error);
    if (/\b(403|429)\b/.test(errText) && typeof fetch === 'function') {
      const wasManual = manualUpdateRequested;
      manualUpdateRequested = false;
      fetchLatestReleaseWithFallback(fetch)
        .then((rel) => {
          if (!rel || !rel.version || !isNewerVersion(rel.version, APP_VERSION)) {
            if (wasManual && window.showToast) {
              window.showToast(`You're on the latest version (v${APP_VERSION}).`, 3000);
            }
            return;
          }
          showUpdateBanner(rel.version, rel.body, rel.apkUrl);
        })
        .catch(() => {
          if (wasManual && window.showToast) window.showToast(`⚠️ ${errText}`, 4200);
        });
      return;
    }
    if (manualUpdateRequested && window.showToast) {
      window.showToast(`⚠️ ${errText}`, 4200);
    }
    manualUpdateRequested = false;
    return;
  }
  const version = String(data.version || data.tag_name || '').replace(/^[vV]/, '').trim();
  const apkUrl = String(data.apkUrl || data.apk_url || '').trim();
  const notes = String(data.body || '').trim();
  if (!version || !apkUrl) {
    if (manualUpdateRequested && window.showToast) {
      window.showToast('No installable APK was found in the latest release.', 3200);
    }
    manualUpdateRequested = false;
    return;
  }
  if (!isNewerVersion(version, APP_VERSION)) {
    if (manualUpdateRequested && window.showToast) {
      window.showToast(`You're on the latest version (v${APP_VERSION}).`, 3000);
    }
    manualUpdateRequested = false;
    return;
  }
  showUpdateBanner(version, notes, apkUrl);
  if (manualUpdateRequested) {
    manualUpdateRequested = false;
    const bridge = getNativeUpdateBridge();
    if (bridge && typeof bridge.downloadAndInstallUpdate === 'function') {
      bridge.downloadAndInstallUpdate(apkUrl, version);
    }
  }
};

document.addEventListener('DOMContentLoaded', () => {
  document.getElementById('btn-update-install-now')?.addEventListener('click', () => {
    const bridge = getNativeUpdateBridge();
    const info = pendingUpdateInfo;
    if (bridge && info && info.apkUrl) {
      bridge.downloadAndInstallUpdate(info.apkUrl, info.version);
    } else {
      requestNativeUpdateCheck(true);
    }
  });
  document.getElementById('btn-update-later')?.addEventListener('click', () => setUpdateBannerVisible(false));
  document.getElementById('btn-update-banner-close')?.addEventListener('click', () => setUpdateBannerVisible(false));

  // Silently check GitHub Releases once per app session inside the Android shell.
  const bridge = getNativeUpdateBridge();
  if (bridge && !sessionStorage.getItem(UPDATE_SESSION_KEY)) {
    sessionStorage.setItem(UPDATE_SESSION_KEY, '1');
    requestAnimationFrame(() => {
      setTimeout(() => requestNativeUpdateCheck(false), 1500);
    });
  }
});

// One-time PWA Service Worker cache-bust on startup so stale cached CSS/JS (including scroll fixes) never persist.
(function bustStaleServiceWorkerOnce() {
  const CACHE_BUST_KEY = 'lockedin_sw_bust_version';
  const TARGET_BUST_VERSION = '2026-12-03-ui-v6';
  try {
    if (localStorage.getItem(CACHE_BUST_KEY) === TARGET_BUST_VERSION) return;
    localStorage.setItem(CACHE_BUST_KEY, TARGET_BUST_VERSION);
    if (!('serviceWorker' in navigator)) return;
    navigator.serviceWorker.getRegistrations().then(async (regs) => {
      if (!regs || regs.length === 0) return;
      let cleared = false;
      if ('caches' in window) {
        const keys = await caches.keys();
        await Promise.all(keys.map((k) => {
          cleared = true;
          return caches.delete(k);
        }));
      }
      await Promise.all(regs.map((r) => r.update().catch(() => {})));
      if (cleared && navigator.onLine && !window.__LOCKEDIN_RELOADING_SW__) {
        window.__LOCKEDIN_RELOADING_SW__ = true;
        window.location.reload();
      }
    }).catch(() => {});
  } catch {}
})();

document.addEventListener('DOMContentLoaded', () => {
  const petLevelBadge = document.getElementById('study-pet-level-badge');
  const refreshPetLevelBadge = () => {
    if (!petLevelBadge) return;
    const level = Math.max(1, Number(window.Leaderboard?.level || window.Leaderboard?.currentUser?.level || 1));
    petLevelBadge.textContent = `Lvl ${level} Apprentice`;
  };
  refreshPetLevelBadge();
  window.addEventListener('lockedin:level-up', refreshPetLevelBadge);

  // 1. Initial State & Defaults
  const urlParams = new URLSearchParams(window.location.search);
  const roomParam = urlParams.get('room');
  const privateParam = urlParams.get('private');
  const keyParam = urlParams.get('key');

  const displayNameInput = document.getElementById('input-display-name');
  const subjectGoalInput = document.getElementById('input-subject-goal');
  const setupModeRadios = document.getElementsByName('setup-mode');

  // Room Health diagnostic pill + Firestore rules publish banner
  const rulesBanner = document.getElementById('rules-warning-banner');
  const rulesRefreshBtn = document.getElementById('btn-rules-refresh');
  const rulesDismissBtn = document.getElementById('btn-rules-dismiss');
  const roomHealthPill = document.getElementById('room-health-pill');
  let rulesBannerDismissed = false;

  if (rulesRefreshBtn) {
    rulesRefreshBtn.addEventListener('click', () => window.location.reload());
  }
  if (rulesDismissBtn && rulesBanner) {
    rulesDismissBtn.addEventListener('click', () => {
      rulesBannerDismissed = true;
      rulesBanner.classList.add('hidden');
    });
  }
  if (roomHealthPill) {
    roomHealthPill.addEventListener('click', () => {
      const s = window.RoomHealth?.getSummary?.();
      if (s && typeof showToast === 'function') {
        showToast(`${s.label}: ${s.detail}`, 4200);
      }
    });
  }
  if (window.RoomHealth && typeof window.RoomHealth.subscribe === 'function') {
    window.RoomHealth.subscribe((summary) => {
      if (rulesBanner && !rulesBannerDismissed) {
        rulesBanner.classList.toggle('hidden', !summary.rulesPublishNeeded);
      }
      if (roomHealthPill) {
        const inRoom = !document.getElementById('study-room-view')?.classList.contains('hidden');
        const showPill = inRoom || summary.status !== 'healthy';
        roomHealthPill.classList.toggle('hidden', !showPill);
        if (summary.status === 'blocked') {
          roomHealthPill.innerHTML = `${window.iconSvg ? window.iconSvg('dot') : ''} ${summary.label}`;
          roomHealthPill.style.background = 'rgba(255,69,58,0.16)';
          roomHealthPill.style.color = '#ff453a';
          roomHealthPill.style.borderColor = 'rgba(255,69,58,0.4)';
        } else if (summary.status === 'warning') {
          roomHealthPill.innerHTML = `${window.iconSvg ? window.iconSvg('dot') : ''} ${summary.label}`;
          roomHealthPill.style.background = 'rgba(255,159,10,0.16)';
          roomHealthPill.style.color = '#ffd60a';
          roomHealthPill.style.borderColor = 'rgba(255,159,10,0.4)';
        } else {
          roomHealthPill.innerHTML = `${window.iconSvg ? window.iconSvg('dot') : ''} ${summary.label}`;
          roomHealthPill.style.background = 'rgba(34,197,94,0.14)';
          roomHealthPill.style.color = '#22C55E';
          roomHealthPill.style.borderColor = 'rgba(34,197,94,0.35)';
        }
        roomHealthPill.title = summary.detail;
      }
    });
  }

  // Load saved profile
  if (displayNameInput) {
    displayNameInput.value = localStorage.getItem('lockedin_display_name') || `Scholar_${Math.floor(1000 + Math.random() * 9000)}`;
  }
  if (subjectGoalInput) {
    subjectGoalInput.value = localStorage.getItem('lockedin_subject_goal') || 'Deep Study & Practice';
  }

  // Lobby layout: the old Public / Private / Host tab switcher and its
  // #section-private-room / #section-host-room panels no longer exist — the
  // lobby renders Create + Join-by-code cards above one shared Active Rooms list.
  const secPublic = document.getElementById('section-public-room');
  const privateRoomInput = document.getElementById('input-private-room');
  const privatePasscodeInput = document.getElementById('input-private-passcode');

  // Surface the join-by-code card when a room turns out to need a passcode.
  function focusPrivateJoinCode(roomCode = '') {
    if (secPublic) secPublic.classList.remove('hidden');
    if (roomCode && privateRoomInput) privateRoomInput.value = roomCode;
    const joinCard = privateRoomInput?.closest('.quick-lobby-card');
    joinCard?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    privatePasscodeInput?.focus();
  }

  // Pre-fill & Handle Smart Room Invites from URL params
  if (roomParam) {
    const isPrivate = (privateParam === '1' || privateParam === 'true');
    const inviteBanner = document.getElementById('invite-banner');
    const inviteRoomName = document.getElementById('invite-room-name');
    const acceptInviteBtn = document.getElementById('btn-accept-invite');
    const declineInviteBtn = document.getElementById('btn-decline-invite');
    const cleanRoomParam = window.normalizeRoomCode
      ? window.normalizeRoomCode(roomParam, '')
      : roomParam.trim().toUpperCase().replace(/[^A-Z0-9_-]/g, '').slice(0, 24);

    if (inviteBanner && inviteRoomName) {
      inviteBanner.classList.remove('hidden');
      inviteRoomName.textContent = cleanRoomParam + (isPrivate ? ' (Private Room)' : ' (Public Lobby)');
    }

    if (privateRoomInput) privateRoomInput.value = cleanRoomParam;
    if (keyParam && privatePasscodeInput) privatePasscodeInput.value = keyParam;

    if (acceptInviteBtn) {
      acceptInviteBtn.addEventListener('click', () => {
        inviteBanner?.classList.add('hidden');
        startStudySession(cleanRoomParam, isPrivate, keyParam || null);
      });
    }

    if (declineInviteBtn) {
      declineInviteBtn.addEventListener('click', () => {
        inviteBanner?.classList.add('hidden');
        try { window.history.replaceState({}, document.title, window.location.pathname); } catch (e) {}
      });
    }
  } else {
    // 4.2.2: restore the deadline-based timer BEFORE joining the saved room.
    // startStudySession() normally begins a fresh 25:00 block, so it must know
    // a restored timer is already running.
    try {
      const savedSession = JSON.parse(localStorage.getItem('lockedin_resume_session') || 'null');
      const activeFlag = localStorage.getItem('lockedin_focus_session') === '1';
      const savedRoomId = localStorage.getItem('lockedin_room_id') || savedSession?.roomId;
      const savedTimerState = localStorage.getItem('lockedin_timer_state') || savedSession?.timerMode || '';
      const deadline = Number(localStorage.getItem('lockedin_timer_deadline') || 0);
      const isAndroid = !!(window.LockedInNative && window.LockedInNative.isAndroid && window.LockedInNative.isAndroid());

      let restoredTimer = false;
      if (window.StudyTimer && typeof window.StudyTimer.restoreSnapshot === 'function') {
        restoredTimer = window.StudyTimer.restoreSnapshot();
      }
      window.__LOCKEDIN_RESTORING_TIMER__ = restoredTimer;

      if (isAndroid && activeFlag && savedRoomId && (restoredTimer || savedTimerState === 'FOCUS' || savedTimerState === 'BREAK')) {
        (async () => {
          try {
            await startStudySession(savedRoomId, !!savedSession?.isPrivate, null);
            if (!restoredTimer && window.StudyTimer) {
              // Legacy fallback for sessions saved by older builds.
              window.StudyTimer.pauseTimer(true);
              window.StudyTimer.mode = savedTimerState;
              if (deadline > 0) {
                const remSec = Math.round((deadline - Date.now()) / 1000);
                if (remSec > 0) {
                  window.StudyTimer.secondsLeft = remSec;
                  window.StudyTimer.deadlineEpoch = deadline;
                  window.StudyTimer.renderDisplay?.();
                  window.StudyTimer.updateModePill?.();
                  window.StudyTimer.startTimer(true);
                  window.StudyTimer.deadlineEpoch = deadline;
                  window.StudyTimer.persistSnapshot?.();
                } else {
                  window.StudyTimer.secondsLeft = 0;
                  window.StudyTimer.renderDisplay?.();
                  window.StudyTimer.updateModePill?.();
                  showToast('✅ Your focus session finished while in the background!', 4500);
                }
              }
            }
          } finally {
            window.__LOCKEDIN_RESTORING_TIMER__ = false;
          }
        })();
      } else {
        window.__LOCKEDIN_RESTORING_TIMER__ = false;
        if (savedSession && savedSession.roomId && savedSession.ts && (Date.now() - savedSession.ts) < 24 * 60 * 60 * 1000) {
        const resumeBanner = document.getElementById('resume-session-banner');
        const resumeDesc = document.getElementById('resume-session-desc');
        const resumeBtn = document.getElementById('btn-resume-session');
        const dismissResumeBtn = document.getElementById('btn-dismiss-resume');
        if (resumeBanner && resumeDesc) {
          const minsLeft = savedSession.secondsLeft ? ` · ${Math.ceil(savedSession.secondsLeft / 60)}m left` : '';
          resumeDesc.textContent = `Resume study session in ${savedSession.roomId}? (${savedSession.timerMode || 'FOCUS'}${minsLeft})`;
          resumeBanner.classList.remove('hidden');
          resumeBtn?.addEventListener('click', async () => {
            resumeBanner.classList.add('hidden');
            await startStudySession(savedSession.roomId, !!savedSession.isPrivate, null);
            if (window.StudyTimer && savedSession.secondsLeft > 0) {
              window.StudyTimer.pauseTimer(true);
              window.StudyTimer.mode = savedSession.timerMode || 'FOCUS';
              window.StudyTimer.secondsLeft = savedSession.secondsLeft;
              window.StudyTimer.renderDisplay?.();
              window.StudyTimer.updateModePill?.();
              window.StudyTimer.startTimer();
            }
          });
          dismissResumeBtn?.addEventListener('click', () => {
            resumeBanner.classList.add('hidden');
            localStorage.removeItem('lockedin_resume_session');
          localStorage.removeItem('lockedin_room_id');
          localStorage.removeItem('lockedin_focus_session');
          localStorage.removeItem('lockedin_timer_state');
          localStorage.removeItem('lockedin_timer_deadline');
          });
        }
        }
      }
    } catch (e) {
      window.__LOCKEDIN_RESTORING_TIMER__ = false;
    }
  }

  // 4.2.2: refresh the real Battery Shield status once every 6 hours in the
  // installed app so the Focus Guard badge is accurate, not a stale default.
  if (window.__LOCKEDIN_APP_CONTEXT__ && window.LockedInNative && typeof window.LockedInNative.syncPermissionStatus === 'function') {
    setTimeout(() => {
      try {
        const key = 'lockedin_native_perm_sync_at';
        const last = Number(localStorage.getItem(key) || 0);
        if (Date.now() - last >= 6 * 3600 * 1000) {
          localStorage.setItem(key, String(Date.now()));
          window.LockedInNative.syncPermissionStatus();
        }
      } catch (e) {}
    }, 2500);
  }

  // Phase 6: Quiet Hours Mute Helper (10pm - 7am)
  window.isQuietHoursActive = () => {
    try {
      if (localStorage.getItem('lockedin_quiet_hours') !== 'true') return false;
      const hr = new Date().getHours();
      return hr >= 22 || hr < 7;
    } catch (e) {
      return false;
    }
  };
  const quietHoursToggle = document.getElementById('quiet-hours-toggle');
  if (quietHoursToggle) {
    quietHoursToggle.checked = localStorage.getItem('lockedin_quiet_hours') === 'true';
    quietHoursToggle.addEventListener('change', (e) => {
      localStorage.setItem('lockedin_quiet_hours', e.target.checked ? 'true' : 'false');
      showToast(e.target.checked ? '🌙 Quiet Hours enabled (muted 10pm–7am)' : '🔔 Quiet Hours disabled');
    });
  }

  // Phase 6: Keyboard Shortcuts Help Modal (? button + shortcut)
  const shortcutsModal = document.getElementById('shortcuts-modal');
  document.getElementById('btn-open-shortcuts')?.addEventListener('click', () => {
    shortcutsModal?.classList.remove('hidden');
  });
  document.getElementById('btn-close-shortcuts')?.addEventListener('click', () => {
    shortcutsModal?.classList.add('hidden');
  });

  // Clicking the LOCKED-IN logo always returns to the Homepage
  const logoArea = document.querySelector('.logo-area');
  if (logoArea) {
    logoArea.style.cursor = 'pointer';
    logoArea.title = 'Go to LOCKED-IN Homepage';
    logoArea.addEventListener('click', async () => {
      const roomView = document.getElementById('study-room-view');
      if (roomView && !roomView.classList.contains('hidden')) {
        if (await showConfirmModal('Leave this study room and go to the Homepage?', 'Go to Homepage?')) {
          localStorage.removeItem('lockedin_resume_session');
          localStorage.removeItem('lockedin_room_id');
          localStorage.removeItem('lockedin_focus_session');
          localStorage.removeItem('lockedin_timer_state');
          localStorage.removeItem('lockedin_timer_deadline');
          if (typeof cleanupRoomChat === 'function') cleanupRoomChat();
          window.WebRTCRoom?.leaveStudyRoom();
        }
      } else {
        document.getElementById('invite-banner')?.classList.add('hidden');
        try { window.history.replaceState({}, document.title, window.location.pathname); } catch (e) {}
      }
    });
  }

  // Toast Notification System
  function escapeHtml(str) {
    if (!str) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }
  window.escapeHtml = escapeHtml;

  function showToast(message, duration = 2500) {
    let toast = document.getElementById('app-toast');
    if (!toast) {
      toast = document.createElement('div');
      toast.id = 'app-toast';
      toast.className = 'app-toast';
      document.body.appendChild(toast);
    }
    toast.style.setProperty('--toast-duration', `${duration}ms`);
    toast.textContent = message;
    toast.classList.remove('hidden', 'visible');
    void toast.offsetWidth;
    toast.classList.add('visible');
    clearTimeout(toast._timeout);
    toast._timeout = setTimeout(() => {
      toast.classList.remove('visible');
      setTimeout(() => toast.classList.add('hidden'), 220);
    }, duration);
  }
  window.showToast = showToast;

  // v1.6.1.11: a failed room/cloud click must never look like "nothing happened".
  window.addEventListener('unhandledrejection', (event) => {
    const reason = event?.reason;
    const message = String(reason?.message || reason || '').trim();
    if (!message) return;
    if (!/room|join|firestore|permission|auth|network|offline/i.test(message)) return;
    showToast(`⚠️ ${message.slice(0, 160)}`, 5200);
  });

  // v1.6.1.9: LinkedIn-style student profile & tappable peer profile cards.
  function getTodayStudyMinutes() {
    try {
      const map = JSON.parse(localStorage.getItem('lockedin_daily_heatmap') || '{}');
      const now = new Date();
      const todayKey = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
      return Math.max(0, Number(map[todayKey]) || 0);
    } catch (e) {
      return 0;
    }
  }

  function getTotalFocusMinutes() {
    const direct = parseInt(localStorage.getItem('lockedin_total_focus_mins') || '0', 10) || 0;
    if (direct > 0) return direct;
    try {
      const map = JSON.parse(localStorage.getItem('lockedin_daily_heatmap') || '{}');
      return Object.values(map).reduce((sum, value) => sum + Math.max(0, Number(value) || 0), 0);
    } catch (e) {
      return 0;
    }
  }

  function getTodayDistractingMinutes() {
    const bridge = window.LockedInNative;
    let stats = null;
    try { stats = bridge?.getDailyUsageStats?.(1) || null; } catch (e) { stats = null; }
    if (!stats || !Array.isArray(stats.apps)) return null;
    const allowlist = new Set((bridge?.getAllowlist?.() || []).map(String));
    return stats.apps.reduce((sum, app) => {
      const pkg = String(app?.packageName || '');
      const label = `${pkg} ${app?.appName || ''}`.toLowerCase();
      if (!pkg || pkg === 'app.omkar.lockedin') return sum;
      const isStudy = allowlist.has(pkg)
        || /study|learn|course|khan|byju|unacademy|vedantu|physics|chem|math|code|github|notion|anki|pdf|docs|classroom|duolingo|wolfram|desmos/.test(label);
      return isStudy ? sum : sum + (Number(app?.minutes) || 0);
    }, 0);
  }

  function getStudentProfileMetrics() {
    let streak = 0;
    try {
      streak = readLocalStreakState(localStorage).streak || 0;
    } catch (e) {
      streak = parseInt(localStorage.getItem('lockedin_study_streak') || '0', 10) || 0;
    }
    const totalMins = getTotalFocusMinutes();
    const todayMins = getTodayStudyMinutes();
    const distractingMins = getTodayDistractingMinutes();
    const efficiencyPct = distractingMins == null
      ? null
      : computeFocusEfficiencyPct(todayMins, distractingMins);
    const petId = window.Leaderboard?.currentUser?.equippedPet
      || window.Leaderboard?.currentUser?.activePet
      || localStorage.getItem('lockedin_active_pet')
      || 'cat';
    const petMeta = window.StudyPets?.PET_META?.[petId] || { name: 'Pixel Cat' };
    const petEvolution = window.StudyPets?.getPetEvolution?.(petId) || { badge: 'Lvl 1 Apprentice' };
    return {
      streak,
      totalMins,
      focusHours: Math.round((totalMins / 60) * 10) / 10,
      todayMins,
      efficiencyPct,
      petName: petMeta.name,
      petLevel: petEvolution.badge,
      petLabel: `${petMeta.name} · ${petEvolution.badge}`
    };
  }

  function loadStudentProfile() {
    try {
      return normalizeStudentProfile(JSON.parse(localStorage.getItem(STUDENT_PROFILE_KEY) || 'null'));
    } catch (e) {
      return normalizeStudentProfile(null);
    }
  }

  function syncProfileInitials(name) {
    const initials = initialsFromName(name);
    ['header-avatar-initials', 'header-avatar-initial', 'header-profile-initial'].forEach((id) => {
      const el = document.getElementById(id);
      if (el) el.textContent = initials;
    });
  }

  function renderProfileChips(element, list) {
    if (!element) return;
    const items = Array.isArray(list) && list.length ? list : [];
    element.innerHTML = items.length
      ? items.map((item) => `<span class="profile-chip">${escapeHtml(item)}</span>`).join('')
      : '<span class="profile-chip profile-chip-empty">Not added yet</span>';
  }

  function renderStudentProfile() {
    const profile = loadStudentProfile();
    const metrics = getStudentProfileMetrics();

    const avatar = document.getElementById('profile-avatar-large');
    if (avatar) avatar.textContent = initialsFromName(profile.displayName);
    const nameEl = document.getElementById('profile-display-name');
    if (nameEl) nameEl.textContent = profile.displayName;
    const examEl = document.getElementById('profile-exam-badge');
    if (examEl) examEl.textContent = profile.targetExam;
    const institutionEl = document.getElementById('profile-institution');
    if (institutionEl) institutionEl.textContent = profile.institution;
    const bioEl = document.getElementById('profile-bio-text');
    if (bioEl) bioEl.textContent = profile.bio;
    renderProfileChips(document.getElementById('profile-interests-chips'), profile.interests);
    renderProfileChips(document.getElementById('profile-hobbies-chips'), profile.hobbies);

    const streakEl = document.getElementById('profile-stat-streak');
    if (streakEl) streakEl.textContent = `🔥 ${metrics.streak}`;
    const hoursEl = document.getElementById('profile-stat-hours');
    if (hoursEl) hoursEl.textContent = `${metrics.focusHours}h`;
    const efficiencyEl = document.getElementById('profile-stat-efficiency');
    if (efficiencyEl) efficiencyEl.textContent = metrics.efficiencyPct == null ? '—%' : `${metrics.efficiencyPct}%`;
    const petEl = document.getElementById('profile-stat-pet');
    if (petEl) petEl.textContent = metrics.petName;
    const petLevelEl = document.getElementById('profile-stat-pet-level');
    if (petLevelEl) petLevelEl.textContent = metrics.petLevel;

    const editName = document.getElementById('profile-input-name');
    if (editName) editName.value = profile.displayName;
    const editExam = document.getElementById('profile-input-exam');
    if (editExam) editExam.value = profile.targetExam;
    const editInstitution = document.getElementById('profile-input-institution');
    if (editInstitution) editInstitution.value = profile.institution;
    const editBio = document.getElementById('profile-input-bio');
    if (editBio) editBio.value = profile.bio;
    const editInterests = document.getElementById('profile-input-interests');
    if (editInterests) editInterests.value = profile.interests.join(', ');
    const editHobbies = document.getElementById('profile-input-hobbies');
    if (editHobbies) editHobbies.value = profile.hobbies.join(', ');

    syncProfileInitials(profile.displayName);
  }

  function setProfileEditMode(editing) {
    const viewPane = document.getElementById('profile-view-pane');
    const editPane = document.getElementById('profile-edit-pane');
    const toggleBtn = document.getElementById('btn-toggle-edit-profile');
    viewPane?.classList.toggle('hidden', !!editing);
    editPane?.classList.toggle('hidden', !editing);
    if (toggleBtn) toggleBtn.textContent = editing ? 'Cancel Edit' : 'Edit Profile';
    if (editing) document.getElementById('profile-input-name')?.focus();
  }

  function openStudentProfileModal() {
    const modal = document.getElementById('student-profile-modal');
    if (!modal) return;
    renderStudentProfile();
    setProfileEditMode(false);
    modal.classList.remove('hidden');
    modal.setAttribute('aria-hidden', 'false');
    document.body.classList.add('student-profile-open');
  }

  function closeStudentProfileModal() {
    const modal = document.getElementById('student-profile-modal');
    if (!modal) return;
    modal.classList.add('hidden');
    modal.setAttribute('aria-hidden', 'true');
    document.body.classList.remove('student-profile-open');
  }

  function saveStudentProfileFromForm() {
    const previous = loadStudentProfile();
    const displayName = (document.getElementById('profile-input-name')?.value || '').trim().slice(0, 40)
      || DEFAULT_STUDENT_PROFILE.displayName;
    const targetExam = (document.getElementById('profile-input-exam')?.value || '').trim().slice(0, 48)
      || DEFAULT_STUDENT_PROFILE.targetExam;
    const institution = (document.getElementById('profile-input-institution')?.value || '').trim().slice(0, 64)
      || DEFAULT_STUDENT_PROFILE.institution;
    const bio = (document.getElementById('profile-input-bio')?.value || '').trim().slice(0, 220)
      || DEFAULT_STUDENT_PROFILE.bio;
    const interests = (document.getElementById('profile-input-interests')?.value || '')
      .split(',').map((item) => item.trim()).filter(Boolean);
    const hobbies = (document.getElementById('profile-input-hobbies')?.value || '')
      .split(',').map((item) => item.trim()).filter(Boolean);
    const next = normalizeStudentProfile({
      ...previous,
      displayName,
      targetExam,
      institution,
      bio,
      interests,
      hobbies
    });

    try {
      localStorage.setItem(STUDENT_PROFILE_KEY, JSON.stringify(next));
      localStorage.setItem('lockedin_callsign', next.displayName);
      localStorage.setItem('lockedin_display_name', next.displayName);
    } catch (e) {
      showToast('⚠️ Could not save your profile on this device.', 3200);
      return;
    }

    if (window.FirebaseSync?.currentUser) {
      window.FirebaseSync.currentUser.callSign = next.displayName;
    }
    const lobbyNameInput = document.getElementById('input-display-name');
    if (lobbyNameInput) lobbyNameInput.value = next.displayName;
    const localAvatarName = document.getElementById('local-avatar-name');
    if (localAvatarName) localAvatarName.textContent = next.displayName;
    const callsignEl = document.getElementById('header-user-callsign');
    if (callsignEl) callsignEl.textContent = next.displayName;
    syncProfileInitials(next.displayName);

    if (window.WebRTCRoom?.roomId && window.WebRTCRoom?.peerId && window.FirebaseSync?.updateParticipantProfile) {
      const summary = buildProfileSummary(next, getStudentProfileMetrics());
      window.FirebaseSync.updateParticipantProfile(
        window.WebRTCRoom.roomId,
        window.WebRTCRoom.peerId,
        summary
      ).catch(() => {});
    }

    renderStudentProfile();
    setProfileEditMode(false);
    showToast('✅ Student profile saved and synced.');
  }

  function openPeerProfile(participant, peerUid) {
    const sheet = document.getElementById('peer-profile-sheet');
    if (!sheet) return;
    const summary = participant?.profileSummary && typeof participant.profileSummary === 'object'
      ? participant.profileSummary
      : {};
    const name = String(participant?.callSign || participant?.displayName || 'Scholar').trim() || 'Scholar';
    const profile = normalizeStudentProfile({ ...summary, displayName: name });
    const streak = Math.max(0, Math.round(Number(summary.streak) || 0));

    const avatar = document.getElementById('peer-profile-avatar');
    if (avatar) avatar.textContent = initialsFromName(name);
    const nameEl = document.getElementById('peer-profile-name');
    if (nameEl) nameEl.textContent = name;
    const examEl = document.getElementById('peer-profile-exam');
    if (examEl) examEl.textContent = profile.targetExam;
    const institutionEl = document.getElementById('peer-profile-institution');
    if (institutionEl) institutionEl.textContent = profile.institution;
    const bioEl = document.getElementById('peer-profile-bio');
    if (bioEl) bioEl.textContent = profile.bio;
    const streakEl = document.getElementById('peer-profile-streak');
    if (streakEl) streakEl.textContent = `🔥 ${streak} day${streak === 1 ? '' : 's'} streak`;
    const petEl = document.getElementById('peer-profile-pet');
    if (petEl) petEl.textContent = summary.petLabel || 'Pixel Cat';
    renderProfileChips(document.getElementById('peer-profile-interests'), profile.interests);
    renderProfileChips(document.getElementById('peer-profile-hobbies'), profile.hobbies);

    sheet.dataset.peerUid = String(peerUid || participant?.peerId || '');
    sheet.classList.remove('hidden');
    sheet.setAttribute('aria-hidden', 'false');
  }

  function closePeerProfile() {
    const sheet = document.getElementById('peer-profile-sheet');
    if (!sheet) return;
    sheet.classList.add('hidden');
    sheet.setAttribute('aria-hidden', 'true');
  }

  window.LockedInProfile = {
    getProfile: loadStudentProfile,
    getMetrics: getStudentProfileMetrics,
    getProfileSummary() {
      return buildProfileSummary(loadStudentProfile(), getStudentProfileMetrics());
    },
    saveProfile: saveStudentProfileFromForm,
    render: renderStudentProfile,
    open: openStudentProfileModal,
    close: closeStudentProfileModal,
    openPeerProfile,
    closePeerProfile
  };

  document.getElementById('btn-close-student-profile')?.addEventListener('click', closeStudentProfileModal);
  document.getElementById('btn-close-student-profile-x')?.addEventListener('click', closeStudentProfileModal);
  document.getElementById('student-profile-modal')?.addEventListener('click', (event) => {
    if (event.target?.id === 'student-profile-modal') closeStudentProfileModal();
  });
  document.getElementById('profile-input-bio')?.addEventListener('input', (event) => {
    const count = document.getElementById('profile-bio-count');
    if (count) count.textContent = `${event.target.value.length}/220 characters`;
  });
  document.getElementById('btn-toggle-edit-profile')?.addEventListener('click', () => {
    const editPane = document.getElementById('profile-edit-pane');
    setProfileEditMode(!!editPane?.classList.contains('hidden'));
  });
  document.getElementById('btn-save-student-profile')?.addEventListener('click', (event) => {
    event.preventDefault();
    saveStudentProfileFromForm();
  });
  document.getElementById('profile-edit-pane')?.addEventListener('submit', (event) => {
    event.preventDefault();
    saveStudentProfileFromForm();
  });
  document.getElementById('btn-open-student-profile')?.addEventListener('click', openStudentProfileModal);
  document.getElementById('btn-open-student-profile-hub')?.addEventListener('click', openStudentProfileModal);
  document.getElementById('btn-close-peer-profile')?.addEventListener('click', closePeerProfile);
  document.getElementById('peer-profile-backdrop')?.addEventListener('click', closePeerProfile);
  document.addEventListener('keydown', (event) => {
    if (event.key !== 'Escape') return;
    const peerSheet = document.getElementById('peer-profile-sheet');
    if (peerSheet && !peerSheet.classList.contains('hidden')) {
      closePeerProfile();
      return;
    }
    const profileModal = document.getElementById('student-profile-modal');
    if (profileModal && !profileModal.classList.contains('hidden')) closeStudentProfileModal();
  });

  function showConfirmModal(message, title = 'Confirm Action') {
    return new Promise((resolve) => {
      const modal = document.getElementById('app-confirm-modal');
      const titleEl = document.getElementById('app-confirm-title');
      const msgEl = document.getElementById('app-confirm-message');
      const okBtn = document.getElementById('app-confirm-ok');
      const cancelBtn = document.getElementById('app-confirm-cancel');
      const closeBtn = document.getElementById('app-confirm-close');
      if (!modal || !okBtn || !cancelBtn) {
        resolve(false);
        return;
      }
      if (titleEl) titleEl.textContent = title;
      if (msgEl) msgEl.textContent = message;
      modal.classList.remove('hidden');

      const cleanup = (result) => {
        modal.classList.add('hidden');
        okBtn.removeEventListener('click', onOk);
        cancelBtn.removeEventListener('click', onCancel);
        closeBtn?.removeEventListener('click', onCancel);
        resolve(result);
      };
      const onOk = () => cleanup(true);
      const onCancel = () => cleanup(false);
      okBtn.addEventListener('click', onOk);
      cancelBtn.addEventListener('click', onCancel);
      closeBtn?.addEventListener('click', onCancel);
    });
  }

  function showCopyModal(text, title = 'Copy Text') {
    const modal = document.getElementById('app-copy-modal');
    const titleEl = document.getElementById('app-copy-title');
    const inp = document.getElementById('app-copy-input');
    const doneBtn = document.getElementById('app-copy-done');
    const closeBtn = document.getElementById('app-copy-close');
    if (!modal || !inp) {
      showToast(text, 4000);
      return;
    }
    if (titleEl) titleEl.textContent = title;
    inp.value = text;
    modal.classList.remove('hidden');
    setTimeout(() => { inp.focus(); inp.select(); }, 30);
    const close = () => modal.classList.add('hidden');
    if (doneBtn) doneBtn.onclick = close;
    if (closeBtn) closeBtn.onclick = close;
  }

  // Export / Import Profile JSON & Generate OG Preview (1200x630)
  const PROFILE_KEYS = [
    'lockedin_student_profile', 'lockedin_mistake_book', 'lockedin_flashcards',
    'lockedin_todos', 'lockedin_syllabus_progress', 'lockedin_daily_heatmap',
    'lockedin_exam_target', 'lockedin_brain_sudoku_best', 'lockedin_brain_memory_best',
    'lockedin_brain_chess_best', 'lockedin_brain_nonogram_best', 'lockedin_brain_wordsearch_best',
    'lockedin_brain_daily_streak'
  ];

  document.getElementById('btn-export-profile')?.addEventListener('click', () => {
    const payload = { version: 1, exportedAt: new Date().toISOString(), data: {} };
    PROFILE_KEYS.forEach((k) => {
      const v = localStorage.getItem(k);
      if (v !== null) payload.data[k] = v;
    });
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `lockedin-profile-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    URL.revokeObjectURL(a.href);
    showToast('📤 Profile exported!');
  });

  document.getElementById('input-import-profile')?.addEventListener('change', (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = async (ev) => {
      try {
        const parsed = JSON.parse(ev.target.result);
        if (!parsed || typeof parsed.data !== 'object') throw new Error('Invalid profile format');
        if (await showConfirmModal('Replace your local study profile, flashcards, and progress with this backup?', 'Import Profile?')) {
          Object.entries(parsed.data).forEach(([k, v]) => {
            if (PROFILE_KEYS.includes(k) && typeof v === 'string') {
              localStorage.setItem(k, v);
            }
          });
          showToast('📥 Profile imported! Reloading...', 2000);
          setTimeout(() => window.location.reload(), 900);
        }
      } catch (err) {
        showToast('❌ Invalid profile JSON file.');
      }
    };
    reader.readAsText(file);
  });

  document.getElementById('btn-generate-og')?.addEventListener('click', () => {
    const c = document.createElement('canvas');
    c.width = 1200;
    c.height = 630;
    const g = c.getContext('2d');
    const bg = g.createLinearGradient(0, 0, 1200, 630);
    bg.addColorStop(0, '#090b10');
    bg.addColorStop(1, '#121826');
    g.fillStyle = bg;
    g.fillRect(0, 0, 1200, 630);
    const glow = g.createRadialGradient(600, 140, 20, 600, 140, 480);
    glow.addColorStop(0, 'rgba(48, 209, 88, 0.25)');
    glow.addColorStop(1, 'transparent');
    g.fillStyle = glow;
    g.fillRect(0, 0, 1200, 630);
    g.fillStyle = '#ffffff';
    g.font = 'bold 74px sans-serif';
    g.textAlign = 'center';
    g.fillText('🔒 LOCKED-IN STUDY', 600, 270);
    g.fillStyle = '#94a3b8';
    g.font = '32px sans-serif';
    g.fillText('Live Accountability Rooms · Pomodoro · AI Coach · Brain Gym', 600, 345);
    g.fillStyle = '#30d158';
    g.font = 'bold 26px monospace';
    g.fillText('omkar5144s.github.io/locked-in-study', 600, 430);
    c.toBlob((blob) => {
      if (!blob) return;
      const a = document.createElement('a');
      a.href = URL.createObjectURL(blob);
      a.download = 'og-preview.png';
      a.click();
      URL.revokeObjectURL(a.href);
      showToast('📸 Downloaded og-preview.png (1200×630)!');
    }, 'image/png');
  });

  // Global Escape key handler + Modal/Drawer Focus Trap
  let lastFocusedBeforeDialog = null;
  function isDialogOpen(el) {
    if (!el || !el.classList) return false;
    if (el.id === 'room-drawer' && window.innerWidth <= 768) {
      return el.classList.contains('open') && !el.classList.contains('hidden');
    }
    return !el.classList.contains('hidden');
  }
  function getOpenDialogs() {
    return Array.from(document.querySelectorAll('.modal, .modal-backdrop, .side-drawer')).filter(isDialogOpen);
  }

  function getFocusable(container) {
    return Array.from(container.querySelectorAll('a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'))
      .filter((el) => el.offsetParent !== null);
  }

  const dialogObserver = new MutationObserver((mutations) => {
    mutations.forEach((m) => {
      const target = m.target;
      if (!target.classList || (!target.classList.contains('modal') && !target.classList.contains('modal-backdrop') && !target.classList.contains('side-drawer'))) return;
      const openNow = isDialogOpen(target);
      if (openNow) {
        if (!lastFocusedBeforeDialog) lastFocusedBeforeDialog = document.activeElement;
        const focusables = getFocusable(target);
        if (focusables.length) setTimeout(() => { try { focusables[0].focus({ preventScroll: true }); } catch (e) {} }, 20);
      } else if (getOpenDialogs().length === 0 && lastFocusedBeforeDialog) {
        try { lastFocusedBeforeDialog.focus({ preventScroll: true }); } catch (e) {}
        lastFocusedBeforeDialog = null;
      }
    });
  });

  document.querySelectorAll('.modal, .modal-backdrop, .side-drawer').forEach((el) => {
    dialogObserver.observe(el, { attributes: true, attributeFilter: ['class'] });
  });

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      getOpenDialogs().forEach((el) => {
        if (el.id === 'room-drawer' && window.innerWidth <= 768) {
          el.classList.remove('open');
        } else {
          el.classList.add('hidden');
        }
      });
      document.getElementById('mobile-menu-drawer')?.classList.add('hidden');
      document.getElementById('header-more-dropdown')?.classList.add('hidden');
      return;
    }
    if (e.key === 'Tab') {
      const open = getOpenDialogs();
      if (!open.length) return;
      const topDialog = open[open.length - 1];
      const focusables = getFocusable(topDialog);
      if (!focusables.length) return;
      const first = focusables[0];
      const last = focusables[focusables.length - 1];
      if (e.shiftKey && (document.activeElement === first || !topDialog.contains(document.activeElement))) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && (document.activeElement === last || !topDialog.contains(document.activeElement))) {
        e.preventDefault();
        first.focus();
      }
    }
  });

  // Three-anchor header proxies retain the established profile and settings actions.
  document.getElementById('btn-header-profile')?.addEventListener('click', () => {
    window.LockedInProfile?.open?.();
  });
  document.getElementById('btn-header-settings')?.addEventListener('click', () => {
    document.getElementById('btn-open-settings')?.click();
  });
  const headerStreakObserver = new MutationObserver(() => {
    const source = document.getElementById('home-streak-count');
    const target = document.getElementById('header-profile-streak-count');
    if (source && target) target.textContent = source.textContent || '1';
  });
  const homeStreakCount = document.getElementById('home-streak-count');
  if (homeStreakCount) headerStreakObserver.observe(homeStreakCount, { childList: true, characterData: true, subtree: true });
  const profileAvatarSource = document.getElementById('header-avatar-initial');
  const headerAvatar = document.getElementById('header-avatar-initials');
  const syncHeaderAvatar = () => {
    if (!profileAvatarSource || !headerAvatar) return;
    const image = profileAvatarSource.querySelector('img');
    if (image) headerAvatar.replaceChildren(image.cloneNode(true));
    else {
      const savedName = (() => {
        try { return loadStudentProfile().displayName; } catch (e) { return ''; }
      })();
      headerAvatar.textContent = savedName ? initialsFromName(savedName) : (profileAvatarSource.textContent || 'S');
    }
  };
  if (profileAvatarSource && headerAvatar) {
    syncHeaderAvatar();
    new MutationObserver(syncHeaderAvatar).observe(profileAvatarSource, { childList: true, characterData: true, subtree: true });
  }
  const syncDot = document.querySelector('.header-sync-dot');
  const offlineStatus = document.getElementById('offline-header-badge');
  const updateSyncDot = () => {
    const offline = offlineStatus && !offlineStatus.classList.contains('hidden');
    if (syncDot) {
      syncDot.style.background = offline ? '#F59E0B' : '#22C55E';
      syncDot.style.boxShadow = offline ? '0 0 10px rgba(245,158,11,.6)' : '0 0 10px rgba(34,197,94,.65)';
      syncDot.title = offline ? 'Offline: local data is safe and will sync later' : 'Sync and shield active';
    }
  };
  if (offlineStatus) {
    updateSyncDot();
    new MutationObserver(updateSyncDot).observe(offlineStatus, { attributes: true, attributeFilter: ['class'] });
  }

  // Header "More (⋯)" Dropdown Toggle
  const headerMoreBtn = document.getElementById('btn-header-more');
  const headerMoreDrop = document.getElementById('header-more-dropdown');
  if (headerMoreBtn && headerMoreDrop) {
    headerMoreBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      const willOpen = headerMoreDrop.classList.contains('hidden');
      headerMoreDrop.classList.toggle('hidden', !willOpen);
      headerMoreBtn.setAttribute('aria-expanded', willOpen ? 'true' : 'false');
    });
    headerMoreDrop.addEventListener('click', () => {
      headerMoreDrop.classList.add('hidden');
      headerMoreBtn.setAttribute('aria-expanded', 'false');
    });
    document.addEventListener('click', (e) => {
      if (!headerMoreDrop.classList.contains('hidden') && !headerMoreDrop.contains(e.target) && e.target !== headerMoreBtn) {
        headerMoreDrop.classList.add('hidden');
        headerMoreBtn.setAttribute('aria-expanded', 'false');
      }
    });
  }

  // 2b. Dynamic App Version Footer & Quick Start Bar
  (function initVersionAndQuickStart() {
    // Native bridges may return an object; keep the visible release label canonical.
    const displayVer = `v${APP_VERSION}`;
    const vMarker = document.getElementById('app-version-marker');
    const vAbout = document.getElementById('about-version-text');
    if (vMarker) vMarker.textContent = displayVer;
    if (vAbout) vAbout.textContent = `v${APP_VERSION} (APK #${APP_VERSION_CODE})`;

    const quickSubjSel = document.getElementById('quick-start-subject-select');
    const deskSubjSel = document.getElementById('desk-subject-select');
    const syncActiveSubject = (val) => {
      const clean = (val || 'General').trim() || 'General';
      localStorage.setItem('lockedin_active_subject', clean);
      if (quickSubjSel && quickSubjSel.value !== clean) quickSubjSel.value = clean;
      if (deskSubjSel && deskSubjSel.value !== clean) deskSubjSel.value = clean;
    };
    const savedActiveSubj = localStorage.getItem('lockedin_active_subject') || 'General';
    syncActiveSubject(savedActiveSubj);
    quickSubjSel?.addEventListener('change', () => {
      syncActiveSubject(quickSubjSel.value);
      refreshQuickLabel();
    });
    deskSubjSel?.addEventListener('change', () => {
      syncActiveSubject(deskSubjSel.value);
      refreshQuickLabel();
    });

    const quickBtn = document.getElementById('btn-quick-start-focus');
    const quickLabel = document.getElementById('quick-start-label');
    const refreshQuickLabel = () => {
      const mins = parseInt(localStorage.getItem('lockedin_last_focus_mins') || '50', 10) || 50;
      if (quickLabel) quickLabel.textContent = `Quick ${mins}m`;
    };
    refreshQuickLabel();
    subjectGoalInput?.addEventListener('input', () => {
      const v = subjectGoalInput.value.trim();
      if (v) localStorage.setItem('lockedin_last_subject', v);
      refreshQuickLabel();
    });
    document.querySelectorAll('.host-timer-btn, .timer-preset-group .preset-btn[data-focus]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const f = parseInt(btn.getAttribute('data-focus') || '50', 10);
        if (f > 0) {
          localStorage.setItem('lockedin_last_focus_mins', String(f));
          refreshQuickLabel();
        }
      });
    });

    if (quickBtn) {
      quickBtn.addEventListener('click', async () => {
        const mins = parseInt(localStorage.getItem('lockedin_last_focus_mins') || '50', 10) || 50;
        const brk = mins >= 60 ? 15 : (mins >= 45 ? 10 : 5);
        await startStudySession('MAIN-STUDY-HALL', false, null);
        if (window.StudyTimer) {
          window.StudyTimer.stopProblemSprint?.();
          window.StudyTimer.setPreset(mins, brk);
          if (!window.StudyTimer.isRunning) window.StudyTimer.startTimer();
        }
      });
    }

    const quickSprintBtn = document.getElementById('btn-quick-problem-sprint');
    if (quickSprintBtn) {
      quickSprintBtn.addEventListener('click', async () => {
        await startStudySession('MAIN-STUDY-HALL', false, null);
        if (window.StudyTimer?.startProblemSprint) {
          document.querySelectorAll('.preset-btn').forEach((b) => b.classList.remove('active'));
          document.getElementById('btn-sprint-preset')?.classList.add('active');
          window.StudyTimer.startProblemSprint(30);
        }
      });
    }
  })();

  // 2. Real Active Public Rooms (Synced with Firestore)
  let currentFilter = 'all';
  let lastPublicRoomsSignature = '';
  const DEFAULT_MAIN_HALL = {
    id: 'MAIN-STUDY-HALL',
    roomId: 'MAIN-STUDY-HALL',
    name: 'Main Study Hall (24/7 Community)',
    title: 'Main Study Hall (24/7 Community)',
    host: 'Community',
    category: 'all',
    sector: 'all',
    tag: '🌐 Open Study Hall',
    timer: '25m',
    color: 'color-green',
    activeCount: 1
  };
  let activeRoomsCache = [{ ...DEFAULT_MAIN_HALL }];

  function mergeRoomsWithMainHall(freshRooms) {
    const list = Array.isArray(freshRooms) ? [...freshRooms] : [];
    const hasMain = list.some(r => (r.roomId || r.id) === 'MAIN-STUDY-HALL');
    if (!hasMain) {
      list.unshift({ ...DEFAULT_MAIN_HALL });
    }
    return list;
  }

  // Private Room Prompt Modal helper
  const privatePromptModal = document.getElementById('private-room-prompt-modal');
  const privatePromptDesc = document.getElementById('private-prompt-desc');
  const privatePromptCodeInput = document.getElementById('private-prompt-code-input');
  const privatePromptPassInput = document.getElementById('private-prompt-passcode-input');
  const privatePromptJoinBtn = document.getElementById('private-prompt-join');
  const privatePromptCancelBtn = document.getElementById('private-prompt-cancel');
  const privatePromptCloseBtn = document.getElementById('private-prompt-close');
  let pendingPrivateRoom = null;

  function closePrivateRoomPrompt() {
    privatePromptModal?.classList.add('hidden');
    pendingPrivateRoom = null;
  }

  function openPrivateRoomPrompt(room) {
    if (!privatePromptModal || !room) return;
    pendingPrivateRoom = room;
    const rTitle = String(room.title || room.name || 'Private Room');
    if (privatePromptDesc) {
      privatePromptDesc.textContent = `Enter the Room Code to join "${rTitle}".`;
    }
    if (privatePromptCodeInput) privatePromptCodeInput.value = '';
    if (privatePromptPassInput) {
      privatePromptPassInput.value = '';
      privatePromptPassInput.classList.toggle('hidden', !room.passcodeHash);
    }
    privatePromptModal.classList.remove('hidden');
    setTimeout(() => privatePromptCodeInput?.focus(), 60);
  }

  function submitPrivateRoomPrompt() {
    if (!pendingPrivateRoom) return;
    const rId = String(pendingPrivateRoom.roomId || pendingPrivateRoom.id || '');
    const enteredCode = privatePromptCodeInput?.value || '';
    if (!validatePrivateRoomCodeEntry(rId, enteredCode)) {
      showToast('Room Code does not match this private room.', 3200);
      privatePromptCodeInput?.focus();
      return;
    }
    const enteredPass = (privatePromptPassInput?.value || '').trim();
    if (pendingPrivateRoom.passcodeHash && !enteredPass) {
      showToast('Enter the room passcode to continue.', 3200);
      privatePromptPassInput?.focus();
      return;
    }
    closePrivateRoomPrompt();
    startStudySession(rId, true, enteredPass || null);
  }

  privatePromptJoinBtn?.addEventListener('click', submitPrivateRoomPrompt);
  privatePromptCancelBtn?.addEventListener('click', closePrivateRoomPrompt);
  privatePromptCloseBtn?.addEventListener('click', closePrivateRoomPrompt);
  privatePromptModal?.querySelector('.modal-backdrop')?.addEventListener('click', closePrivateRoomPrompt);
  [privatePromptCodeInput, privatePromptPassInput].forEach((inp) => {
    inp?.addEventListener('keydown', (e) => { if (e.key === 'Enter') submitPrivateRoomPrompt(); });
  });

  function triggerHapticFeedback(pattern = 12) {
    try {
      if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
        navigator.vibrate(pattern);
      }
      if (window.LockedInNative && typeof window.LockedInNative.haptic === 'function') {
        window.LockedInNative.haptic();
      }
    } catch (e) {}
  }
  window.triggerHapticFeedback = triggerHapticFeedback;

  function resolveRoomSubjectMeta(room = {}) {
    const raw = `${room.subject || ''} ${room.topic || ''} ${room.title || ''} ${room.sector || ''} ${room.category || ''}`.toLowerCase();
    if (/\bphysics\b|\bphy\b/.test(raw)) return { key: 'physics', label: 'Physics' };
    if (/\bmaths?\b|\bmathematics\b/.test(raw)) return { key: 'maths', label: 'Maths' };
    if (/\bchem(istry)?\b/.test(raw)) return { key: 'chemistry', label: 'Chemistry' };
    if (/\bbio(logy)?\b|\bmed(icine)?\b/.test(raw)) return { key: 'med', label: 'Biology / Med' };
    if (/\bcode\b|\bcoding\b|\bcs\b|\bcomputer\b/.test(raw)) return { key: 'code', label: 'Code / CS' };
    if (/\blaw\b/.test(raw)) return { key: 'law', label: 'Law' };
    if (/\bsilent\b/.test(raw)) return { key: 'silent', label: 'Silent Focus' };
    if (/\bstem\b/.test(raw)) return { key: 'stem', label: 'STEM' };
    return null;
  }

  function updateSilentLibraryPill(roomsList = activeRoomsCache) {
    const textEl = document.getElementById('silent-library-status-text');
    if (!textEl) return;
    const list = Array.isArray(roomsList) ? roomsList : [];
    const totalActive = list.reduce((sum, r) => sum + (parseInt(r.activeCount || r.participantCount || 1, 10) || 1), 0);
    const perSubject = new Map();
    list.forEach((r) => {
      const meta = resolveRoomSubjectMeta(r);
      if (!meta) return;
      const count = parseInt(r.activeCount || r.participantCount || 1, 10) || 1;
      const prev = perSubject.get(meta.key);
      perSubject.set(meta.key, {
        key: meta.key,
        label: meta.label,
        count: (prev ? prev.count : 0) + count
      });
    });
    const subjectEntries = [...perSubject.values()].sort((a, b) => b.count - a.count);
    const subjectsLabel = subjectEntries.length
      ? subjectEntries.slice(0, 3).map((s) => s.label).join(' · ')
      : 'Physics · Maths · Chemistry';
    const subjectPills = subjectEntries.length > 1
      ? subjectEntries.map((s) => `<span class="silent-library-subject-pill silent-subject-${s.key}" data-subject="${s.key}">${s.label} · ${s.count}</span>`).join('')
      : (subjectEntries.length === 1
        ? `<span class="silent-library-subject-pill silent-subject-${subjectEntries[0].key}" data-subject="${subjectEntries[0].key}">${subjectEntries[0].label} · ${subjectEntries[0].count}</span>`
        : '');
    textEl.innerHTML = `<span>${totalActive > 1 ? `${totalActive} Active Squad` : 'Active Squad'} · ${subjectsLabel}</span>${subjectPills}`;
  }

  function renderPublicRooms(roomsList = activeRoomsCache) {
    updateSilentLibraryPill(roomsList);
    const listEl = document.getElementById('public-room-list');
    if (!listEl) return;
    listEl.innerHTML = '';

    // Show ALL active rooms (both Public and Private) filtered only by sector
    const filtered = filterDirectoryRooms(roomsList, currentFilter);
    const renderSignature = JSON.stringify(filtered.map((room) => [
      room.roomId || room.id, room.title || room.name, room.activeCount || room.participantCount || 1,
      room.tag, room.sector, room.category, room.timer, room.color, normalizeRoomVisibility(room)
    ]));
    if (renderSignature === lastPublicRoomsSignature) return;
    lastPublicRoomsSignature = renderSignature;

    if (filtered.length === 0) {
      listEl.innerHTML = `
        <div class="empty-state">
          <div class="empty-state-art">${window.iconSvg ? window.iconSvg('rocket', 'li-icon-lg') : ''}</div>
          <p style="font-weight: 600; margin-bottom: 4px;">${window.t ? window.t('empty.rooms') : 'No active rooms. Be the first to start one!'}</p>
          <p style="font-size: 0.78rem; color: var(--text-tertiary);">Launch a room in <strong>HOST</strong> or enter the Main Study Hall!</p>
        </div>
      `;
      return;
    }

    filtered.forEach(room => {
      const card = document.createElement('div');
      card.className = 'au-room-card';
      const rId = String(room.roomId || room.id || '');
      const count = parseInt(room.activeCount || room.participantCount || 1, 10) || 1;
      const rawTitle = String(room.title || room.name || rId).replace(/^⚡\s*/, '');
      const safeTitle = escapeHtml(rawTitle);
      const safeTag = escapeHtml(room.tag || (room.sector ? room.sector.toUpperCase() : (room.category ? String(room.category).toUpperCase() : 'FOCUS')));
      const safeTimer = escapeHtml(room.timer || '25m');
      const safeColor = escapeHtml(room.color || 'color-orange').replace(/[^a-zA-Z0-9_-]/g, '');
      const isPrivateRoom = normalizeRoomVisibility(room) === 'private';

      const isMainHall = rId === 'MAIN-STUDY-HALL';
      const roomBadgeHtml = isMainHall
        ? `<div class="study-hall-badge" aria-hidden="true">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none">
              <path d="M3 10h18L12 3 3 10Z" fill="currentColor" fill-opacity="0.22" stroke="currentColor" stroke-width="1.75" stroke-linejoin="round"/>
              <path d="M6 10v7M10 10v7M14 10v7M18 10v7" stroke="currentColor" stroke-width="1.75" stroke-linecap="round"/>
              <path d="M3 20h18" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
            </svg>
          </div>`
        : `<div class="study-hall-badge study-hall-badge-alt ${safeColor}" aria-hidden="true">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none">
              <path d="M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H20v20H6.5a2.5 2.5 0 0 1 0-5H20" fill="currentColor" fill-opacity="0.16" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
          </div>`;

      const privateBadgeHtml = isPrivateRoom
        ? `<span class="au-private-badge"><svg class="li-icon" aria-hidden="true"><use href="#icon-lock"/></svg> Private</span>`
        : '';
      const roomCap = Math.max(1, Number(room.maxCapacity || MAX_ROOM_CAPACITY));
      const roomFull = isRoomAtCapacity(room, roomCap);

      card.innerHTML = `
        <div class="au-room-left">
          ${roomBadgeHtml}
          <div class="au-room-details">
            <span class="au-room-title">${safeTitle}</span>
            <div class="au-room-tags">
              ${privateBadgeHtml}
              <span class="au-tag-chip">${safeTag}</span>
              <span class="au-timer-chip">${safeTimer}</span>
              <span class="au-timer-chip" style="color:${roomFull ? '#f87171' : '#10b981'}; border-color:${roomFull ? 'rgba(248,113,113,0.4)' : 'rgba(16,185,129,0.4)'};"><svg class="li-icon" aria-hidden="true"><use href="#icon-dot"/></svg> ${count}/${roomCap} Seats</span>
            </div>
          </div>
        </div>
        <div class="au-room-right">
          <button type="button" class="au-join-btn"${roomFull ? ' disabled aria-disabled="true"' : ''}>${roomFull ? 'FULL' : (isPrivateRoom ? 'UNLOCK' : 'JOIN')}</button>
        </div>
      `;

      const joinBtn = card.querySelector('.au-join-btn');
      if (joinBtn) {
        joinBtn.addEventListener('click', () => {
          if (roomFull) {
            showToast(`Room is full (${roomCap}/${roomCap} seats) — try another room or host a new one!`, 3600);
            return;
          }
          if (canDirectJoinRoom(room)) {
            startStudySession(rId, false, null);
          } else {
            openPrivateRoomPrompt(room);
          }
        });
      }
      listEl.appendChild(card);
    });
  }

  // Connect Active Rooms to Real-Time Firestore Listener
  window.FirebaseSync.listenToActiveRooms((freshRooms) => {
    activeRoomsCache = mergeRoomsWithMainHall(freshRooms);
    renderPublicRooms(activeRoomsCache);
  });

  // Render default immediately until Firestore snapshot arrives
  renderPublicRooms(activeRoomsCache);

  // Filter chips
  document.querySelectorAll('.filter-chip').forEach(chip => {
    chip.addEventListener('click', () => {
      document.querySelectorAll('.filter-chip').forEach(c => c.classList.remove('active'));
      chip.classList.add('active');
      currentFilter = chip.getAttribute('data-filter');
      renderPublicRooms(activeRoomsCache);
    });
  });

  // Wire 🔄 Refresh button with spinning animation & immediate get() fetch
  const refreshRoomsBtn = document.getElementById('btn-refresh-rooms');
  if (refreshRoomsBtn) {
    refreshRoomsBtn.addEventListener('click', async () => {
      refreshRoomsBtn.classList.add('is-spinning');
      try {
        const fresh = await window.FirebaseSync.getActiveRoomsOnce();
        activeRoomsCache = mergeRoomsWithMainHall(fresh);
        renderPublicRooms(activeRoomsCache);
        showToast(`🔄 Refreshed (${activeRoomsCache.length} active ${activeRoomsCache.length === 1 ? 'room' : 'rooms'})`);
      } catch (err) {
        console.warn('Refresh error:', err);
        showToast('❌ Refresh failed: ' + (err.message || 'Check Firestore connection'), 4000);
      } finally {
        setTimeout(() => refreshRoomsBtn.classList.remove('is-spinning'), 650);
      }
    });
  }

  // Enter Room by Code Button & Arrow Button (Case-insensitive trim)
  const joinPrivateBtn = document.getElementById('btn-join-private');
  const submitCodeArrow = document.getElementById('btn-submit-code-arrow');

  function handlePrivateJoin() {
    const rawCode = (privateRoomInput.value || '').trim();
    const passcode = (privatePasscodeInput.value || '').trim();

    if (!rawCode) {
      showToast('⚠️ Please enter a Room Code (e.g. "STUDY-492" or "MATH").');
      privateRoomInput.focus();
      return;
    }

    const cleanCode = window.normalizeRoomCode
      ? window.normalizeRoomCode(rawCode, '')
      : rawCode.toUpperCase().replace(/[^A-Z0-9_-]/g, '').slice(0, 24);
    if (!cleanCode) {
      showToast('⚠️ Use letters, numbers, "-" or "_" for the room code.');
      privateRoomInput.focus();
      return;
    }
    startStudySession(cleanCode, !!passcode, passcode || null);
  }

  if (joinPrivateBtn) joinPrivateBtn.addEventListener('click', handlePrivateJoin);
  if (submitCodeArrow) submitCodeArrow.addEventListener('click', handlePrivateJoin);
  [privateRoomInput, privatePasscodeInput].forEach((inp) => {
    if (inp) inp.addEventListener('keydown', (e) => { if (e.key === 'Enter') handlePrivateJoin(); });
  });

  // Host / Create Room Visibility Toggle (Public vs Private)
  let hostVisibility = 'public';
  const hostVisBtns = document.querySelectorAll('#host-visibility-toggle .vis-toggle-btn');
  const hostPasscodeInputEl = document.getElementById('input-host-passcode');
  hostVisBtns.forEach((btn) => {
    btn.addEventListener('click', () => {
      hostVisibility = btn.getAttribute('data-visibility') === 'private' ? 'private' : 'public';
      hostVisBtns.forEach((b) => {
        const active = b === btn;
        b.classList.toggle('active', active);
        b.setAttribute('aria-pressed', String(active));
      });
      if (hostPasscodeInputEl) {
        hostPasscodeInputEl.classList.toggle('hidden', hostVisibility !== 'private');
      }
    });
  });

  // Host / Create Room Button
  const hostTimerBtns = document.querySelectorAll('.host-timer-btn');
  let hostFocus = 25;
  let hostBreak = 5;

  hostTimerBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      hostTimerBtns.forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      hostFocus = parseInt(btn.getAttribute('data-focus'), 10);
      hostBreak = parseInt(btn.getAttribute('data-break'), 10);
    });
  });

  const createHostBtn = document.getElementById('btn-create-host-room');
  const createRoomHandledEvents = new WeakSet();
  const createRoomButtonSelector = '#btn-create-host-room, #btn-create-room, #btn-quick-create-room, [data-action="create-room"]';
  const handleCreateRoom = async (event, triggerButton = null) => {
      event?.preventDefault?.();
      if (event && createRoomHandledEvents.has(event)) return;
      if (event) createRoomHandledEvents.add(event);
      const button = triggerButton || event?.currentTarget || event?.target?.closest?.(createRoomButtonSelector) || createHostBtn;
      if (!button || button.disabled) return;

      const titleInput = document.getElementById('input-host-room-title');
      const passcodeInput = document.getElementById('input-host-passcode');
      const subjectSelect = document.getElementById('select-host-subject');
      const rawTitle = (titleInput && titleInput.value.trim()) || '';
      const passcode = hostVisibility === 'private' ? ((passcodeInput && passcodeInput.value.trim()) || '') : '';
      const sector = subjectSelect ? subjectSelect.value : 'stem';
      const visibility = (hostVisibility === 'private' || !!passcode) ? 'private' : 'public';
      const isPrivateRoom = visibility === 'private';

      // Clean 6-character uppercase code e.g. STUDY-492 OR custom room name
      let cleanId = rawTitle
        ? (window.normalizeRoomCode ? window.normalizeRoomCode(rawTitle, '') : rawTitle.toUpperCase().replace(/[^A-Z0-9_-]/g, '').slice(0, 24))
        : '';
      if (!cleanId) cleanId = 'STUDY-' + Math.floor(100 + Math.random() * 900);

      const displayTitle = rawTitle || `Study Lounge (${cleanId})`;

      if (window.StudyTimer) {
        window.StudyTimer.setPreset(hostFocus, hostBreak);
      }

      if (window.TriggerEngine) window.TriggerEngine.suppressTabSwitchUntil = Date.now() + 20000;
      if (window.TriggerEngine) window.TriggerEngine.roomInitializationInProgress = true;

      try {
        await createRoomWithFallback({
          button,
          showToast,
          createCloudRoom: async () => {
            if (!navigator.onLine) throw new Error('Device is offline.');
            if (!window.FirebaseSync?.ensureAuth || !window.FirebaseSync?.createRoom) {
              throw new Error('Cloud room sync is unavailable.');
            }
            const authUid = await window.FirebaseSync.ensureAuth();
            return window.FirebaseSync.createRoom({
              roomId: cleanId,
              authUid,
              title: displayTitle,
              sector,
              focusMinutes: hostFocus,
              visibility,
              isPrivate: isPrivateRoom,
              passcode
            });
          },
          enterRoom: async ({ forceLocal }) => {
            await startStudySession(cleanId, isPrivateRoom, passcode || null, {
              createdRoom: true,
              forceLocal,
              roomTitle: displayTitle
            });
            const studyView = document.getElementById('study-room-view');
            if (!studyView || studyView.classList.contains('hidden')) {
              if (window.WebRTCRoom?.roomId !== cleanId) {
                throw new Error('The study room did not finish opening.');
              }
              console.warn('[App] Room joined but its view was still hidden; completing room activation.');
              document.body.classList.add('in-study-room');
              document.querySelectorAll('#create-room-modal, #create-room-dialog, [data-create-room-modal]').forEach((modal) => modal.classList.add('hidden'));
              document.getElementById('lobby-view')?.classList.add('hidden');
              studyView.classList.remove('hidden', 'hidden-view');
              studyView.classList.add('active');
              const title = document.getElementById('active-room-title');
              if (title) title.textContent = displayTitle;
              window.WebRTCRoom.renderRoomCodeBar?.();
              window.WebRTCRoom.updateGridLayout?.();
              window.StudyPets?.renderDeskPet?.();
              const leaveButton = document.getElementById('btn-leave-room-header');
              if (leaveButton) leaveButton.style.display = 'inline-flex';
              if (!window.StudyTimer?.isRunning) {
                window.StudyTimer?.resetTimer?.();
                window.StudyTimer?.startTimer?.();
              }
            }
            if (!forceLocal) showToast(`Room ${cleanId} (${visibility}) launched!`);
          },
          logError: (err) => console.warn('[App] Cloud room setup failed; continuing locally:', err?.code || err?.message || err)
        });
      } catch (err) {
        console.error('[App] Failed to launch host session:', err);
      } finally {
        if (window.TriggerEngine) window.TriggerEngine.roomInitializationInProgress = false;
      }
  };
  if (createHostBtn) createHostBtn.addEventListener('click', (event) => handleCreateRoom(event, createHostBtn));
  document.addEventListener('click', (event) => {
    const button = event.target?.closest?.(createRoomButtonSelector);
    if (button && button !== createHostBtn) handleCreateRoom(event, button);
  });
  document.addEventListener('submit', (event) => {
    const form = event.target;
    if (!(form instanceof HTMLFormElement) || !/create.*room|room.*create/i.test(`${form.id} ${form.dataset?.action || ''}`)) return;
    event.preventDefault();
    const button = form.querySelector(createRoomButtonSelector) || createHostBtn;
    handleCreateRoom(event, button);
  });

  let watermarkInterval = null;
  let unsubscribeNativePresence = null;
  function updateWatermark(name) {
    const overlay = document.getElementById('study-watermark-overlay');
    if (!overlay) return;
    const cleanName = String(name || 'Scholar').replace(/[<>&"']/g, '').slice(0, 20);
    const timeStr = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    const txt = `LOCKED-IN • ${cleanName} • ${timeStr}`;
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="340" height="180"><text x="20" y="95" fill="rgba(255,255,255,0.035)" font-family="sans-serif" font-size="11" font-weight="700" transform="rotate(-24 170 90)">${txt}</text></svg>`;
    overlay.innerHTML = '';
    overlay.style.backgroundImage = `url("data:image/svg+xml,${encodeURIComponent(svg)}")`;
    overlay.style.backgroundRepeat = 'repeat';
    overlay.style.opacity = '1';
  }

  // 3. Centralized Study Session Starter (strictly single-flight to prevent duplicate joins on multi-tap)
  let isJoiningSession = false;
  let isJoiningSessionSince = 0;
  const JOIN_LOCK_TIMEOUT_MS = 45000;
  async function startStudySession(roomId, isPrivate = false, passcode = null, options = {}) {
    if (isJoiningSession) {
      if (Date.now() - isJoiningSessionSince < JOIN_LOCK_TIMEOUT_MS) {
        showToast('⏳ A room join is already in progress…', 2500);
        return;
      }
      // Never leave a failed join blocking every later tap forever.
      console.warn('[App] Recovering stale room-join lock');
      isJoiningSession = false;
      isJoiningSessionSince = 0;
    }

    const cleanRoom = window.normalizeRoomCode
      ? window.normalizeRoomCode(roomId, 'MAIN-STUDY-HALL')
      : (roomId ? String(roomId).trim().toUpperCase().replace(/[^A-Z0-9_-]/g, '').slice(0, 24) : 'MAIN-STUDY-HALL');
    if (window.WebRTCRoom && window.WebRTCRoom.roomId === cleanRoom) {
      showToast(`You're already in room ${cleanRoom}.`, 2500);
      return;
    }
    if (window.WebRTCRoom && window.WebRTCRoom.roomId && window.WebRTCRoom.roomId !== cleanRoom) {
      // Switching rooms: await leaving the old one first so presence/listeners clean up before joining the new code.
      if (unsubscribeNativePresence) {
        unsubscribeNativePresence();
        unsubscribeNativePresence = null;
      }
      try {
        await window.WebRTCRoom.leaveStudyRoom();
      } catch (leaveErr) {
        console.warn('[App] Could not leave previous room cleanly:', leaveErr);
      }
    }
    if (window.TriggerEngine) window.TriggerEngine.suppressTabSwitchUntil = Date.now() + 20000;
    if (window.TriggerEngine) window.TriggerEngine.roomInitializationInProgress = true;
    isJoiningSession = true;
    isJoiningSessionSince = Date.now();
    let localFallbackRequested = !!options?.forceLocal;
    const displayName = (displayNameInput?.value || '').trim() || 'FocusScholar';
    const subjectGoal = (subjectGoalInput?.value || '').trim() || 'General Deep Study';
    let selectedMode = 'dual';
    for (const radio of setupModeRadios) {
      if (radio.checked) selectedMode = radio.value;
    }

    // Save profile
    try {
      localStorage.setItem('lockedin_display_name', displayName);
      localStorage.setItem('lockedin_subject_goal', subjectGoal);
    } catch (err) { console.warn('[App] Could not save room profile:', err); }

    if (window.Leaderboard) {
      try {
        window.Leaderboard.currentUser.displayName = displayName;
        window.Leaderboard.currentUser.subjectGoal = subjectGoal;
        window.Leaderboard.saveCurrentUser();
        window.Leaderboard.renderHUD();
      } catch (err) {
        console.warn('[App] Could not update leaderboard profile:', err);
      }
    }

    // Lock ALL entry buttons immediately so rapid multi-taps cannot queue duplicate joins
    const allJoinBtns = [
      quickJoinPublicBtn,
      joinPrivateBtn,
      submitCodeArrow,
      createHostBtn,
      document.getElementById('btn-accept-invite'),
      ...document.querySelectorAll('.au-join-btn')
    ].filter(Boolean);
    allJoinBtns.forEach(b => { b.disabled = true; });

    if (quickJoinPublicBtn) quickJoinPublicBtn.textContent = '⏳ Connecting...';
    if (joinPrivateBtn) joinPrivateBtn.textContent = '⏳ Entering...';
    const slowJoinNotice = setTimeout(() => {
      showToast('Still connecting to the room… check your internet if this takes long.', 4200);
    }, 7000);

    try {
      // 4.4 room-code reliability: never silently create a random room from a typed code.
      // v1.6.1.10: a room we just created is already confirmed; don't re-check a stale directory.
      if (!localFallbackRequested && cleanRoom !== 'MAIN-STUDY-HALL' && window.FirebaseSync && !options?.createdRoom) {
        let roomInfo = { exists: false, isPrivate: false };
        try {
          roomInfo = window.FirebaseSync.getRoomInfo
            ? await window.FirebaseSync.getRoomInfo(cleanRoom)
            : { exists: await window.FirebaseSync.roomExists(cleanRoom), isPrivate };
          if (!roomInfo.exists) {
            await new Promise((r) => setTimeout(r, 300));
            roomInfo = window.FirebaseSync.getRoomInfo
              ? await window.FirebaseSync.getRoomInfo(cleanRoom)
              : { exists: await window.FirebaseSync.roomExists(cleanRoom), isPrivate };
          }
        } catch (err) {
          const info = window.RoomHealth?.recordError('room-sync', err);
          if (info?.needsRulesPublish || !navigator.onLine) {
            localFallbackRequested = true;
          } else {
            showToast(`Could not join room: ${describeRoomJoinError(err)}`, 5200);
            return;
          }
        }
        if (!localFallbackRequested && !roomInfo.exists) {
          showToast(`🚫 No room found for code ${cleanRoom}. Check the code or create a room.`, 5200);
          return;
        }
        const cachedRoom = activeRoomsCache.find((r) => String(r.roomId || r.id || '').toUpperCase() === cleanRoom);
        const selfPeerId = (() => {
          try { return sessionStorage.getItem('lockedin_tab_peer_id') || window.FirebaseSync?.auth?.currentUser?.uid || null; } catch (e) { return window.FirebaseSync?.auth?.currentUser?.uid || null; }
        })();
        if (!localFallbackRequested && cachedRoom && isRoomAtCapacity(cachedRoom, MAX_ROOM_CAPACITY, selfPeerId)) {
          showToast(`🪑 Room ${cleanRoom} is at full capacity (${MAX_ROOM_CAPACITY}/${MAX_ROOM_CAPACITY} seats).`, 4500);
          return;
        }
        if (!localFallbackRequested && (roomInfo.isPrivate || isPrivate) && roomInfo.hasPasscodeHash) {
          if (!passcode) {
            focusPrivateJoinCode(cleanRoom);
            showToast('🔑 This room is private. Enter the room passcode to join.', 4500);
            return;
          }
          let allowed = false;
          try {
            allowed = await window.FirebaseSync.verifyRoomPasscode(cleanRoom, passcode);
          } catch (err) {
            const info = window.RoomHealth?.recordError('room-sync', err);
            if (info?.needsRulesPublish || !navigator.onLine) localFallbackRequested = true;
            else {
              showToast(`⚠️ Could not check room passcode: ${err?.message || 'network error'}`, 5000);
              return;
            }
          }
          if (!localFallbackRequested && !allowed) {
            showToast('🔑 Wrong passcode for this room.', 4500);
            return;
          }
        }
      }

      // Initialize Desk-Less / Camera-Off mode first (never blocks joining or calls getUserMedia!)
      await window.WebRTCRoom.initLocalMedia({ mode: selectedMode, requestCamera: false });

      // Join WebRTC room with normalized uppercase room ID
      try {
        const joined = await joinWithLocalFallback(
          () => window.WebRTCRoom.joinStudyRoom(cleanRoom, isPrivate, passcode, { forceLocal: localFallbackRequested }),
          async () => {
            localFallbackRequested = true;
            return window.WebRTCRoom.joinStudyRoom(cleanRoom, isPrivate, passcode, { forceLocal: true });
          },
          localFallbackRequested || !navigator.onLine
        );
        if (!joined) {
          showToast('Could not join room: another join is already in progress.', 5000);
          await window.WebRTCRoom.leaveStudyRoom();
          return;
        }
      } catch (joinErr) {
        console.error('[App] Failed to join cloud study room:', joinErr);
        window.RoomHealth?.recordError('participant-write', joinErr);
        showToast(`Could not join room: ${describeRoomJoinError(joinErr)}`, 5000);
        await window.WebRTCRoom.leaveStudyRoom();
        return;
      }

      if (localFallbackRequested || window.WebRTCRoom.localOnlyRoom) {
        showToast('Joined in local mode — publish Firestore rules for live multiplayer', 5000);
        window.StudyGhost?.toggle?.(true);
      }

      // Start Trigger Engine monitoring with active camera element
      const localCamVideo = document.getElementById('local-cam-video');
      const localScreenVideo = document.getElementById('local-screen-video');
      const activeCam = (window.WebRTCRoom && window.WebRTCRoom.isDualFeedActive) ? localCamVideo : localScreenVideo;

      window.TriggerEngine?.startMonitoring?.({
        localVideoEl: activeCam,
        screenVideoEl: localScreenVideo,
        localAudioStream: window.WebRTCRoom.localCamStream
      });

      // Ensure audio context is ready for meme triggers
      if (window.Soundboard) {
        window.Soundboard.ensureAudioResumed();
      }

      // Update Local Tile HUD
      const localUserName = document.getElementById('local-user-name');
      const localSubjectGoal = document.getElementById('local-subject-goal');
      if (localUserName) localUserName.textContent = displayName;
      if (localSubjectGoal) localSubjectGoal.textContent = subjectGoal;

      // Switch from Lobby to Study Room
      document.body.classList.toggle('silent-library-mode', !!options?.silentLibrary);
      document.body.classList.add('in-study-room');
      document.querySelectorAll('#create-room-modal, #create-room-dialog, [data-create-room-modal]').forEach((modal) => modal.classList.add('hidden'));
      document.getElementById('lobby-view')?.classList.add('hidden');
      const studyView = document.getElementById('study-room-view');
      studyView?.classList.remove('hidden', 'hidden-view');
      studyView?.classList.add('active');
      const roomTitle = document.getElementById('active-room-title');
      if (roomTitle) roomTitle.textContent = options?.roomTitle || `Study Room ${cleanRoom}`;
      window.StudyPets?.renderDeskPet?.();
      if (roomHealthPill) roomHealthPill.classList.remove('hidden');
      if (typeof window.renderDeskPinnedFormulas === 'function') window.renderDeskPinnedFormulas();
      if (options?.silentLibrary) {
        showToast('🤫 Joined Silent Library — Zero-Cam & Zero-Mic', 3600);
      }
    } catch (err) {
      console.error('[App] Room initialization failed safely:', err);
      showToast('⚠️ Could not finish opening the study room. Please try again.', 4500);
      if (window.WebRTCRoom?.roomId) {
        try { await window.WebRTCRoom.leaveStudyRoom(); } catch (leaveErr) { console.warn('[App] Room cleanup failed:', leaveErr); }
      }
      return;
    } finally {
      clearTimeout(slowJoinNotice);
      isJoiningSession = false;
      isJoiningSessionSince = 0;
      if (window.TriggerEngine) window.TriggerEngine.roomInitializationInProgress = false;
      allJoinBtns.forEach(b => { b.disabled = false; });
      if (quickJoinPublicBtn) quickJoinPublicBtn.innerHTML = `${window.iconSvg ? window.iconSvg('zap') : ''} Enter Main Study Hall (24/7 Community)`;
      if (joinPrivateBtn) joinPrivateBtn.textContent = 'Join Room ➔';
    }

    // Show Leave Room button in header
    const leaveBtnHeader = document.getElementById('btn-leave-room-header');
    if (leaveBtnHeader) leaveBtnHeader.style.display = 'inline-flex';

    // Phase 4 & 6: Save active room & timer state so user can resume (<24h or after Android process kill)
    try {
      localStorage.setItem('lockedin_room_id', cleanRoom);
      localStorage.setItem('lockedin_display_name', displayName);
      localStorage.setItem('lockedin_focus_session', '1');
      localStorage.setItem('lockedin_resume_session', JSON.stringify({
        roomId: cleanRoom,
        isPrivate: !!isPrivate,
        timerMode: window.StudyTimer?.mode || 'FOCUS',
        secondsLeft: window.StudyTimer?.secondsLeft || 25 * 60,
        ts: Date.now()
      }));
    } catch (e) {
      console.warn('[App] Failed to persist resume session state:', e?.message || e);
    }

    // Initialize & auto-start Study Timer so focus triggers are live immediately.
    // 4.2.2: a restored session already has its original deadline — do not reset it.
    if (window.__LOCKEDIN_RESTORING_TIMER__ && window.StudyTimer?.isRunning) {
      window.StudyTimer.updateControlsUI?.();
      window.StudyTimer.syncNativeGuard?.();
    } else {
      if (window.StudyTimer.resetSessionStats) window.StudyTimer.resetSessionStats();
      window.StudyTimer.resetTimer();
      window.StudyTimer.startTimer();
    }

    // Start lightweight tiled SVG watermark (updates once per minute)
    updateWatermark(displayName);
    if (watermarkInterval) clearInterval(watermarkInterval);
    watermarkInterval = setInterval(() => {
      if (!document.hidden) updateWatermark(displayName);
    }, 60000);

    // Subscribe to Real-Time Room Chat
    if (typeof subscribeRoomChat === 'function') {
      subscribeRoomChat(cleanRoom);
    }

    // 4.2.3: show native background presence ("on YouTube") on each tile.
    if (window.FirebaseSync && typeof window.FirebaseSync.listenToNativePresence === 'function') {
      if (unsubscribeNativePresence) unsubscribeNativePresence();
      unsubscribeNativePresence = window.FirebaseSync.listenToNativePresence(cleanRoom, (items) => {
        const nowTs = Date.now();
        (items || []).forEach((p) => {
          if (!p || !p.peerId) return;
          const tile = document.getElementById('tile-' + p.peerId);
          const badge = tile ? tile.querySelector('.study-app-badge') : null;
          if (!badge) return;
          const updatedAt = Number(p.updatedAt || 0);
          const expiresAt = Number(p.expiresAt || 0);
          if (expiresAt ? expiresAt < nowTs : (nowTs - updatedAt > 120000)) {
            badge.classList.add('hidden');
            return;
          }
          if (p.status === 'IN_ROOM') {
            badge.innerHTML = `${window.iconSvg ? window.iconSvg('dot') : ''} In room`;
          } else if (p.status === 'STUDYING') {
            badge.innerHTML = `${window.iconSvg ? window.iconSvg('tv') : ''} ${p.appLabel || 'Studying'}`;
          } else {
            badge.innerHTML = `${window.iconSvg ? window.iconSvg('smartphone') : ''} ${p.appLabel || 'Away'}`;
          }
          badge.classList.remove('hidden');
        });
      });
    }
  }

  // Leave Room Handlers (Header & Dock) + Shareable Session Recap ("Flex Card")
  const leaveBtnHeader = document.getElementById('btn-leave-room-header');
  const leaveBtnDock = document.getElementById('btn-leave-room-dock');
  const recapModal = document.getElementById('session-recap-modal');
  const closeRecapBtn = document.getElementById('btn-close-recap');
  const recapBackdrop = document.getElementById('recap-backdrop');
  const downloadFlexBtn = document.getElementById('btn-download-flex-card');
  const recapContinueBtn = document.getElementById('btn-recap-continue');
  const recapFlowBtn = document.getElementById('btn-recap-flow');
  let lastSessionRecap = null;

  const SUBJECT_BADGE_MAP = {
    'Physics': { color: '#38bdf8', icon: 'atom' },
    'Chemistry': { color: '#a855f7', icon: 'flask' },
    'Mathematics': { color: '#f59e0b', icon: 'sigma' },
    'Informatics Practices': { color: '#22c55e', icon: 'monitor' },
    'English': { color: '#fb7185', icon: 'book-open' }
  };

  function resolveRecapSubjectMeta(rawGoal) {
    const active = (localStorage.getItem('lockedin_active_subject') || rawGoal || 'Physics').trim();
    const matchKey = Object.keys(SUBJECT_BADGE_MAP).find((k) => k.toLowerCase() === active.toLowerCase())
      || Object.keys(SUBJECT_BADGE_MAP).find((k) => active.toLowerCase().includes(k.toLowerCase()));
    if (matchKey) {
      return { label: matchKey, ...SUBJECT_BADGE_MAP[matchKey] };
    }
    return { label: active || 'Deep Focus', color: '#30d158', icon: 'target' };
  }

  function getTodayLockedMinutes(sessionFallback = 0) {
    try {
      const map = JSON.parse(localStorage.getItem('lockedin_daily_heatmap') || '{}');
      const todayKey = new Date().toISOString().slice(0, 10);
      const val = parseInt(map[todayKey] || '0', 10) || 0;
      return Math.max(val, sessionFallback || 0);
    } catch (e) {
      return sessionFallback || 0;
    }
  }

  function resolveRecapKeyConcept(subjectLabel, stats) {
    if (stats?.keyConcept && String(stats.keyConcept).trim()) {
      return String(stats.keyConcept).trim().slice(0, 64);
    }
    const subjLower = String(subjectLabel || localStorage.getItem('lockedin_active_subject') || 'General').toLowerCase();
    try {
      const vault = window.FormulaVault;
      const pinned = vault?.getPinnedFormulas ? vault.getPinnedFormulas() : [];
      const all = vault?.getAllFormulas ? vault.getAllFormulas() : [];
      const matchPinned = pinned.find((f) => String(f.subj || '').toLowerCase().includes(subjLower)) || pinned[0];
      const matchAll = all.find((f) => String(f.subj || '').toLowerCase().includes(subjLower)) || all[0];
      const chosen = matchPinned || matchAll;
      if (chosen) {
        const text = chosen.eq ? `${chosen.title}: ${chosen.eq}` : chosen.title;
        return String(text).trim().slice(0, 64);
      }
      const mistakes = JSON.parse(localStorage.getItem('lockedin_mistake_book') || '[]');
      if (Array.isArray(mistakes) && mistakes.length) {
        const m = mistakes.find((x) => !x.mastered && String(x.subject || '').toLowerCase().includes(subjLower)) || mistakes[0];
        if (m?.q) return String(m.q).trim().slice(0, 64);
      }
    } catch (e) {}
    return `${subjectLabel || 'Deep Focus'} Core Concept`;
  }

  function showSessionRecap(stats) {
    if (!recapModal) return;
    lastSessionRecap = stats;
    const setTxt = (id, v) => { const el = document.getElementById(id); if (el) el.textContent = v; };
    const subjMeta = resolveRecapSubjectMeta(stats.goal);
    const todayTotal = getTodayLockedMinutes(stats.cleanMinutes || 0);
    const keyConcept = resolveRecapKeyConcept(subjMeta.label, stats);
    lastSessionRecap._subjectMeta = subjMeta;
    lastSessionRecap._todayTotal = todayTotal;
    lastSessionRecap._keyConcept = keyConcept;

    setTxt('recap-user-name', stats.name || 'Scholar');
    setTxt('recap-goal-text', subjMeta.label);
    setTxt('recap-concept-text', keyConcept);
    setTxt('recap-mins-val', `${stats.cleanMinutes || 0}m`);
    setTxt('recap-today-mins-val', `${todayTotal}m`);
    setTxt('recap-pomos-val', `${stats.pomodoros || 0}`);
    setTxt('recap-tasks-val', `${stats.tasksDone ?? 0}`);
    setTxt('recap-coins-val', `+${stats.coins || 0}`);
    setTxt('recap-date-label', new Date().toLocaleDateString(undefined, { month: 'short', day: 'numeric' }));

    const subjBadgeEl = document.getElementById('recap-subject-badge');
    if (subjBadgeEl) {
      subjBadgeEl.style.color = subjMeta.color;
      subjBadgeEl.style.borderColor = `${subjMeta.color}55`;
      subjBadgeEl.style.background = `${subjMeta.color}22`;
      const iconEl = subjBadgeEl.querySelector('svg use');
      if (iconEl) iconEl.setAttribute('href', `#icon-${subjMeta.icon}`);
    }

    const streakEl = document.getElementById('recap-streak-badge');
    if (streakEl) {
      const s = stats.streak || (window.GrowthFeatures?.getCurrentStreak ? window.GrowthFeatures.getCurrentStreak() : 1);
      streakEl.innerHTML = `${window.iconSvg ? window.iconSvg('flame') : ''} ${s}d`;
    }
    const duelBadge = document.getElementById('recap-duel-badge');
    if (duelBadge) {
      if (stats.duelBonus && stats.duelBonus > 0) {
        duelBadge.textContent = `Focus Duel Won! +${stats.duelBonus} Bonus Coins`;
        duelBadge.classList.remove('hidden');
      } else {
        duelBadge.classList.add('hidden');
      }
    }
    if (recapFlowBtn) {
      recapFlowBtn.classList.toggle('hidden', !stats.fromTimerCompletion);
    }
    setupBreakRecallDrill(stats);
    if (window.StudyPets?.renderDeskPet) {
      window.StudyPets.renderDeskPet();
    } else if (stats.petLabel) {
      setTxt('recap-pet-badge', stats.petLabel);
    }

    // Render Pet Sprite & Level Pill in 9:16 Focus Receipt
    const petSpriteEl = document.getElementById('recap-pet-sprite');
    const petLvlEl = document.getElementById('recap-pet-level-pill');
    const activePetId = window.Leaderboard?.currentUser?.equippedPet || localStorage.getItem('lockedin_active_pet') || 'cat';
    const petEvo = window.StudyPets?.getPetEvolution ? window.StudyPets.getPetEvolution(activePetId) : { tier: 1, badge: 'Lvl 1' };
    const userLvl = window.Leaderboard?.level || petEvo.tier || 1;
    if (petSpriteEl && window.StudyPets?.getPetSvg) {
      petSpriteEl.innerHTML = window.StudyPets.getPetSvg(activePetId, { size: 38, withHeadphones: false, tier: petEvo.tier });
    }
    if (petLvlEl) {
      petLvlEl.textContent = `Lvl ${userLvl}`;
    }

    recapModal.classList.remove('hidden');
  }
  function getBreakRecallItem() {
    const activeSubj = (localStorage.getItem('lockedin_active_subject') || 'General').toLowerCase();
    try {
      const mistakes = JSON.parse(localStorage.getItem('lockedin_mistake_book') || '[]');
      if (Array.isArray(mistakes) && mistakes.length) {
        const match = mistakes.find(m => !m.mastered && String(m.subject || '').toLowerCase().includes(activeSubj)) || mistakes.find(m => !m.mastered) || mistakes[0];
        if (match && match.q) {
          return { subject: match.subject || 'Mistake Book', q: match.q, a: match.trap || 'Review in Mistake Book' };
        }
      }
      const pyqs = JSON.parse(localStorage.getItem('lockedin_live_pyq_cache') || '[]');
      if (Array.isArray(pyqs) && pyqs.length) {
        const match = pyqs.find(p => String(p.chapter || '').toLowerCase().includes(activeSubj)) || pyqs[0];
        if (match && match.q) {
          const ansText = Array.isArray(match.opts) && typeof match.ans === 'number'
            ? `${match.opts[match.ans] || ''} ${match.trap ? `— ${match.trap}` : ''}`.trim()
            : (match.trap || 'Check Practice Questions');
          return { subject: match.chapter || 'Practice', q: match.q, a: ansText };
        }
      }
      const syllabus = JSON.parse(localStorage.getItem('lockedin_syllabus_progress') || '{}');
      const hasSyllabus = syllabus && typeof syllabus === 'object' && Object.keys(syllabus).length > 0;
      if (hasSyllabus) {
        return {
          subject: localStorage.getItem('lockedin_active_subject') || 'Study Hub',
          q: 'Quick Recall: State one key formula or core definition from the topic you just studied without looking at notes.',
          a: 'Self-check: Verify every variable, sign, and unit against your Study Hub notes.'
        };
      }
    } catch (e) {}
    return null;
  }

  function setupBreakRecallDrill(stats) {
    const card = document.getElementById('recap-recall-card');
    if (!card) return;
    const item = stats?.fromTimerCompletion ? getBreakRecallItem() : null;
    if (!item) {
      card.classList.add('hidden');
      return;
    }
    const subjEl = document.getElementById('recap-recall-subject');
    const qEl = document.getElementById('recap-recall-question');
    const aEl = document.getElementById('recap-recall-answer');
    const revealBtn = document.getElementById('btn-recall-reveal');
    const gotItBtn = document.getElementById('btn-recall-got-it');
    const againBtn = document.getElementById('btn-recall-again');
    const skipBtn = document.getElementById('btn-recall-skip');

    if (subjEl) subjEl.textContent = item.subject;
    if (qEl) qEl.textContent = item.q;
    if (aEl) {
      aEl.textContent = item.a;
      aEl.classList.add('hidden');
    }
    revealBtn?.classList.remove('hidden');
    gotItBtn?.classList.add('hidden');
    againBtn?.classList.add('hidden');
    card.classList.remove('hidden');

    if (revealBtn) {
      revealBtn.onclick = () => {
        aEl?.classList.remove('hidden');
        revealBtn.classList.add('hidden');
        gotItBtn?.classList.remove('hidden');
        againBtn?.classList.remove('hidden');
      };
    }
    if (gotItBtn) {
      gotItBtn.onclick = () => {
        if (window.Leaderboard && window.Leaderboard.currentUser) {
          const cu = window.Leaderboard.currentUser;
          cu.coins = Math.max(0, (Number(cu.coins) || 0) + 5);
          window.Leaderboard.saveCurrentUser?.();
          window.Leaderboard.renderHUD?.();
        }
        showToast('🧠 Active Recall nailed! +5 Coins');
        card.classList.add('hidden');
      };
    }
    if (againBtn) {
      againBtn.onclick = () => {
        showToast('📌 Flagged for your next session review!');
        card.classList.add('hidden');
      };
    }
    if (skipBtn) {
      skipBtn.onclick = () => {
        card.classList.add('hidden');
        recapContinueBtn?.click();
      };
    }
  }

  window.showSessionRecap = showSessionRecap;

  if (closeRecapBtn && recapModal) closeRecapBtn.addEventListener('click', () => recapModal.classList.add('hidden'));
  if (recapBackdrop && recapModal) recapBackdrop.addEventListener('click', () => recapModal.classList.add('hidden'));
  if (recapContinueBtn && recapModal) {
    recapContinueBtn.addEventListener('click', () => {
      recapModal.classList.add('hidden');
      if (lastSessionRecap?.fromTimerCompletion) {
        document.getElementById('btn-start-break-now')?.click();
      }
    });
  }
  if (recapFlowBtn && recapModal) {
    recapFlowBtn.addEventListener('click', () => {
      recapModal.classList.add('hidden');
      document.getElementById('btn-flow-extend')?.click();
    });
  }

  if (downloadFlexBtn) {
    downloadFlexBtn.addEventListener('click', async () => {
      if (!lastSessionRecap) return;
      const W = 1080;
      const H = 1920;
      const canvas = document.createElement('canvas');
      canvas.width = W;
      canvas.height = H;
      const ctx = canvas.getContext('2d');

      const subjMeta = lastSessionRecap._subjectMeta || resolveRecapSubjectMeta(lastSessionRecap.goal);
      const todayTotal = lastSessionRecap._todayTotal ?? getTodayLockedMinutes(lastSessionRecap.cleanMinutes || 0);
      const streakNum = lastSessionRecap.streak || (window.GrowthFeatures?.getCurrentStreak ? window.GrowthFeatures.getCurrentStreak() : 1);
      const activePetId = window.Leaderboard?.currentUser?.equippedPet || localStorage.getItem('lockedin_active_pet') || 'cat';
      const petEvo = window.StudyPets?.getPetEvolution ? window.StudyPets.getPetEvolution(activePetId) : { tier: 1 };
      const petMeta = window.StudyPets?.PET_META?.[activePetId] || { name: 'Pixel Cat' };
      const userLvl = window.Leaderboard?.level || petEvo.tier || 1;

      // 9:16 Dark-Glass Background
      const bg = ctx.createLinearGradient(0, 0, W, H);
      bg.addColorStop(0, '#090B10');
      bg.addColorStop(0.55, '#101522');
      bg.addColorStop(1, '#080A0F');
      ctx.fillStyle = bg;
      ctx.fillRect(0, 0, W, H);

      // Ambient Subject & Emerald Glow
      const glow = ctx.createRadialGradient(540, 520, 40, 540, 520, 580);
      glow.addColorStop(0, 'rgba(48, 209, 88, 0.22)');
      glow.addColorStop(0.55, `${subjMeta.color}18`);
      glow.addColorStop(1, 'rgba(0, 0, 0, 0)');
      ctx.fillStyle = glow;
      ctx.fillRect(0, 0, W, H);

      // Dark-Glass Story Card
      ctx.fillStyle = 'rgba(18, 22, 32, 0.88)';
      ctx.strokeStyle = 'rgba(255, 255, 255, 0.14)';
      ctx.lineWidth = 3;
      ctx.beginPath();
      ctx.roundRect(72, 140, 936, 1640, 48);
      ctx.fill();
      ctx.stroke();

      // Top Watermark & Streak
      ctx.fillStyle = '#30d158';
      ctx.font = 'bold 34px monospace';
      ctx.fillText('LOCKED-IN', 132, 238);

      ctx.fillStyle = 'rgba(255, 255, 255, 0.08)';
      ctx.beginPath();
      ctx.roundRect(780, 194, 168, 60, 30);
      ctx.fill();
      ctx.fillStyle = '#fb923c';
      ctx.font = 'bold 30px sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText(`${streakNum}d Streak`, 864, 234);

      // Colored Subject Pill
      ctx.font = 'bold 34px sans-serif';
      const subjTextWidth = ctx.measureText(subjMeta.label).width;
      const pillW = Math.min(760, Math.max(260, subjTextWidth + 96));
      const pillX = (W - pillW) / 2;
      ctx.fillStyle = `${subjMeta.color}28`;
      ctx.strokeStyle = `${subjMeta.color}88`;
      ctx.lineWidth = 2.5;
      ctx.beginPath();
      ctx.roundRect(pillX, 330, pillW, 76, 38);
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = subjMeta.color;
      ctx.fillText(subjMeta.label, W / 2, 380);
      ctx.fillStyle = '#94a3b8';
      ctx.font = '600 24px sans-serif';
      ctx.fillText(`Subject split: ${subjMeta.label} · ${lastSessionRecap.cleanMinutes || 0}m`, W / 2, 438);

      // Hero Session Duration + Today's Total
      ctx.fillStyle = 'rgba(255, 255, 255, 0.04)';
      ctx.strokeStyle = 'rgba(255, 255, 255, 0.08)';
      ctx.beginPath();
      ctx.roundRect(132, 470, 816, 400, 36);
      ctx.fill();
      ctx.stroke();

      ctx.fillStyle = '#94a3b8';
      ctx.font = 'bold 28px sans-serif';
      ctx.fillText('SESSION FOCUS', W / 2, 555);

      ctx.fillStyle = '#30d158';
      ctx.font = 'bold 172px monospace';
      ctx.fillText(`${lastSessionRecap.cleanMinutes || 0}m`, W / 2, 745);

      ctx.fillStyle = '#cbd5e1';
      ctx.font = '600 32px sans-serif';
      ctx.fillText(`Today: ${todayTotal}m locked in`, W / 2, 825);

      // 3 Stat Tiles
      const statTiles = [
        { lbl: 'BLOCKS', val: `${lastSessionRecap.pomodoros || 0}`, col: '#ffffff' },
        { lbl: 'QUESTIONS', val: `${lastSessionRecap.questionsSolved ?? lastSessionRecap.tasksDone ?? 0}`, col: '#38bdf8' },
        { lbl: 'COINS', val: `+${lastSessionRecap.coins || 0}`, col: '#f59e0b' }
      ];
      statTiles.forEach((st, idx) => {
        const bx = 132 + idx * 282;
        ctx.fillStyle = 'rgba(255, 255, 255, 0.045)';
        ctx.beginPath();
        ctx.roundRect(bx, 930, 252, 210, 28);
        ctx.fill();
        ctx.fillStyle = st.col;
        ctx.font = 'bold 58px monospace';
        ctx.fillText(st.val, bx + 126, 1032);
        ctx.fillStyle = '#94a3b8';
        ctx.font = 'bold 24px sans-serif';
        ctx.fillText(st.lbl, bx + 126, 1096);
      });

      // Key Concept / Formula Reviewed Badge
      const conceptLabel = lastSessionRecap._keyConcept || resolveRecapKeyConcept(subjMeta.label, lastSessionRecap);
      ctx.fillStyle = `${subjMeta.color}18`;
      ctx.strokeStyle = `${subjMeta.color}55`;
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.roundRect(132, 1175, 816, 128, 26);
      ctx.fill();
      ctx.stroke();

      ctx.textAlign = 'center';
      ctx.fillStyle = '#94a3b8';
      ctx.font = 'bold 21px sans-serif';
      ctx.fillText('KEY CONCEPT / FORMULA REVIEWED', W / 2, 1222);
      ctx.fillStyle = '#f8fafc';
      ctx.font = 'bold 28px sans-serif';
      const trimmedConcept = conceptLabel.length > 46 ? `${conceptLabel.slice(0, 44)}…` : conceptLabel;
      ctx.fillText(trimmedConcept, W / 2, 1270);

      // Study Pet & Level Pill Box
      ctx.fillStyle = 'rgba(255, 255, 255, 0.05)';
      ctx.strokeStyle = 'rgba(255, 255, 255, 0.1)';
      ctx.beginPath();
      ctx.roundRect(132, 1340, 816, 220, 32);
      ctx.fill();
      ctx.stroke();

      // Render Pet SVG onto Canvas
      if (window.StudyPets?.getPetSvg) {
        try {
          const svgMarkup = window.StudyPets.getPetSvg(activePetId, { size: 120, withHeadphones: false, tier: petEvo.tier });
          const img = new Image();
          const svgBlob = new Blob([svgMarkup], { type: 'image/svg+xml;charset=utf-8' });
          const svgUrl = URL.createObjectURL(svgBlob);
          await new Promise((resolve) => {
            img.onload = () => {
              ctx.drawImage(img, 175, 1388, 124, 124);
              URL.revokeObjectURL(svgUrl);
              resolve();
            };
            img.onerror = () => {
              URL.revokeObjectURL(svgUrl);
              resolve();
            };
            img.src = svgUrl;
          });
        } catch (e) {}
      }

      ctx.textAlign = 'left';
      ctx.fillStyle = '#ffffff';
      ctx.font = 'bold 42px sans-serif';
      ctx.fillText(lastSessionRecap.name || 'Scholar', 330, 1438);
      ctx.fillStyle = '#94a3b8';
      ctx.font = '30px sans-serif';
      ctx.fillText(petMeta.name || 'Study Pet', 330, 1492);

      // Level Pill
      ctx.fillStyle = 'rgba(245, 158, 11, 0.18)';
      ctx.strokeStyle = 'rgba(245, 158, 11, 0.5)';
      ctx.beginPath();
      ctx.roundRect(770, 1412, 142, 68, 34);
      ctx.fill();
      ctx.stroke();
      ctx.fillStyle = '#fbbf24';
      ctx.font = 'bold 30px sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText(`Lvl ${userLvl}`, 841, 1456);

      // Footer Watermark
      ctx.textAlign = 'left';
      ctx.fillStyle = '#64748b';
      ctx.font = 'bold 26px monospace';
      ctx.fillText('LOCKED-IN • FOCUS RECEIPT', 132, 1690);
      ctx.textAlign = 'right';
      ctx.fillText(new Date().toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' }), 948, 1690);
      ctx.textAlign = 'left';

      if (window.LockedInNative?.isNativeShell?.() && typeof window.LockedInNative.saveAndShareReceipt === 'function') {
        try {
          const dataUrl = canvas.toDataURL('image/png');
          if (window.LockedInNative.saveAndShareReceipt(dataUrl, 'both')) {
            return;
          }
        } catch (e) {}
      }

      canvas.toBlob(async (blob) => {
        if (!blob) return;
        const file = new File([blob], 'locked-in-focus-receipt.png', { type: 'image/png' });
        if (navigator.canShare && navigator.canShare({ files: [file] })) {
          try {
            await navigator.share({ files: [file], title: 'My LOCKED-IN Focus Receipt' });
            return;
          } catch (e) {}
        }
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'locked-in-focus-receipt.png';
        a.click();
        setTimeout(() => URL.revokeObjectURL(url), 5000);
        showToast('Focus Receipt (9:16) downloaded!');
      }, 'image/png');
    });
  }

  [leaveBtnHeader, leaveBtnDock].forEach(btn => {
    if (btn) {
      btn.addEventListener('click', async () => {
        if (await showConfirmModal('Leave current study room and return to the lobby?', 'Leave Study Room?')) {
          const petHud = document.getElementById('study-pet-hud');
          const recapSnapshot = {
            name: (displayNameInput && displayNameInput.value.trim()) || 'Scholar',
            goal: (subjectGoalInput && subjectGoalInput.value.trim()) || 'Deep Focus',
            petLabel: petHud ? petHud.textContent.trim() : 'Pixel Cat',
            cleanMinutes: window.StudyTimer ? window.StudyTimer.sessionFocusMinutes : 0,
            pomodoros: window.StudyTimer ? window.StudyTimer.sessionPomodorosCompleted : 0,
            coins: window.StudyTimer ? window.StudyTimer.sessionCoinsEarned : 0
          };
          if (watermarkInterval) {
            clearInterval(watermarkInterval);
            watermarkInterval = null;
          }
          localStorage.removeItem('lockedin_resume_session');
          localStorage.removeItem('lockedin_room_id');
          localStorage.removeItem('lockedin_focus_session');
          localStorage.removeItem('lockedin_timer_state');
          localStorage.removeItem('lockedin_timer_deadline');
          if (typeof cleanupRoomChat === 'function') cleanupRoomChat();
          if (unsubscribeNativePresence) {
            unsubscribeNativePresence();
            unsubscribeNativePresence = null;
          }
          await window.WebRTCRoom.leaveStudyRoom();
          document.body.classList.remove('silent-library-mode', 'in-study-room');
          const lby = document.getElementById('lobby-view');
          if (lby) {
            lby.classList.remove('view-transition-in');
            void lby.offsetWidth;
            lby.classList.add('view-transition-in');
          }
          if (recapSnapshot.pomodoros >= 1) {
            showSessionRecap(recapSnapshot);
          }
        }
      });
    }
  });

  // 4. Room Code & Invite Link Actions

  // Phase 7: Desk Formula Pin Mini-Card Renderer
  let deskPinCollapsed = false;
  function renderDeskPinnedFormulas() {
    const dock = document.getElementById('desk-formula-pin-dock');
    const body = document.getElementById('desk-formula-pin-body');
    const countEl = document.getElementById('desk-pin-count');
    if (!dock || !body) return;

    const pinned = window.FormulaVault?.getPinnedFormulas ? window.FormulaVault.getPinnedFormulas() : [];
    if (!pinned.length) {
      dock.classList.add('hidden');
      body.innerHTML = '';
      if (countEl) countEl.textContent = '0';
      return;
    }

    dock.classList.remove('hidden');
    if (countEl) countEl.textContent = String(pinned.length);
    body.classList.toggle('hidden', deskPinCollapsed);
    body.innerHTML = '';

    pinned.forEach((f) => {
      const item = document.createElement('div');
      item.className = 'desk-pin-item';
      item.innerHTML = `
        <div class="desk-pin-item-top">
          <span>${escapeHtml(f.subj)}${f.chapter ? ` • ${escapeHtml(f.chapter)}` : ''}</span>
          <button type="button" class="desk-pin-unpin-btn" title="Unpin formula" aria-label="Unpin ${escapeHtml(f.title)}">&times;</button>
        </div>
        <div style="font-size:0.76rem; font-weight:700; color:var(--text-primary);">${escapeHtml(f.title)}</div>
        <div style="font-family:var(--font-mono); font-size:0.76rem; color:var(--accent); word-break:break-word;">${escapeHtml(f.eq)}</div>
        ${f.note ? `<div style="font-size:0.68rem; color:var(--text-muted);">${escapeHtml(f.note)}</div>` : ''}
      `;
      item.querySelector('.desk-pin-unpin-btn')?.addEventListener('click', () => {
        window.FormulaVault?.togglePinnedFormula?.(f.id);
        renderDeskPinnedFormulas();
      });
      body.appendChild(item);
    });
  }
  window.renderDeskPinnedFormulas = renderDeskPinnedFormulas;

  const btnDeskPinCollapse = document.getElementById('btn-desk-pin-collapse');
  btnDeskPinCollapse?.addEventListener('click', () => {
    deskPinCollapsed = !deskPinCollapsed;
    btnDeskPinCollapse.textContent = deskPinCollapsed ? 'Show' : 'Hide';
    btnDeskPinCollapse.setAttribute('aria-expanded', String(!deskPinCollapsed));
    document.getElementById('desk-formula-pin-body')?.classList.toggle('hidden', deskPinCollapsed);
  });

  document.getElementById('btn-desk-pin-vault')?.addEventListener('click', () => {
    document.getElementById('syllabus-modal')?.classList.remove('hidden');
    document.querySelector('.hub-tab-btn[data-hubtab="formulas"]')?.click();
  });
  renderDeskPinnedFormulas();

  const btnCopyRoomCode = document.getElementById('btn-copy-room-code');
  if (btnCopyRoomCode) {
    btnCopyRoomCode.addEventListener('click', () => {
      const code = window.WebRTCRoom.roomId || 'MAIN-STUDY-HALL';
      navigator.clipboard.writeText(code).then(() => {
        showToast('Room Code copied: ' + code);
      }).catch(() => {
        showCopyModal(code, 'Copy Room Code');
      });
    });
  }

  const btnCopyRoomLink = document.getElementById('btn-copy-room-link');
  const btnMobCopyLink = document.getElementById('btn-mobile-copy-link');
  btnMobCopyLink?.addEventListener('click', () => btnCopyRoomLink?.click());
  if (btnCopyRoomLink) {
    btnCopyRoomLink.addEventListener('click', async () => {
      const code = window.WebRTCRoom.roomId || 'MAIN-STUDY-HALL';
      const inviteUrl = `https://omkar5144s.github.io/locked-in-study/?room=${encodeURIComponent(code)}`;

      if (navigator.share) {
        try {
          await navigator.share({
            title: 'LOCKED-IN Study Room',
            text: `Join my LOCKED-IN study room (#${code})!`,
            url: inviteUrl
          });
          return;
        } catch (err) {
          if (err && err.name === 'AbortError') return;
        }
      }

      navigator.clipboard.writeText(inviteUrl).then(() => {
        showToast('Invite Link copied!');
      }).catch(() => {
        showCopyModal(inviteUrl, 'Copy Invite Link');
      });
    });
  }

  const copyLinkBtn = document.getElementById('btn-copy-invite');
  if (copyLinkBtn) {
    copyLinkBtn.addEventListener('click', () => {
      const currentRoom = window.WebRTCRoom.roomId || 'MAIN-STUDY-HALL';
      const isPrivate = window.WebRTCRoom.isPrivate;
      const passcode = window.WebRTCRoom.passcode;

      let inviteUrl = `https://omkar5144s.github.io/locked-in-study/?room=${encodeURIComponent(currentRoom)}`;
      if (isPrivate) {
        inviteUrl += '&private=1';
        if (passcode) {
          inviteUrl += `&key=${encodeURIComponent(passcode)}`;
        }
      }

      navigator.clipboard.writeText(inviteUrl).then(() => {
        showToast('Invite Link copied!');
      }).catch(() => {
        showCopyModal(inviteUrl, 'Copy Invite Link');
      });
    });
  }

  // Google Sign-In & Verified Profile Chip
  const googleAuthBtn = document.getElementById('btn-google-auth');
  const userProfileChip = document.getElementById('user-profile-chip');
  const headerAvatarInitial = document.getElementById('header-avatar-initial');
  const headerUserCallsign = document.getElementById('header-user-callsign');

  function updateAuthUI(user) {
    // Show verified chip ONLY for genuinely authenticated Firebase Google users (never anonymous/local)
    const fbAuthUser = window.FirebaseSync && window.FirebaseSync.auth ? window.FirebaseSync.auth.currentUser : null;
    if (user && fbAuthUser && !fbAuthUser.isAnonymous && user.isVerified) {
      if (googleAuthBtn) googleAuthBtn.style.display = 'none';
      if (userProfileChip) {
        userProfileChip.classList.remove('hidden');
        userProfileChip.title = 'Signed in with Google (Click to sign out)';
        const label = user.callSign || user.displayName || 'Scholar';
        const initial = label.slice(0, 1).toUpperCase();
        if (headerAvatarInitial) {
          headerAvatarInitial.textContent = '';
          if (user.photoURL) {
            const img = document.createElement('img');
            img.src = user.photoURL;
            img.alt = '';
            img.referrerPolicy = 'no-referrer';
            img.style.cssText = 'width:100%;height:100%;border-radius:50%;object-fit:cover;';
            img.onerror = () => { headerAvatarInitial.textContent = initial; };
            headerAvatarInitial.appendChild(img);
          } else {
            headerAvatarInitial.textContent = initial;
          }
        }
        if (headerUserCallsign) headerUserCallsign.textContent = label;
        if (window.WebRTCRoom && window.WebRTCRoom.updateLocalAvatarDisplay) {
          window.WebRTCRoom.updateLocalAvatarDisplay(label);
        }
        if (displayNameInput && (!displayNameInput.value || displayNameInput.value.startsWith('Scholar_') || displayNameInput.value === 'FocusScholar')) {
          displayNameInput.value = label;
        }
        if (subjectGoalInput && user.subjectGoal && (!subjectGoalInput.value || subjectGoalInput.value === 'Deep Study & Practice' || subjectGoalInput.value === 'Organic Chemistry & Calculus')) {
          subjectGoalInput.value = user.subjectGoal;
        }
      }
    } else {
      if (googleAuthBtn) googleAuthBtn.style.display = 'inline-flex';
      if (userProfileChip) userProfileChip.classList.add('hidden');
    }
  }

  if (userProfileChip) {
    userProfileChip.style.cursor = 'pointer';
    userProfileChip.addEventListener('click', async () => {
      if (await showConfirmModal('Sign out of your Google Scholar account?', 'Sign Out?')) {
        try {
          await window.FirebaseSync.signOut();
          showToast('Signed out.');
        } catch (err) {
          showToast('❌ ' + (err.message || 'Sign-out failed.'));
        }
      }
    });
  }

  if (googleAuthBtn) {
    googleAuthBtn.addEventListener('click', async () => {
      await window.FirebaseSync.init();
      if (!window.FirebaseSync.isConfigured) {
        showToast('⚠️ Firebase not configured. Paste your config in Admin → Firebase Setup first.', 4000);
        return;
      }
      try {
        googleAuthBtn.disabled = true;
        googleAuthBtn.innerHTML = '<span>⏳ Signing in...</span>';
        const user = await window.FirebaseSync.signInWithGoogle();
        if (user) {
          updateAuthUI(user);
          showToast(
            user.isVerified
              ? `✅ Signed in as ${user.callSign || user.displayName}.`
              : `✅ Signed in as ${user.callSign || user.displayName} (guest/offline backup preserved).`
          );
        }
        // If user is null, a redirect was triggered — page will reload
      } catch (err) {
        const errCode = err?.code || 'unknown';
        console.warn('[Auth] Sign-in error:', errCode);
        if (['auth/network-request-failed', 'auth/network-request-timed-out'].includes(errCode)) {
          window.FirebaseSync.offlineLocalMode = true;
          showToast('📡 Network unavailable — continuing in offline guest mode.', 4500);
          return;
        }
        const msg = err?.message || 'Sign-in failed. Offline guest mode remains active.';
        // Show the real error — never silently swallow it
        showToast(`❌ ${msg}`, 5000);
      } finally {
        googleAuthBtn.disabled = false;
        googleAuthBtn.innerHTML = `<span id="auth-btn-icon">${window.iconSvg ? window.iconSvg('globe') : ''}</span> <span id="auth-btn-label">Sign in</span>`;
      }
    });
  }

  window.FirebaseSync.onAuth(updateAuthUI);

  // 4. Picture-in-Picture Swap
  const pipSwapBtn = document.getElementById('btn-pip-swap');
  const pipOverlay = document.getElementById('local-pip-wrapper');
  if (pipSwapBtn) {
    pipSwapBtn.addEventListener('click', () => window.WebRTCRoom.swapPiP());
  }
  if (pipOverlay) {
    pipOverlay.addEventListener('click', () => window.WebRTCRoom.swapPiP());
  }

  // 5. Timer Controls & Presets
  const timerStartBtn = document.getElementById('timer-start-btn');
  const timerResetBtn = document.getElementById('timer-reset-btn');
  if (timerStartBtn) {
    timerStartBtn.addEventListener('click', () => {
      if (window.StudyTimer.isRunning) {
        window.StudyTimer.pauseTimer();
      } else {
        window.StudyTimer.startTimer();
      }
    });
  }
  if (timerResetBtn) {
    timerResetBtn.addEventListener('click', () => window.StudyTimer.resetTimer());
  }

  // Preset Buttons
  document.querySelectorAll('.preset-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.preset-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      const focus = parseInt(btn.getAttribute('data-focus'), 10);
      const brk = parseInt(btn.getAttribute('data-break'), 10);
      window.StudyTimer.setPreset(focus, brk);
    });
  });

  // Custom Timer Form
  const customTimerBtn = document.getElementById('btn-apply-custom-timer');
  if (customTimerBtn) {
    customTimerBtn.addEventListener('click', () => {
      const fVal = document.getElementById('custom-focus-mins').value;
      const bVal = document.getElementById('custom-break-mins').value;
      window.StudyTimer.setCustom(fVal, bVal);
      showToast(`⏱️ Applied custom timer: ${fVal}m Focus / ${bVal}m Break`);
    });
  }

  // 6. Push-to-Talk & Microphone Controls
  const micBtn = document.getElementById('toggle-mic-btn');
  const pttCheckbox = document.getElementById('ptt-mode-toggle');

  if (micBtn) {
    micBtn.addEventListener('click', () => {
      window.WebRTCRoom.muteMic(!window.WebRTCRoom.isMicMuted);
    });

    // Hold on mobile touch
    micBtn.addEventListener('touchstart', (e) => {
      if (pttCheckbox && pttCheckbox.checked) {
        e.preventDefault();
        window.WebRTCRoom.muteMic(false);
      }
    });
    micBtn.addEventListener('touchend', () => {
      if (pttCheckbox && pttCheckbox.checked) {
        window.WebRTCRoom.muteMic(true);
      }
    });
  }

  // Push-to-Talk & Desktop Keyboard Shortcuts (Space = Pause/Resume Timer, M = Toggle Mic)
  let isSpacePressed = false;
  window.addEventListener('keydown', (e) => {
    const activeEl = document.activeElement;
    const activeTag = activeEl ? activeEl.tagName : '';
    if (activeTag === 'INPUT' || activeTag === 'TEXTAREA' || activeTag === 'SELECT' || (activeEl && activeEl.isContentEditable)) return;

    if (e.key === '?' && !e.ctrlKey && !e.metaKey && !e.altKey) {
      e.preventDefault();
      document.getElementById('shortcuts-modal')?.classList.toggle('hidden');
      return;
    }

    const studyView = document.getElementById('study-room-view');
    const inRoom = studyView && !studyView.classList.contains('hidden');
    if (!inRoom) return;

    if (e.code === 'Space') {
      if (pttCheckbox && pttCheckbox.checked) {
        if (!isSpacePressed) {
          isSpacePressed = true;
          window.WebRTCRoom.muteMic(false);
        }
      } else {
        e.preventDefault();
        if (window.StudyTimer) {
          if (window.StudyTimer.isRunning) window.StudyTimer.pauseTimer();
          else window.StudyTimer.startTimer();
        }
      }
    } else if (e.code === 'KeyM' && !e.ctrlKey && !e.metaKey && !e.altKey) {
      e.preventDefault();
      if (window.WebRTCRoom) window.WebRTCRoom.toggleMic();
    } else if (e.code === 'KeyC' && !e.ctrlKey && !e.metaKey && !e.altKey) {
      e.preventDefault();
      if (window.WebRTCRoom) window.WebRTCRoom.toggleCamera();
    }
  });
  window.addEventListener('keyup', (e) => {
    if (e.code === 'Space' && isSpacePressed && pttCheckbox && pttCheckbox.checked) {
      isSpacePressed = false;
      window.WebRTCRoom.muteMic(true);
    }
  });

  // Live Focus Status Tag Cycling on Local Tile
  const localSubjectBadge = document.getElementById('local-subject-goal');
  const FOCUS_STATUS_TAGS = ['Deep Focus', 'Practice Qs', '5m Break', 'Stuck / Doubt'];
  if (localSubjectBadge) {
    localSubjectBadge.addEventListener('click', () => {
      const current = localSubjectBadge.textContent.trim();
      const idx = FOCUS_STATUS_TAGS.indexOf(current);
      const nextStatus = FOCUS_STATUS_TAGS[(idx + 1) % FOCUS_STATUS_TAGS.length];
      localSubjectBadge.textContent = nextStatus;
      if (window.WebRTCRoom && window.WebRTCRoom.roomId) {
        window.WebRTCRoom.broadcastData({
          type: 'STATUS_TAG_UPDATED',
          statusTag: nextStatus
        });
      }
      showToast(`🏷️ Status: ${nextStatus}`);
    });
  }

  // Camera Background / Virtual Background Selector & Quick Cycle Button
  const VIDEO_FILTERS = ['none', 'bg-blur', 'bg-library', 'bg-cafe', 'bg-aurora', 'bg-minimal', 'bg-custom', 'privacy-blur', 'bg-dim', 'bw'];
  const videoFilterSelect = document.getElementById('video-filter-select');
  const cycleFilterBtn = document.getElementById('btn-cycle-filter');
  const customBgFileInput = document.getElementById('custom-bg-file-input');

  if (customBgFileInput) {
    customBgFileInput.addEventListener('change', (e) => {
      const file = e.target.files?.[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = () => {
        const img = new Image();
        img.onload = async () => {
          const c = document.createElement('canvas');
          c.width = 640;
          c.height = 480;
          const ctx = c.getContext('2d');
          const scale = Math.max(c.width / img.width, c.height / img.height);
          const dw = img.width * scale;
          const dh = img.height * scale;
          ctx.drawImage(img, (c.width - dw) / 2, (c.height - dh) / 2, dw, dh);
          try {
            localStorage.setItem('lockedin_custom_bg_image', c.toDataURL('image/jpeg', 0.82));
          } catch (err) {
            console.warn('[WebRTC] Custom background too large for localStorage:', err);
          }
          if (videoFilterSelect) videoFilterSelect.value = 'bg-custom';
          if (window.WebRTCRoom && window.WebRTCRoom.setVideoFilter) {
            await window.WebRTCRoom.setVideoFilter('bg-custom', true);
          }
          showToast('🖼️ Custom virtual background applied!');
        };
        img.src = reader.result;
      };
      reader.readAsDataURL(file);
    });
  }

  if (videoFilterSelect) {
    const savedFilter = localStorage.getItem('lockedin_video_filter') || 'none';
    videoFilterSelect.value = savedFilter;
    videoFilterSelect.addEventListener('change', async () => {
      const mode = videoFilterSelect.value;
      if (window.WebRTCRoom && window.WebRTCRoom.setVideoFilter) {
        await window.WebRTCRoom.setVideoFilter(mode);
      } else {
        localStorage.setItem('lockedin_video_filter', mode);
      }
      showToast(`🎭 Filter: ${videoFilterSelect.options[videoFilterSelect.selectedIndex].text}`);
    });
  }

  if (cycleFilterBtn) {
    cycleFilterBtn.addEventListener('click', async () => {
      const cur = (window.WebRTCRoom && window.WebRTCRoom.activeVideoFilter) || localStorage.getItem('lockedin_video_filter') || 'none';
      const idx = VIDEO_FILTERS.indexOf(cur);
      const next = VIDEO_FILTERS[(idx + 1) % VIDEO_FILTERS.length];
      if (window.WebRTCRoom && window.WebRTCRoom.setVideoFilter) {
        await window.WebRTCRoom.setVideoFilter(next);
      }
      if (videoFilterSelect) videoFilterSelect.value = next;
    });
  }

  // Video Quality Selector (Auto, 1080p 60fps, 720p 60fps, 540p, 480p, 360p)
  const videoQualitySelect = document.getElementById('video-quality-select');
  if (videoQualitySelect) {
    const savedQuality = localStorage.getItem('lockedin_video_quality') || 'auto';
    videoQualitySelect.value = savedQuality;
    videoQualitySelect.addEventListener('change', async () => {
      const mode = videoQualitySelect.value;
      if (window.WebRTCRoom && window.WebRTCRoom.setVideoQuality) {
        await window.WebRTCRoom.setVideoQuality(mode);
      } else {
        localStorage.setItem('lockedin_video_quality', mode);
      }
      showToast(`🎥 Video Quality: ${videoQualitySelect.options[videoQualitySelect.selectedIndex].text}`);
    });
  }

  // Battery Saver Toggle (480p @ 12fps)
  const batterySaverToggle = document.getElementById('battery-saver-toggle');
  if (batterySaverToggle) {
    const initialSaver = localStorage.getItem('lockedin_battery_saver') === 'true';
    batterySaverToggle.checked = initialSaver;
    document.body.classList.toggle('battery-saver', initialSaver);
    batterySaverToggle.addEventListener('change', () => {
      const enabled = batterySaverToggle.checked;
      document.body.classList.toggle('battery-saver', enabled);
      if (window.WebRTCRoom && window.WebRTCRoom.setBatterySaver) {
        window.WebRTCRoom.setBatterySaver(enabled);
      } else {
        localStorage.setItem('lockedin_battery_saver', enabled ? 'true' : 'false');
      }
      showToast(enabled ? '🔋 Battery Saver ON (blur off, 480p @ 12fps)' : '⚡ Standard Video Quality (20fps)');
    });
  }

  const pauseAudioHiddenToggle = document.getElementById('pause-audio-hidden-toggle');
  if (pauseAudioHiddenToggle) {
    pauseAudioHiddenToggle.checked = localStorage.getItem('lockedin_pause_audio_when_minimized') !== 'false';
    pauseAudioHiddenToggle.addEventListener('change', () => {
      localStorage.setItem('lockedin_pause_audio_when_minimized', pauseAudioHiddenToggle.checked ? 'true' : 'false');
      window.StudyNoise?.setPauseWhenHidden?.(pauseAudioHiddenToggle.checked);
    });
  }

  const deskStatusSelect = document.getElementById('local-desk-status-select');
  if (deskStatusSelect) {
    const savedDesk = localStorage.getItem('lockedin_desk_status');
    if (savedDesk) deskStatusSelect.value = savedDesk;
    deskStatusSelect.addEventListener('change', () => {
      const status = deskStatusSelect.value;
      try { localStorage.setItem('lockedin_desk_status', status); } catch (e) {}
      if (window.WebRTCRoom?.roomId && window.WebRTCRoom?.peerId && window.FirebaseSync?.setParticipantPresence) {
        const callSign = window.FirebaseSync?.currentUser?.callSign || localStorage.getItem('lockedin_display_name') || 'Scholar';
        window.FirebaseSync.setParticipantPresence(window.WebRTCRoom.roomId, window.WebRTCRoom.peerId, {
          callSign,
          displayName: callSign,
          deskStatus: status,
          cameraMode: window.WebRTCRoom.isDualFeedActive ? 'dual' : 'single'
        }).catch(() => {});
      }
    });
  }

  // Optional AI Camera Phone Detection (OFF by default to prevent high CPU usage)
  const aiVisionToggle = document.getElementById('ai-vision-toggle');
  if (aiVisionToggle) {
    aiVisionToggle.checked = localStorage.getItem('lockedin_ai_vision') === 'true';
    aiVisionToggle.addEventListener('change', () => {
      const enabled = aiVisionToggle.checked;
      if (window.TriggerEngine && window.TriggerEngine.setAiVisionEnabled) {
        window.TriggerEngine.setAiVisionEnabled(enabled);
      } else {
        localStorage.setItem('lockedin_ai_vision', enabled ? 'true' : 'false');
      }
      showToast(enabled ? '🤖 AI Camera Detection enabled (higher CPU usage)' : '⚡ AI Camera Detection OFF (Low CPU mode)');
    });
  }

  // 7. Zoom-Style Media & Privacy Controls
  const toggleCamBtn = document.getElementById('toggle-cam-btn');
  if (toggleCamBtn) {
    toggleCamBtn.addEventListener('click', () => {
      window.WebRTCRoom.toggleCamera();
    });
  }

  const toggleScreenBtn = document.getElementById('toggle-screen-btn');
  if (toggleScreenBtn) {
    toggleScreenBtn.addEventListener('click', () => {
      window.WebRTCRoom.toggleScreenShare();
    });
  }

  const dockJarvisBtn = document.getElementById('dock-jarvis-btn');
  if (dockJarvisBtn) {
    dockJarvisBtn.addEventListener('click', () => {
      document.getElementById('btn-open-doubts')?.click();
      document.querySelector('.doubt-tab-btn[data-tab="ai"]')?.click();
    });
  }

  // 8. Raise Hand Control
  const raiseHandBtn = document.getElementById('raise-hand-btn');
  if (raiseHandBtn) {
    raiseHandBtn.addEventListener('click', () => {
      window.WebRTCRoom.toggleRaiseHand();
    });
  }

  // 8. Grace Period Banner False Alarm Button
  const cancelGraceBtn = document.getElementById('btn-cancel-grace');
  if (cancelGraceBtn) {
    cancelGraceBtn.addEventListener('click', () => {
      window.TriggerEngine.cancelGraceByFalseAlarm();
    });
  }

  // 9. Leaderboard Drawer
  const openLeaderboardBtn = document.getElementById('btn-open-leaderboard');
  const closeLeaderboardBtn = document.getElementById('btn-close-leaderboard');
  const leaderboardDrawer = document.getElementById('leaderboard-drawer');

  if (openLeaderboardBtn && leaderboardDrawer) {
    openLeaderboardBtn.addEventListener('click', () => {
      leaderboardDrawer.classList.remove('hidden');
      window.Leaderboard?.renderBoards?.(true);
      window.Leaderboard?.refreshFromCloud?.();
    });
  }
  if (closeLeaderboardBtn && leaderboardDrawer) {
    closeLeaderboardBtn.addEventListener('click', () => {
      leaderboardDrawer.classList.add('hidden');
    });
  }

  document.querySelectorAll('.board-period-btn').forEach((btn) => {
    btn.addEventListener('click', () => {
      const period = btn.getAttribute('data-period') || 'daily';
      window.Leaderboard?.setPeriod?.(period);
    });
  });

  // Leaderboard Tab Switching (Top Grinders vs Wall of Shame)
  document.querySelectorAll('.board-tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.board-tab-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      const target = btn.getAttribute('data-target');
      if (target === 'grinders') {
        document.getElementById('tab-grinders').classList.remove('hidden');
        document.getElementById('tab-shame').classList.add('hidden');
      } else {
        document.getElementById('tab-grinders').classList.add('hidden');
        document.getElementById('tab-shame').classList.remove('hidden');
      }
    });
  });

  // Mobile Compact Menu Drawer (<=768px)
  const mobileMenuBtn = document.getElementById('btn-mobile-menu');
  const mobileMenuDrawer = document.getElementById('mobile-menu-drawer');
  if (mobileMenuBtn && mobileMenuDrawer) {
    mobileMenuBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      const pts = document.getElementById('user-points-badge');
      const gami = document.getElementById('user-gamification-pill');
      const mPts = document.getElementById('mobile-menu-points');
      const mGami = document.getElementById('mobile-menu-gamification');
      if (pts && mPts) mPts.textContent = pts.textContent;
      if (gami && mGami) mGami.textContent = gami.textContent;
      mobileMenuDrawer.classList.toggle('hidden');
    });

    mobileMenuDrawer.querySelectorAll('.mobile-menu-item').forEach((item) => {
      item.addEventListener('click', () => {
        const targetId = item.getAttribute('data-target');
        const targetBtn = targetId ? document.getElementById(targetId) : null;
        mobileMenuDrawer.classList.add('hidden');
        if (targetBtn) targetBtn.click();
      });
    });

    document.addEventListener('click', (e) => {
      if (!mobileMenuDrawer.classList.contains('hidden') &&
          !mobileMenuDrawer.contains(e.target) &&
          !mobileMenuBtn.contains(e.target)) {
        mobileMenuDrawer.classList.add('hidden');
      }
    });
  }

  // 10. Settings & Admin Soundboard Studio Modal & Auth
  const openSettingsBtn = document.getElementById('btn-open-settings') || document.getElementById('btn-open-admin');
  const closeAdminBtn = document.getElementById('btn-close-admin');
  const adminModal = document.getElementById('admin-studio-modal');
  const adminAuthView = document.getElementById('admin-auth-view');
  const adminContentView = document.getElementById('admin-content-view');
  const adminPinInput = document.getElementById('admin-pin-input');
  const adminUnlockBtn = document.getElementById('admin-unlock-btn');
  const adminPinFeedback = document.getElementById('admin-pin-feedback');

  function unlockAdminStudioUI() {
    if (window.Soundboard) {
      window.Soundboard.isAdminAuthenticated = true;
    }
    localStorage.setItem('lockedin_admin_authenticated', 'true');
    if (adminAuthView) {
      adminAuthView.classList.add('hidden');
      adminAuthView.style.display = 'none';
    }
    if (adminContentView) {
      adminContentView.classList.remove('hidden');
      adminContentView.style.display = 'block';
    }
    if (adminPinFeedback) adminPinFeedback.textContent = '';
    try {
      renderAdminSoundboardList();
    } catch (e) {
      console.warn('[Admin] Render list error:', e);
    }
  }

  let adminPromptRevealed = (urlParams.get('admin') === 'true');

  function syncAdminVisibilityInSettings() {
    if (!adminPromptRevealed) {
      if (adminAuthView) {
        adminAuthView.classList.add('hidden');
        adminAuthView.style.display = 'none';
      }
      if (adminContentView) {
        adminContentView.classList.add('hidden');
        adminContentView.style.display = 'none';
      }
      return;
    }
    if (window.Soundboard && window.Soundboard.isAdminAuthenticated) {
      if (adminAuthView) {
        adminAuthView.classList.add('hidden');
        adminAuthView.style.display = 'none';
      }
      if (adminContentView) {
        adminContentView.classList.remove('hidden');
        adminContentView.style.display = 'block';
      }
      try {
        renderAdminSoundboardList();
      } catch (e) {
        console.warn('[Admin] Render list error:', e);
      }
    } else {
      if (adminAuthView) {
        adminAuthView.classList.remove('hidden');
        adminAuthView.style.display = 'block';
      }
      if (adminContentView) {
        adminContentView.classList.add('hidden');
        adminContentView.style.display = 'none';
      }
      if (adminPinFeedback) adminPinFeedback.textContent = '';
    }
  }

  // Hidden Admin Shortcut: Ctrl + Shift + A
  window.addEventListener('keydown', (e) => {
    if ((e.ctrlKey || e.metaKey) && e.shiftKey && e.code === 'KeyA') {
      e.preventDefault();
      adminPromptRevealed = true;
      if (adminModal) adminModal.classList.remove('hidden');
      syncAdminVisibilityInSettings();
    }
  });

  if (openSettingsBtn && adminModal) {
    openSettingsBtn.addEventListener('click', () => {
      const settingsCloudPill = document.getElementById('settings-cloud-status-pill');
      if (settingsCloudPill && window.FirebaseSync) {
        const cfg = window.FirebaseSync.getSavedConfig();
        const isSignedIn = !!(window.FirebaseSync.auth?.currentUser && !window.FirebaseSync.auth.currentUser.isAnonymous);
        settingsCloudPill.textContent = window.FirebaseSync.isConfigured
          ? (isSignedIn ? '✓ Signed In (Cloud Synced)' : 'Cloud Ready')
          : 'Cloud Disconnected';
      }
      adminModal.classList.remove('hidden');
      syncAdminVisibilityInSettings();
    });
  }

  if (closeAdminBtn && adminModal) {
    closeAdminBtn.addEventListener('click', () => {
      adminModal.classList.add('hidden');
    });
  }

  // Phase 2 & 3: Focus Guard (Android) & Strict Web Shame Settings UI
  (function initFocusGuardSettingsUI() {
    const native = window.LockedInNative;
    if (!native) return;

    const androidCard = document.getElementById('focus-guard-android-card');
    const strictShameToggle = document.getElementById('strict-web-shame-toggle');
    const nativeGuardToggle = document.getElementById('native-guard-toggle');
    const usageStatusEl = document.getElementById('perm-usage-status');
    const overlayStatusEl = document.getElementById('perm-overlay-status');
    const batteryStatusEl = document.getElementById('perm-battery-status');
    const notifStatusEl = document.getElementById('perm-notif-status');
    const presetsContainer = document.getElementById('native-allowlist-presets');
    const customChipsContainer = document.getElementById('native-allowlist-custom-chips');
    const advDetails = document.getElementById('native-advanced-pkg-details');
    const customInput = document.getElementById('native-allowlist-custom-input');
    const addPkgBtn = document.getElementById('btn-add-native-pkg');

    if (advDetails && (native.isAndroid() || window.AndroidFocusBridge)) {
      advDetails.style.display = 'none';
    }
    if (androidCard && !native.isAndroid() && !window.AndroidFocusBridge) {
      androidCard.style.opacity = '0.92';
    }

    const syncNativeSessionIfRunning = () => {
      const list = native.getAllowlist();
      native.setAllowlist(list);
      if (window.StudyTimer && window.StudyTimer.isRunning && window.StudyTimer.mode === 'FOCUS' && native.isGuardEnabled()) {
        native.startFocusSession({
          minutes: window.StudyTimer.focusDurationMinutes,
          seconds: window.StudyTimer.secondsLeft,
          allowlist: list
        });
      }
    };

    const setBadge = (el, ok, labelOk = 'Granted', labelNeed = 'Required') => {
      if (!el) return;
      el.textContent = ok ? labelOk : labelNeed;
      el.className = `fg-perm-badge ${ok ? 'fg-perm-granted' : 'fg-perm-required'}`;
    };

    const updateShieldsProgress = () => {
      const liveNative = native.getNativePermissionStatuses?.();
      const guardOn = !!(nativeGuardToggle?.checked || (native.isGuardEnabled && native.isGuardEnabled()));
      const shortsOn = !!document.getElementById('yt-block-shorts-toggle')?.checked;
      const adultOn = !!document.getElementById('adult-shield-toggle')?.checked;
      const adminOn = !!(liveNative && liveNative.deviceAdmin);
      const activeCount = [guardOn, shortsOn, adultOn, adminOn].filter(Boolean).length;
      const pct = Math.round((activeCount / 4) * 100);
      const countEl = document.getElementById('fg-shields-count-text');
      const pctEl = document.getElementById('fg-shields-pct-badge');
      const fillEl = document.getElementById('fg-shields-progress-fill');
      const barEl = fillEl?.parentElement;
      if (countEl) countEl.textContent = `${activeCount} / 4 Shields Active`;
      if (pctEl) pctEl.textContent = `${pct}%`;
      if (fillEl) fillEl.style.width = `${pct}%`;
      if (barEl) barEl.setAttribute('aria-valuenow', String(activeCount));
    };

    const toggleTurnOnBtn = (id, granted) => {
      const btn = document.getElementById(id);
      if (btn) btn.classList.toggle('hidden', !!granted);
    };

    const renderPermStatus = () => {
      const liveNative = native.getNativePermissionStatuses?.();
      const perms = liveNative || native.getConfirmedPerms();
      const usageOk = !!(liveNative ? liveNative.usageAccess : perms.usage);
      const overlayOk = !!perms.overlay;
      const batteryOk = !!perms.battery;
      const a11yOk = !!(liveNative && liveNative.accessibility);
      const adminOk = !!(liveNative && liveNative.deviceAdmin);

      setBadge(usageStatusEl, usageOk);
      setBadge(overlayStatusEl, overlayOk);
      setBadge(batteryStatusEl, batteryOk);
      const a11yEl = document.getElementById('perm-accessibility-status');
      const adminEl = document.getElementById('perm-device-admin-status');
      const focusRunning = !!(window.StudyTimer?.isRunning && String(window.StudyTimer.mode).toUpperCase() === 'FOCUS');
      setBadge(a11yEl, a11yOk, focusRunning ? 'Blocking Now' : 'Armed · Focus Only', 'Off');
      if (a11yEl && a11yOk && !focusRunning) a11yEl.classList.add('fg-perm-armed');
      setBadge(adminEl, adminOk, 'Active', 'Off');
      const notifPerm = typeof Notification !== 'undefined' ? Notification.permission : 'default';
      const notifOk = (liveNative && typeof liveNative.notifications === 'boolean')
        ? liveNative.notifications
        : (notifPerm === 'granted');
      setBadge(notifStatusEl, notifOk, 'Active', notifPerm === 'denied' ? 'Denied' : 'Required');

      toggleTurnOnBtn('btn-grant-usage', usageOk);
      toggleTurnOnBtn('btn-grant-overlay', overlayOk);
      toggleTurnOnBtn('btn-grant-battery', batteryOk);
      toggleTurnOnBtn('btn-grant-notif', notifOk);
      toggleTurnOnBtn('btn-enable-accessibility', a11yOk);
      updateShieldsProgress();
    };

    // Phase 2 Focus Shield UI bindings (YouTube Study Mode, Adult Shield, Private DNS, Anti-Uninstall, App Updates)
    const shieldPrefs = native.getShieldPrefs ? native.getShieldPrefs() : { blockShorts: true, youtubeStudyOnly: false, blockAdultSites: true };
    const ytShortsToggle = document.getElementById('yt-block-shorts-toggle');
    const ytStudyOnlyToggle = document.getElementById('yt-study-only-toggle');
    const ytSilentShortsToggle = document.getElementById('yt-silent-shorts-toggle');
    const adultShieldToggle = document.getElementById('adult-shield-toggle');
    if (nativeGuardToggle) {
      nativeGuardToggle.addEventListener('change', updateShieldsProgress);
    }
    if (ytShortsToggle) {
      ytShortsToggle.checked = !!shieldPrefs.blockShorts;
      ytShortsToggle.addEventListener('change', () => {
        native.setShieldPref?.('blockShorts', ytShortsToggle.checked);
        syncNativeSessionIfRunning();
        updateShieldsProgress();
      });
    }
    if (ytStudyOnlyToggle) {
      ytStudyOnlyToggle.checked = !!shieldPrefs.youtubeStudyOnly;
      ytStudyOnlyToggle.addEventListener('change', () => {
        native.setShieldPref?.('youtubeStudyOnly', ytStudyOnlyToggle.checked);
        syncNativeSessionIfRunning();
      });
    }
    if (ytSilentShortsToggle) {
      ytSilentShortsToggle.checked = !!shieldPrefs.silentShortsAutoBack;
      ytSilentShortsToggle.addEventListener('change', () => native.setShieldPref?.('silentShortsAutoBack', ytSilentShortsToggle.checked));
    }
    if (adultShieldToggle) {
      adultShieldToggle.checked = !!shieldPrefs.blockAdultSites;
      adultShieldToggle.addEventListener('change', () => {
        native.setShieldPref?.('blockAdultSites', adultShieldToggle.checked);
        syncNativeSessionIfRunning();
        updateShieldsProgress();
      });
    }
    updateShieldsProgress();

    const renderAllowedChannels = () => {
      const box = document.getElementById('yt-allowed-channels-chips');
      if (!box || !native.getAllowedChannels) return;
      const list = native.getAllowedChannels();
      box.innerHTML = '';
      list.forEach((ch) => {
        const chip = document.createElement('span');
        chip.className = 'yt-channel-chip';
        chip.textContent = ch;
        const rm = document.createElement('button');
        rm.type = 'button';
        rm.className = 'yt-channel-chip-rm';
        rm.setAttribute('aria-label', `Remove ${ch}`);
        rm.textContent = '×';
        rm.addEventListener('click', () => {
          native.saveAllowedChannels(list.filter((x) => x !== ch));
          renderAllowedChannels();
          syncNativeSessionIfRunning();
        });
        chip.appendChild(rm);
        box.appendChild(chip);
      });
    };
    renderAllowedChannels();

    document.getElementById('btn-add-yt-channel')?.addEventListener('click', () => {
      const inp = document.getElementById('yt-allowed-channel-input');
      const val = (inp?.value || '').trim();
      if (!val || !native.getAllowedChannels) return;
      const list = native.getAllowedChannels();
      if (!list.includes(val)) {
        list.push(val);
        native.saveAllowedChannels(list);
      }
      if (inp) inp.value = '';
      renderAllowedChannels();
      syncNativeSessionIfRunning();
    });

    document.getElementById('btn-enable-accessibility')?.addEventListener('click', () => {
      if (!native.openNativeSystemSettings?.('accessibility')) {
        showToast('ℹ️ Accessibility Shield runs inside the Android APK.');
      }
    });
    document.getElementById('btn-open-private-dns')?.addEventListener('click', () => {
      if (!native.openNativeSystemSettings?.('private_dns')) {
        showToast('ℹ️ Open your device Settings → Network → Private DNS and enter family.cloudflare-dns.com');
      }
    });
    document.getElementById('btn-enable-device-admin')?.addEventListener('click', () => {
      if (native.getNativePermissionStatuses?.()?.deviceAdmin) {
        showToast('🔒 Anti-Uninstall Lock is active during focus and unlocks automatically when the session ends.');
        return;
      }
      if (!native.openNativeSystemSettings?.('device_admin')) {
        showToast('ℹ️ Anti-Uninstall Lock runs inside the Android APK.');
      }
    });
    document.getElementById('btn-check-app-updates')?.addEventListener('click', () => {
      if (!requestNativeUpdateCheck(true)) {
        showToast(`ℹ️ In-app APK updates run inside the Android build. This web build is v${APP_VERSION}.`);
      }
    });
    const nativeVer = native.getNativeAppVersion?.();
    if (nativeVer && nativeVer.versionName) {
      const verEl = document.getElementById('about-version-text');
      if (verEl) verEl.textContent = `v${APP_VERSION} (APK #${APP_VERSION_CODE})`;
    }

    const renderAllowlistUI = () => {
      const current = new Set(native.getAllowlist());
      const presetPkgs = new Set(native.PRESETS.map((p) => p.pkg));

      if (presetsContainer) {
        presetsContainer.innerHTML = '';
        native.PRESETS.forEach((p) => {
          const btn = document.createElement('button');
          btn.type = 'button';
          const isLocked = typeof native.isProtectedPackage === 'function' && native.isProtectedPackage(p.pkg);
          const active = isLocked || current.has(p.pkg);
          btn.className = `filter-chip${active ? ' active' : ''}`;
          btn.style.fontSize = '0.74rem';
          btn.style.padding = '4px 10px';
          btn.setAttribute('aria-pressed', active ? 'true' : 'false');
          if (isLocked) {
            btn.textContent = `🔒 ${p.label}`;
            btn.title = 'Protected: required so LOCKED-IN TWA can run without overlaying itself';
            btn.addEventListener('click', () => {
              showToast('🔒 Chrome stays allowed because LOCKED-IN runs inside Chrome TWA.');
            });
          } else {
            btn.textContent = `${active ? '✓ ' : ''}${p.label}`;
            btn.addEventListener('click', () => {
              const next = new Set(native.getAllowlist());
              if (next.has(p.pkg)) next.delete(p.pkg);
              else next.add(p.pkg);
              native.setAllowlist(Array.from(next));
              renderAllowlistUI();
              syncNativeSessionIfRunning();
            });
          }
          presetsContainer.appendChild(btn);
        });
      }

      if (customChipsContainer) {
        customChipsContainer.innerHTML = '';
        Array.from(current).forEach((pkg) => {
          if (pkg === native.OWN_PACKAGE || presetPkgs.has(pkg)) return;
          const isLocked = typeof native.isProtectedPackage === 'function' && native.isProtectedPackage(pkg);
          const chip = document.createElement('span');
          chip.className = 'yt-channel-chip';
          chip.title = isLocked ? `${pkg} (Protected system/essential app)` : pkg;
          chip.textContent = (isLocked ? '🔒 ' : '') + native.getFriendlyAppName(pkg);
          if (!isLocked) {
            const rm = document.createElement('button');
            rm.type = 'button';
            rm.className = 'yt-channel-chip-rm';
            rm.textContent = '×';
            rm.setAttribute('aria-label', `Remove ${pkg}`);
            rm.addEventListener('click', () => {
              const next = native.getAllowlist().filter((x) => x !== pkg);
              native.setAllowlist(next);
              renderAllowlistUI();
              syncNativeSessionIfRunning();
            });
            chip.appendChild(rm);
          }
          customChipsContainer.appendChild(chip);
        });
      }
    };

    if (strictShameToggle) {
      strictShameToggle.checked = native.isStrictWebShameEnabled();
      strictShameToggle.addEventListener('change', (e) => {
        native.setStrictWebShameEnabled(!!e.target.checked);
        showToast(e.target.checked ? '⚡ Strict web tab-switch shame ON' : '🛡️ Strict web tab-switch shame OFF (Focus Guard handles distraction check)');
      });
    }

    if (nativeGuardToggle) {
      nativeGuardToggle.checked = native.isGuardEnabled();
      nativeGuardToggle.addEventListener('change', (e) => {
        const on = native.setGuardEnabled(!!e.target.checked);
        if (!on) native.stopFocusSession();
        showToast(on ? '🛡️ Android Focus Guard enabled' : 'Android Focus Guard paused');
      });
    }

    document.getElementById('btn-grant-usage')?.addEventListener('click', () => {
      if (!native.openNativeSystemSettings?.('usage')) {
        native.openAndroidPermissions('usage');
      }
      showToast('Opening Android Usage Access settings...');
    });
    document.getElementById('btn-grant-overlay')?.addEventListener('click', () => {
      if (!native.openNativeSystemSettings?.('overlay')) {
        native.openAndroidPermissions('overlay');
      }
      showToast('Opening Display over other apps settings...');
    });
    document.getElementById('btn-grant-battery')?.addEventListener('click', () => {
      native.openBatterySettings();
      showToast('Opening Battery Optimization settings...');
    });
    document.getElementById('btn-run-native-setup')?.addEventListener('click', () => {
      if (!native.isNativeShell?.() && !native.isAndroid() && !window.AndroidFocusBridge) {
        showToast('ℹ️ Guided native permission setup runs inside the Android APK.');
        return;
      }
      native.openSetupGuide();
    });
    document.getElementById('btn-sync-native-status')?.addEventListener('click', () => {
      if (!native.isNativeShell?.() && !native.isAndroid() && !window.AndroidFocusBridge) {
        showToast('ℹ️ Native Android permissions can only be synced inside the Android APK.');
        return;
      }
      native.resolveAllowlistLabels?.();
      renderPermStatus();
      renderAllowlistUI();
      native.syncPermissionStatus();
    });
    document.getElementById('btn-pick-installed-apps')?.addEventListener('click', () => {
      if (!native.isAndroid() && !window.AndroidFocusBridge) {
        if (advDetails) advDetails.open = true;
        showToast('ℹ️ Native App Picker opens inside the Android APK. Use Advanced below on desktop.');
        return;
      }
      native.openAppPicker();
    });
    document.getElementById('btn-grant-notif')?.addEventListener('click', async () => {
      if (typeof Notification !== 'undefined' && typeof Notification.requestPermission === 'function') {
        try {
          await Notification.requestPermission();
        } catch (e) {}
        renderPermStatus();
      } else {
        native.openAndroidPermissions('notifications');
      }
    });

    if (addPkgBtn && customInput) {
      addPkgBtn.addEventListener('click', () => {
        const raw = (customInput.value || '').trim();
        if (!raw || !/^[a-zA-Z0-9_.]+$/.test(raw)) {
          showToast('⚠️ Enter a valid Android package name (e.g. xyz.penpencil.physicswala)');
          return;
        }
        const next = native.getAllowlist();
        if (!next.includes(raw)) next.push(raw);
        native.setAllowlist(next);
        customInput.value = '';
        renderAllowlistUI();
        syncNativeSessionIfRunning();
        showToast(`✓ Added ${raw} to allowed study apps`);
      });
    }

    document.getElementById('btn-mobile-focus-guard')?.addEventListener('click', () => {
      document.getElementById('mobile-menu-drawer')?.classList.add('hidden');
      if (adminModal) {
        adminModal.classList.remove('hidden');
        syncAdminVisibilityInSettings();
        setTimeout(() => {
          document.getElementById('focus-guard-settings-section')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }, 80);
      }
    });

    window.addEventListener('lockedin:native-sync', () => {
      native.resolveAllowlistLabels?.();
      renderPermStatus();
      renderAllowlistUI();
    });
    window.addEventListener('lockedin:timer-state', renderPermStatus);
    document.addEventListener('visibilitychange', () => {
      if (!document.hidden) {
        native.resolveAllowlistLabels?.();
        renderPermStatus();
      }
    });

    native.resolveAllowlistLabels?.();
    renderPermStatus();
    renderAllowlistUI();
  })();

  if (adminUnlockBtn) {
    adminUnlockBtn.addEventListener('click', async () => {
      const pin = (adminPinInput.value || '').trim();
      const ok = window.Soundboard ? await window.Soundboard.verifyAdminPin(pin) : false;
      if (ok) {
        if (window.FirebaseSync?.auth?.currentUser?.email) {
          localStorage.setItem('lockedin_owner_email', window.FirebaseSync.auth.currentUser.email);
        }
        unlockAdminStudioUI();
      } else {
        if (adminPinFeedback) {
          adminPinFeedback.textContent = 'Incorrect passcode.';
        }
      }
    });
  }

  if (adminPinInput) {
    adminPinInput.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        if (adminUnlockBtn) adminUnlockBtn.click();
      }
    });
  }

  const togglePinVisibilityBtn = document.getElementById('btn-toggle-pin-visibility');
  if (togglePinVisibilityBtn && adminPinInput) {
    togglePinVisibilityBtn.addEventListener('click', () => {
      const isPassword = adminPinInput.type === 'password';
      adminPinInput.type = isPassword ? 'text' : 'password';
      togglePinVisibilityBtn.textContent = isPassword ? '🙈' : '👁️';
    });
  }

  // Render 25 Triggers in Admin Soundboard
  function renderAdminSoundboardList() {
    const container = document.getElementById('soundboard-cards-container');
    if (!container) return;
    container.innerHTML = '';

    const triggers = window.TRIGGER_DEFINITIONS || [];
    triggers.forEach(t => {
      const conf = (window.Soundboard && window.Soundboard.soundConfigs && window.Soundboard.soundConfigs[t.id]) || {};
      const card = document.createElement('div');
      card.className = 'soundboard-card';
      card.innerHTML = `
        <div class="card-header">
          <span class="trigger-group-tag">${t.group}</span>
          <span class="trigger-points-tag">-${t.penalty} pts</span>
        </div>
        <h4>${t.name}</h4>
        <p class="trigger-desc">${t.desc}</p>
        <div class="sound-inputs">
          <label class="file-drop-label" for="file-${t.id}">
            📁 <span>${conf.fileName || 'Drop/Upload Audio (<800KB)'}</span>
            <input type="file" id="file-${t.id}" accept=".mp3,.wav,.ogg" class="hidden-file-input">
          </label>
          <input type="url" class="sound-url-input" placeholder="Or paste direct MP3/Audio URL..." value="${conf.url || ''}">
        </div>
        <div class="card-actions">
          <div class="vol-wrapper">
            <span>🔊</span>
            <input type="range" class="vol-slider" min="0" max="100" value="${conf.volume !== undefined ? conf.volume : 80}">
          </div>
          <button class="test-play-btn" title="Test Play Sound">▶ Play</button>
          <button class="clear-slot-btn" title="Clear custom sound">🗑 Reset</button>
        </div>
      `;

      // Event handlers
      const fileInput = card.querySelector(`#file-${t.id}`);
      const dropLabel = card.querySelector('.file-drop-label span');
      const urlInput = card.querySelector('.sound-url-input');
      const volSlider = card.querySelector('.vol-slider');
      const playBtn = card.querySelector('.test-play-btn');
      const clearBtn = card.querySelector('.clear-slot-btn');

      fileInput.addEventListener('change', (e) => {
        const file = e.target.files[0];
        if (file) {
          if (file.size > 800 * 1024) {
            showToast('⚠️ Audio file size exceeds 800KB limit for free offline storage.', 4000);
            return;
          }
          const reader = new FileReader();
          reader.onload = (re) => {
            const dataUrl = re.target.result;
            window.Soundboard.saveSoundSlot(t.id, {
              blob: file,
              dataUrl: dataUrl,
              fileName: file.name,
              volume: parseInt(volSlider.value, 10)
            });
            dropLabel.textContent = file.name;
          };
          reader.readAsDataURL(file);
        }
      });

      urlInput.addEventListener('change', () => {
        window.Soundboard.saveSoundSlot(t.id, {
          url: urlInput.value.trim(),
          volume: parseInt(volSlider.value, 10)
        });
      });

      volSlider.addEventListener('input', () => {
        window.Soundboard.saveSoundSlot(t.id, {
          volume: parseInt(volSlider.value, 10)
        });
      });

      playBtn.addEventListener('click', () => {
        window.Soundboard.playTrigger(t.id, true);
      });

      clearBtn.addEventListener('click', () => {
        window.Soundboard.clearSoundSlot(t.id);
        dropLabel.textContent = 'Drop/Upload Audio (<800KB)';
        urlInput.value = '';
      });

      container.appendChild(card);
    });
  }

  // Admin Studio: Search Filter
  const soundSearchInput = document.getElementById('search-soundboard-triggers');
  if (soundSearchInput) {
    soundSearchInput.addEventListener('input', (e) => {
      const q = e.target.value.toLowerCase();
      document.querySelectorAll('.soundboard-card').forEach(card => {
        const text = card.textContent.toLowerCase();
        card.style.display = text.includes(q) ? 'flex' : 'none';
      });
    });
  }

  // Admin Studio: Change Passcode
  const changePinBtn = document.getElementById('btn-change-pin');
  if (changePinBtn) {
    changePinBtn.addEventListener('click', async () => {
      const oldPin = (document.getElementById('admin-pin-input')?.value || '').trim();
      if (!oldPin) {
        showToast('⚠️ Enter your current passcode in the Admin Passcode field first.', 3500);
        return;
      }
      const newPin = (document.getElementById('admin-new-pin-input')?.value || oldPin).trim();
      const ok = window.Soundboard ? await window.Soundboard.changeAdminPin(oldPin, newPin) : false;
      if (ok) {
        showToast('✅ Admin passcode updated successfully.');
      } else {
        showToast('❌ Failed to update passcode (min 4 characters).');
      }
    });
  }

  // Admin Studio: Broadcast Soundboard to Room
  const broadcastSoundboardBtn = document.getElementById('btn-broadcast-soundboard');
  if (broadcastSoundboardBtn) {
    broadcastSoundboardBtn.addEventListener('click', () => {
      if (window.Soundboard) {
        const ok = window.Soundboard.broadcastSoundboardToRoom();
        if (ok) {
          showToast('📡 Custom soundboard broadcast to all study room members!');
        }
      }
    });
  }

  // Admin Studio: Export & Import Soundboard Backups
  const exportSoundboardBtn = document.getElementById('btn-export-soundboard');
  if (exportSoundboardBtn) {
    exportSoundboardBtn.addEventListener('click', () => {
      window.Soundboard.exportSoundboardBackup();
    });
  }

  const importSoundboardInput = document.getElementById('input-import-soundboard');
  if (importSoundboardInput) {
    importSoundboardInput.addEventListener('change', (e) => {
      const file = e.target.files[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = (re) => {
        const ok = window.Soundboard.importSoundboardBackup(re.target.result);
        if (ok) {
          showToast('✅ Soundboard backup restored successfully!');
          renderAdminSoundboardList();
        } else {
          showToast('❌ Failed to parse soundboard backup JSON.');
        }
      };
      reader.readAsText(file);
    });
  }

  // 11. Focus Audio & Study Noise Lounge
  const openNoiseBtn = document.getElementById('btn-open-noise');
  const closeNoiseBtn = document.getElementById('btn-close-noise');
  const noiseModal = document.getElementById('study-noise-modal');
  const noiseVolSlider = document.getElementById('noise-volume-slider');
  const stopNoiseBtn = document.getElementById('btn-stop-noise');
  const customTrackInput = document.getElementById('input-custom-track');
  const checkStudyAudio = document.getElementById('check-is-study-audio');
  const setTrackBtn = document.getElementById('btn-set-custom-track');
  const clearTrackBtn = document.getElementById('btn-clear-track');

  if (openNoiseBtn && noiseModal) {
    openNoiseBtn.addEventListener('click', () => {
      noiseModal.classList.remove('hidden');
    });
  }

  if (closeNoiseBtn && noiseModal) {
    closeNoiseBtn.addEventListener('click', () => {
      noiseModal.classList.add('hidden');
    });
  }

  // Audio Drawer Tabs (Soundscapes | YT / YT Music | Spotify)
  document.querySelectorAll('.audio-tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.audio-tab-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      const target = btn.getAttribute('data-audiotab');
      const tabSounds = document.getElementById('audio-tab-soundscapes');
      const tabMusic = document.getElementById('audio-tab-music');
      const tabSpotify = document.getElementById('audio-tab-spotify');
      if (tabSounds) tabSounds.classList.toggle('hidden', target !== 'soundscapes');
      if (tabMusic) tabMusic.classList.toggle('hidden', target !== 'music');
      if (tabSpotify) tabSpotify.classList.toggle('hidden', target !== 'spotify');
    });
  });

  // 14 Procedural Web Audio Soundscape Buttons
  document.querySelectorAll('.btn-noise-preset').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.btn-noise-preset').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      const noiseType = btn.getAttribute('data-noise');

      if (window.StudyNoise) {
        window.StudyNoise.ensureAudio();
        if (window.StudyNoise.playSoundscape) {
          window.StudyNoise.playSoundscape(noiseType);
        }
      }
    });
  });

  if (noiseVolSlider) {
    noiseVolSlider.addEventListener('input', (e) => {
      if (window.StudyNoise) {
        window.StudyNoise.setVolume(parseInt(e.target.value, 10) / 100);
      }
    });
  }

  if (stopNoiseBtn) {
    stopNoiseBtn.addEventListener('click', () => {
      document.querySelectorAll('.btn-noise-preset').forEach(b => b.classList.remove('active'));
      if (window.StudyNoise) {
        window.StudyNoise.stopNoise();
        window.StudyNoise.setNowListening('None');
      }
    });
  }

  // Zero-Key YouTube Study Music Search & Controls
  const ytPlayPauseBtn = document.getElementById('btn-yt-play-pause');
  const ytNextBtn = document.getElementById('btn-yt-next');
  const ytVolSlider = document.getElementById('yt-volume-slider');

  if (setTrackBtn && customTrackInput) {
    const triggerSearch = () => {
      const query = (customTrackInput.value || '').trim();
      if (!query) {
        showToast('Enter a song or study mix to search.');
        return;
      }
      if (window.StudyNoise && window.StudyNoise.searchStudyMusic) {
        window.StudyNoise.searchStudyMusic(query);
        showToast(`🎵 Searching: ${query}`);
      }
    };
    setTrackBtn.addEventListener('click', triggerSearch);
    customTrackInput.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        triggerSearch();
      }
    });
  }

  if (ytPlayPauseBtn) {
    ytPlayPauseBtn.addEventListener('click', () => {
      if (window.StudyNoise && window.StudyNoise.toggleYouTubePlayPause) {
        window.StudyNoise.toggleYouTubePlayPause();
      }
    });
  }
  if (ytNextBtn) {
    ytNextBtn.addEventListener('click', () => {
      if (window.StudyNoise && window.StudyNoise.nextYouTubeTrack) {
        window.StudyNoise.nextYouTubeTrack();
      }
    });
  }
  if (ytVolSlider) {
    ytVolSlider.addEventListener('input', (e) => {
      if (window.StudyNoise && window.StudyNoise.setYouTubeVolume) {
        window.StudyNoise.setYouTubeVolume(e.target.value);
      }
    });
  }

  if (clearTrackBtn) {
    clearTrackBtn.addEventListener('click', () => {
      if (customTrackInput) customTrackInput.value = '';
      if (window.StudyNoise && window.StudyNoise.clearStudyMusic) {
        window.StudyNoise.clearStudyMusic();
      }
    });
  }

  // YT / YT Music Quick Chips
  document.querySelectorAll('.yt-quick-chip').forEach(chip => {
    chip.addEventListener('click', () => {
      const target = chip.getAttribute('data-url') || chip.getAttribute('data-query');
      const label = chip.getAttribute('data-label') || chip.textContent.trim();
      if (target && window.StudyNoise && window.StudyNoise.searchStudyMusic) {
        if (customTrackInput) customTrackInput.value = target;
        window.StudyNoise.searchStudyMusic(target, label);
        showToast(`🎵 Loading: ${label}`);
      }
    });
  });

  document.getElementById('btn-yt-fallback-preset')?.addEventListener('click', () => {
    const lofiUrl = 'https://www.youtube.com/playlist?list=PL6NdkXsPL07KN01gH2vucrHCEyyNmVEx4';
    if (customTrackInput) customTrackInput.value = lofiUrl;
    window.StudyNoise?.searchStudyMusic?.(lofiUrl, 'Lofi Girl');
    showToast('🎵 Switched to Lofi Girl preset');
  });

  // Free Spotify Embeds Wiring
  const spotifyInput = document.getElementById('input-spotify-url');
  const loadSpotifyBtn = document.getElementById('btn-load-spotify');
  const clearSpotifyBtn = document.getElementById('btn-clear-spotify');

  if (loadSpotifyBtn && spotifyInput) {
    const loadSp = () => {
      const val = (spotifyInput.value || '').trim();
      if (!val) {
        showToast('Paste a Spotify track, playlist, or album link.');
        return;
      }
      if (window.StudyNoise && window.StudyNoise.loadSpotifyEmbed(val)) {
        showToast('🟢 Spotify player loaded!');
      } else {
        showToast('⚠️ Invalid Spotify link. Use open.spotify.com/track/... or /playlist/...');
      }
    };
    loadSpotifyBtn.addEventListener('click', loadSp);
    spotifyInput.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        loadSp();
      }
    });
  }

  document.querySelectorAll('.spotify-quick-chip').forEach(chip => {
    chip.addEventListener('click', () => {
      const url = chip.getAttribute('data-spotify');
      const label = chip.getAttribute('data-label') || 'Spotify Study';
      if (url && window.StudyNoise && window.StudyNoise.loadSpotifyEmbed(url, label)) {
        if (spotifyInput) spotifyInput.value = url;
        showToast(`🟢 ${label}`);
      }
    });
  });

  if (clearSpotifyBtn) {
    clearSpotifyBtn.addEventListener('click', () => {
      if (spotifyInput) spotifyInput.value = '';
      if (window.StudyNoise && window.StudyNoise.clearSpotifyEmbed) {
        window.StudyNoise.clearSpotifyEmbed();
      }
    });
  }

  // 12. Theme Switcher (Vibrant Daylight vs Dark Studio)
  const toggleThemeBtn = document.getElementById('btn-toggle-theme');
  const themeIcon = document.getElementById('theme-icon');
  const themeLabel = document.getElementById('theme-label');
  const themeMenu = document.getElementById('theme-radial-menu');
  const themeCycleBtn = document.getElementById('btn-cycle-theme');
  const THEME_LIST = [
    { id: 'obsidian', icon: 'moon', label: 'Obsidian', scheme: 'dark', meta: '#090B10' },
    { id: 'paper', icon: 'sun', label: 'Paper', scheme: 'light', meta: '#F8FAFC' },
    { id: 'midnight', icon: 'cloud-rain', label: 'Midnight', scheme: 'dark', meta: '#070D19' },
    { id: 'desklamp', icon: 'sparkles', label: 'Desk Lamp', scheme: 'dark', meta: '#120E0A' },
    { id: 'matcha', icon: 'leaf', label: 'Matcha', scheme: 'dark', meta: '#0B120E' },
    { id: 'cyber', icon: 'zap', label: 'Cyber', scheme: 'dark', meta: '#0B0816' },
    { id: 'nord', icon: 'snowflake', label: 'Nordic', scheme: 'dark', meta: '#10141D' },
    { id: 'amoled', icon: 'moon', label: 'AMOLED', scheme: 'dark', meta: '#000000' }
  ];
  const THEME_ALIASES = {
    dark: 'obsidian',
    vibrant: 'paper',
    'midnight-rain': 'midnight',
    'ocean-deep': 'midnight',
    'warm-lamp': 'desklamp',
    'warm-sepia': 'desklamp',
    'matcha-zen': 'matcha',
    'sage-forest': 'matcha',
    'cyber-glass': 'cyber',
    'nordic-frost': 'nord',
    'crimson-night': 'amoled'
  };

  function applyTheme(theme) {
    const normalized = THEME_ALIASES[theme] || theme || 'obsidian';
    const info = THEME_LIST.find((t) => t.id === normalized) || THEME_LIST[0];
    document.documentElement.classList.add('theme-transitioning');
    document.documentElement.setAttribute('data-theme', info.id);
    document.body.setAttribute('data-theme', info.id);
    localStorage.setItem('lockedin_theme', info.id);
    setTimeout(() => document.documentElement.classList.remove('theme-transitioning'), 220);

    document.documentElement.style.colorScheme = info.scheme;
    document.body.style.colorScheme = info.scheme;
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) metaTheme.setAttribute('content', info.meta);
    window.LockedInNative?.setSystemBarTheme?.(info.meta, info.scheme === 'light');
    if (themeIcon) themeIcon.innerHTML = window.iconSvg ? window.iconSvg(info.icon) : '';
    if (themeLabel) themeLabel.textContent = info.label;
    if (window.Leaderboard?.currentUser) {
      window.Leaderboard.currentUser.equippedTheme = info.id;
    }

    document.querySelectorAll('.theme-option-btn[data-theme-pick]').forEach((btn) => {
      const pick = THEME_ALIASES[btn.getAttribute('data-theme-pick')] || btn.getAttribute('data-theme-pick');
      btn.classList.toggle('active', pick === info.id);
    });
  }
  window.applyLockedInTheme = applyTheme;

  window.__lockedInHandleBackButton = () => {
    try {
      if (themeMenu && !themeMenu.classList.contains('hidden')) {
        themeMenu.classList.add('hidden');
        toggleThemeBtn?.setAttribute('aria-expanded', 'false');
        return true;
      }
      const openDrawers = Array.from(document.querySelectorAll('.side-drawer:not(.hidden)'));
      const openModals = Array.from(document.querySelectorAll('.modal:not(.hidden)'));
      if (openModals.length > 0) {
        const topModal = openModals[openModals.length - 1];
        const closeBtn = topModal.querySelector('.modal-close-btn, .drawer-close-btn, [id^="btn-close-"], #confirm-cancel-btn');
        if (closeBtn) closeBtn.click();
        else topModal.classList.add('hidden');
        return true;
      }
      if (openDrawers.length > 0) {
        const topDrawer = openDrawers[openDrawers.length - 1];
        const closeBtn = topDrawer.querySelector('.drawer-close-btn, [id^="btn-close-"]');
        if (closeBtn) closeBtn.click();
        else topDrawer.classList.add('hidden');
        return true;
      }
      const roomView = document.getElementById('study-room-view');
      if (roomView && !roomView.classList.contains('hidden')) {
        (leaveBtnHeader || leaveBtnDock)?.click();
        return true;
      }
      if (window.StudyTimer?.isRunning) {
        if (typeof showToast === 'function') {
          showToast('⏱️ Focus session active — pause timer before exiting.', 2500);
        }
        return true;
      }
    } catch (e) {}
    return false;
  };

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && !e.defaultPrevented) {
      if (window.__lockedInHandleBackButton?.()) {
        e.preventDefault();
      }
    }
  });

  function cycleTheme() {
    const current = document.documentElement.getAttribute('data-theme') || 'dark';
    const idx = THEME_LIST.findIndex((t) => t.id === current);
    const next = THEME_LIST[(idx + 1) % THEME_LIST.length].id;
    applyTheme(next);
  }

  const savedTheme = localStorage.getItem('lockedin_theme') || 'dark';
  applyTheme(savedTheme);

  if (toggleThemeBtn) {
    toggleThemeBtn.addEventListener('click', (e) => {
      e.preventDefault();
      e.stopPropagation();
      if (themeMenu) {
        const isOpen = !themeMenu.classList.contains('hidden');
        themeMenu.classList.toggle('hidden', isOpen);
        toggleThemeBtn.setAttribute('aria-expanded', isOpen ? 'false' : 'true');
      } else {
        cycleTheme();
      }
    });
    toggleThemeBtn.addEventListener('dblclick', (e) => {
      e.preventDefault();
      cycleTheme();
      themeMenu?.classList.add('hidden');
      toggleThemeBtn.setAttribute('aria-expanded', 'false');
    });
  }

  document.querySelectorAll('.theme-option-btn[data-theme-pick]').forEach((btn) => {
    btn.addEventListener('click', (e) => {
      e.stopPropagation();
      applyTheme(btn.getAttribute('data-theme-pick'));
      themeMenu?.classList.add('hidden');
      toggleThemeBtn?.setAttribute('aria-expanded', 'false');
    });
  });

  if (themeCycleBtn) {
    themeCycleBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      cycleTheme();
    });
  }

  document.addEventListener('click', (e) => {
    if (themeMenu && !themeMenu.classList.contains('hidden') && !e.target.closest('#theme-picker-wrap')) {
      themeMenu.classList.add('hidden');
      toggleThemeBtn?.setAttribute('aria-expanded', 'false');
    }
  });

  // 13. Fullscreen Immersive Study Mode
  const fullscreenBtn = document.getElementById('btn-toggle-fullscreen');
  if (fullscreenBtn) {
    fullscreenBtn.addEventListener('click', () => {
      if (!document.fullscreenElement) {
        document.documentElement.requestFullscreen().catch(() => {});
        fullscreenBtn.innerHTML = '<span>✕ Exit</span>';
      } else {
        document.exitFullscreen().catch(() => {});
        fullscreenBtn.innerHTML = `<span>${window.iconSvg ? window.iconSvg('maximize') : ''} Immersive</span>`;
      }
    });
  }

  // 14. Study Streak Tracker (reads local calendar streak on launch; increments only on completed focus blocks)
  const renderStreakDisplay = (streakCount) => {
    const streak = Math.max(0, Number(streakCount) || 0);
    const streakBadge = document.getElementById('user-streak-badge');
    if (streakBadge) {
      streakBadge.innerHTML = `${window.iconSvg ? window.iconSvg('flame') : ''} ${streak} ${streak === 1 ? 'Day' : 'Days'}`;
    }
    const homeStreakCount = document.getElementById('home-streak-count');
    if (homeStreakCount) homeStreakCount.textContent = String(streak);
  };
  const initialStreak = readLocalStreakState(localStorage).streak;
  renderStreakDisplay(initialStreak);
  document.addEventListener('visibilitychange', () => {
    if (!document.hidden) {
      renderStreakDisplay(readLocalStreakState(localStorage).streak);
    }
  });
  window.recordFocusStreak = () => {
    const res = recordCompletedStudyStreak(localStorage);
    renderStreakDisplay(res.streak);
    return res.streak;
  };

  const homeYoutubeCard = document.getElementById('home-youtube-card');
  const homeAppLockCard = document.getElementById('home-app-lock-card');
  const homeSquadCard = document.getElementById('home-squad-card');
  const openFocusGuardSettings = (targetId) => {
    document.getElementById('btn-open-settings')?.click();
    const accordion = document.getElementById('focus-guard-settings-section');
    if (accordion) accordion.open = true;
    setTimeout(() => document.getElementById(targetId)?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 120);
  };
  homeYoutubeCard?.addEventListener('click', () => {
    openFocusGuardSettings('yt-study-only-toggle');
    document.getElementById('yt-study-only-toggle')?.click();
  });
  homeAppLockCard?.addEventListener('click', () => openFocusGuardSettings('native-allowlist-presets'));
  homeSquadCard?.addEventListener('click', () => {
    window.switchLobbyNavTab?.('hub');
    const createBtn = document.getElementById('btn-create-host-room');
    createBtn?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    createBtn?.click();
  });
  const updateHomeShieldCards = () => {
    const native = window.LockedInNative;
    const ytStatus = document.getElementById('home-youtube-status');
    const lockStatus = document.getElementById('home-app-lock-status');
    const ytEnabled = !!(native?.getShieldPrefs?.()?.youtubeStudyOnly || document.getElementById('yt-study-only-toggle')?.checked);
    const nativeStatus = native?.getNativePermissionStatuses?.();
    const shortsOn = !!document.getElementById('yt-block-shorts-toggle')?.checked;
    const ytActive = !!nativeStatus?.accessibility && (ytEnabled || shortsOn);
    const appLockActive = !!nativeStatus?.usageAccess && !!native?.isGuardEnabled?.();
    if (ytStatus) ytStatus.textContent = ytActive ? 'Active' : 'Turn On';
    if (lockStatus) lockStatus.textContent = appLockActive ? 'Distractions blocked in focus' : 'Set allowed study apps';
    homeYoutubeCard?.classList.toggle('is-active', ytActive);
    homeAppLockCard?.classList.toggle('is-active', appLockActive);
  };
  updateHomeShieldCards();
  window.addEventListener('lockedin:native-sync', updateHomeShieldCards);
  document.getElementById('yt-study-only-toggle')?.addEventListener('change', updateHomeShieldCards);
  document.getElementById('yt-block-shorts-toggle')?.addEventListener('change', updateHomeShieldCards);

  // 14b. Non-Intrusive Top Update Pill Banner
  const updatePill = document.getElementById('update-pill-banner');
  const updatePillFill = document.getElementById('update-pill-fill');
  const updatePillText = document.getElementById('update-pill-text');
  let updateDownloading = false;
  let updateHideTimer = null;

  if (updatePill) {
    window.addEventListener('lockedin:update-available', (ev) => {
      if (updateDownloading) return;
      const ver = ev?.detail?.version ? `v${ev.detail.version}` : '';
      if (updatePillFill) updatePillFill.style.width = '0%';
      if (updatePillText) updatePillText.textContent = ver ? `✨ Update ${ver} ready — Tap to install` : '✨ Update ready — Tap to install';
      updatePill.classList.remove('hidden');
    });

    window.addEventListener('lockedin:update-progress', (ev) => {
      const { version = '', percent = 0, status = 'downloading' } = ev?.detail || {};
      const verLabel = version ? `v${version}` : 'update';
      if (updateHideTimer) { clearTimeout(updateHideTimer); updateHideTimer = null; }
      updatePill.classList.remove('hidden');
      if (status === 'downloading') {
        updateDownloading = true;
        const pct = Math.max(0, Math.min(100, Number(percent) || 0));
        if (updatePillFill) updatePillFill.style.width = `${pct}%`;
        if (updatePillText) updatePillText.textContent = `Downloading ${verLabel}... ${pct}%`;
      } else if (status === 'completed') {
        updateDownloading = false;
        if (updatePillFill) updatePillFill.style.width = '100%';
        if (updatePillText) updatePillText.textContent = `Installing ${verLabel}...`;
        updateHideTimer = setTimeout(() => updatePill.classList.add('hidden'), 4000);
      } else if (status === 'failed') {
        updateDownloading = false;
        if (updatePillFill) updatePillFill.style.width = '0%';
        if (updatePillText) updatePillText.textContent = 'Update failed — Tap to retry';
      }
    });

    updatePill.addEventListener('click', () => {
      if (updateDownloading) return;
      updateDownloading = true;
      if (updatePillText) updatePillText.textContent = 'Starting download...';
      const info = pendingUpdateInfo;
      if (info && info.apkUrl) {
        const bridge = getNativeUpdateBridge();
        if (!bridge || !bridge.downloadAndInstallUpdate(info.apkUrl, info.version)) {
          updateDownloading = false;
          requestNativeUpdateCheck(true);
        }
      } else {
        updateDownloading = false;
        requestNativeUpdateCheck(true);
      }
    });
  }

  // 14c. Floating Interactive Lumi Companion & Break Formula Flash
  const lumi = document.getElementById('lumi-companion');
  const lumiOrbBtn = document.getElementById('lumi-orb-btn');
  const lumiBubble = document.getElementById('lumi-bubble');
  const lumiBubbleText = document.getElementById('lumi-bubble-text');
  const lumiBreakOffer = document.getElementById('lumi-break-flash-offer');
  const lumiFlashCard = document.getElementById('lumi-break-flash-card');
  const lumiScratchpadCard = document.getElementById('lumi-break-scratchpad-card');
  const lumiErrorCard = document.getElementById('lumi-break-error-card');
  const btnLumiFlashStart = document.getElementById('btn-lumi-flash-start');
  const btnLumiScratchpad = document.getElementById('btn-lumi-scratchpad');
  const btnLumiErrorCheck = document.getElementById('btn-lumi-error-check');
  const btnLumiFlashSkip = document.getElementById('btn-lumi-flash-skip');
  const btnLumiFlashNext = document.getElementById('btn-lumi-flash-next');
  const btnLumiFlashDone = document.getElementById('btn-lumi-flash-done');
  const btnLumiScratchpadClear = document.getElementById('btn-lumi-scratchpad-clear');
  const btnLumiScratchpadDone = document.getElementById('btn-lumi-scratchpad-done');
  const btnLumiErrorDone = document.getElementById('btn-lumi-error-done');
  const lumiScratchpadCanvas = document.getElementById('lumi-scratchpad-canvas');
  const lumiScratchpadTimerEl = document.getElementById('lumi-scratchpad-timer');
  let scratchpadCountdownTimer = null;
  let scratchpadDrawingBound = false;

  let wasFocusing = false;
  let celebrateUntil = 0;
  let lastShieldCardRefresh = 0;
  let lumiBubbleTimer = null;
  let breakFlashItems = [];
  let breakFlashIndex = 0;

  let lumiJustDragged = false;
  let triggerLumiOrbit = () => {};
  let pokeLumiMood = () => {};
  if (lumi) {
    let dragStartX = 0;
    let dragStartY = 0;
    let txStart = 0;
    let tyStart = 0;
    let hasMoved = false;
    let isDragging = false;
    let lastTapTime = 0;

    // 2D Physics state (offset relative to fixed lower-right anchor)
    let tx = 0;
    let ty = 0;
    let vx = 0;
    let vy = 0;
    let scaleX = 1;
    let scaleY = 1;
    let tiltDeg = 0;
    let orbitUntil = 0;
    let orbitAngle = 0;
    let pokeTimer = null;
    let rafId = null;
    let lastFrameTime = 0;
    let lastEmberTime = 0;
    let activeEmbers = 0;
    let pointerSamples = [];
    let lastMoveTime = 0;

    const getLumiBounds = () => {
      const inRoom = document.body.classList.contains('in-study-room');
      const dock = inRoom ? document.querySelector('.timer-dock') : null;
      const dockTop = dock ? dock.getBoundingClientRect().top : window.innerHeight;
      const baseRight = 16;
      const baseBottom = inRoom ? Math.max(96, window.innerHeight - dockTop + 10) : 86;
      const w = lumi.offsetWidth || 64;
      const h = lumi.offsetHeight || 64;
      const minTx = -(window.innerWidth - w - baseRight - 8);
      const maxTx = baseRight - 8;
      const minTy = -(window.innerHeight - h - baseBottom - (inRoom ? 60 : 12));
      const maxTy = Math.max(0, baseBottom - (inRoom ? 92 : 18));
      return {
        minTx: Math.min(0, minTx),
        maxTx: Math.max(0, maxTx),
        minTy: Math.min(0, minTy),
        maxTy
      };
    };

    // v1.6.1.10: never let a non-finite value reach translate3d().
    const sanitizePhysicsState = () => {
      const { minTx, maxTx, minTy, maxTy } = getLumiBounds();
      const safe = sanitizeLumiState(
        { x: tx, y: ty, vx, vy, scaleX, scaleY, tiltDeg },
        { minX: minTx, maxX: maxTx, minY: minTy, maxY: maxTy }
      );
      tx = safe.x;
      ty = safe.y;
      vx = safe.vx;
      vy = safe.vy;
      scaleX = safe.scaleX;
      scaleY = safe.scaleY;
      tiltDeg = safe.tiltDeg;
      return safe;
    };

    const spawnLumiEmber = (velX, velY) => {
      if (activeEmbers >= 22 || !lumiOrbBtn) return;
      const now = performance.now();
      if (now - lastEmberTime < 34) return;
      lastEmberTime = now;

      const rect = lumiOrbBtn.getBoundingClientRect();
      const ember = document.createElement('span');
      ember.className = 'lumi-ember-particle';
      const jitterX = (Math.random() - 0.5) * 18;
      const jitterY = (Math.random() - 0.5) * 18;
      ember.style.left = `${rect.left + rect.width * 0.5 + jitterX - 4}px`;
      ember.style.top = `${rect.top + rect.height * 0.5 + jitterY - 4}px`;
      const driftX = Math.max(-42, Math.min(42, -velX * 0.03 + (Math.random() - 0.5) * 20));
      const driftY = Math.max(-42, Math.min(42, -velY * 0.03 - 12));
      ember.style.setProperty('--ember-dx', `${driftX.toFixed(1)}px`);
      ember.style.setProperty('--ember-dy', `${driftY.toFixed(1)}px`);
      document.body.appendChild(ember);
      activeEmbers++;
      setTimeout(() => {
        ember.remove();
        activeEmbers = Math.max(0, activeEmbers - 1);
      }, 450);
    };

    const applyLumiTransforms = () => {
      sanitizePhysicsState();
      lumi.style.transform = `translate3d(${tx.toFixed(1)}px, ${ty.toFixed(1)}px, 0)`;
      if (lumiOrbBtn) {
        const now = performance.now();
        const orbiting = now < orbitUntil;
        lumi.classList.toggle('is-orbiting', orbiting);
        const orbitOx = orbiting ? Math.cos(orbitAngle) * 14 : 0;
        const orbitOy = orbiting ? Math.sin(orbitAngle) * 14 : 0;
        const rot = orbiting ? (orbitAngle * 180) / Math.PI : tiltDeg;
        lumiOrbBtn.style.transform = `translate3d(${(Number.isFinite(orbitOx) ? orbitOx : 0).toFixed(1)}px, ${(Number.isFinite(orbitOy) ? orbitOy : 0).toFixed(1)}px, 0) rotate(${(Number.isFinite(rot) ? rot : 0).toFixed(1)}deg) scale(${scaleX.toFixed(3)}, ${scaleY.toFixed(3)})`;
      }
    };

    const stepPhysics = (now) => {
      const dt = lastFrameTime ? Math.min(0.032, Math.max(0.008, (now - lastFrameTime) / 1000)) : 0.016;
      lastFrameTime = now;

      const orbiting = now < orbitUntil;
      if (orbiting) {
        orbitAngle += dt * 11.5;
        spawnLumiEmber(Math.cos(orbitAngle) * 380, Math.sin(orbitAngle) * 380);
      }

      if (!isDragging) {
        const { minTx, maxTx, minTy, maxTy } = getLumiBounds();
        const gravity = 260;
        const drag = Math.pow(0.985, dt * 60);

        vy += gravity * dt;
        vx *= drag;
        vy *= drag;

        tx += vx * dt;
        ty += vy * dt;

        // Screen-edge collision bounce with squash-and-stretch deformation
        if (tx <= minTx) {
          tx = minTx;
          if (vx < -40) {
            vx = -vx * 0.72;
            scaleX = 0.74;
            scaleY = 1.28;
          } else {
            vx = 0;
          }
        } else if (tx >= maxTx) {
          tx = maxTx;
          if (vx > 40) {
            vx = -vx * 0.72;
            scaleX = 0.74;
            scaleY = 1.28;
          } else {
            vx = 0;
          }
        }

        if (ty <= minTy) {
          ty = minTy;
          if (vy < -40) {
            vy = -vy * 0.72;
            scaleX = 1.28;
            scaleY = 0.74;
          } else {
            vy = 0;
          }
        } else if (ty >= maxTy) {
          ty = maxTy;
          if (vy > 65) {
            vy = -vy * 0.68;
            scaleX = 1.26;
            scaleY = 0.76;
          } else {
            vy = 0;
            vx *= Math.pow(0.88, dt * 60);
          }
        }

        sanitizePhysicsState();

        const speed = Math.hypot(vx, vy);
        if (speed > 260) {
          spawnLumiEmber(vx, vy);
        }
      }

      // Spring squash/stretch and velocity-aligned tilt back smoothly
      const spring = 1 - Math.pow(0.76, dt * 60);
      scaleX += (1 - scaleX) * spring;
      scaleY += (1 - scaleY) * spring;
      const targetTilt = isDragging ? Math.max(-26, Math.min(26, vx * 0.02)) : Math.max(-28, Math.min(28, vx * 0.024));
      tiltDeg += (targetTilt - tiltDeg) * spring;

      applyLumiTransforms();

      const settled = !isDragging
        && !orbiting
        && Math.hypot(vx, vy) < 4
        && Math.abs(scaleX - 1) < 0.008
        && Math.abs(scaleY - 1) < 0.008
        && Math.abs(tiltDeg) < 0.3;

      if (settled) {
        vx = 0;
        vy = 0;
        scaleX = 1;
        scaleY = 1;
        tiltDeg = 0;
        applyLumiTransforms();
        rafId = null;
        lastFrameTime = 0;
        return;
      }

      rafId = requestAnimationFrame(stepPhysics);
    };

    const ensurePhysicsRunning = () => {
      if (!rafId) {
        lastFrameTime = 0;
        rafId = requestAnimationFrame(stepPhysics);
      }
    };

    pokeLumiMood = () => {
      lumi.dataset.mood = 'poked';
      scaleX = 1.22;
      scaleY = 0.8;
      ensurePhysicsRunning();
      if (pokeTimer) clearTimeout(pokeTimer);
      pokeTimer = setTimeout(() => {
        delete lumi.dataset.mood;
      }, 650);
    };

    triggerLumiOrbit = (durationMs = 1150) => {
      orbitUntil = performance.now() + durationMs;
      orbitAngle = 0;
      ensurePhysicsRunning();
    };

    const resetLumiPosition = () => {
      tx = 0;
      ty = 0;
      vx = 0;
      vy = 0;
      scaleX = 1;
      scaleY = 1;
      tiltDeg = 0;
      lumi.classList.remove('is-dragging');
      applyLumiTransforms();
    };

    lumiOrbBtn?.addEventListener('pointerdown', (event) => {
      if (event.button !== 0 && event.pointerType === 'mouse') return;
      isDragging = true;
      dragStartX = event.clientX;
      dragStartY = event.clientY;
      txStart = tx;
      tyStart = ty;
      vx = 0;
      vy = 0;
      hasMoved = false;
      lastMoveTime = performance.now();
      pointerSamples = [{ x: event.clientX, y: event.clientY, t: lastMoveTime }];
      try { lumiOrbBtn.setPointerCapture(event.pointerId); } catch (e) {}
      // Keep the mascot visible at its current coordinates while held.
      applyLumiTransforms();
    });

    lumiOrbBtn?.addEventListener('pointermove', (event) => {
      if (!isDragging || !lumiOrbBtn.hasPointerCapture?.(event.pointerId)) return;
      const dx = event.clientX - dragStartX;
      const dy = event.clientY - dragStartY;
      if (!hasMoved && Math.hypot(dx, dy) < 6) return;
      hasMoved = true;
      lumi.classList.add('is-dragging');

      const now = performance.now();
      pointerSamples.push({ x: event.clientX, y: event.clientY, t: now });
      if (pointerSamples.length > 6) pointerSamples.shift();

      const prev = pointerSamples[Math.max(0, pointerSamples.length - 2)];
      // Zero-delta pointer holds must never divide by zero (NaN/Infinity velocity).
      const dt = Math.max(now - lastMoveTime, 8);
      lastMoveTime = now;
      const velocity = computeLumiVelocity(prev, { x: event.clientX, y: event.clientY }, dt);
      vx = velocity.vx;
      vy = velocity.vy;

      const { minTx, maxTx, minTy, maxTy } = getLumiBounds();
      const safe = sanitizeLumiState(
        { x: txStart + dx, y: tyStart + dy, vx, vy, scaleX, scaleY, tiltDeg },
        { minX: minTx, maxX: maxTx, minY: minTy, maxY: maxTy }
      );
      tx = safe.x;
      ty = safe.y;
      vx = safe.vx;
      vy = safe.vy;

      if (Math.hypot(vx, vy) > 320) {
        spawnLumiEmber(vx, vy);
      }
      ensurePhysicsRunning();
    });

    const endLumiDrag = (event) => {
      if (!isDragging) return;
      isDragging = false;
      lumi.classList.remove('is-dragging');

      if (hasMoved) {
        lumiJustDragged = true;
        setTimeout(() => { lumiJustDragged = false; }, 60);
        const now = performance.now();
        const recent = pointerSamples.find((s) => now - s.t <= 110) || pointerSamples[0];
        const latest = pointerSamples[pointerSamples.length - 1];
        if (recent && latest && latest.t > recent.t) {
          const fling = computeLumiVelocity(recent, latest, latest.t - recent.t);
          vx = Math.max(-2200, Math.min(2200, fling.vx));
          vy = Math.max(-2200, Math.min(2200, fling.vy));
        }
        ensurePhysicsRunning();
      } else {
        const now = performance.now();
        if (now - lastTapTime < 320) {
          lastTapTime = 0;
          triggerLumiOrbit(1150);
        } else {
          lastTapTime = now;
          pokeLumiMood();
        }
      }
      hasMoved = false;
      pointerSamples = [];
      if (event?.pointerId != null && lumiOrbBtn?.hasPointerCapture?.(event.pointerId)) {
        try { lumiOrbBtn.releasePointerCapture(event.pointerId); } catch (e) {}
      }
    };

    lumiOrbBtn?.addEventListener('pointerup', endLumiDrag);
    lumiOrbBtn?.addEventListener('pointercancel', endLumiDrag);

    let wasInRoom = document.body.classList.contains('in-study-room');
    new MutationObserver(() => {
      const nowInRoom = document.body.classList.contains('in-study-room');
      if (nowInRoom !== wasInRoom) {
        wasInRoom = nowInRoom;
        resetLumiPosition();
      }
    }).observe(document.body, { attributes: true, attributeFilter: ['class'] });
  }

  const stopScratchpadTimer = () => {
    if (scratchpadCountdownTimer) {
      clearInterval(scratchpadCountdownTimer);
      scratchpadCountdownTimer = null;
    }
  };

  const hideLumiBubble = () => {
    if (lumiBubbleTimer) { clearTimeout(lumiBubbleTimer); lumiBubbleTimer = null; }
    stopScratchpadTimer();
    lumiBubble?.classList.add('hidden');
    lumiBreakOffer?.classList.add('hidden');
    lumiFlashCard?.classList.add('hidden');
    lumiScratchpadCard?.classList.add('hidden');
    lumiErrorCard?.classList.add('hidden');
  };

  const showLumiSpeech = (msg, durationMs = 3500) => {
    if (!lumiBubble || !lumiBubbleText) return;
    if (lumiBubbleTimer) { clearTimeout(lumiBubbleTimer); lumiBubbleTimer = null; }
    stopScratchpadTimer();
    lumiBreakOffer?.classList.add('hidden');
    lumiFlashCard?.classList.add('hidden');
    lumiScratchpadCard?.classList.add('hidden');
    lumiErrorCard?.classList.add('hidden');
    lumiBubbleText.textContent = msg;
    lumiBubble.classList.remove('hidden');
    if (durationMs > 0) {
      lumiBubbleTimer = setTimeout(hideLumiBubble, durationMs);
    }
  };

  const getContextualLumiLine = () => {
    const timer = window.StudyTimer;
    if (timer?.isRunning && String(timer.mode).toUpperCase() === 'FOCUS') {
      const minsLeft = Math.max(1, Math.ceil((timer.secondsLeft || 0) / 60));
      return `Locked in! ${minsLeft}m left in this block 🔥`;
    }
    if (Date.now() < celebrateUntil) {
      return 'Brilliant work! Keep that streak glowing ✨';
    }
    const ytOn = !!(document.getElementById('yt-study-only-toggle')?.checked || document.getElementById('yt-block-shorts-toggle')?.checked);
    const appLockOn = !!homeAppLockCard?.classList.contains('is-active');
    if (ytOn && appLockOn) return 'All shields armed. Ready when you are!';
    if (!ytOn) return 'Tip: Turn on YouTube Study Mode to block Shorts!';
    return 'Tap Quick 50m whenever you’re ready to lock in ✨';
  };

  const shuffleArray = (arr) => {
    const copy = [...arr];
    for (let i = copy.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [copy[i], copy[j]] = [copy[j], copy[i]];
    }
    return copy;
  };

  const getBreakFlashFormulas = () => {
    const vault = window.FormulaVault;
    if (!vault) return [];
    const pinned = vault.getPinnedFormulas ? vault.getPinnedFormulas() : [];
    const all = vault.getAllFormulas ? vault.getAllFormulas() : [];
    const activeSubj = localStorage.getItem('lockedin_active_subject') || '';
    const pool = [...shuffleArray(pinned)];
    const seen = new Set(pool.map((f) => f.id));
    const subjectMatches = shuffleArray(all.filter((f) => activeSubj && f.subj === activeSubj && !seen.has(f.id)));
    for (const f of subjectMatches) {
      pool.push(f);
      seen.add(f.id);
      if (pool.length >= 3) break;
    }
    for (const f of shuffleArray(all)) {
      if (pool.length >= 3) break;
      if (!seen.has(f.id)) {
        pool.push(f);
        seen.add(f.id);
      }
    }
    return pool.slice(0, 3);
  };

  const renderBreakFlashCard = () => {
    const item = breakFlashItems[breakFlashIndex];
    if (!item) {
      hideLumiBubble();
      return;
    }
    const counterEl = document.getElementById('lumi-flash-counter');
    const subjEl = document.getElementById('lumi-flash-subj');
    const titleEl = document.getElementById('lumi-flash-title');
    const eqEl = document.getElementById('lumi-flash-eq');
    if (counterEl) counterEl.textContent = `${breakFlashIndex + 1} / ${breakFlashItems.length}`;
    if (subjEl) subjEl.textContent = item.subj || 'Formula';
    if (titleEl) titleEl.textContent = item.title || 'Saved Formula';
    if (eqEl) eqEl.textContent = item.eq || item.note || '';
    if (btnLumiFlashNext) {
      btnLumiFlashNext.textContent = breakFlashIndex < breakFlashItems.length - 1 ? 'Next →' : 'Finish ✨';
    }
  };

  lumiOrbBtn?.addEventListener('click', () => {
    if (lumiJustDragged || !lumiBubble) return;
    const subPanelOpen = !lumiBreakOffer?.classList.contains('hidden') ||
      !lumiFlashCard?.classList.contains('hidden') ||
      !lumiScratchpadCard?.classList.contains('hidden') ||
      !lumiErrorCard?.classList.contains('hidden');
    if (!lumiBubble.classList.contains('hidden') && !subPanelOpen) {
      hideLumiBubble();
      return;
    }
    showLumiSpeech(getContextualLumiLine(), 3500);
  });

  btnLumiFlashStart?.addEventListener('click', () => {
    if (lumiBubbleTimer) { clearTimeout(lumiBubbleTimer); lumiBubbleTimer = null; }
    breakFlashItems = getBreakFlashFormulas();
    breakFlashIndex = 0;
    if (!breakFlashItems.length) {
      showLumiSpeech('Save formulas in Formula Vault to unlock Formula Drill!', 3500);
      return;
    }
    lumiBreakOffer?.classList.add('hidden');
    lumiScratchpadCard?.classList.add('hidden');
    lumiErrorCard?.classList.add('hidden');
    lumiFlashCard?.classList.remove('hidden');
    if (lumiBubbleText) lumiBubbleText.textContent = '⚡ Formula Drill';
    renderBreakFlashCard();
  });

  const clearLumiScratchpad = () => {
    if (!lumiScratchpadCanvas) return;
    const ctx = lumiScratchpadCanvas.getContext('2d');
    if (!ctx) return;
    ctx.clearRect(0, 0, lumiScratchpadCanvas.width, lumiScratchpadCanvas.height);
  };

  const bindScratchpadDrawing = () => {
    if (scratchpadDrawingBound || !lumiScratchpadCanvas) return;
    scratchpadDrawingBound = true;
    const ctx = lumiScratchpadCanvas.getContext('2d');
    if (!ctx) return;
    let drawing = false;
    const getPos = (e) => {
      const r = lumiScratchpadCanvas.getBoundingClientRect();
      const sx = lumiScratchpadCanvas.width / Math.max(1, r.width);
      const sy = lumiScratchpadCanvas.height / Math.max(1, r.height);
      return { x: (e.clientX - r.left) * sx, y: (e.clientY - r.top) * sy };
    };
    lumiScratchpadCanvas.addEventListener('pointerdown', (e) => {
      drawing = true;
      lumiScratchpadCanvas.setPointerCapture?.(e.pointerId);
      const { x, y } = getPos(e);
      ctx.strokeStyle = '#38bdf8';
      ctx.lineWidth = 2.4;
      ctx.lineCap = 'round';
      ctx.lineJoin = 'round';
      ctx.beginPath();
      ctx.moveTo(x, y);
    });
    lumiScratchpadCanvas.addEventListener('pointermove', (e) => {
      if (!drawing) return;
      const { x, y } = getPos(e);
      ctx.lineTo(x, y);
      ctx.stroke();
    });
    const endDraw = (e) => {
      drawing = false;
      if (e?.pointerId != null && lumiScratchpadCanvas.hasPointerCapture?.(e.pointerId)) {
        try { lumiScratchpadCanvas.releasePointerCapture(e.pointerId); } catch (err) {}
      }
    };
    lumiScratchpadCanvas.addEventListener('pointerup', endDraw);
    lumiScratchpadCanvas.addEventListener('pointercancel', endDraw);
  };

  btnLumiScratchpad?.addEventListener('click', () => {
    if (lumiBubbleTimer) { clearTimeout(lumiBubbleTimer); lumiBubbleTimer = null; }
    stopScratchpadTimer();
    clearLumiScratchpad();
    bindScratchpadDrawing();
    lumiBreakOffer?.classList.add('hidden');
    lumiFlashCard?.classList.add('hidden');
    lumiErrorCard?.classList.add('hidden');
    lumiScratchpadCard?.classList.remove('hidden');
    if (lumiBubbleText) lumiBubbleText.textContent = 'Sketch rough steps or formulas below:';
    let secLeft = 30;
    if (lumiScratchpadTimerEl) lumiScratchpadTimerEl.textContent = `${secLeft}s`;
    scratchpadCountdownTimer = setInterval(() => {
      secLeft -= 1;
      if (lumiScratchpadTimerEl) lumiScratchpadTimerEl.textContent = `${Math.max(0, secLeft)}s`;
      if (secLeft <= 0) {
        stopScratchpadTimer();
        showLumiSpeech('30s scratchpad done! Enjoy your break ☕', 3500);
      }
    }, 1000);
  });

  btnLumiScratchpadClear?.addEventListener('click', clearLumiScratchpad);
  btnLumiScratchpadDone?.addEventListener('click', () => {
    stopScratchpadTimer();
    showLumiSpeech('Nice rough work! Enjoy your break ☕', 3000);
  });

  btnLumiErrorCheck?.addEventListener('click', () => {
    if (lumiBubbleTimer) { clearTimeout(lumiBubbleTimer); lumiBubbleTimer = null; }
    stopScratchpadTimer();
    let latestError = null;
    try {
      const mistakes = JSON.parse(localStorage.getItem('lockedin_mistake_book') || '[]');
      if (Array.isArray(mistakes) && mistakes.length) {
        latestError = mistakes.find((m) => !m.mastered) || mistakes[0];
      }
    } catch (e) {}
    if (!latestError) {
      showLumiSpeech('No Error Bank traps logged yet — keep your streak clean! 🎯', 3500);
      return;
    }
    lumiBreakOffer?.classList.add('hidden');
    lumiFlashCard?.classList.add('hidden');
    lumiScratchpadCard?.classList.add('hidden');
    lumiErrorCard?.classList.remove('hidden');
    if (lumiBubbleText) lumiBubbleText.textContent = '🎯 Last Error Check';
    const subjEl = document.getElementById('lumi-error-subj');
    const qEl = document.getElementById('lumi-error-question');
    const trapEl = document.getElementById('lumi-error-trap');
    if (subjEl) subjEl.textContent = latestError.subject || 'Error Bank';
    if (qEl) qEl.textContent = latestError.q || 'Recent Mistake';
    if (trapEl) trapEl.textContent = latestError.trap ? `Fix: ${latestError.trap}` : 'Review this trap before your next block.';
  });

  btnLumiErrorDone?.addEventListener('click', () => {
    showLumiSpeech('Trap reviewed! +0 mistakes next block 💪', 3000);
  });

  btnLumiFlashNext?.addEventListener('click', () => {
    if (breakFlashIndex < breakFlashItems.length - 1) {
      breakFlashIndex += 1;
      renderBreakFlashCard();
    } else {
      showLumiSpeech('3/3 recalled! Enjoy your break ☕', 3500);
    }
  });

  btnLumiFlashSkip?.addEventListener('click', hideLumiBubble);
  btnLumiFlashDone?.addEventListener('click', hideLumiBubble);

  const celebrateLumi = () => {
    celebrateUntil = Date.now() + 2400;
    triggerLumiOrbit(1250);
  };
  window.addEventListener('lockedin:minitest-complete', celebrateLumi);
  window.addEventListener('lockedin:break-start', () => {
    celebrateLumi();
    if (!lumiBubble || !lumiBubbleText) return;
    if (lumiBubbleTimer) { clearTimeout(lumiBubbleTimer); lumiBubbleTimer = null; }
    stopScratchpadTimer();
    lumiFlashCard?.classList.add('hidden');
    lumiScratchpadCard?.classList.add('hidden');
    lumiErrorCard?.classList.add('hidden');
    lumiBubbleText.textContent = 'Break time! Pick a 30s Recall Trigger:';
    lumiBreakOffer?.classList.remove('hidden');
    lumiBubble.classList.remove('hidden');
    lumiBubbleTimer = setTimeout(hideLumiBubble, 28000);
  });

  // 14d. 1-Tap Pre-Exam Lockdown Mode (Zero-Clutter Focus UI)
  const lockdownToggleBtn = document.getElementById('btn-exam-lockdown-toggle');
  const lockdownPanel = document.getElementById('exam-lockdown-panel');
  const lockdownTimerDisplay = document.getElementById('lockdown-timer-display');
  const lockdownArcProgress = document.getElementById('lockdown-arc-progress');
  const lockdownTimerToggleBtn = document.getElementById('btn-lockdown-timer-toggle');
  const lockdownTimerResetBtn = document.getElementById('btn-lockdown-timer-reset');
  const lockdownShieldStatusEl = document.getElementById('lockdown-shield-status');
  const lockdownTasksListEl = document.getElementById('lockdown-tasks-list');
  const lockdownErrorsListEl = document.getElementById('lockdown-errors-list');

  const LOCKDOWN_ARC_CIRC = 2 * Math.PI * 54;
  let lockdownSoloTotalSec = (parseInt(localStorage.getItem('lockedin_last_focus_mins') || '50', 10) || 50) * 60;
  let lockdownSoloLeftSec = lockdownSoloTotalSec;
  let lockdownSoloInterval = null;

  const formatMmSs = (sec) => {
    const s = Math.max(0, Math.floor(sec));
    const m = String(Math.floor(s / 60)).padStart(2, '0');
    const rem = String(s % 60).padStart(2, '0');
    return `${m}:${rem}`;
  };

  const renderLockdownTimer = () => {
    const timer = window.StudyTimer;
    const useRoomTimer = !!(timer && (timer.isRunning || document.body.classList.contains('in-study-room')));
    const total = useRoomTimer ? Math.max(1, (timer.totalSeconds || lockdownSoloTotalSec)) : lockdownSoloTotalSec;
    const left = useRoomTimer ? Math.max(0, timer.secondsLeft ?? total) : lockdownSoloLeftSec;
    if (lockdownTimerDisplay) lockdownTimerDisplay.textContent = formatMmSs(left);
    if (lockdownArcProgress) {
      const pct = Math.max(0, Math.min(1, left / total));
      lockdownArcProgress.style.strokeDasharray = `${LOCKDOWN_ARC_CIRC}`;
      lockdownArcProgress.style.strokeDashoffset = `${LOCKDOWN_ARC_CIRC * (1 - pct)}`;
    }
    if (lockdownTimerToggleBtn) {
      const running = useRoomTimer ? !!timer.isRunning : !!lockdownSoloInterval;
      lockdownTimerToggleBtn.textContent = running ? '⏸ Pause Focus' : '▶ Start Focus';
    }
  };

  const renderExamLockdownData = () => {
    if (lockdownShieldStatusEl) {
      const ytOn = !!(document.getElementById('yt-study-only-toggle')?.checked || document.getElementById('yt-block-shorts-toggle')?.checked);
      const tabOn = !!window.TriggerEngine?.isTabBlockerEnabled;
      const appLockOn = !!homeAppLockCard?.classList.contains('is-active');
      const activeList = [
        ytOn ? 'YT Study' : null,
        tabOn ? 'Tab Guard' : null,
        appLockOn ? 'App Lock' : null
      ].filter(Boolean);
      lockdownShieldStatusEl.textContent = activeList.length
        ? `🛡️ Active: ${activeList.join(' · ')}`
        : '🛡️ Shields: Standby';
      lockdownShieldStatusEl.classList.toggle('is-armed', activeList.length > 0);
    }

    if (lockdownTasksListEl) {
      let todos = [];
      try {
        todos = JSON.parse(localStorage.getItem('lockedin_todos') || '[]');
      } catch (e) {}
      const topTasks = Array.isArray(todos) ? todos.filter((t) => t && !t.done).slice(0, 3) : [];
      lockdownTasksListEl.innerHTML = '';
      if (!topTasks.length) {
        lockdownTasksListEl.innerHTML = '<li class="lockdown-empty">No pending tasks — stay locked in!</li>';
      } else {
        topTasks.forEach((task) => {
          const li = document.createElement('li');
          li.className = 'lockdown-item';
          const btn = document.createElement('button');
          btn.type = 'button';
          btn.className = 'lockdown-task-check';
          btn.textContent = '○';
          btn.title = 'Mark task complete';
          btn.addEventListener('click', () => {
            task.done = true;
            localStorage.setItem('lockedin_todos', JSON.stringify(todos));
            renderExamLockdownData();
            showToast('✅ Task completed!');
          });
          const span = document.createElement('span');
          span.textContent = task.text || task.title || 'Focus Task';
          li.append(btn, span);
          lockdownTasksListEl.appendChild(li);
        });
      }
    }

    if (lockdownErrorsListEl) {
      let mistakes = [];
      try {
        mistakes = JSON.parse(localStorage.getItem('lockedin_mistake_book') || '[]');
      } catch (e) {}
      const topErrors = Array.isArray(mistakes) ? mistakes.filter((m) => m && !m.mastered).slice(0, 3) : [];
      lockdownErrorsListEl.innerHTML = '';
      if (!topErrors.length) {
        lockdownErrorsListEl.innerHTML = '<li class="lockdown-empty">Error Bank clear — zero active traps.</li>';
      } else {
        topErrors.forEach((err) => {
          const li = document.createElement('li');
          li.className = 'lockdown-item lockdown-error-item';
          const badge = document.createElement('span');
          badge.className = 'lockdown-error-subj';
          badge.textContent = err.subject || 'Trap';
          const txt = document.createElement('span');
          txt.textContent = err.trap ? `${err.q} → ${err.trap}` : (err.q || 'Review trap');
          li.append(badge, txt);
          lockdownErrorsListEl.appendChild(li);
        });
      }
    }

    renderLockdownTimer();
  };

  const focusLockdownToggleBtn = document.getElementById('btn-focus-lockdown-toggle');
  const setExamLockdownMode = (enabled) => {
    const on = !!enabled;
    document.body.classList.toggle('exam-lockdown-mode', on);
    localStorage.setItem('lockedin_exam_lockdown', on ? '1' : '0');
    if (lockdownToggleBtn) {
      lockdownToggleBtn.setAttribute('aria-pressed', on ? 'true' : 'false');
      lockdownToggleBtn.classList.toggle('is-active', on);
      const lbl = lockdownToggleBtn.querySelector('.exam-lockdown-label');
      if (lbl) lbl.textContent = on ? 'Exit Lockdown' : 'Exam Lockdown';
    }
    if (focusLockdownToggleBtn) {
      focusLockdownToggleBtn.setAttribute('aria-pressed', on ? 'true' : 'false');
      focusLockdownToggleBtn.textContent = on ? 'Exit Lockdown' : 'Turn On';
    }
    if (lockdownPanel) lockdownPanel.classList.toggle('hidden', !on);
    if (on) renderExamLockdownData();
  };

  lockdownToggleBtn?.addEventListener('click', () => {
    const next = !document.body.classList.contains('exam-lockdown-mode');
    triggerHapticFeedback(12);
    setExamLockdownMode(next);
    showToast(next ? '🛡️ Pre-Exam Lockdown Mode ON — Zero Clutter' : 'Lockdown Mode exited');
  });
  focusLockdownToggleBtn?.addEventListener('click', () => lockdownToggleBtn?.click());

  lockdownTimerToggleBtn?.addEventListener('click', () => {
    const timer = window.StudyTimer;
    if (timer && document.body.classList.contains('in-study-room')) {
      if (timer.isRunning) timer.pause?.();
      else timer.start?.();
      renderLockdownTimer();
      return;
    }
    if (lockdownSoloInterval) {
      clearInterval(lockdownSoloInterval);
      lockdownSoloInterval = null;
      renderLockdownTimer();
      return;
    }
    lockdownSoloInterval = setInterval(() => {
      lockdownSoloLeftSec -= 1;
      if (lockdownSoloLeftSec <= 0) {
        clearInterval(lockdownSoloInterval);
        lockdownSoloInterval = null;
        lockdownSoloLeftSec = lockdownSoloTotalSec;
        showToast('🏆 Lockdown Focus Block Complete!');
        window.recordFocusStreak?.();
        window.dispatchEvent(new CustomEvent('lockedin:break-start'));
      }
      renderLockdownTimer();
    }, 1000);
    renderLockdownTimer();
  });

  lockdownTimerResetBtn?.addEventListener('click', () => {
    if (lockdownSoloInterval) {
      clearInterval(lockdownSoloInterval);
      lockdownSoloInterval = null;
    }
    lockdownSoloTotalSec = (parseInt(localStorage.getItem('lockedin_last_focus_mins') || '50', 10) || 50) * 60;
    lockdownSoloLeftSec = lockdownSoloTotalSec;
    renderLockdownTimer();
  });

  if (localStorage.getItem('lockedin_exam_lockdown') === '1') {
    setExamLockdownMode(true);
  }

  // 3-Tab Bottom Navigation & Passive Silent Library (v1.6.1.2)
  const switchLobbyNavTab = (tabName = 'focus') => {
    const valid = ['focus', 'calendar', 'hub'].includes(tabName) ? tabName : 'focus';
    document.querySelectorAll('.nav-tab-panel').forEach((panel) => {
      const match = panel.dataset.navPanel === valid;
      panel.classList.toggle('hidden', !match);
    });
    document.querySelectorAll('#bottom-nav-dock .bottom-nav-btn').forEach((btn) => {
      const match = btn.dataset.navTarget === valid;
      btn.classList.toggle('is-active', match);
      btn.setAttribute('aria-pressed', match ? 'true' : 'false');
    });
    try { localStorage.setItem('lockedin_active_nav_tab', valid); } catch (e) {}
    const lobby = document.getElementById('lobby-view');
    if (lobby && typeof lobby.scrollTo === 'function') lobby.scrollTo({ top: 0, behavior: 'smooth' });
  };
  window.switchLobbyNavTab = switchLobbyNavTab;

  document.querySelectorAll('#bottom-nav-dock .bottom-nav-btn').forEach((btn) => {
    btn.addEventListener('click', () => {
      triggerHapticFeedback(12);
      switchLobbyNavTab(btn.dataset.navTarget || 'focus');
    });
  });
  switchLobbyNavTab(localStorage.getItem('lockedin_active_nav_tab') || 'focus');

  document.getElementById('btn-join-silent-library')?.addEventListener('click', async () => {
    await startStudySession('MAIN-STUDY-HALL', false, null, { silentLibrary: true });
  });
  updateSilentLibraryPill(activeRoomsCache);

  document.getElementById('btn-hub-tab-formulas')?.addEventListener('click', () => {
    document.getElementById('btn-open-syllabus')?.click();
    document.querySelector('.hub-tab-btn[data-hubtab="formulas"]')?.click();
  });
  document.getElementById('btn-hub-tab-mistakes')?.addEventListener('click', () => {
    document.getElementById('btn-open-syllabus')?.click();
    document.querySelector('.hub-tab-btn[data-hubtab="mistakes"]')?.click();
  });
  document.getElementById('btn-hub-tab-revision')?.addEventListener('click', () => {
    document.getElementById('btn-open-doubts')?.click();
    document.querySelector('.doubt-tab-btn[data-tab="flashcards"]')?.click();
  });
  document.getElementById('btn-hub-tab-settings')?.addEventListener('click', () => {
    document.getElementById('btn-open-settings')?.click();
  });

  let lastInStudyRoom = null;
  let lastLumiState = '';
  window.setInterval(() => {
    const roomEl = document.getElementById('study-room-view') || document.getElementById('room-screen');
    const inStudyRoom = !!(roomEl && !roomEl.classList.contains('hidden'));
    if (lastInStudyRoom !== inStudyRoom) {
      lastInStudyRoom = inStudyRoom;
      document.body.classList.toggle('in-study-room', inStudyRoom);
    }
    if (document.body.classList.contains('exam-lockdown-mode')) {
      renderLockdownTimer();
    }
    if (!lumi) return;
    const timer = window.StudyTimer;
    const focusing = !!(timer?.isRunning && String(timer.mode).toUpperCase() === 'FOCUS');
    if (wasFocusing && !focusing && String(timer?.mode).toUpperCase() === 'BREAK') celebrateLumi();
    wasFocusing = focusing;
    const state = Date.now() < celebrateUntil ? 'celebrate' : focusing ? 'focus' : 'idle';
    if (lastLumiState !== state) {
      lastLumiState = state;
      lumi.dataset.state = state;
    }
    if (!inStudyRoom && Date.now() - lastShieldCardRefresh > 5000) {
      updateHomeShieldCards();
      lastShieldCardRefresh = Date.now();
    }
  }, 700);

  // 15. Tab-Switch Blocker Toggle in Dock
  const tabBlockerBtn = document.getElementById('toggle-tab-blocker-btn');
  const tabBlockerLabel = document.getElementById('tab-blocker-label');
  if (tabBlockerBtn && window.TriggerEngine) {
    const updateTabBlockerUI = () => {
      const isEnabled = window.TriggerEngine.isTabBlockerEnabled;
      tabBlockerBtn.classList.toggle('tab-blocker-active', isEnabled);
      tabBlockerBtn.classList.toggle('tab-blocker-inactive', !isEnabled);
      if (tabBlockerLabel) tabBlockerLabel.innerHTML = isEnabled ? `${window.iconSvg ? window.iconSvg('shield') : ''} Tab Guard: ON` : `${window.iconSvg ? window.iconSvg('shield') : ''} Tab Guard: OFF`;
    };
    updateTabBlockerUI();
    tabBlockerBtn.addEventListener('click', () => {
      window.TriggerEngine.setTabBlockerEnabled(!window.TriggerEngine.isTabBlockerEnabled);
      updateTabBlockerUI();
      showToast(window.TriggerEngine.isTabBlockerEnabled ? 'Tab Guard Active (8s grace)' : 'Tab Guard Paused');
    });
  }

  // 16. Session To-Do List Widget
  const todoWidget = document.getElementById('session-todo-widget');
  const todoToggleBtn = document.getElementById('todo-toggle-btn');
  const todoInput = document.getElementById('todo-input');
  const addTodoBtn = document.getElementById('btn-add-todo');
  const todoList = document.getElementById('todo-list');
  const todoProgressCount = document.getElementById('todo-progress-count');

  let sessionTodos = [];
  try {
    sessionTodos = JSON.parse(localStorage.getItem('lockedin_session_todos') || '[]');
  } catch (e) {
    sessionTodos = [];
  }

  function renderTodos() {
    if (!todoList) return;
    todoList.innerHTML = '';
    const total = sessionTodos.length;
    const doneCount = sessionTodos.filter(t => t.done).length;
    if (todoProgressCount) {
      todoProgressCount.textContent = `${doneCount}/${total}`;
      todoProgressCount.style.color = (doneCount === total && total > 0) ? 'var(--apple-green)' : 'inherit';
    }
    const todoBarFill = document.getElementById('todo-progress-bar-fill');
    if (todoBarFill) {
      todoBarFill.style.width = total > 0 ? `${Math.round((doneCount / total) * 100)}%` : '0%';
    }

    if (sessionTodos.length === 0) {
      todoList.innerHTML = '<li style="font-size:0.75rem; color:var(--text-muted); text-align:center; padding:8px;">No tasks added for this study block.</li>';
      return;
    }

    sessionTodos.forEach((task, idx) => {
      const li = document.createElement('li');
      li.className = `todo-item ${task.done ? 'done' : ''}`;
      li.innerHTML = `
        <label style="display:flex; align-items:center; gap:8px; flex:1; cursor:pointer;">
          <input type="checkbox" class="todo-check" data-idx="${idx}" ${task.done ? 'checked' : ''}>
          <span style="word-break:break-word;">${escapeHtml(task.text)}</span>
        </label>
        <button type="button" class="todo-del-btn" data-idx="${idx}" title="Delete task">&times;</button>
      `;
      todoList.appendChild(li);
    });

    todoList.querySelectorAll('.todo-check').forEach(chk => {
      chk.addEventListener('change', (e) => {
        const i = parseInt(e.target.dataset.idx, 10);
        if (sessionTodos[i]) {
          sessionTodos[i].done = e.target.checked;
          saveTodos();
          renderTodos();
          if (sessionTodos[i].done) {
            if (window.Leaderboard) window.Leaderboard.awardCleanStudyMinute();
            window.GrowthFeatures?.onTaskCompleted?.();
            showToast('✅ Task completed (+2 study points!)');
          }
        }
      });
    });

    todoList.querySelectorAll('.todo-del-btn').forEach(btn => {
      btn.addEventListener('click', (e) => {
        const i = parseInt(e.target.dataset.idx, 10);
        sessionTodos.splice(i, 1);
        saveTodos();
        renderTodos();
      });
    });
  }

  function saveTodos() {
    localStorage.setItem('lockedin_session_todos', JSON.stringify(sessionTodos));
  }

  function addTodoItem() {
    if (!todoInput) return;
    const text = todoInput.value.trim();
    if (!text) return;
    sessionTodos.push({ text, done: false, id: Date.now() });
    todoInput.value = '';
    saveTodos();
    renderTodos();
  }

  // Tabbed Room Drawer (💬 Chat | ✅ To-Do) & Unread Dot
  const dockRoomBtn = document.getElementById('dock-room-btn');
  const roomDrawer = document.getElementById('room-drawer');
  const closeRoomDrawerBtn = document.getElementById('btn-close-room-drawer');
  const roomUnreadDot = document.getElementById('room-unread-dot');
  const roomChatMessagesEl = document.getElementById('room-chat-messages');
  const roomChatInput = document.getElementById('room-chat-input');
  const sendRoomChatBtn = document.getElementById('btn-send-room-chat');
  let unsubscribeRoomChat = null;
  let lastSeenMessageCount = 0;

  function cleanupRoomChat() {
    if (unsubscribeRoomChat) {
      unsubscribeRoomChat();
      unsubscribeRoomChat = null;
    }
    lastSeenMessageCount = 0;
    if (roomUnreadDot) roomUnreadDot.classList.add('hidden');
    if (roomChatMessagesEl) {
      roomChatMessagesEl.innerHTML = `<div class="empty-state"><div class="empty-wave-cat" aria-hidden="true">${window.iconSvg ? window.iconSvg('message-square', 'li-icon-lg') : ''}</div><p>Your study room is quiet. Invite a friend!</p></div>`;
    }
  }

  function isRoomDrawerClosed() {
    if (!roomDrawer) return true;
    if (window.innerWidth <= 768) {
      return !roomDrawer.classList.contains('open') || roomDrawer.classList.contains('hidden');
    }
    return roomDrawer.classList.contains('hidden');
  }

  function setRoomDrawerOpen(open) {
    if (!roomDrawer) return;
    if (window.innerWidth <= 768) {
      roomDrawer.classList.remove('hidden');
      roomDrawer.classList.toggle('open', open);
    } else {
      roomDrawer.classList.remove('open');
      roomDrawer.classList.toggle('hidden', !open);
    }
    if (open && roomUnreadDot) {
      roomUnreadDot.classList.add('hidden');
      if (roomChatMessagesEl) roomChatMessagesEl.scrollTop = roomChatMessagesEl.scrollHeight;
    }
  }

  function renderRoomChatMessages(messages) {
    if (!roomChatMessagesEl) return;
    const isDrawerClosed = isRoomDrawerClosed();
    if (isDrawerClosed && messages.length > lastSeenMessageCount && lastSeenMessageCount > 0) {
      if (roomUnreadDot) roomUnreadDot.classList.remove('hidden');
    } else if (!isDrawerClosed) {
      lastSeenMessageCount = messages.length;
      if (roomUnreadDot) roomUnreadDot.classList.add('hidden');
    }
    if (lastSeenMessageCount === 0 && messages.length > 0 && isDrawerClosed) {
      // Mark initial load count so only new incoming messages trigger the unread dot
      lastSeenMessageCount = messages.length;
    }

    if (!messages.length) {
      roomChatMessagesEl.innerHTML = `<div class="empty-state"><div class="empty-wave-cat" aria-hidden="true">${window.iconSvg ? window.iconSvg('message-square', 'li-icon-lg') : ''}</div><p>Your study room is quiet. Invite a friend!</p></div>`;
      return;
    }

    const myUid = window.FirebaseSync?.auth?.currentUser?.uid || window.Leaderboard?.currentUser?.uid || '';
    const myName = (displayNameInput && displayNameInput.value.trim()) || 'Scholar';

    roomChatMessagesEl.innerHTML = '';
    messages.forEach((m) => {
      const isSelf = (myUid && m.uid === myUid) || (!m.uid && m.senderName === myName);
      const div = document.createElement('div');
      div.className = `chat-msg-item ${isSelf ? 'is-self' : ''}`;
      const authorName = m.senderName || 'Scholar';
      const initial = authorName.slice(0, 1).toUpperCase();
      const timeStr = m.clientTs ? new Date(m.clientTs).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : '';
      div.innerHTML = `
        <div class="chat-msg-meta">
          <span class="chat-msg-author">
            <span class="chat-msg-avatar">${escapeHtml(initial)}</span>
            <span>${escapeHtml(isSelf ? 'You' : authorName)}</span>
          </span>
          <span>${escapeHtml(timeStr)}</span>
        </div>
        <div>${escapeHtml(m.text)}</div>
      `;
      roomChatMessagesEl.appendChild(div);
    });
    roomChatMessagesEl.scrollTop = roomChatMessagesEl.scrollHeight;
  }

  function subscribeRoomChat(roomId) {
    cleanupRoomChat();
    if (window.FirebaseSync && window.FirebaseSync.listenToRoomMessages) {
      unsubscribeRoomChat = window.FirebaseSync.listenToRoomMessages(roomId, renderRoomChatMessages);
    }
  }

  const recentChatTimestamps = [];
  async function sendChatText(text) {
    const clean = String(text || '').trim().slice(0, 200);
    const roomId = window.WebRTCRoom && window.WebRTCRoom.roomId;
    if (!clean || !roomId || !window.FirebaseSync?.sendRoomMessage) return;

    // Anti-distraction chat nudge if chatting too much during an active Focus timer
    if (window.StudyTimer && window.StudyTimer.isRunning && String(window.StudyTimer.mode).toUpperCase() === 'FOCUS') {
      const now = Date.now();
      recentChatTimestamps.push(now);
      while (recentChatTimestamps.length && now - recentChatTimestamps[0] > 60000) {
        recentChatTimestamps.shift();
      }
      if (recentChatTimestamps.length >= 5) {
        recentChatTimestamps.length = 0;
        showToast('🎯 Focus on your studies right now. Don\'t chat that much.', 4500);
      }
    }

    try {
      await window.FirebaseSync.sendRoomMessage(roomId, clean, (displayNameInput && displayNameInput.value) || 'Scholar');
    } catch (err) {
      showToast('❌ Failed to send message: ' + (err.message || 'Check connection'));
    }
  }

  if (dockRoomBtn && roomDrawer) {
    dockRoomBtn.addEventListener('click', () => {
      setRoomDrawerOpen(isRoomDrawerClosed());
    });
  }
  if (closeRoomDrawerBtn && roomDrawer) {
    closeRoomDrawerBtn.addEventListener('click', () => setRoomDrawerOpen(false));
  }

  // Mobile Touch Gestures:
  // 1) Swipe-down to dismiss bottom sheet drawers (<= 768px)
  document.querySelectorAll('.side-drawer').forEach((drawer) => {
    let startY = 0;
    let startX = 0;
    let tracking = false;
    let currentDy = 0;

    drawer.addEventListener('touchstart', (e) => {
      if (window.innerWidth > 768 || e.touches.length !== 1) return;
      const inHandleOrHeader = !!e.target.closest('.drawer-drag-handle, .drawer-header');
      const body = e.target.closest('.drawer-body');
      const atScrollTop = !body || body.scrollTop <= 2;
      if (!inHandleOrHeader && !atScrollTop) return;
      startY = e.touches[0].clientY;
      startX = e.touches[0].clientX;
      currentDy = 0;
      tracking = true;
    }, { passive: true });

    drawer.addEventListener('touchmove', (e) => {
      if (!tracking || e.touches.length !== 1) return;
      const dy = e.touches[0].clientY - startY;
      const dx = Math.abs(e.touches[0].clientX - startX);
      if (dy > 12 && dy > dx * 1.2) {
        currentDy = dy;
        if (e.target.closest('.drawer-drag-handle, .drawer-header')) {
          drawer.style.transition = 'none';
          drawer.style.transform = `translateY(${Math.min(dy, 260)}px)`;
        }
      }
    }, { passive: true });

    const finishDrawerSwipe = () => {
      if (!tracking) return;
      tracking = false;
      drawer.style.transition = '';
      drawer.style.transform = '';
      if (currentDy > 80) {
        if (drawer.id === 'room-drawer') setRoomDrawerOpen(false);
        else drawer.classList.add('hidden');
      }
      currentDy = 0;
    };
    drawer.addEventListener('touchend', finishDrawerSwipe, { passive: true });
    drawer.addEventListener('touchcancel', finishDrawerSwipe, { passive: true });
  });

  // 2) Swipe left/right in Brain Gym to switch games
  const brainTabEl = document.getElementById('room-tab-brain');
  if (brainTabEl) {
    let bgStartX = 0;
    let bgStartY = 0;
    brainTabEl.addEventListener('touchstart', (e) => {
      if (e.touches.length !== 1 || e.target.closest('.ws-grid')) {
        bgStartX = 0;
        return;
      }
      bgStartX = e.touches[0].clientX;
      bgStartY = e.touches[0].clientY;
    }, { passive: true });
    brainTabEl.addEventListener('touchend', (e) => {
      if (!bgStartX || !e.changedTouches.length) return;
      const dx = e.changedTouches[0].clientX - bgStartX;
      const dy = e.changedTouches[0].clientY - bgStartY;
      bgStartX = 0;
      if (Math.abs(dx) < 65 || Math.abs(dx) < Math.abs(dy) * 1.6) return;
      const chips = Array.from(brainTabEl.querySelectorAll('.brain-game-chip'));
      if (!chips.length) return;
      const curIdx = Math.max(0, chips.findIndex((c) => c.classList.contains('active')));
      const nextIdx = dx < 0 ? (curIdx + 1) % chips.length : (curIdx - 1 + chips.length) % chips.length;
      chips[nextIdx].click();
    }, { passive: true });
  }

  // 3) Pull-to-refresh on the public rooms list
  const publicRoomsListEl = document.getElementById('public-room-list');
  if (publicRoomsListEl && refreshRoomsBtn) {
    let ptrStartY = 0;
    let ptrPulling = false;
    publicRoomsListEl.addEventListener('touchstart', (e) => {
      if (e.touches.length !== 1 || publicRoomsListEl.scrollTop > 2) {
        ptrPulling = false;
        return;
      }
      ptrStartY = e.touches[0].clientY;
      ptrPulling = true;
    }, { passive: true });
    publicRoomsListEl.addEventListener('touchend', (e) => {
      if (!ptrPulling || !e.changedTouches.length) return;
      ptrPulling = false;
      const dy = e.changedTouches[0].clientY - ptrStartY;
      if (dy > 70 && publicRoomsListEl.scrollTop <= 2) {
        refreshRoomsBtn.click();
      }
    }, { passive: true });
  }

  document.querySelectorAll('.room-drawer-tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.room-drawer-tab-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      const tab = btn.getAttribute('data-roomtab');
      const chatTab = document.getElementById('room-tab-chat');
      const todoTab = document.getElementById('room-tab-todo');
      const duelTab = document.getElementById('room-tab-duel');
      const notesTab = document.getElementById('room-tab-notes');
      const brainTab = document.getElementById('room-tab-brain');
      if (chatTab) chatTab.classList.toggle('hidden', tab !== 'chat');
      if (todoTab) todoTab.classList.toggle('hidden', tab !== 'todo');
      if (duelTab) duelTab.classList.toggle('hidden', tab !== 'duel');
      if (notesTab) notesTab.classList.toggle('hidden', tab !== 'notes');
      if (brainTab) brainTab.classList.toggle('hidden', tab !== 'brain');
    });
  });

  if (sendRoomChatBtn && roomChatInput) {
    sendRoomChatBtn.addEventListener('click', () => {
      const txt = roomChatInput.value;
      roomChatInput.value = '';
      sendChatText(txt);
    });
    roomChatInput.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        const txt = roomChatInput.value;
        roomChatInput.value = '';
        sendChatText(txt);
      }
    });
  }

  document.querySelectorAll('.chat-chip-btn').forEach(chip => {
    chip.addEventListener('click', () => {
      const msg = chip.getAttribute('data-msg');
      if (msg) sendChatText(msg);
    });
  });

  const clearDoneTodosBtn = document.getElementById('btn-clear-done-todos');
  if (clearDoneTodosBtn) {
    clearDoneTodosBtn.addEventListener('click', () => {
      sessionTodos = sessionTodos.filter(t => !t.done);
      saveTodos();
      renderTodos();
    });
  }

  if (addTodoBtn) {
    addTodoBtn.addEventListener('click', addTodoItem);
  }

  if (todoInput) {
    todoInput.addEventListener('keydown', (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        addTodoItem();
      }
    });
  }
  renderTodos();

  // 17. Coin Shop & Study Pets Modal
  const openShopBtn = document.getElementById('btn-open-shop');
  const closeShopBtn = document.getElementById('btn-close-shop');
  const shopBackdrop = document.getElementById('coin-shop-backdrop');
  const shopModal = document.getElementById('coin-shop-modal');
  const shopUserCoins = document.getElementById('shop-user-coins');

  function updateShopUI() {
    // Ensure Leaderboard is ready with safe defaults
    if (!window.Leaderboard) return;
    const cu = window.Leaderboard.currentUser;
    if (!cu) return;

    // Guarantee inventory has correct defaults
    if (!cu.inventory) cu.inventory = { pets: ['cat'], frames: [], themes: ['obsidian', 'paper'] };
    if (!cu.inventory.pets) cu.inventory.pets = ['cat'];
    if (!cu.inventory.themes) cu.inventory.themes = ['obsidian', 'paper'];
    // Normalize legacy aliases in inventory
    const themeAliases = {
      dark: 'obsidian', vibrant: 'paper', 'midnight-rain': 'midnight',
      'warm-lamp': 'desklamp', 'matcha-zen': 'matcha', 'cyber-glass': 'cyber',
      'nordic-frost': 'nord', 'crimson-night': 'amoled'
    };
    cu.inventory.themes = Array.from(new Set(cu.inventory.themes.map((t) => themeAliases[t] || t)));
    if (cu.inventory.pets.includes('bonsai') && !cu.inventory.pets.includes('panda')) {
      cu.inventory.pets.push('panda');
    }
    if (!cu.equippedPet) cu.equippedPet = cu.activePet || 'cat';
    if (cu.equippedPet === 'bonsai') cu.equippedPet = 'panda';
    const rawTheme = cu.equippedTheme || localStorage.getItem('lockedin_theme') || 'obsidian';
    cu.equippedTheme = themeAliases[rawTheme] || rawTheme;
    if (!cu.inventory.pets.includes('cat')) cu.inventory.pets.push('cat');
    if (!cu.inventory.themes.includes('obsidian')) cu.inventory.themes.push('obsidian');
    if (!cu.inventory.themes.includes('paper')) cu.inventory.themes.push('paper');

    if (shopUserCoins) {
      shopUserCoins.innerHTML = `${window.iconSvg ? window.iconSvg('coins') : ''} ${cu.coins || 0} Coins`;
    }
    const inv = cu.inventory;
    const activePet = cu.equippedPet || cu.activePet;
    const activeTheme = cu.equippedTheme;

    const setCardCostBadge = (card, owned) => {
      const costEl = card.querySelector('.shop-cost');
      if (!costEl) return;
      if (owned) {
        costEl.innerHTML = `<span class="shop-owned-badge">${window.iconSvg ? window.iconSvg('check') : '✓'} Owned</span>`;
      } else {
        const cost = parseInt(card.dataset.cost || '0', 10);
        costEl.innerHTML = cost > 0
          ? `${window.iconSvg ? window.iconSvg('coins') : ''} ${cost}c`
          : 'Free';
      }
    };

    // Update Pet Evolution Banner & SVG previews (5 Living Desk Pets)
    const evoBanner = document.getElementById('shop-pet-evolution-banner');
    if (evoBanner && window.StudyPets?.getPetEvolution) {
      const activeEvo = window.StudyPets.getPetEvolution(activePet);
      const hrs = (activeEvo.mins / 60).toFixed(1);
      const nextLabel = activeEvo.tier >= 3
        ? 'Max Evolution Reached (Golden Aura + Headphones)'
        : `${activeEvo.mins} / ${activeEvo.nextMins}m to Lvl ${activeEvo.tier + 1}`;
      evoBanner.innerHTML = `
        <div class="shop-pet-evo-top">
          <strong>${window.StudyPets.PET_META[activePet]?.name || 'Study Pet'} • ${activeEvo.badge}</strong>
          <span style="font-family:var(--font-mono); font-size:0.74rem; color:var(--text-muted);">${hrs}h focused</span>
        </div>
        <div class="todo-progress-track" style="margin:6px 0 4px; height:6px;">
          <div class="todo-progress-fill" style="width:${activeEvo.progressPct}%;"></div>
        </div>
        <div style="font-size:0.72rem; color:var(--text-muted);">${nextLabel}</div>
      `;
    }

    document.querySelectorAll('#shop-tab-pets .shop-card').forEach(card => {
      const id = card.dataset.item;
      const previewEl = card.querySelector('.shop-pet-preview');
      const cardEvo = window.StudyPets?.getPetEvolution ? window.StudyPets.getPetEvolution(id) : { tier: 1 };
      if (previewEl && window.StudyPets?.getPetSvg) {
        previewEl.innerHTML = window.StudyPets.getPetSvg(id, { size: 68, tier: cardEvo.tier });
      }
      const btn = card.querySelector('.shop-action-btn');
      if (!btn) return;
      const isEquipped = id === activePet;
      const isOwned = Boolean(inv.pets && inv.pets.includes(id));
      setCardCostBadge(card, isOwned);
      if (isEquipped) {
        btn.className = 'shop-action-btn equipped-btn';
        btn.textContent = 'Equipped ✓';
        btn.onclick = null;
      } else if (isOwned) {
        btn.className = 'shop-action-btn equip-btn';
        btn.textContent = 'Equip';
        btn.onclick = () => {
          window.Leaderboard.setActivePet(id);
          window.StudyPets?.renderDeskPet?.();
          updateShopUI();
          showToast(`Equipped pet: ${card.querySelector('h4').textContent}`);
        };
      } else {
        btn.className = 'shop-action-btn buy-btn';
        btn.textContent = 'Buy';
        btn.onclick = () => {
          const cost = parseInt(card.dataset.cost, 10);
          if (window.Leaderboard.buyItem('pets', id, cost)) {
            window.Leaderboard.setActivePet(id);
            window.StudyPets?.renderDeskPet?.();
            updateShopUI();
            showToast(`Unlocked & equipped: ${card.querySelector('h4').textContent}!`);
          } else {
            showToast('Not enough coins! Earn +1 coin/min during focus.');
          }
        };
      }
    });

    // Update Theme buttons (8 Atmospheric Themes)
    document.querySelectorAll('#shop-tab-themes .shop-card').forEach(card => {
      const id = card.dataset.item;
      const btn = card.querySelector('.shop-action-btn');
      if (!btn) return;
      const isEquipped = id === activeTheme;
      const isOwned = Boolean(inv.themes && inv.themes.includes(id));
      setCardCostBadge(card, isOwned);
      if (isEquipped) {
        btn.className = 'shop-action-btn equipped-btn';
        btn.textContent = 'Equipped ✓';
        btn.onclick = null;
      } else if (isOwned) {
        btn.className = 'shop-action-btn equip-btn';
        btn.textContent = 'Equip';
        btn.onclick = () => {
          window.Leaderboard.setActiveTheme(id);
          updateShopUI();
          showToast(`Applied theme: ${card.querySelector('h4').textContent}`);
        };
      } else {
        btn.className = 'shop-action-btn buy-btn';
        btn.textContent = 'Buy';
        btn.onclick = () => {
          const cost = parseInt(card.dataset.cost, 10);
          if (window.Leaderboard.buyItem('themes', id, cost)) {
            window.Leaderboard.setActiveTheme(id);
            updateShopUI();
            showToast(`Unlocked & applied: ${card.querySelector('h4').textContent}!`);
          } else {
            showToast('Not enough coins! Earn +1 coin/min during focus.');
          }
        };
      }
    });

    // Update Special / Frame buttons
    document.querySelectorAll('#shop-tab-special .shop-card[data-item]').forEach(card => {
      const id = card.dataset.item;
      const type = card.dataset.type || 'frames';
      const btn = card.querySelector('.shop-action-btn');
      if (!btn) return;
      const isOwned = Boolean(inv[type] && inv[type].includes(id));
      setCardCostBadge(card, isOwned);
      if (isOwned) {
        btn.className = 'shop-action-btn equipped-btn';
        btn.textContent = 'Owned ✓';
        btn.onclick = null;
      } else {
        btn.className = 'shop-action-btn buy-btn';
        btn.textContent = 'Buy';
        btn.onclick = () => {
          const cost = parseInt(card.dataset.cost, 10);
          if (window.Leaderboard.buyItem(type, id, cost)) {
            updateShopUI();
            showToast(`Unlocked: ${card.querySelector('h4').textContent}!`);
          } else {
            showToast('Not enough coins!');
          }
        };
      }
    });

    // Daily Sign-In Bonus state
    const dailyBtn = document.getElementById('btn-claim-daily-bonus');
    if (dailyBtn) {
      const todayKey = new Date().toISOString().split('T')[0];
      const claimedToday = localStorage.getItem('lockedin_last_daily_claim') === todayKey;
      dailyBtn.disabled = claimedToday;
      dailyBtn.innerHTML = claimedToday ? `${window.iconSvg ? window.iconSvg('check') : ''} Claimed Today` : `Claim +25 ${window.iconSvg ? window.iconSvg('coins') : 'Coins'}`;
      dailyBtn.style.opacity = claimedToday ? '0.6' : '1';
    }
  }

  const claimDailyBtn = document.getElementById('btn-claim-daily-bonus');
  if (claimDailyBtn) {
    claimDailyBtn.addEventListener('click', () => {
      const todayKey = new Date().toISOString().split('T')[0];
      if (localStorage.getItem('lockedin_last_daily_claim') === todayKey) return;
      localStorage.setItem('lockedin_last_daily_claim', todayKey);
      if (window.Leaderboard && window.Leaderboard.currentUser) {
        window.Leaderboard.currentUser.coins = (window.Leaderboard.currentUser.coins || 0) + 25;
        window.Leaderboard.saveCurrentUser();
        window.Leaderboard.renderHUD();
      }
      updateShopUI();
      showToast('🎁 +25 Coins Daily Sign-In Bonus claimed!');
    });
  }

  const refreshStoreBtn = document.getElementById('btn-refresh-store');
  if (refreshStoreBtn) {
    refreshStoreBtn.addEventListener('click', () => {
      if (window.Leaderboard) {
        window.Leaderboard.renderHUD();
      }
      updateShopUI();
      showToast('🔄 Store refreshed!');
    });
  }

  if (openShopBtn && shopModal) {
    openShopBtn.addEventListener('click', () => {
      updateShopUI();
      shopModal.classList.remove('hidden');
    });
  }
  const openThemesBtn = document.getElementById('btn-open-themes');
  if (openThemesBtn && shopModal) {
    openThemesBtn.addEventListener('click', () => {
      updateShopUI();
      document.querySelector('.shop-tab-btn[data-tab="themes"]')?.click();
      shopModal.classList.remove('hidden');
    });
  }
  if (closeShopBtn && shopModal) closeShopBtn.addEventListener('click', () => shopModal.classList.add('hidden'));
  if (shopBackdrop && shopModal) shopBackdrop.addEventListener('click', () => shopModal.classList.add('hidden'));

  document.querySelectorAll('.shop-tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.shop-tab-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      const target = btn.dataset.tab;
      document.querySelectorAll('.shop-tab-content').forEach(c => c.classList.add('hidden'));
      const activeContent = document.getElementById(`shop-tab-${target}`);
      if (activeContent) activeContent.classList.remove('hidden');
    });
  });

  // 18. Peer Doubt Board & BYOK Gemini AI Tutor
  const openDoubtsBtn = document.getElementById('btn-open-doubts');
  const closeDoubtsBtn = document.getElementById('btn-close-doubts');
  const doubtsDrawer = document.getElementById('doubt-board-drawer');
  const submitDoubtBtn = document.getElementById('btn-submit-doubt');
  const doubtSubjectInput = document.getElementById('doubt-subject-input');
  const doubtQuestionInput = document.getElementById('doubt-question-input');
  const doubtImageFile = document.getElementById('doubt-image-file');
  const doubtImageFilename = document.getElementById('doubt-image-filename');
  const doubtImagePreviewBox = document.getElementById('doubt-image-preview-box');
  const doubtImagePreview = document.getElementById('doubt-image-preview');
  const doubtsListEl = document.getElementById('doubts-list');

  let activeDoubtFilter = 'all';
  let cachedDoubts = [];
  let compressedDoubtImage = '';

  // Client-side Canvas Image Compression (<90KB, maxWidth 800px)
  function compressImageClient(file, maxWidth = 800, quality = 0.65) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onerror = reject;
      reader.onload = (e) => {
        const img = new Image();
        img.onerror = reject;
        img.onload = () => {
          const canvas = document.createElement('canvas');
          let width = img.width;
          let height = img.height;
          if (width > maxWidth) {
            height = Math.round((height * maxWidth) / width);
            width = maxWidth;
          }
          canvas.width = width;
          canvas.height = height;
          const ctx = canvas.getContext('2d');
          ctx.drawImage(img, 0, 0, width, height);
          const dataUrl = canvas.toDataURL('image/jpeg', quality);
          resolve(dataUrl);
        };
        img.src = e.target.result;
      };
      reader.readAsDataURL(file);
    });
  }

  if (doubtImageFile) {
    doubtImageFile.addEventListener('change', async (e) => {
      const file = e.target.files[0];
      if (!file) return;
      if (doubtImageFilename) doubtImageFilename.textContent = file.name;
      try {
        compressedDoubtImage = await compressImageClient(file);
        if (doubtImagePreview && doubtImagePreviewBox) {
          doubtImagePreview.src = compressedDoubtImage;
          doubtImagePreviewBox.classList.remove('hidden');
        }
      } catch (err) {
        console.warn('[Doubt] Image compression error:', err);
      }
    });
  }

  if (openDoubtsBtn && doubtsDrawer) {
    openDoubtsBtn.addEventListener('click', () => {
      doubtsDrawer.classList.remove('hidden');
    });
  }
  if (closeDoubtsBtn && doubtsDrawer) {
    closeDoubtsBtn.addEventListener('click', () => {
      doubtsDrawer.classList.add('hidden');
    });
  }

  // Switch between Peer Doubts and AI Tutor tabs
  document.querySelectorAll('.doubt-tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.doubt-tab-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      const tab = btn.dataset.tab;
      document.querySelectorAll('.doubt-tab-view').forEach(v => v.classList.add('hidden'));
      const activeView = document.getElementById(`doubt-tab-${tab}`);
      if (activeView) activeView.classList.remove('hidden');
    });
  });

  // Filter doubts (All | Open | Resolved)
  document.querySelectorAll('.doubt-filter-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.doubt-filter-btn').forEach(b => b.classList.remove('active'));
      btn.classList.add('active');
      activeDoubtFilter = btn.dataset.filter;
      renderDoubtCards(cachedDoubts);
    });
  });

  const HIDDEN_DOUBTS_KEY = 'lockedin_hidden_doubts_v1';
  const MUTED_AUTHORS_KEY = 'lockedin_muted_authors_v1';

  function readLocalIdSet(key) {
    try {
      const parsed = JSON.parse(localStorage.getItem(key) || '[]');
      return new Set(Array.isArray(parsed) ? parsed : []);
    } catch (e) {
      return new Set();
    }
  }

  function addLocalIdToSet(key, id) {
    if (!id) return;
    const set = readLocalIdSet(key);
    set.add(String(id));
    try { localStorage.setItem(key, JSON.stringify([...set].slice(-200))); } catch (e) {}
  }

  function renderDoubtCards(doubts) {
    cachedDoubts = doubts || [];
    if (!doubtsListEl) return;
    doubtsListEl.innerHTML = '';

    const hiddenDoubts = readLocalIdSet(HIDDEN_DOUBTS_KEY);
    const mutedAuthors = readLocalIdSet(MUTED_AUTHORS_KEY);
    const myUid = window.FirebaseSync?.currentUser?.uid || '';

    let filtered = cachedDoubts.filter(
      (d) => !hiddenDoubts.has(d.doubtId) && !mutedAuthors.has(d.authorUid)
    );
    if (activeDoubtFilter === 'open') {
      filtered = filtered.filter(d => d.status === 'OPEN');
    } else if (activeDoubtFilter === 'resolved') {
      filtered = filtered.filter(d => d.status === 'RESOLVED');
    } else if (activeDoubtFilter === 'mine') {
      filtered = myUid ? filtered.filter(d => d.authorUid === myUid) : [];
    }

    if (filtered.length === 0) {
      const emptyMsg = activeDoubtFilter === 'mine' && !myUid
        ? 'Sign in or post a doubt to see your questions here.'
        : 'No doubts matching current filter. Post one above!';
      doubtsListEl.innerHTML = `<div class="empty-state">${emptyMsg}</div>`;
      return;
    }

    filtered.forEach(d => {
      const card = document.createElement('div');
      card.className = 'doubt-card';
      const isOpen = d.status === 'OPEN';
      card.innerHTML = `
        <div class="doubt-card-top">
          <span class="doubt-subject-badge">${escapeHtml(d.subject || 'Study Question')}</span>
          <span class="${isOpen ? 'doubt-status-open' : 'doubt-status-resolved'}">
            ${isOpen ? '⏳ Open (20 🪙 Bounty)' : '✅ Solved'}
          </span>
        </div>
        <div class="doubt-card-text">${escapeHtml(d.questionText || '')}</div>
        <div class="doubt-card-footer">
          <span>By ${escapeHtml(d.authorCallSign || 'Scholar')}</span>
          <span style="color:var(--apple-blue); font-weight:600;">View & Solve ➔</span>
        </div>
      `;
      card.addEventListener('click', () => openDoubtDetail(d));
      doubtsListEl.appendChild(card);
    });
  }

  // Real-time listener for doubts
  if (window.FirebaseSync) {
    window.FirebaseSync.listenToDoubts(
      (doubts) => renderDoubtCards(doubts),
      (errCode) => {
        if (!doubtsListEl) return;
        const msg = errCode === 'auth/unauthenticated'
          ? 'Community Doubts require an internet connection & Firebase session. Your AI Tutor and Flashcards work offline.'
          : errCode === 'permission-denied'
            ? 'Community Doubts access denied by Firestore rules.'
            : 'Could not load Community Doubts right now (offline or network error).';
        doubtsListEl.innerHTML = `<div class="empty-state">${escapeHtml(msg)}</div>`;
      }
    );
  }

  // Post doubt
  if (submitDoubtBtn) {
    submitDoubtBtn.addEventListener('click', async () => {
      const subject = (doubtSubjectInput ? doubtSubjectInput.value : '').trim();
      const questionText = (doubtQuestionInput ? doubtQuestionInput.value : '').trim();
      if (!questionText) {
        showToast('⚠️ Please write your question or doubt first.');
        return;
      }

      if (window.Leaderboard && (window.Leaderboard.currentUser?.coins || 0) < 20) {
        showToast('⚠️ Posting a community doubt costs 20 Coins. Finish a focus block to earn coins!');
        return;
      }

      submitDoubtBtn.disabled = true;
      submitDoubtBtn.textContent = 'Posting...';

      try {
        await window.FirebaseSync.createDoubt({
          subject: subject || 'General Doubt',
          questionText: questionText,
          imageUrl: compressedDoubtImage || '',
          bountyCoins: 20
        });
        if (window.Leaderboard) {
          window.Leaderboard.spendCoins(20);
        }

        showToast('✅ Doubt posted with 20 coin bounty!');
        if (doubtSubjectInput) doubtSubjectInput.value = '';
        if (doubtQuestionInput) doubtQuestionInput.value = '';
        if (doubtImageFilename) doubtImageFilename.textContent = '';
        if (doubtImagePreviewBox) doubtImagePreviewBox.classList.add('hidden');
        compressedDoubtImage = '';
      } catch (err) {
        console.warn('[Doubt] Create failed:', err?.code || 'unknown');
        showToast('⚠️ Could not post doubt (offline or permission denied). Your 20 coins were not deducted.');
      } finally {
        submitDoubtBtn.disabled = false;
        submitDoubtBtn.innerHTML = `Post Doubt (20 ${window.iconSvg ? window.iconSvg('coins') : 'Coins'})`;
      }
    });
  }

  // Doubt Detail Modal & Solution Answering
  const doubtDetailModal = document.getElementById('doubt-detail-modal');
  const closeDoubtDetailBtn = document.getElementById('btn-close-doubt-detail');
  const doubtDetailBackdrop = document.getElementById('doubt-detail-backdrop');
  const doubtDetailSubject = document.getElementById('doubt-detail-subject');
  const doubtDetailAuthor = document.getElementById('doubt-detail-author');
  const doubtDetailQuestion = document.getElementById('doubt-detail-question');
  const doubtDetailImageBox = document.getElementById('doubt-detail-image-box');
  const doubtDetailImage = document.getElementById('doubt-detail-image');
  const doubtAnswersList = document.getElementById('doubt-answers-list');
  const doubtAnswerInput = document.getElementById('doubt-answer-input');
  const submitAnswerBtn = document.getElementById('btn-submit-answer');

  let currentActiveDoubt = null;
  let unsubscribeAnswers = null;

  function openDoubtDetail(doubt) {
    currentActiveDoubt = doubt;
    if (doubtDetailSubject) doubtDetailSubject.textContent = doubt.subject || 'Doubt Details';
    if (doubtDetailAuthor) {
      doubtDetailAuthor.textContent = `Asked by ${doubt.authorCallSign || 'Scholar'} • Status: ${doubt.status} • Public board`;
    }
    if (doubtDetailQuestion) doubtDetailQuestion.textContent = doubt.questionText || '';

    const myUid = window.FirebaseSync?.currentUser?.uid || '';
    let safetyRow = document.getElementById('doubt-safety-controls');
    if (!safetyRow && doubtDetailQuestion?.parentNode) {
      safetyRow = document.createElement('div');
      safetyRow.id = 'doubt-safety-controls';
      safetyRow.style.cssText = 'display:flex; gap:8px; flex-wrap:wrap; margin:8px 0;';
      doubtDetailQuestion.insertAdjacentElement('afterend', safetyRow);
    }
    if (safetyRow) {
      safetyRow.innerHTML = '';
      if (!myUid || doubt.authorUid !== myUid) {
        const hideBtn = document.createElement('button');
        hideBtn.type = 'button';
        hideBtn.className = 'mod-btn';
        hideBtn.style.cssText = 'padding:4px 10px; font-size:0.74rem;';
        hideBtn.textContent = 'Hide & Report';
        hideBtn.addEventListener('click', () => {
          addLocalIdToSet(HIDDEN_DOUBTS_KEY, doubt.doubtId);
          if (unsubscribeAnswers) unsubscribeAnswers();
          doubtDetailModal?.classList.add('hidden');
          renderDoubtCards(cachedDoubts);
          showToast('Doubt hidden from your feed.');
        });

        const muteBtn = document.createElement('button');
        muteBtn.type = 'button';
        muteBtn.className = 'mod-btn';
        muteBtn.style.cssText = 'padding:4px 10px; font-size:0.74rem;';
        muteBtn.textContent = 'Mute Author';
        muteBtn.addEventListener('click', () => {
          addLocalIdToSet(MUTED_AUTHORS_KEY, doubt.authorUid);
          if (unsubscribeAnswers) unsubscribeAnswers();
          doubtDetailModal?.classList.add('hidden');
          renderDoubtCards(cachedDoubts);
          showToast('Author muted locally.');
        });
        safetyRow.appendChild(hideBtn);
        safetyRow.appendChild(muteBtn);
      }
    }

    if (doubt.imageUrl && doubtDetailImageBox && doubtDetailImage) {
      doubtDetailImage.src = doubt.imageUrl;
      doubtDetailImageBox.classList.remove('hidden');
    } else if (doubtDetailImageBox) {
      doubtDetailImageBox.classList.add('hidden');
    }

    if (unsubscribeAnswers) unsubscribeAnswers();
    if (doubtAnswersList) {
      doubtAnswersList.innerHTML = '<div class="empty-state">Loading answers…</div>';
    }
    if (window.FirebaseSync) {
      unsubscribeAnswers = window.FirebaseSync.listenToDoubtAnswers(
        doubt.doubtId,
        (answers) => renderDoubtAnswers(answers, doubt),
        () => {
          if (doubtAnswersList) {
            doubtAnswersList.innerHTML = '<div class="empty-state">Could not load answers (offline or permission denied).</div>';
          }
        }
      );
    }

    if (doubtDetailModal) doubtDetailModal.classList.remove('hidden');
  }

  function renderDoubtAnswers(answers, doubt) {
    if (!doubtAnswersList) return;
    doubtAnswersList.innerHTML = '';
    const myUid = (window.FirebaseSync && window.FirebaseSync.currentUser) ? window.FirebaseSync.currentUser.uid : '';
    const isAuthor = (myUid && doubt.authorUid === myUid);

    if (!answers || answers.length === 0) {
      doubtAnswersList.innerHTML = '<div class="empty-state">No answers submitted yet. Provide a solution below!</div>';
      return;
    }

    answers.forEach(a => {
      const item = document.createElement('div');
      item.className = `doubt-answer-item ${a.isAccepted ? 'accepted' : ''}`;
      item.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:4px;">
          <strong style="font-size:0.8rem;">${escapeHtml(a.authorCallSign || 'Scholar')}</strong>
          ${a.isAccepted ? '<span class="doubt-status-resolved">✓ ACCEPTED SOLUTION (+50 🪙)</span>' : ''}
        </div>
        <div style="font-size:0.85rem; line-height:1.4; white-space:pre-wrap; margin-bottom:6px;">${escapeHtml(a.answerText || '')}</div>
        ${(isAuthor && !a.isAccepted && doubt.status !== 'RESOLVED') ? `
          <div style="display:flex; justify-content:flex-end;">
            <button type="button" class="btn-timer btn-play accept-btn" data-aid="${a.answerId}" data-suid="${a.authorUid}" style="padding:3px 10px; font-size:0.75rem;">Accept Solution ✓ (+50 🪙)</button>
          </div>
        ` : ''}
      `;

      const acceptBtn = item.querySelector('.accept-btn');
      if (acceptBtn) {
        acceptBtn.addEventListener('click', async () => {
          acceptBtn.disabled = true;
          acceptBtn.textContent = 'Accepting…';
          try {
            await window.FirebaseSync.acceptDoubtAnswer(doubt.doubtId, a.answerId, a.authorUid);
            if (window.Leaderboard) {
              window.Leaderboard.awardDoubtSolved(a.authorUid);
            }
            showToast('🎉 Solution accepted! Bounty awarded to solver.');
          } catch (err) {
            console.warn('[Doubt] Accept answer failed:', err?.code || 'unknown');
            acceptBtn.disabled = false;
            acceptBtn.textContent = 'Accept Solution ✓ (+50 🪙)';
            showToast('⚠️ Could not accept solution. Check connection and try again.');
          }
        });
      }
      doubtAnswersList.appendChild(item);
    });
  }

  if (submitAnswerBtn && doubtAnswerInput) {
    submitAnswerBtn.addEventListener('click', async () => {
      const text = doubtAnswerInput.value.trim();
      if (!text || !currentActiveDoubt) return;
      submitAnswerBtn.disabled = true;
      try {
        await window.FirebaseSync.addDoubtAnswer(currentActiveDoubt.doubtId, text);
        doubtAnswerInput.value = '';
        showToast('Solution submitted!');
      } catch (e) {
        showToast('⚠️ Could not submit answer.');
      } finally {
        submitAnswerBtn.disabled = false;
      }
    });
  }

  if (closeDoubtDetailBtn && doubtDetailModal) {
    closeDoubtDetailBtn.addEventListener('click', () => {
      if (unsubscribeAnswers) unsubscribeAnswers();
      doubtDetailModal.classList.add('hidden');
    });
  }
  if (doubtDetailBackdrop && doubtDetailModal) {
    doubtDetailBackdrop.addEventListener('click', () => {
      if (unsubscribeAnswers) unsubscribeAnswers();
      doubtDetailModal.classList.add('hidden');
    });
  }

  // 19. BYOK Gemini AI Tutor Integration
  const geminiKeyInput = document.getElementById('gemini-api-key-input');
  const saveGeminiKeyBtn = document.getElementById('btn-save-gemini-key');
  const geminiKeyStatus = document.getElementById('gemini-key-status');
  const askGeminiBtn = document.getElementById('btn-ask-gemini');
  const aiTutorQuestion = document.getElementById('ai-tutor-question');
  const aiTutorImageFile = document.getElementById('ai-tutor-image-file');
  const aiTutorImageFilename = document.getElementById('ai-tutor-image-filename');
  const aiTutorImagePreviewBox = document.getElementById('ai-tutor-image-preview-box');
  const aiTutorImagePreview = document.getElementById('ai-tutor-image-preview');
  const aiTutorResponseBox = document.getElementById('ai-tutor-response-box');
  const aiTutorOutput = document.getElementById('ai-tutor-output');
  const copyAiResponseBtn = document.getElementById('btn-copy-ai-response');
  const aiVoiceMicBtn = document.getElementById('btn-ai-voice-mic');
  const aiVoiceStatusEl = document.getElementById('ai-voice-status');
  const aiSpeakToggleBtn = document.getElementById('btn-ai-speak-toggle');
  const aiVoiceAutoSpeakEl = document.getElementById('ai-voice-autospeak');

  let compressedAiImage = '';
  let lastQueryTriggeredByVoice = false;
  let isVoiceListening = false;
  let speechRecognition = null;
  let preferredTutorVoice = null;

  function setAiVoiceStatus(msg) {
    if (!aiVoiceStatusEl) return;
    if (!msg) {
      aiVoiceStatusEl.textContent = '';
      aiVoiceStatusEl.classList.add('hidden');
    } else {
      aiVoiceStatusEl.textContent = msg;
      aiVoiceStatusEl.classList.remove('hidden');
    }
  }

  function pickTutorVoice() {
    if (typeof window === 'undefined' || !('speechSynthesis' in window)) return null;
    const voices = window.speechSynthesis.getVoices() || [];
    if (!voices.length) return null;
    return (
      voices.find((v) => /en[-_]IN/i.test(v.lang)) ||
      voices.find((v) => /india/i.test(v.name) && /^en/i.test(v.lang)) ||
      voices.find((v) => /^en/i.test(v.lang)) ||
      voices[0]
    );
  }

  function stopTutorSpeech() {
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      try { window.speechSynthesis.cancel(); } catch (e) {}
    }
    if (aiSpeakToggleBtn) aiSpeakToggleBtn.innerHTML = `${window.iconSvg ? window.iconSvg('volume-2') : ''} Listen`;
    if (!isVoiceListening) setAiVoiceStatus('');
  }

  function speakTutorReply(rawText) {
    if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
      showToast('🔊 Text-to-speech is not supported in this browser.');
      return;
    }
    const clean = String(rawText || '')
      .replace(/```[\s\S]*?```/g, ' code snippet ')
      .replace(/[*_`#>]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim()
      .slice(0, 2400);
    if (!clean) return;

    stopTutorSpeech();
    const utter = new SpeechSynthesisUtterance(clean);
    preferredTutorVoice = preferredTutorVoice || pickTutorVoice();
    if (preferredTutorVoice) {
      utter.voice = preferredTutorVoice;
      utter.lang = preferredTutorVoice.lang || 'en-IN';
    } else {
      utter.lang = 'en-IN';
    }
    utter.rate = 1.0;
    utter.pitch = 1.0;

    utter.onstart = () => {
      if (aiSpeakToggleBtn) aiSpeakToggleBtn.innerHTML = `${window.iconSvg ? window.iconSvg('square') : ''} Stop`;
      setAiVoiceStatus('🔊 Speaking reply...');
    };
    utter.onend = () => {
      if (aiSpeakToggleBtn) aiSpeakToggleBtn.innerHTML = `${window.iconSvg ? window.iconSvg('volume-2') : ''} Listen`;
      if (!isVoiceListening) setAiVoiceStatus('');
    };
    utter.onerror = () => {
      if (aiSpeakToggleBtn) aiSpeakToggleBtn.innerHTML = `${window.iconSvg ? window.iconSvg('volume-2') : ''} Listen`;
      if (!isVoiceListening) setAiVoiceStatus('');
    };

    try {
      window.speechSynthesis.speak(utter);
    } catch (e) {
      if (aiSpeakToggleBtn) aiSpeakToggleBtn.innerHTML = `${window.iconSvg ? window.iconSvg('volume-2') : ''} Listen`;
    }
  }

  if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
    preferredTutorVoice = pickTutorVoice();
    window.speechSynthesis.addEventListener?.('voiceschanged', () => {
      preferredTutorVoice = pickTutorVoice();
    });
  } else if (aiSpeakToggleBtn) {
    aiSpeakToggleBtn.disabled = true;
    aiSpeakToggleBtn.title = 'Text-to-speech not supported in this browser';
  }

  if (aiSpeakToggleBtn) {
    aiSpeakToggleBtn.addEventListener('click', () => {
      if (typeof window !== 'undefined' && 'speechSynthesis' in window && window.speechSynthesis.speaking) {
        stopTutorSpeech();
      } else {
        speakTutorReply(aiTutorOutput ? aiTutorOutput.textContent : '');
      }
    });
  }

  document.getElementById('btn-close-doubts')?.addEventListener('click', stopTutorSpeech);

  // Voice Input: Web Speech API (Push-to-Talk hold + Tap-to-Talk toggle fallback)
  const SpeechRecCtor = typeof window !== 'undefined' ? (window.SpeechRecognition || window.webkitSpeechRecognition) : null;
  if (aiVoiceMicBtn) {
    if (!SpeechRecCtor) {
      aiVoiceMicBtn.disabled = true;
      aiVoiceMicBtn.title = 'Voice input is not supported in this browser';
      aiVoiceMicBtn.textContent = '🎤 Unsupported';
    } else {
      let pressStartTs = 0;
      let holdMode = false;
      let suppressNextClick = false;
      let finalTranscript = '';

      const updateMicUI = (listening) => {
        isVoiceListening = listening;
        aiVoiceMicBtn.classList.toggle('is-listening', listening);
        aiVoiceMicBtn.setAttribute('aria-pressed', listening ? 'true' : 'false');
        aiVoiceMicBtn.innerHTML = listening ? `${window.iconSvg ? window.iconSvg('square') : ''} Listening...` : `${window.iconSvg ? window.iconSvg('mic') : ''} Speak`;
        if (listening) setAiVoiceStatus('🎤 Listening... speak your question');
        else if (!window.speechSynthesis?.speaking) setAiVoiceStatus('');
      };

      const startVoiceCapture = () => {
        if (isVoiceListening) return;
        stopTutorSpeech();
        finalTranscript = '';
        try {
          speechRecognition = new SpeechRecCtor();
          speechRecognition.lang = 'en-IN';
          speechRecognition.interimResults = true;
          speechRecognition.continuous = false;
          speechRecognition.maxAlternatives = 1;

          speechRecognition.onstart = () => updateMicUI(true);

          speechRecognition.onresult = (event) => {
            let interim = '';
            for (let i = event.resultIndex; i < event.results.length; i += 1) {
              const txt = event.results[i][0]?.transcript || '';
              if (event.results[i].isFinal) {
                finalTranscript += (finalTranscript ? ' ' : '') + txt.trim();
              } else {
                interim += txt;
              }
            }
            const combined = (finalTranscript + (interim ? ' ' + interim : '')).trim();
            if (aiTutorQuestion && combined) {
              aiTutorQuestion.value = combined;
            }
          };

          speechRecognition.onerror = (event) => {
            const errCode = event?.error || 'unknown';
            updateMicUI(false);
            if (errCode === 'not-allowed' || errCode === 'service-not-allowed') {
              showToast('🎤 Mic permission denied. Type your question or allow mic access.', 4000);
            } else if (errCode === 'audio-capture') {
              showToast('🎤 No microphone detected.', 3500);
            } else if (errCode === 'no-speech') {
              showToast('🎤 No speech detected. Tap Speak and try again.', 3000);
            }
          };

          speechRecognition.onend = () => {
            const spoken = (finalTranscript || (aiTutorQuestion ? aiTutorQuestion.value : '')).trim();
            const wasListening = isVoiceListening;
            updateMicUI(false);
            if (wasListening && finalTranscript.trim() && spoken) {
              if (!localStorage.getItem('lockedin_gemini_api_key')) {
                showToast('🎤 Transcribed! Save your Gemini API key above to ask.');
              } else if (askGeminiBtn && !askGeminiBtn.disabled) {
                lastQueryTriggeredByVoice = true;
                askGeminiBtn.click();
              }
            }
          };

          speechRecognition.start();
        } catch (err) {
          updateMicUI(false);
          showToast('🎤 Could not start voice input. Please type your question.');
        }
      };

      const stopVoiceCapture = () => {
        if (!isVoiceListening || !speechRecognition) return;
        try { speechRecognition.stop(); } catch (e) { updateMicUI(false); }
      };

      aiVoiceMicBtn.addEventListener('pointerdown', (e) => {
        if (e.button && e.button !== 0) return;
        pressStartTs = Date.now();
        holdMode = false;
        if (!isVoiceListening) {
          startVoiceCapture();
          holdMode = true;
        }
      });

      const endHold = () => {
        if (!holdMode) return;
        const heldMs = Date.now() - pressStartTs;
        holdMode = false;
        if (heldMs > 320) {
          suppressNextClick = true;
          stopVoiceCapture();
        }
      };

      aiVoiceMicBtn.addEventListener('pointerup', endHold);
      aiVoiceMicBtn.addEventListener('pointercancel', endHold);
      aiVoiceMicBtn.addEventListener('click', () => {
        if (suppressNextClick) {
          suppressNextClick = false;
          return;
        }
        if (isVoiceListening) stopVoiceCapture();
        else startVoiceCapture();
      });
    }
  }

  function checkGeminiKeyStatus() {
    const savedKey = localStorage.getItem('lockedin_gemini_api_key');
    const byokGuide = document.getElementById('byok-guide-details');
    if (savedKey && geminiKeyStatus) {
      geminiKeyStatus.textContent = '✓ Active';
      geminiKeyStatus.style.borderColor = 'rgba(16, 185, 129, 0.4)';
      geminiKeyStatus.style.color = '#10b981';
      if (geminiKeyInput) geminiKeyInput.value = savedKey;
      if (byokGuide) byokGuide.open = false;
    } else if (geminiKeyStatus) {
      geminiKeyStatus.textContent = 'Not Set';
      geminiKeyStatus.style.borderColor = 'rgba(239, 68, 68, 0.4)';
      geminiKeyStatus.style.color = 'var(--apple-red)';
      if (byokGuide) byokGuide.open = true;
    }
  }
  checkGeminiKeyStatus();

  document.getElementById('btn-byok-video-guide')?.addEventListener('click', () => {
    const msgEl = document.getElementById('byok-video-msg');
    if (BYOK_TUTORIAL_VIDEO_URL && /^https?:\/\//i.test(BYOK_TUTORIAL_VIDEO_URL)) {
      if (msgEl) msgEl.classList.add('hidden');
      window.open(BYOK_TUTORIAL_VIDEO_URL, '_blank', 'noopener,noreferrer');
    } else {
      const msg = 'Video walkthrough coming soon - use the 3 quick steps above!';
      if (msgEl) {
        msgEl.textContent = msg;
        msgEl.classList.remove('hidden');
      }
      showToast(msg, 3500);
    }
  });

  if (saveGeminiKeyBtn && geminiKeyInput) {
    saveGeminiKeyBtn.addEventListener('click', () => {
      const key = geminiKeyInput.value.trim();
      if (!key) {
        localStorage.removeItem('lockedin_gemini_api_key');
        showToast('Gemini key removed.');
      } else {
        localStorage.setItem('lockedin_gemini_api_key', key);
        showToast('Gemini key saved securely in browser storage! 🔑');
      }
      checkGeminiKeyStatus();
    });
  }

  if (aiTutorImageFile) {
    aiTutorImageFile.addEventListener('change', async (e) => {
      const file = e.target.files[0];
      if (!file) return;
      if (aiTutorImageFilename) aiTutorImageFilename.textContent = file.name;
      try {
        compressedAiImage = await compressImageClient(file, 800, 0.7);
        if (aiTutorImagePreview && aiTutorImagePreviewBox) {
          aiTutorImagePreview.src = compressedAiImage;
          aiTutorImagePreviewBox.classList.remove('hidden');
        }
      } catch (err) {
        console.warn('[AI Tutor] Image compression error:', err);
      }
    });
  }

  const cancelGeminiBtn = document.getElementById('btn-cancel-gemini');
  const aiTutorStatusEl = document.getElementById('ai-tutor-status');
  let activeAiAbortController = null;

  function setAiTutorState(label, tone = 'neutral') {
    if (!aiTutorStatusEl) return;
    if (!label) {
      aiTutorStatusEl.textContent = '';
      aiTutorStatusEl.classList.add('hidden');
      return;
    }
    aiTutorStatusEl.textContent = label;
    aiTutorStatusEl.classList.remove('hidden');
    if (tone === 'success') {
      aiTutorStatusEl.style.color = '#10b981';
      aiTutorStatusEl.style.background = 'rgba(16, 185, 129, 0.14)';
    } else if (tone === 'error') {
      aiTutorStatusEl.style.color = '#f87171';
      aiTutorStatusEl.style.background = 'rgba(239, 68, 68, 0.14)';
    } else {
      aiTutorStatusEl.style.color = 'var(--text-secondary)';
      aiTutorStatusEl.style.background = 'rgba(255, 255, 255, 0.08)';
    }
  }

  if (cancelGeminiBtn) {
    cancelGeminiBtn.addEventListener('click', () => {
      if (activeAiAbortController) {
        activeAiAbortController.abort();
        activeAiAbortController = null;
      }
    });
  }

  if (askGeminiBtn) {
    askGeminiBtn.addEventListener('click', async () => {
      const apiKey = localStorage.getItem('lockedin_gemini_api_key');
      if (!apiKey) {
        if (aiTutorResponseBox) aiTutorResponseBox.classList.remove('hidden');
        setAiTutorState('API key required', 'error');
        if (aiTutorOutput) aiTutorOutput.textContent = 'Add your Gemini API key above (Google AI Studio) to use AI Tutor.';
        showToast('⚠️ Please enter and save your Gemini API key above first.');
        return;
      }
      const question = (aiTutorQuestion ? aiTutorQuestion.value : '').trim();
      if (!question) {
        showToast('⚠️ Please enter a question or problem to explain.');
        return;
      }

      activeAiAbortController?.abort();
      activeAiAbortController = new AbortController();
      const signal = activeAiAbortController.signal;

      askGeminiBtn.disabled = true;
      askGeminiBtn.textContent = 'Thinking...';
      if (cancelGeminiBtn) cancelGeminiBtn.classList.remove('hidden');
      if (aiTutorResponseBox) aiTutorResponseBox.classList.remove('hidden');
      setAiTutorState('Generating…', 'neutral');
      if (aiTutorOutput) aiTutorOutput.textContent = 'Analyzing question and generating step-by-step solution...';

      try {
        const currentTopic = (sessionStorage.getItem('lockedin_jarvis_topic') || '').trim();
        const topicContext = currentTopic ? `Current study topic in this session: ${currentTopic}.\n` : '';
        const parts = [
          { text: `You are Jarvis, an encouraging academic study companion in LOCKED-IN. ${topicContext}Explain this concept or problem clearly, providing step-by-step reasoning, key formulas, and practical intuition:\n\n` + question }
        ];

        if (compressedAiImage) {
          const match = compressedAiImage.match(/^data:(image\/[a-zA-Z]+);base64,(.+)$/);
          if (match) {
            parts.push({
              inlineData: {
                mimeType: match[1],
                data: match[2]
              }
            });
          }
        }

        const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent?key=${encodeURIComponent(apiKey)}`;
        const res = await fetch(endpoint, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ contents: [{ parts }] }),
          signal
        });

        if (!res.ok) {
          const errData = await res.json().catch(() => ({}));
          const statusMsg = res.status === 401 || res.status === 403
            ? 'Invalid or unauthorized Gemini API key.'
            : res.status === 429
              ? 'Rate limit reached. Wait a moment and retry.'
              : (errData.error?.message || `HTTP ${res.status}`);
          throw new Error(statusMsg);
        }

        const data = await res.json();
        const reply = data.candidates?.[0]?.content?.parts?.[0]?.text || 'No response generated.';
        if (aiTutorOutput) {
          aiTutorOutput.textContent = reply;
        }
        setAiTutorState('Ready', 'success');
        const shouldAutoSpeak = lastQueryTriggeredByVoice && (!aiVoiceAutoSpeakEl || aiVoiceAutoSpeakEl.checked);
        lastQueryTriggeredByVoice = false;
        if (shouldAutoSpeak) {
          speakTutorReply(reply);
        }
        showToast('✓ Gemini Tutor explained the concept!');
      } catch (err) {
        lastQueryTriggeredByVoice = false;
        if (err?.name === 'AbortError') {
          setAiTutorState('Cancelled', 'neutral');
          if (aiTutorOutput) {
            aiTutorOutput.textContent = 'Request cancelled. Edit your question and ask again anytime.';
          }
          showToast('AI Tutor request cancelled.');
          return;
        }
        console.warn('[AI Tutor] Query error:', err?.message || 'unknown');
        setAiTutorState('Error', 'error');
        if (aiTutorOutput) {
          aiTutorOutput.textContent = `⚠️ ${err?.message || 'Could not reach Gemini API.'} Check your API key and network connection.`;
        }
      } finally {
        activeAiAbortController = null;
        if (cancelGeminiBtn) cancelGeminiBtn.classList.add('hidden');
        askGeminiBtn.disabled = false;
        askGeminiBtn.innerHTML = `${window.iconSvg ? window.iconSvg('zap') : ''} Ask Gemini 3.8 Flash`;
      }
    });
  }

  // Jarvis Study Check-Ins (BYOK Gemini + Push-to-Talk Web Speech)
  const jarvisIntervalSelect = document.getElementById('jarvis-checkin-interval');
  if (jarvisIntervalSelect) {
    jarvisIntervalSelect.value = localStorage.getItem('lockedin_jarvis_checkin_mins') || '0';
    jarvisIntervalSelect.addEventListener('change', () => {
      try { localStorage.setItem('lockedin_jarvis_checkin_mins', jarvisIntervalSelect.value); } catch (e) {}
      showToast(jarvisIntervalSelect.value === '0'
        ? '🤖 Jarvis check-ins turned off'
        : `🤖 Jarvis check-ins set to every ${jarvisIntervalSelect.value}m`);
    });
  }

  window.triggerJarvisCheckIn = (elapsedMins = 20) => {
    const apiKey = (localStorage.getItem('lockedin_gemini_api_key') || '').trim();
    if (!apiKey) return;
    document.getElementById('jarvis-checkin-floating')?.remove();

    const promptText = `Hey, ${elapsedMins} minutes in — what topic are you working through right now?`;
    if (typeof window !== 'undefined' && 'speechSynthesis' in window && (!aiVoiceAutoSpeakEl || aiVoiceAutoSpeakEl.checked)) {
      speakTutorReply(promptText);
    }

    const card = document.createElement('div');
    card.id = 'jarvis-checkin-floating';
    card.className = 'jarvis-checkin-card';
    card.innerHTML = `
      <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:6px;">
        <strong style="font-size:0.84rem;">🤖 Jarvis Study Check-In</strong>
        <button type="button" id="jarvis-dismiss-btn" class="mod-btn" style="padding:2px 8px; font-size:0.72rem;">✕</button>
      </div>
      <p style="margin:0 0 8px; font-size:0.8rem; color:var(--text-secondary);">${promptText}</p>
      <div style="display:flex; flex-wrap:wrap; gap:6px; margin-bottom:8px;">
        <button type="button" class="chat-chip-btn jarvis-quick-chip" data-reply="Making steady progress">Making steady progress</button>
        <button type="button" class="chat-chip-btn jarvis-quick-chip" data-reply="Stuck on a concept">Stuck on a concept</button>
        <button type="button" class="chat-chip-btn jarvis-quick-chip" data-reply="Quiz me on break">Quiz me on break</button>
      </div>
      <div style="display:flex; gap:6px;">
        <input type="text" id="jarvis-topic-input" class="form-input" placeholder="Topic (e.g. Organic Chem)..." style="flex:1; min-height:44px; font-size:0.8rem;">
        <button type="button" id="jarvis-ptt-btn" class="mod-btn" style="min-height:44px; padding:0 12px;" title="Hold to speak (push-to-talk)">🎤 Hold</button>
      </div>
    `;
    document.body.appendChild(card);

    const saveTopic = (txt) => {
      if (txt) {
        try { sessionStorage.setItem('lockedin_jarvis_topic', txt); } catch (e) {}
      }
    };

    card.querySelector('#jarvis-dismiss-btn')?.addEventListener('click', () => card.remove());
    card.querySelectorAll('.jarvis-quick-chip').forEach((chip) => {
      chip.addEventListener('click', () => {
        const reply = chip.getAttribute('data-reply') || '';
        const topicVal = card.querySelector('#jarvis-topic-input')?.value?.trim() || sessionStorage.getItem('lockedin_jarvis_topic') || 'your current study topic';
        saveTopic(topicVal);
        if (reply === 'Stuck on a concept' && aiTutorQuestion) {
          aiTutorQuestion.value = `I'm studying ${topicVal} and stuck on a concept. Help me break it down simply.`;
          document.getElementById('btn-open-doubts')?.click();
          document.querySelector('.doubt-tab-btn[data-tab="ai"]')?.click();
        } else if (reply === 'Quiz me on break' && aiTutorQuestion) {
          aiTutorQuestion.value = `Give me 2 quick quiz questions on ${topicVal} for my next break.`;
          showToast(`🧠 Saved topic "${topicVal}" for your break quiz!`);
        } else {
          showToast(`✅ Noted — keep going on ${topicVal}!`);
        }
        card.remove();
      });
    });

    // Push-to-Talk (only listens while held, never background listening)
    const pttBtn = card.querySelector('#jarvis-ptt-btn');
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (pttBtn && SpeechRec) {
      let rec = null;
      const startPtt = () => {
        try {
          rec = new SpeechRec();
          rec.lang = 'en-US';
          rec.interimResults = false;
          rec.onresult = (ev) => {
            const said = ev.results?.[0]?.[0]?.transcript || '';
            const inp = card.querySelector('#jarvis-topic-input');
            if (inp && said) {
              inp.value = said;
              saveTopic(said);
            }
          };
          rec.start();
          pttBtn.innerHTML = `${window.iconSvg ? window.iconSvg('dot') : ''} Listening...`;
        } catch (e) {}
      };
      const stopPtt = () => {
        if (rec) {
          try { rec.stop(); } catch (e) {}
          rec = null;
        }
        pttBtn.innerHTML = `${window.iconSvg ? window.iconSvg('mic') : ''} Hold`;
      };
      pttBtn.addEventListener('pointerdown', startPtt);
      pttBtn.addEventListener('pointerup', stopPtt);
      pttBtn.addEventListener('pointerleave', stopPtt);
    }
  };

  if (copyAiResponseBtn && aiTutorOutput) {
    copyAiResponseBtn.addEventListener('click', () => {
      navigator.clipboard.writeText(aiTutorOutput.textContent || '').then(() => {
        showToast('Copied explanation to clipboard!');
      }).catch(() => {});
    });
  }

  // Initial HUD render
  if (window.Leaderboard) {
    window.Leaderboard.renderHUD();
  }

  // ---- Part D4: Offline Header Indicator ----
  const offlineBadge = document.getElementById('offline-header-badge');
  const syncOnlineBadge = () => {
    if (offlineBadge) offlineBadge.classList.toggle('hidden', navigator.onLine !== false);
  };
  window.addEventListener('online', syncOnlineBadge);
  window.addEventListener('offline', syncOnlineBadge);
  syncOnlineBadge();

  // ---- Part C2: Client-Side Plugin System (window.LOCKEDIN_PLUGINS) ----
  window.LOCKEDIN_PLUGINS = window.LOCKEDIN_PLUGINS || [];
  const registeredPluginIds = new Set();
  function registerPlugin(plugin) {
    if (!plugin || !plugin.id || registeredPluginIds.has(plugin.id)) return;
    registeredPluginIds.add(plugin.id);
    try {
      // Optional drawer tab
      if (plugin.tab && typeof plugin.tab.render === 'function') {
        const drawer = document.getElementById('room-drawer');
        const tabsRow = drawer?.querySelector('.room-drawer-tabs');
        const tabKey = String(plugin.tab.id || plugin.id).replace(/[^a-z0-9_-]/gi, '');
        if (drawer && tabsRow && tabKey) {
          const btn = document.createElement('button');
          btn.type = 'button';
          btn.className = 'room-drawer-tab-btn';
          btn.setAttribute('data-roomtab', tabKey);
          btn.textContent = plugin.tab.label || `${plugin.icon || '🔌'} ${plugin.name || tabKey}`;
          tabsRow.appendChild(btn);

          const pane = document.createElement('div');
          pane.id = `room-tab-${tabKey}`;
          pane.className = 'drawer-body hidden';
          drawer.appendChild(pane);
          plugin.tab.render(pane);

          btn.addEventListener('click', () => {
            drawer.querySelectorAll('.room-drawer-tab-btn').forEach((b) => b.classList.remove('active'));
            btn.classList.add('active');
            drawer.querySelectorAll('.drawer-body').forEach((p) => p.classList.toggle('hidden', p.id !== `room-tab-${tabKey}`));
          });
        }
      }

      // Optional Brain Gym mini-game
      if (plugin.game && typeof plugin.game.mount === 'function') {
        const tryRegisterGame = () => {
          if (window.Games && window.Games.registerPluginGame) {
            window.Games.registerPluginGame({ slug: plugin.game.slug || plugin.id, label: plugin.game.label || `${plugin.icon || '🎮'} ${plugin.name}`, ...plugin.game });
          } else {
            setTimeout(tryRegisterGame, 400);
          }
        };
        tryRegisterGame();
      }

      // Optional custom modal
      if (plugin.modal && typeof plugin.modal.render === 'function') {
        const mId = `plugin-modal-${String(plugin.modal.id || plugin.id).replace(/[^a-z0-9_-]/gi, '')}`;
        if (!document.getElementById(mId)) {
          const modalEl = document.createElement('div');
          modalEl.id = mId;
          modalEl.className = 'modal hidden';
          modalEl.innerHTML = `
            <div class="modal-backdrop"></div>
            <div class="modal-card" style="max-width:480px;">
              <div class="modal-header">
                <h3 style="margin:0;">${escapeHtml(plugin.modal.title || plugin.name || plugin.id)}</h3>
                <button type="button" class="drawer-close-btn" aria-label="Close">&times;</button>
              </div>
              <div class="plugin-modal-body"></div>
            </div>
          `;
          modalEl.querySelector('.modal-backdrop').addEventListener('click', () => modalEl.classList.add('hidden'));
          modalEl.querySelector('.drawer-close-btn').addEventListener('click', () => modalEl.classList.add('hidden'));
          plugin.modal.render(modalEl.querySelector('.plugin-modal-body'));
          document.body.appendChild(modalEl);
        }
      }

      if (typeof plugin.init === 'function') {
        plugin.init(window.LOCKEDIN_PLUGIN_API);
      }
    } catch (err) {
      console.error(`[Plugin] Error initializing "${plugin.id}":`, err);
    }
  }
  window.LOCKEDIN_PLUGIN_API = {
    register(plugin) {
      if (plugin && !window.LOCKEDIN_PLUGINS.includes(plugin)) window.LOCKEDIN_PLUGINS.push(plugin);
      registerPlugin(plugin);
    },
    openModal(id) {
      const clean = String(id).replace(/[^a-z0-9_-]/gi, '');
      document.getElementById(`plugin-modal-${clean}`)?.classList.remove('hidden');
    }
  };
  window.LOCKEDIN_PLUGINS.forEach(registerPlugin);

  // ---- Part C3: Community Flashcard Decks Share/Browse & Puzzle Contribution ----
  try {
    const deckParam = new URLSearchParams(window.location.search).get('deck');
    if (deckParam) {
      const json = decodeURIComponent(escape(atob(deckParam)));
      const incoming = JSON.parse(json);
      if (Array.isArray(incoming) && incoming.length) {
        const cur = JSON.parse(localStorage.getItem('lockedin_flashcards') || '[]');
        const merged = [...incoming.slice(0, 40), ...cur].slice(0, 80);
        localStorage.setItem('lockedin_flashcards', JSON.stringify(merged));
        showToast(`🗂️ Imported ${incoming.length} shared flashcard(s)!`, 4000);
        try { window.history.replaceState({}, document.title, window.location.pathname); } catch (e) {}
      }
    }
  } catch (e) {}

  document.getElementById('btn-share-flashcards')?.addEventListener('click', async () => {
    try {
      const deck = JSON.parse(localStorage.getItem('lockedin_flashcards') || '[]').slice(0, 25);
      if (!deck.length) { showToast('⚠️ Create at least 1 flashcard before sharing.'); return; }
      const encoded = btoa(unescape(encodeURIComponent(JSON.stringify(deck))));
      const shareUrl = `${window.location.origin}${window.location.pathname}?deck=${encoded}`;
      if (navigator.clipboard?.writeText) await navigator.clipboard.writeText(shareUrl);
      else showCopyModal(shareUrl, 'Share Flashcard Deck Link');
      showToast('🔗 Shareable Flashcard Deck link copied!');
    } catch (e) {
      showToast('❌ Could not encode flashcard deck.');
    }
  });

  document.getElementById('btn-publish-community-deck')?.addEventListener('click', async () => {
    try {
      const cards = JSON.parse(localStorage.getItem('lockedin_flashcards') || '[]').slice(0, 40);
      if (!cards.length) { showToast('⚠️ Create at least 1 flashcard first.'); return; }
      if (!window.FirebaseSync?.db || !window.firebase) { showToast('⚠️ Connect online to publish a community deck.'); return; }
      const goalTitle = (document.getElementById('input-subject-goal')?.value || 'Community Deck').trim().slice(0, 40);
      const author = (document.getElementById('input-display-name')?.value || 'Scholar').trim().slice(0, 24);
      const deckPayload = {
        title: `${goalTitle} (${author})`,
        cards,
        createdAt: window.firebase.firestore.FieldValue.serverTimestamp()
      };
      await window.FirebaseSync.db.collection('community_decks').add(
        window.FirebaseSync.sanitizePayload?.(deckPayload) || deckPayload
      );
      showToast(`📤 Published "${goalTitle}" (${cards.length} cards) to Community Decks!`);
    } catch (e) {
      showToast('⚠️ Could not publish deck (check sign-in/connection).');
    }
  });

  document.getElementById('btn-browse-community-decks')?.addEventListener('click', async () => {
    const box = document.getElementById('community-decks-list');
    if (!box) return;
    box.classList.toggle('hidden');
    if (box.classList.contains('hidden')) return;
    box.innerHTML = '<small style="color:var(--text-muted);">Loading community decks...</small>';
    try {
      if (!window.FirebaseSync?.db) throw new Error('Offline or Firebase unavailable');
      const snap = await window.FirebaseSync.db.collection('community_decks').limit(12).get();
      if (snap.empty) {
        box.innerHTML = '<small style="color:var(--text-muted);">No community decks published yet.</small>';
        return;
      }
      box.innerHTML = '';
      snap.forEach((doc) => {
        const d = doc.data() || {};
        const cards = Array.isArray(d.cards) ? d.cards : [];
        const row = document.createElement('div');
        row.style.cssText = 'display:flex; justify-content:space-between; align-items:center; gap:8px; padding:6px 8px; border-radius:8px; background:rgba(255,255,255,0.04);';
        row.innerHTML = `<span style="font-size:0.78rem;"><strong>${escapeHtml(d.title || doc.id)}</strong> · ${cards.length} cards</span><button type="button" class="mod-btn" style="font-size:0.72rem; padding:3px 8px;">+ Import</button>`;
        row.querySelector('button').addEventListener('click', () => {
          const cur = JSON.parse(localStorage.getItem('lockedin_flashcards') || '[]');
          localStorage.setItem('lockedin_flashcards', JSON.stringify([...cards, ...cur].slice(0, 80)));
          showToast(`🗂️ Imported "${d.title || 'Deck'}" (${cards.length} cards)!`);
        });
        box.appendChild(row);
      });
    } catch (e) {
      box.innerHTML = '<small style="color:var(--text-muted);">Community decks require an active internet connection.</small>';
    }
  });

  document.getElementById('btn-toggle-puzzle-contrib')?.addEventListener('click', () => {
    document.getElementById('community-puzzle-form')?.classList.toggle('hidden');
  });

  document.getElementById('btn-submit-puzzle-contrib')?.addEventListener('click', async () => {
    const type = document.getElementById('contrib-puzzle-type')?.value || 'sudoku';
    const title = (document.getElementById('contrib-puzzle-title')?.value || '').trim().slice(0, 48);
    const data = (document.getElementById('contrib-puzzle-data')?.value || '').trim().slice(0, 1200);
    if (!title || !data) { showToast('⚠️ Enter both a title and puzzle data.'); return; }
    try {
      if (window.FirebaseSync?.db && window.firebase) {
        const puzzlePayload = {
          type,
          title,
          data,
          createdAt: window.firebase.firestore.FieldValue.serverTimestamp()
        };
        await window.FirebaseSync.db.collection('community_puzzles').add(
          window.FirebaseSync.sanitizePayload?.(puzzlePayload) || puzzlePayload
        );
        showToast('🧩 Puzzle submitted to community collection!');
      } else {
        throw new Error('offline');
      }
    } catch (e) {
      const drafts = JSON.parse(localStorage.getItem('lockedin_puzzle_drafts') || '[]');
      drafts.unshift({ type, title, data, ts: Date.now() });
      localStorage.setItem('lockedin_puzzle_drafts', JSON.stringify(drafts.slice(0, 20)));
      showToast('💾 Saved puzzle draft locally (sign in online to publish globally).');
    }
    if (document.getElementById('contrib-puzzle-title')) document.getElementById('contrib-puzzle-title').value = '';
    if (document.getElementById('contrib-puzzle-data')) document.getElementById('contrib-puzzle-data').value = '';
  });

  // ---- Part C4: Load GitHub Contributors in Settings -> About ----
  let contributorsLoaded = false;
  document.getElementById('btn-open-settings')?.addEventListener('click', async () => {
    const buildEl = document.getElementById('about-build-date');
    if (buildEl && typeof __BUILD_DATE__ !== 'undefined') buildEl.textContent = __BUILD_DATE__;
    if (contributorsLoaded) return;
    const listEl = document.getElementById('about-contributors-list');
    if (!listEl) return;
    listEl.textContent = 'Loading contributors...';
    try {
      const res = await fetch('https://api.github.com/repos/Omkar5144S/locked-in-study/contributors?per_page=12');
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const users = await res.json();
      if (!Array.isArray(users) || !users.length) throw new Error('Empty');
      contributorsLoaded = true;
      listEl.innerHTML = users.map((u) =>
        `<a href="${escapeHtml(u.html_url || '#')}" target="_blank" rel="noopener" class="chip-badge" style="text-decoration:none; font-size:0.72rem;">@${escapeHtml(u.login)} (${parseInt(u.contributions, 10) || 1})</a>`
      ).join('');
    } catch (e) {
      listEl.innerHTML = '<a href="https://github.com/Omkar5144S/locked-in-study/graphs/contributors" target="_blank" rel="noopener" style="color:var(--accent);">View Contributors on GitHub ↗</a>';
    }
  });
});
