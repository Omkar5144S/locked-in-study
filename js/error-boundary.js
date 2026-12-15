/**
 * error-boundary.js
 * Global error boundary for the vanilla-JS app: window 'error' and
 * 'unhandledrejection' handlers, view-init wrapping, and a one-click
 * recovery fallback (Reload / Dismiss) instead of a blank screen.
 */
(function () {
  'use strict';

  const API_NAME = 'LockedInErrorBoundary';
  const OVERLAY_ID = 'lockedin-error-boundary';

  let overlay = null;
  let currentError = null;

  function ensureOverlay() {
    if (overlay) return overlay;
    overlay = document.createElement('div');
    overlay.id = OVERLAY_ID;
    overlay.setAttribute('role', 'alert');
    overlay.style.cssText = [
      'position:fixed', 'inset:0', 'z-index:99999', 'display:none',
      'align-items:center', 'justify-content:center', 'background:rgba(6,8,12,0.92)',
      'color:#e8eaf0', 'font-family:inherit', 'padding:24px'
    ].join(';');
    overlay.innerHTML =
      '<div style="max-width:420px;border:1px solid rgba(255,255,255,0.14);border-radius:14px;padding:22px;background:#0d1017;">' +
      '<div style="font-size:1rem;font-weight:700;margin-bottom:6px;">Something went wrong</div>' +
      '<div id="lockedin-error-boundary-message" style="font-size:0.82rem;color:#9aa3b2;margin-bottom:14px;"></div>' +
      '<div style="display:flex;gap:8px;">' +
      '<button type="button" id="lockedin-error-boundary-reload" class="mod-btn" style="font-size:0.78rem;">Reload</button>' +
      '<button type="button" id="lockedin-error-boundary-dismiss" class="mod-btn" style="font-size:0.78rem;">Dismiss</button>' +
      '</div></div>';
    const btnReload = overlay.querySelector('#lockedin-error-boundary-reload');
    const btnDismiss = overlay.querySelector('#lockedin-error-boundary-dismiss');
    btnReload.addEventListener('click', function () { window.location.reload(); });
    btnDismiss.addEventListener('click', function () { hide(); });
    document.body.appendChild(overlay);
    return overlay;
  }

  function show(message, error) {
    currentError = error || null;
    const el = ensureOverlay();
    const msgEl = el.querySelector('#lockedin-error-boundary-message');
    if (msgEl) msgEl.textContent = message || 'An unexpected error occurred.';
    el.style.display = 'flex';
  }

  function hide() {
    if (overlay) overlay.style.display = 'none';
    currentError = null;
  }

  function isShown() {
    return !!(overlay && overlay.style.display !== 'none' && overlay.style.display !== '');
  }

  function report(scope, error) {
    const msg = (error && (error.message || String(error))) || 'Unknown error';
    console.error('[ErrorBoundary]', scope || 'error', error || msg);
    show(msg, error);
  }

  function onError(event) {
    const err = event && event.error ? event.error : (event && event.message ? new Error(event.message) : new Error('Unknown error'));
    report('window.onerror', err);
  }

  function onUnhandledRejection(event) {
    const reason = event && event.reason ? event.reason : new Error('Unhandled rejection');
    report('unhandledrejection', reason);
  }

  function wrap(fn, options) {
    if (typeof fn !== 'function') return fn;
    const opts = options || {};
    return function () {
      try {
        return fn.apply(this, arguments);
      } catch (e) {
        report('wrapped function', e);
        if (typeof opts.fallback === 'function') {
          try {
            return opts.fallback.apply(this, arguments);
          } catch (e2) {
            report('fallback', e2);
          }
        }
      }
    };
  }

  function wrapViewInit(name) {
    const mod = window[name];
    if (!mod || typeof mod.init !== 'function') return;
    const original = mod.init;
    mod.init = function () {
      try {
        return original.apply(this, arguments);
      } catch (e) {
        report(name + '.init', e);
      }
    };
  }

  function install() {
    window.addEventListener('error', onError, true);
    window.addEventListener('unhandledrejection', onUnhandledRejection, true);
    ['StudySuite', 'StudyHub', 'GrowthFeatures'].forEach(wrapViewInit);
  }

  const EB = {
    install,
    wrap,
    show,
    hide,
    isShown,
    report
  };

  window[API_NAME] = EB;

  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', install);
    } else {
      install();
    }
  }
})();
