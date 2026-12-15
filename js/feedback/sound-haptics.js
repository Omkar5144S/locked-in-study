/**
 * sound-haptics.js — zero-dependency Web Audio cues + native haptic fallback.
 * Standalone. Plugs in via `window.SoundHaptics` or the `lockedin:feedback` event.
 * No external MP3 assets. Preferences live under `lockedin_fb_*` keys.
 */
(function (global) {
  'use strict';

  /** @typedef {'sessionComplete'|'breakStart'|'taskCheck'|'buttonClick'} Cue */
  /** @typedef {[number, number, number, number, number?]} ToneSpec [freqStart, freqEnd, durSec, gainScale, delaySec] */

  var KEYS = {
    sound: 'lockedin_fb_sound',
    haptics: 'lockedin_fb_haptics',
    volume: 'lockedin_fb_volume'
  };

  /** @type {Record<Cue, {tones: ToneSpec[], haptic: string}>} */
  var CUES = {
    buttonClick: {
      tones: [[880, 620, 0.035, 0.45]],
      haptic: 'light'
    },
    taskCheck: {
      tones: [[740, 988, 0.09, 0.6]],
      haptic: 'light'
    },
    breakStart: {
      tones: [[523.25, 523.25, 0.16, 0.7, 0], [659.25, 659.25, 0.22, 0.7, 0.12]],
      haptic: 'medium'
    },
    sessionComplete: {
      tones: [
        [659.25, 659.25, 0.28, 0.8, 0],
        [880, 880, 0.32, 0.8, 0.16],
        [1046.5, 1046.5, 0.5, 0.8, 0.32]
      ],
      haptic: 'success'
    }
  };

  var ctx = null;
  var state = {
    sound: readBool(KEYS.sound, true),
    haptics: readBool(KEYS.haptics, true),
    volume: readVolume(KEYS.volume, 0.7)
  };

  /** @param {string} key @param {boolean} fallback @returns {boolean} */
  function readBool(key, fallback) {
    try {
      var v = global.localStorage && global.localStorage.getItem(key);
      if (v === null || v === undefined) return fallback;
      return String(v) !== 'false';
    } catch (e) {
      return fallback;
    }
  }

  /** @param {string} key @param {number} fallback @returns {number} */
  function readVolume(key, fallback) {
    try {
      var raw = global.localStorage && global.localStorage.getItem(key);
      if (raw === null || raw === undefined) return fallback;
      var n = Number(raw);
      return isFinite(n) ? Math.min(1, Math.max(0, n)) : fallback;
    } catch (e) {
      return fallback;
    }
  }

  /** @param {string} key @param {string|number} value */
  function write(key, value) {
    try {
      if (global.localStorage) global.localStorage.setItem(key, String(value));
    } catch (e) { /* storage disabled / quota — feedback still works in-memory */ }
  }

  /** @returns {AudioContext|null} */
  function getCtx() {
    if (!state.sound) return null;
    if (!ctx) {
      var AC = global.AudioContext || global.webkitAudioContext;
      if (!AC) return null;
      try { ctx = new AC(); } catch (e) { return null; }
    }
    if (ctx.state === 'suspended') {
      try { ctx.resume().catch(function () {}); } catch (e) { /* noop */ }
    }
    return ctx;
  }

  /** @returns {object|null} Capacitor Haptics plugin when available. */
  function hapticsPlugin() {
    var c = global.Capacitor;
    return (c && c.Plugins && c.Plugins.Haptics) || global.Haptics || null;
  }

  /** @param {string} kind */
  function haptic(kind) {
    if (!state.haptics) return;
    var p = hapticsPlugin();
    if (p) {
      try {
        if (kind === 'success' && typeof p.notification === 'function') {
          var n = p.notification({ type: 'Success' });
          if (n && typeof n.catch === 'function') n.catch(function () {});
          return;
        }
        if (typeof p.impact === 'function') {
          var style = kind === 'medium' ? 'Medium' : 'Light';
          var r = p.impact({ style: style });
          if (r && typeof r.catch === 'function') r.catch(function () {});
          return;
        }
      } catch (e) { /* fall through to navigator.vibrate */ }
    }
    try {
      if (global.navigator && typeof global.navigator.vibrate === 'function') {
        global.navigator.vibrate(kind === 'medium' ? 18 : kind === 'success' ? [12, 30, 16] : 8);
      }
    } catch (e) { /* no vibration on this device */ }
  }

  /** @param {ToneSpec} spec */
  function playTone(spec) {
    var c = getCtx();
    if (!c || state.volume <= 0) return;
    try {
      var startFreq = spec[0];
      var endFreq = spec[1];
      var dur = spec[2];
      var gainScale = spec[3];
      var delay = spec[4] || 0;
      var t0 = c.currentTime + delay;
      var osc = c.createOscillator();
      var gain = c.createGain();
      var peak = Math.max(0.0001, 0.055 * state.volume * gainScale);
      osc.type = 'sine';
      osc.frequency.setValueAtTime(startFreq, t0);
      if (endFreq && endFreq !== startFreq) {
        osc.frequency.exponentialRampToValueAtTime(Math.max(40, endFreq), t0 + dur);
      }
      gain.gain.setValueAtTime(0.0001, t0);
      gain.gain.linearRampToValueAtTime(peak, t0 + 0.006);
      gain.gain.exponentialRampToValueAtTime(0.0001, t0 + dur);
      osc.connect(gain);
      gain.connect(c.destination);
      osc.start(t0);
      osc.stop(t0 + dur + 0.02);
    } catch (e) { /* never let feedback break the app */ }
  }

  var SoundHaptics = {
    /** @param {Cue} cue */
    play: function (cue) {
      var def = CUES[cue];
      if (!def) return;
      if (state.sound) def.tones.forEach(playTone);
      haptic(def.haptic);
    },
    isSoundEnabled: function () { return state.sound; },
    /** @param {boolean} value */
    setSoundEnabled: function (value) {
      state.sound = !!value;
      write(KEYS.sound, state.sound ? 'true' : 'false');
    },
    isHapticsEnabled: function () { return state.haptics; },
    /** @param {boolean} value */
    setHapticsEnabled: function (value) {
      state.haptics = !!value;
      write(KEYS.haptics, state.haptics ? 'true' : 'false');
    },
    getVolume: function () { return state.volume; },
    /** @param {number} value 0..1 */
    setVolume: function (value) {
      var n = Number(value);
      state.volume = isFinite(n) ? Math.min(1, Math.max(0, n)) : 0.7;
      write(KEYS.volume, state.volume.toFixed(2));
    },
    getState: function () {
      return { sound: state.sound, haptics: state.haptics, volume: state.volume };
    },
    /** @returns {string[]} */
    cues: function () { return Object.keys(CUES); }
  };

  // Lightweight event hook: core modules fire without importing this file.
  global.addEventListener('lockedin:feedback', function (e) {
    var detail = e && e.detail;
    if (detail && typeof detail.cue === 'string') SoundHaptics.play(/** @type {Cue} */ (detail.cue));
  });

  // Mirror the legacy `ui-sfx-toggle` so old and new preferences stay in sync.
  document.addEventListener('change', function (e) {
    if (e.target && e.target.id === 'ui-sfx-toggle') {
      var on = !!e.target.checked;
      SoundHaptics.setSoundEnabled(on);
      SoundHaptics.setHapticsEnabled(on);
    }
  }, { passive: true });

  // Unlock the AudioContext on the first real gesture (autoplay policy).
  function unlock() {
    if (ctx && ctx.state === 'suspended') {
      try { ctx.resume().catch(function () {}); } catch (e) { /* noop */ }
    }
  }
  document.addEventListener('pointerdown', unlock, { passive: true, once: true });
  document.addEventListener('keydown', unlock, { passive: true, once: true });

  global.SoundHaptics = SoundHaptics;
})(typeof window !== 'undefined' ? window : globalThis);
