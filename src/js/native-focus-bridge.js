/**
 * src/js/native-focus-bridge.js
 * Minimal Web <-> Android Native bridge for LOCKED-IN TWA/APK.
 * Uses window.AndroidFocusBridge if running inside a WebView shell, or
 * dispatches the `lockedin://focus/...` custom URL scheme in TWA mode.
 */
(function () {
  const STATE_KEY = 'lockedin_native_focus_state';

  function readLocalState() {
    try {
      return JSON.parse(localStorage.getItem(STATE_KEY) || 'null') || {
        isFocusing: false,
        allowlist: ['app.omkar.lockedin', 'com.android.chrome', 'com.google.android.youtube']
      };
    } catch (e) {
      return { isFocusing: false, allowlist: [] };
    }
  }

  function writeLocalState(next) {
    try { localStorage.setItem(STATE_KEY, JSON.stringify(next)); } catch (e) {}
  }

  function isAndroidDevice() {
    return typeof navigator !== 'undefined' && /Android/i.test(navigator.userAgent || '');
  }

  function dispatchDeepLink(url) {
    if (!isAndroidDevice()) return false;
    try {
      const a = document.createElement('a');
      a.href = url;
      a.style.display = 'none';
      document.body.appendChild(a);
      a.click();
      setTimeout(() => a.remove(), 200);
      return true;
    } catch (e) {
      return false;
    }
  }

  window.LockedInNative = {
    startFocusSession(configJson) {
      let cfg = {};
      try {
        cfg = typeof configJson === 'string' ? JSON.parse(configJson) : (configJson || {});
      } catch (e) {}
      const minutes = Math.max(1, Math.min(240, Number(cfg.minutes || 25)));
      const allowlist = Array.isArray(cfg.allowlist) ? cfg.allowlist : readLocalState().allowlist;
      writeLocalState({ isFocusing: true, minutes, allowlist, startedAt: Date.now() });

      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.startFocusSession === 'function') {
        return window.AndroidFocusBridge.startFocusSession(JSON.stringify({ minutes, allowlist }));
      }
      const allowParam = encodeURIComponent((allowlist || []).join(','));
      return dispatchDeepLink(`lockedin://focus/start?minutes=${minutes}&allow=${allowParam}`);
    },

    stopFocusSession() {
      const cur = readLocalState();
      writeLocalState({ ...cur, isFocusing: false });

      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.stopFocusSession === 'function') {
        return window.AndroidFocusBridge.stopFocusSession();
      }
      return dispatchDeepLink('lockedin://focus/stop');
    },

    setAllowlist(json) {
      let list = [];
      try {
        list = typeof json === 'string' ? JSON.parse(json) : (Array.isArray(json) ? json : []);
      } catch (e) {}
      const cur = readLocalState();
      writeLocalState({ ...cur, allowlist: list });

      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.setAllowlist === 'function') {
        return window.AndroidFocusBridge.setAllowlist(JSON.stringify(list));
      }
      return dispatchDeepLink(`lockedin://focus/allowlist?packages=${encodeURIComponent(list.join(','))}`);
    },

    getFocusState() {
      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.getFocusState === 'function') {
        try { return JSON.parse(window.AndroidFocusBridge.getFocusState()); } catch (e) {}
      }
      return readLocalState();
    },

    openAndroidPermissions() {
      return dispatchDeepLink('lockedin://focus/permissions');
    }
  };
})();
