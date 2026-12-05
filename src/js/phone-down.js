/**
 * LOCKED-IN: Phone-Down 1.5x Sensor Multiplier & Stillness Detector
 * Uses DeviceMotionEvent (flat & still face-up/face-down) with a graceful
 * Page Visibility + input-stillness fallback on devices without motion sensors.
 */

export const BASE_POINTS_PER_MINUTE = 2;
export const PHONE_DOWN_MULTIPLIER = 1.5;
export const PHONE_DOWN_POINTS_PER_MINUTE = 3; // 2 * 1.5
export const PHONE_DOWN_FLAT_Z_RATIO = 0.9;
export const PHONE_DOWN_MOTION_DELTA_THRESHOLD = 0.55;
export const PHONE_DOWN_HOLD_MS = 10_000;

/**
 * Pure check for whether an accelerometer reading (including gravity, m/s^2)
 * represents a phone placed flat (face-up or face-down) and still.
 */
export function isAccelerometerFlatAndStill(sample, prevSample = null, opts = {}) {
  if (!sample) return false;
  const x = Number(sample.x);
  const y = Number(sample.y);
  const z = Number(sample.z);
  if (![x, y, z].every(Number.isFinite)) return false;

  const mag = Math.hypot(x, y, z);
  if (mag < 5 || mag > 20) return false; // Invalid or strong shaking/freefall

  const zRatio = Math.abs(z) / mag;
  const minZRatio = Number.isFinite(opts.minZRatio) ? opts.minZRatio : PHONE_DOWN_FLAT_Z_RATIO;
  if (zRatio < minZRatio) return false;

  if (prevSample && [prevSample.x, prevSample.y, prevSample.z].every((v) => Number.isFinite(Number(v)))) {
    const delta =
      Math.abs(x - Number(prevSample.x)) +
      Math.abs(y - Number(prevSample.y)) +
      Math.abs(z - Number(prevSample.z));
    const maxDelta = Number.isFinite(opts.maxDelta) ? opts.maxDelta : PHONE_DOWN_MOTION_DELTA_THRESHOLD;
    if (delta > maxDelta) return false;
  }
  return true;
}

/**
 * Pure calculation for focus points with Phone-Down 1.5x multiplier.
 * Normal minute = 2 pts, Phone-Down minute = 3 pts (1.5x).
 */
export function calculateFocusPoints(normalMinutes, phoneDownMinutes = 0) {
  const safeNormal = Math.max(0, Math.floor(Number(normalMinutes) || 0));
  const safePhoneDown = Math.max(0, Math.floor(Number(phoneDownMinutes) || 0));
  return safeNormal * BASE_POINTS_PER_MINUTE + safePhoneDown * PHONE_DOWN_POINTS_PER_MINUTE;
}

class PhoneDownMonitor {
  constructor() {
    this.isActive = false;
    this.isFocusing = false;
    this.stillSinceMs = 0;
    this.lastInputAtMs = Date.now();
    this.lastMotionSample = null;
    this.hasDeviceMotion = false;
    this.lastMotionAtMs = 0;
    this._phoneDownTicksInMinute = 0;
    this._totalTicksInMinute = 0;
    this._checkInterval = null;
    this._boundMotion = (e) => this._onDeviceMotion(e);
    this._boundActivity = () => this._onUserActivity();
    this._boundVisibility = () => this._onVisibilityChange();
    this._boundTimerState = () => this._syncWithTimerState();
  }

  init() {
    if (typeof window === 'undefined' || typeof document === 'undefined') return;
    window.addEventListener('lockedin:timer-state', this._boundTimerState);
    document.addEventListener('visibilitychange', this._boundVisibility, { passive: true });
    this._syncWithTimerState();
  }

  _syncWithTimerState() {
    const timer = window.StudyTimer;
    const focusing = !!(timer && timer.isRunning && String(timer.mode).toUpperCase() === 'FOCUS');
    if (focusing && !this.isFocusing) {
      this.start();
    } else if (!focusing && this.isFocusing) {
      this.stop();
    }
  }

