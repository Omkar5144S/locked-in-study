/**
 * Lumi 2D physics guards.
 * Pure helpers shared by the floating mascot in app.js and the unit tests.
 *
 * Holding a finger on the mascot can emit pointermove events with a zero (or
 * negative) delta time. Dividing by that delta produced NaN/Infinity
 * velocities, and translate3d(NaNpx, ...) makes Android WebView stop painting
 * the element completely. Every value that reaches a CSS transform must
 * therefore be finite and inside the mascot bounds.
 */

export const LUMI_MAX_VELOCITY = 2400;
export const LUMI_MIN_DT_MS = 8;

function finiteOr(value, fallback) {
  const n = Number(value);
  return Number.isFinite(n) ? n : fallback;
}

/** Clamps a velocity to +/- LUMI_MAX_VELOCITY; non-finite values become 0. */
export function clampLumiVelocity(value) {
  const n = Number(value);
  if (!Number.isFinite(n)) return 0;
  return Math.max(-LUMI_MAX_VELOCITY, Math.min(LUMI_MAX_VELOCITY, n));
}

/**
 * Velocity between two pointer samples. dtMs is enforced to at least
 * LUMI_MIN_DT_MS so a zero-delta hold yields vx = vy = 0 instead of NaN.
 */
export function computeLumiVelocity(prev, next, dtMs) {
  const px = Number(prev?.x);
  const py = Number(prev?.y);
  const nx = Number(next?.x);
  const ny = Number(next?.y);
  const dt = Math.max(finiteOr(dtMs, 0), LUMI_MIN_DT_MS);
  if (![px, py, nx, ny].every(Number.isFinite)) {
    return { vx: 0, vy: 0, dt };
  }
  return {
    vx: clampLumiVelocity((nx - px) / (dt / 1000)),
    vy: clampLumiVelocity((ny - py) / (dt / 1000)),
    dt
  };
}

/**
 * Returns a physics state whose x/y are clamped inside the bounds and whose
 * x/y/vx/vy/scale/tilt are always finite. A non-finite position or velocity
 * kills the velocity (so the mascot rests where it is instead of flying away)
 * and re-clamps the position into the safe box.
 */
export function sanitizeLumiState(state = {}, bounds = {}) {
  const minX = finiteOr(bounds.minX, 0);
  const maxX = Math.max(minX, finiteOr(bounds.maxX, 0));
  const minY = finiteOr(bounds.minY, 0);
  const maxY = Math.max(minY, finiteOr(bounds.maxY, 0));

  const rawX = Number(state.x);
  const rawY = Number(state.y);
  const unsafe = ![rawX, rawY, Number(state.vx), Number(state.vy)].every(Number.isFinite);

  let vx = unsafe ? 0 : clampLumiVelocity(state.vx);
  let vy = unsafe ? 0 : clampLumiVelocity(state.vy);

  const clampAxis = (value, min, max) => {
    if (!Number.isFinite(value)) return Math.max(min, Math.min(max, 0));
    return Math.max(min, Math.min(max, value));
  };

  return {
    x: clampAxis(rawX, minX, maxX),
    y: clampAxis(rawY, minY, maxY),
    vx,
    vy,
    scaleX: finiteOr(state.scaleX, 1),
    scaleY: finiteOr(state.scaleY, 1),
    tiltDeg: finiteOr(state.tiltDeg, 0),
    recovered: unsafe
  };
}
