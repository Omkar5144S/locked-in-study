/**
 * ui-feedback.js
 * Premium tactile Web Audio micro-sound effects + mobile Haptic Feedback (navigator.vibrate).
 * Zero external audio files, lazy AudioContext unlock on first gesture, user-toggleable in Settings.
 */

(function () {
  const KEY_SFX = 'lockedin_ui_sfx';
  let ctx = null;

  function isEnabled() {
    if (window.isQuietHoursActive && window.isQuietHoursActive()) return false;
    return localStorage.getItem(KEY_SFX) !== 'false';
  }

  function getCtx() {
    if (!ctx) {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!AC) return null;
      ctx = new AC();
    }
    if (ctx.state === 'suspended') {
      ctx.resume().catch(() => {});
    }
    return ctx;
  }

  function vibrate(pattern) {
    if (!isEnabled()) return;
    try {
      if (navigator.vibrate) navigator.vibrate(pattern);
      if (window.LockedInNative && typeof window.LockedInNative.haptic === 'function') {
        window.LockedInNative.haptic();
      }
    } catch (e) {}
  }

  function playTone(freqStart, freqEnd, durSec, gainVal, type = 'sine', delay = 0) {
    if (!isEnabled()) return;
    try {
      const c = getCtx();
      if (!c) return;
      const now = c.currentTime + delay;
      const osc = c.createOscillator();
      const gain = c.createGain();
      osc.type = type;
      osc.frequency.setValueAtTime(freqStart, now);
      if (freqEnd && freqEnd !== freqStart) {
        osc.frequency.exponentialRampToValueAtTime(Math.max(40, freqEnd), now + durSec);
      }
      gain.gain.setValueAtTime(0.0001, now);
      gain.gain.linearRampToValueAtTime(gainVal, now + 0.005);
      gain.gain.exponentialRampToValueAtTime(0.0001, now + durSec);
      osc.connect(gain);
      gain.connect(c.destination);
      osc.start(now);
      osc.stop(now + durSec + 0.01);
    } catch (e) {}
  }

  const UIFeedback = {
    isEnabled,
    setEnabled(val) {
      localStorage.setItem(KEY_SFX, val ? 'true' : 'false');
    },
    tap() {
      vibrate(8);
      playTone(760, 420, 0.028, 0.025, 'sine');
    },
    keyTap() {
      vibrate(4);
      playTone(1080, 620, 0.018, 0.016, 'triangle');
    },
    toggle(on = true) {
      vibrate(12);
      if (on) playTone(520, 780, 0.045, 0.03, 'sine');
      else playTone(640, 380, 0.045, 0.025, 'sine');
    },
    coin() {
      vibrate([12, 28, 16]);
      playTone(987.77, 987.77, 0.08, 0.045, 'triangle', 0);
      playTone(1318.51, 1318.51, 0.14, 0.05, 'triangle', 0.07);
    },
    startFocus() {
      vibrate(18);
      playTone(523.25, 523.25, 0.12, 0.04, 'sine', 0);
      playTone(659.25, 659.25, 0.18, 0.045, 'sine', 0.09);
    },
    error() {
      vibrate([18, 35, 18]);
      playTone(190, 115, 0.11, 0.04, 'triangle');
    }
  };

  // Lightweight global delegation for instant tactile feel across all buttons, tabs & keys
  document.addEventListener('click', (e) => {
    const target = e.target.closest('button, summary, .mode-card, .shop-action-btn, .filter-chip, .preset-btn, .theme-option-btn, .doubt-tab-btn, .shop-tab-btn, .hub-tab-btn, .room-drawer-tab-btn');
    if (!target || target.disabled) return;

    setTimeout(() => {
      if (target.id === 'timer-start-btn') {
        UIFeedback.startFocus();
      } else if (target.classList.contains('buy-btn') || target.classList.contains('equip-btn') || target.classList.contains('btn-start-duel')) {
        UIFeedback.coin();
      } else if (target.classList.contains('control-btn') || target.classList.contains('ob-choice-btn') || target.classList.contains('theme-option-btn')) {
        UIFeedback.toggle(true);
      } else {
        UIFeedback.tap();
      }
    }, 0);
  }, { passive: true });

  let lastKeySoundAt = 0;
  document.addEventListener('keydown', (e) => {
    if (e.repeat || e.metaKey || e.ctrlKey || e.altKey) return;
    if (!e.target || !e.target.matches('input, textarea, select')) return;
    const now = Date.now();
    if (now - lastKeySoundAt < 28) return;
    lastKeySoundAt = now;
    UIFeedback.keyTap();
  }, { passive: true });

  document.addEventListener('change', (e) => {
    if (e.target && e.target.type === 'checkbox') {
      const checked = !!e.target.checked;
      setTimeout(() => UIFeedback.toggle(checked), 0);
    }
  }, { passive: true });

  function bindSettingsToggle() {
    const el = document.getElementById('ui-sfx-toggle');
    if (!el) return;
    el.checked = isEnabled();
    el.addEventListener('change', () => {
      UIFeedback.setEnabled(el.checked);
      if (el.checked) UIFeedback.coin();
    });
  }

  window.UIFeedback = UIFeedback;
  const safeBind = () => {
    try { bindSettingsToggle(); } catch (err) {
      console.error('[ErrorBoundary] UIFeedback init failed:', err);
    }
  };
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', safeBind);
  } else {
    safeBind();
  }
})();