  start() {
    if (this.isFocusing) return;
    this.isFocusing = true;
    this.stillSinceMs = 0;
    this.lastMotionSample = null;
    this.lastInputAtMs = Date.now();
    this._phoneDownTicksInMinute = 0;
    this._totalTicksInMinute = 0;
    this._setActive(false);

    if (typeof window !== 'undefined') {
      window.addEventListener('devicemotion', this._boundMotion, { passive: true });
      ['pointerdown', 'keydown', 'touchstart'].forEach((evt) => {
        window.addEventListener(evt, this._boundActivity, { passive: true });
      });
    }

    if (this._checkInterval) clearInterval(this._checkInterval);
    this._checkInterval = setInterval(() => this._evaluateTick(), 1000);
  }

  stop() {
    this.isFocusing = false;
    this.stillSinceMs = 0;
    this.lastMotionSample = null;
    this._phoneDownTicksInMinute = 0;
    this._totalTicksInMinute = 0;
    if (this._checkInterval) {
      clearInterval(this._checkInterval);
      this._checkInterval = null;
    }
    if (typeof window !== 'undefined') {
      window.removeEventListener('devicemotion', this._boundMotion);
      ['pointerdown', 'keydown', 'touchstart'].forEach((evt) => {
        window.removeEventListener(evt, this._boundActivity);
      });
    }
    this._setActive(false);
  }

  _onDeviceMotion(ev) {
    if (!this.isFocusing) return;
    const acc = ev?.accelerationIncludingGravity;
    if (!acc || (acc.x === null && acc.y === null && acc.z === null)) return;
    const sample = { x: Number(acc.x) || 0, y: Number(acc.y) || 0, z: Number(acc.z) || 0 };
    const now = Date.now();
    this.hasDeviceMotion = true;
    this.lastMotionAtMs = now;

    const flatStill = isAccelerometerFlatAndStill(sample, this.lastMotionSample);
    this.lastMotionSample = sample;

    if (flatStill) {
      if (!this.stillSinceMs) this.stillSinceMs = now;
    } else {
      this.stillSinceMs = 0;
      if (this.isActive) this._setActive(false);
    }
  }

  _onUserActivity() {
    this.lastInputAtMs = Date.now();
    if (!this.hasDeviceMotion && this.isActive) {
      this.stillSinceMs = 0;
      this._setActive(false);
    }
  }

  _onVisibilityChange() {
    if (!this.isFocusing) return;
    if (document.hidden && !this.hasDeviceMotion) {
      this.stillSinceMs = 0;
      this._setActive(false);
    }
  }

  _evaluateTick() {
    if (!this.isFocusing) return;
    const now = Date.now();

    let nextActive = false;
    const recentMotion = this.hasDeviceMotion && (now - this.lastMotionAtMs < 5000);
    if (recentMotion) {
      nextActive = this.stillSinceMs > 0 && (now - this.stillSinceMs) >= PHONE_DOWN_HOLD_MS;
    } else if (typeof document !== 'undefined' && !document.hidden) {
      // Desktop / sensorless fallback: untouched screen while timer runs
      nextActive = (now - this.lastInputAtMs) >= PHONE_DOWN_HOLD_MS;
    }

    this._setActive(nextActive);
    this._totalTicksInMinute += 1;
    if (nextActive) {
      this._phoneDownTicksInMinute += 1;
    }
  }

  _setActive(active) {
    if (this.isActive === active) return;
    this.isActive = active;
    this._renderBadges();
    if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function') {
      window.dispatchEvent(new CustomEvent('lockedin:phone-down', { detail: { active } }));
    }
  }

  _renderBadges() {
    if (typeof document === 'undefined') return;
    document.querySelectorAll('.phone-down-badge').forEach((el) => {
      el.classList.toggle('hidden', !this.isActive);
      el.setAttribute('aria-hidden', this.isActive ? 'false' : 'true');
    });
  }

  /**
   * Consumes the current minute's accumulated stillness ratio and returns 1.5
   * when the phone was down for at least half the minute (or currently active >= 10s).
   */
  consumeMinuteMultiplier() {
    const ratio = this._totalTicksInMinute > 0
      ? (this._phoneDownTicksInMinute / this._totalTicksInMinute)
      : (this.isActive ? 1 : 0);
    this._phoneDownTicksInMinute = 0;
    this._totalTicksInMinute = 0;
    return (this.isActive || ratio >= 0.5) ? PHONE_DOWN_MULTIPLIER : 1;
  }
}

const monitor = new PhoneDownMonitor();
if (typeof window !== 'undefined') {
  window.PhoneDownMonitor = monitor;
  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', () => monitor.init(), { once: true });
    } else {
      monitor.init();
    }
  }
}

export default monitor;
