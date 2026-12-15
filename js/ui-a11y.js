/**
 * ui-a11y.js
 * Modal/dialog keyboard focus handling: focus first control on open,
 * Tab cycling inside the modal, Escape closes, focus restored on close.
 * Also exposes setLoading(el, isLoading) for loading skeleton states.
 */
(function () {
  'use strict';

  const API_NAME = 'LockedInUIA11y';
  const SCOPE_SELECTOR = '.modal, .modal-backdrop, .side-drawer';
  const FOCUSABLE_SELECTOR = 'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])';

  let visibleScopes = [];
  let restoreFocusTarget = null;

  function isHidden(el) {
    return el.classList.contains('hidden');
  }

  function getScope(el) {
    if (el.matches && el.matches('.modal, .modal-backdrop')) return el;
    if (el.querySelector) {
      return el.querySelector('.modal-window, [role="dialog"]') || el;
    }
    return el;
  }

  function getFocusable(scope) {
    if (!scope || !scope.querySelectorAll) return [];
    return Array.prototype.slice.call(scope.querySelectorAll(FOCUSABLE_SELECTOR));
  }

  function focusFirst(scope) {
    const focusables = getFocusable(scope);
    const visible = focusables.filter(function (el) {
      return !el.closest('.hidden');
    });
    if (visible.length > 0) {
      visible[0].focus();
      return true;
    }
    if (scope && typeof scope.focus === 'function') {
      scope.focus();
      return true;
    }
    return false;
  }

  function show(el) {
    const scope = getScope(el);
    if (visibleScopes.indexOf(scope) === -1) visibleScopes.push(scope);
    if (!restoreFocusTarget && document.activeElement) restoreFocusTarget = document.activeElement;
    focusFirst(scope);
  }

  function hide(el) {
    const scope = getScope(el);
    const idx = visibleScopes.indexOf(scope);
    if (idx !== -1) visibleScopes.splice(idx, 1);
    if (restoreFocusTarget && typeof restoreFocusTarget.focus === 'function') {
      restoreFocusTarget.focus();
    }
    restoreFocusTarget = null;
  }

  const hiddenStateMap = new Map();

  function onClassChange(el) {
    const nowHidden = isHidden(el);
    const wasHidden = hiddenStateMap.has(el) ? hiddenStateMap.get(el) : isHidden(el);
    if (nowHidden !== wasHidden) {
      if (nowHidden) {
        hide(el);
      } else {
        show(el);
      }
    }
    hiddenStateMap.set(el, nowHidden);
  }

  function findCloseButton(scope) {
    if (!scope || !scope.querySelectorAll) return null;
    return scope.querySelector('[aria-label*="Close" i], .drawer-close-btn, .modal-close-btn, button.close, [data-close-modal]');
  }

  function onKeydown(e) {
    if (e.key === 'Escape') {
      for (let i = visibleScopes.length - 1; i >= 0; i--) {
        const btn = findCloseButton(visibleScopes[i]);
        if (btn) {
          btn.click();
          return;
        }
      }
      return;
    }
    if (e.key !== 'Tab') return;
    if (visibleScopes.length === 0) return;
    const scope = visibleScopes[visibleScopes.length - 1];
    const focusables = getFocusable(scope).filter(function (el) {
      return !el.closest('.hidden');
    });
    if (focusables.length === 0) return;
    const active = document.activeElement;
    if (!scope.contains(active)) {
      e.preventDefault();
      focusFirst(scope);
      return;
    }
    const idx = focusables.indexOf(active);
    if (e.shiftKey) {
      if (idx <= 0) {
        e.preventDefault();
        focusables[focusables.length - 1].focus();
      }
    } else {
      if (idx === focusables.length - 1) {
        e.preventDefault();
        focusables[0].focus();
      }
    }
  }

  function scan() {
    const els = document.querySelectorAll(SCOPE_SELECTOR);
    els.forEach(function (el) {
      if (!el.__a11yBound) {
        el.__a11yBound = true;
        const mo = new MutationObserver(function () {
          onClassChange(el);
        });
        mo.observe(el, { attributes: true, attributeFilter: ['class'] });
      }
    });
  }

  function bindGlobal() {
    document.addEventListener('keydown', onKeydown, true);
  }

  function setLoading(el, isLoading) {
    if (!el) return;
    if (isLoading) {
      el.setAttribute('data-loading', 'true');
      el.classList.add('is-loading');
    } else {
      el.removeAttribute('data-loading');
      el.classList.remove('is-loading');
    }
  }

  function init() {
    if (typeof document === 'undefined') return;
    bindGlobal();
    if (typeof MutationObserver !== 'undefined') {
      const mo = new MutationObserver(function () {
        scan();
      });
      mo.observe(document.body, { childList: true, subtree: true });
    }
    scan();
  }

  const UIA11y = {
    show,
    hide,
    setLoading,
    init
  };

  window[API_NAME] = UIA11y;

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
