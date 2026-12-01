/**
 * src/js/native-focus-bridge.js
 * Web <-> Android Native bridge for LOCKED-IN TWA/APK.
 * Uses window.AndroidFocusBridge if running inside a WebView shell, or
 * dispatches the `lockedin://focus/...` custom URL scheme in TWA mode.
 */
(function () {
  const STATE_KEY = 'lockedin_native_focus_state';
  const ALLOWLIST_KEY = 'lockedin_native_allowlist';
  const PERMS_KEY = 'lockedin_native_perms';
  const GUARD_ENABLED_KEY = 'lockedin_native_guard_enabled';
  const STRICT_WEB_SHAME_KEY = 'lockedin_strict_web_shame';

  const OWN_PACKAGE = 'app.omkar.lockedin';
  const DEFAULT_ALLOWLIST = [
    OWN_PACKAGE,
    'com.android.chrome',
    'com.google.android.youtube'
  ];

  const PRESETS = [
    { id: 'youtube', label: 'YouTube', pkg: 'com.google.android.youtube' },
    { id: 'chrome', label: 'Chrome', pkg: 'com.android.chrome' },
    { id: 'ytmusic', label: 'YT Music', pkg: 'com.google.android.apps.youtube.music' },
    { id: 'meet', label: 'Google Meet', pkg: 'com.google.android.apps.meetings' },
    { id: 'zoom', label: 'Zoom', pkg: 'us.zoom.videomeetings' },
    { id: 'pw', label: 'Physics Wallah', pkg: 'xyz.penpencil.physicswala' },
    { id: 'notion', label: 'Notion', pkg: 'notion.id' },
    { id: 'docs', label: 'Google Docs', pkg: 'com.google.android.apps.docs.editors.docs' }
  ];

  function isAndroidDevice() {
    return typeof navigator !== 'undefined' && /Android/i.test(navigator.userAgent || '');
  }

  function normalizeAllowlist(list) {
    const set = new Set([OWN_PACKAGE]);
    if (Array.isArray(list)) {
      list.forEach((item) => {
        const clean = String(item || '').trim();
        if (clean) set.add(clean);
      });
    }
    return Array.from(set);
  }

  function getAllowlist() {
    try {
      const raw = localStorage.getItem(ALLOWLIST_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (Array.isArray(parsed)) return normalizeAllowlist(parsed);
      }
    } catch (e) {}
    return [...DEFAULT_ALLOWLIST];
  }

  function saveAllowlist(list) {
    const clean = normalizeAllowlist(list);
    try { localStorage.setItem(ALLOWLIST_KEY, JSON.stringify(clean)); } catch (e) {}
    return clean;
  }

  function getConfirmedPerms() {
    try {
      const raw = JSON.parse(localStorage.getItem(PERMS_KEY) || 'null');
      if (raw && typeof raw === 'object') {
        return { usage: !!raw.usage, overlay: !!raw.overlay };
      }
    } catch (e) {}
    return { usage: false, overlay: false };
  }

  function setConfirmedPerm(key, val) {
    const cur = getConfirmedPerms();
    cur[key] = !!val;
    try { localStorage.setItem(PERMS_KEY, JSON.stringify(cur)); } catch (e) {}
    return cur;
  }

  function isGuardEnabled() {
    try {
      const raw = localStorage.getItem(GUARD_ENABLED_KEY);
      if (raw === '0' || raw === 'false') return false;
      if (raw === '1' || raw === 'true') return true;
    } catch (e) {}
    return isAndroidDevice();
  }

  function setGuardEnabled(enabled) {
    try { localStorage.setItem(GUARD_ENABLED_KEY, enabled ? '1' : '0'); } catch (e) {}
    return !!enabled;
  }

  function isStrictWebShameEnabled() {
    try {
      const raw = localStorage.getItem(STRICT_WEB_SHAME_KEY);
      if (raw === '0' || raw === 'false') return false;
      if (raw === '1' || raw === 'true') return true;
    } catch (e) {}
    // Default OFF on Android so allowed study apps (PW/YouTube) don't trigger immediate web shame; ON on desktop web
    return !isAndroidDevice();
  }

  function setStrictWebShameEnabled(enabled) {
    try { localStorage.setItem(STRICT_WEB_SHAME_KEY, enabled ? '1' : '0'); } catch (e) {}
    return !!enabled;
  }

  function readLocalState() {
    try {
      const saved = JSON.parse(localStorage.getItem(STATE_KEY) || 'null');
      if (saved && typeof saved === 'object') {
        return { ...saved, allowlist: getAllowlist() };
      }
    } catch (e) {}
    return { isFocusing: false, allowlist: getAllowlist() };
  }

  function writeLocalState(next) {
    try { localStorage.setItem(STATE_KEY, JSON.stringify(next)); } catch (e) {}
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
    OWN_PACKAGE,
    PRESETS,
    isAndroid: isAndroidDevice,
    isGuardEnabled,
    setGuardEnabled,
    isStrictWebShameEnabled,
    setStrictWebShameEnabled,
    getAllowlist,
    getConfirmedPerms,
    setConfirmedPerm,

    startFocusSession(configJson) {
      let cfg = {};
      try {
        cfg = typeof configJson === 'string' ? JSON.parse(configJson) : (configJson || {});
      } catch (e) {}
      const minutes = Math.max(1, Math.min(240, Number(cfg.minutes || 25)));
      const allowlist = Array.isArray(cfg.allowlist) ? saveAllowlist(cfg.allowlist) : getAllowlist();
      writeLocalState({ isFocusing: true, minutes, allowlist, startedAt: Date.now() });

      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.startFocusSession === 'function') {
        return window.AndroidFocusBridge.startFocusSession(JSON.stringify({ minutes, allowlist }));
      }
      const allowParam = encodeURIComponent(allowlist.join(','));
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
      const clean = saveAllowlist(list);
      const cur = readLocalState();
      writeLocalState({ ...cur, allowlist: clean });

      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.setAllowlist === 'function') {
        return window.AndroidFocusBridge.setAllowlist(JSON.stringify(clean));
      }
      return dispatchDeepLink(`lockedin://focus/allowlist?packages=${encodeURIComponent(clean.join(','))}`);
    },

    getFocusState() {
      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.getFocusState === 'function') {
        try { return JSON.parse(window.AndroidFocusBridge.getFocusState()); } catch (e) {}
      }
      return readLocalState();
    },

    openAndroidPermissions(target = '') {
      const q = target ? `?target=${encodeURIComponent(target)}` : '';
      return dispatchDeepLink(`lockedin://focus/permissions${q}`);
    }
  };
})();
