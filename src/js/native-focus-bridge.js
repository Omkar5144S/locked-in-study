/**
 * src/js/native-focus-bridge.js
 * Web <-> Android Native bridge for LOCKED-IN TWA/APK.
 * Uses window.AndroidFocusBridge if running inside a WebView shell, or
 * dispatches the `lockedin://focus/...` custom URL scheme in TWA mode.
 */
(function () {
  const STATE_KEY = 'lockedin_native_focus_state';
  const ALLOWLIST_KEY = 'lockedin_native_allowlist';
  const ALLOWLIST_LABELS_KEY = 'lockedin_native_allowlist_labels';
  const PERMS_KEY = 'lockedin_native_perms';
  const GUARD_ENABLED_KEY = 'lockedin_native_guard_enabled';
  const STRICT_WEB_SHAME_KEY = 'lockedin_strict_web_shame';

  const OWN_PACKAGE = 'app.omkar.lockedin';
  const PROTECTED_PACKAGES = [
    OWN_PACKAGE,
    'com.android.chrome',
    'com.android.systemui',
    'com.android.settings',
    'com.android.permissioncontroller',
    'com.google.android.permissioncontroller',
    'com.google.android.gms',
    'com.android.dialer',
    'com.google.android.dialer',
    'com.android.camera',
    'com.android.deskclock',
    'com.google.android.deskclock'
  ];
  const PROTECTED_SET = new Set(PROTECTED_PACKAGES);
  const PROTECTED_LABELS = {
    [OWN_PACKAGE]: 'LOCKED-IN',
    'com.android.chrome': 'Chrome',
    'com.android.systemui': 'System UI',
    'com.android.settings': 'Settings',
    'com.android.permissioncontroller': 'Permissions',
    'com.google.android.permissioncontroller': 'Permissions',
    'com.google.android.gms': 'Google Play Services',
    'com.android.dialer': 'Phone',
    'com.google.android.dialer': 'Phone',
    'com.android.camera': 'Camera',
    'com.android.deskclock': 'Clock',
    'com.google.android.deskclock': 'Clock'
  };
  const DEFAULT_ALLOWLIST = [
    ...PROTECTED_PACKAGES,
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

  function isProtectedPackage(pkg) {
    return PROTECTED_SET.has(String(pkg || '').trim());
  }

  function normalizeAllowlist(list) {
    const set = new Set(PROTECTED_PACKAGES);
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
    return normalizeAllowlist(DEFAULT_ALLOWLIST);
  }

  function saveAllowlist(list) {
    const clean = normalizeAllowlist(list);
    try { localStorage.setItem(ALLOWLIST_KEY, JSON.stringify(clean)); } catch (e) {}
    return clean;
  }

  function getAllowlistLabels() {
    const map = { ...PROTECTED_LABELS };
    PRESETS.forEach((p) => { map[p.pkg] = p.label; });
    try {
      const saved = JSON.parse(localStorage.getItem(ALLOWLIST_LABELS_KEY) || '{}');
      if (saved && typeof saved === 'object') {
        Object.assign(map, saved);
      }
    } catch (e) {}
    return map;
  }

  function saveAllowlistLabels(mapObj) {
    if (!mapObj || typeof mapObj !== 'object') return;
    const merged = getAllowlistLabels();
    Object.assign(merged, mapObj);
    try { localStorage.setItem(ALLOWLIST_LABELS_KEY, JSON.stringify(merged)); } catch (e) {}
  }

  function getFriendlyAppName(pkg) {
    const labels = getAllowlistLabels();
    if (labels[pkg]) return labels[pkg];
    const parts = String(pkg || '').split('.').filter(Boolean);
    const tail = parts[parts.length - 1] || pkg;
    return tail.charAt(0).toUpperCase() + tail.slice(1);
  }

  function getConfirmedPerms() {
    try {
      const raw = JSON.parse(localStorage.getItem(PERMS_KEY) || 'null');
      if (raw && typeof raw === 'object') {
        return { usage: !!raw.usage, overlay: !!raw.overlay, battery: !!raw.battery };
      }
    } catch (e) {}
    return { usage: false, overlay: false, battery: false };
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
    const inApp = !!(
      window.__LOCKEDIN_APP_CONTEXT__ ||
      document.documentElement?.classList?.contains('app-context') ||
      window.AndroidFocusBridge
    );
    if (!inApp) return false;
    try {
      window.__LOCKEDIN_DEEPLINK_AT__ = Date.now();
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

  const SHIELD_PREFS_KEY = 'lockedin_native_shield_prefs';
  const ALLOWED_CHANNELS_KEY = 'lockedin_allowed_yt_channels';
  const DEFAULT_ALLOWED_CHANNELS = [
    'Physics Wallah', 'Mohit Tyagi', '3Blue1Brown', 'Khan Academy',
    'Unacademy', 'MIT OpenCourseWare', 'Gate Smashers', 'Neso Academy',
    'Apna College', 'CodeWithHarry'
  ];

  function getAllowedChannels() {
    try {
      const raw = JSON.parse(localStorage.getItem(ALLOWED_CHANNELS_KEY) || 'null');
      if (Array.isArray(raw) && raw.length) return raw;
    } catch (e) {}
    return [...DEFAULT_ALLOWED_CHANNELS];
  }

  function saveAllowedChannels(list) {
    const clean = Array.from(new Set((Array.isArray(list) ? list : []).map(x => String(x || '').trim()).filter(Boolean)));
    try { localStorage.setItem(ALLOWED_CHANNELS_KEY, JSON.stringify(clean)); } catch (e) {}
    const bridge = getRawNativeBridge();
    if (bridge && typeof bridge.setAllowedChannels === 'function') {
      try { bridge.setAllowedChannels(JSON.stringify(clean)); } catch (e) {}
    }
    return clean;
  }

  function getShieldPrefs() {
    try {
      const raw = JSON.parse(localStorage.getItem(SHIELD_PREFS_KEY) || 'null');
      if (raw && typeof raw === 'object') {
        return {
          blockShorts: raw.blockShorts !== false,
          youtubeStudyOnly: !!raw.youtubeStudyOnly,
          silentShortsAutoBack: !!raw.silentShortsAutoBack,
          blockAdultSites: raw.blockAdultSites !== false,
          antiUninstall: !!raw.antiUninstall
        };
      }
    } catch (e) {}
    return { blockShorts: true, youtubeStudyOnly: false, silentShortsAutoBack: false, blockAdultSites: true, antiUninstall: false };
  }

  function setShieldPref(key, val) {
    const prefs = getShieldPrefs();
    prefs[key] = !!val;
    try { localStorage.setItem(SHIELD_PREFS_KEY, JSON.stringify(prefs)); } catch (e) {}
    const bridge = getRawNativeBridge();
    if (key === 'youtubeStudyOnly' && bridge && typeof bridge.setYoutubeStudyOnly === 'function') {
      try { bridge.setYoutubeStudyOnly(!!val); } catch (e) {}
    } else if (key === 'blockShorts' && bridge && typeof bridge.setBlockShorts === 'function') {
      try { bridge.setBlockShorts(!!val); } catch (e) {}
    } else if (key === 'silentShortsAutoBack' && bridge && typeof bridge.setSilentShortsAutoBack === 'function') {
      try { bridge.setSilentShortsAutoBack(!!val); } catch (e) {}
    }
    return prefs;
  }

  function getRawNativeBridge() {
    if (typeof window === 'undefined') return null;
    const candidates = [
      window.LockedInAndroid,
      window.AndroidBridge,
      window.NativeFocus,
      window.LockedInNative
    ];
    for (const candidate of candidates) {
      if (!candidate || candidate.__isLockedInApi) continue;
      if (typeof candidate.syncFocusState === 'function'
        || typeof candidate.checkLatestReleaseNative === 'function'
        || typeof candidate.getAppVersion === 'function') {
        return candidate;
      }
    }
    return null;
  }

  const USAGE_CATEGORIES_KEY = 'lockedin_usage_app_categories';

  function getUsageCategoryOverrides() {
    try {
      const parsed = JSON.parse(localStorage.getItem(USAGE_CATEGORIES_KEY) || '{}');
      return parsed && typeof parsed === 'object' ? parsed : {};
    } catch (e) {
      return {};
    }
  }

  function setUsageCategoryOverride(pkg, category) {
    const cleanPkg = String(pkg || '').trim();
    if (!cleanPkg) return getUsageCategoryOverrides();
    const map = getUsageCategoryOverrides();
    if (category === 'study' || category === 'distracting' || category === 'other') {
      map[cleanPkg] = category;
    } else {
      delete map[cleanPkg];
    }
    try { localStorage.setItem(USAGE_CATEGORIES_KEY, JSON.stringify(map)); } catch (e) {}
    return map;
  }

  const api = {
    OWN_PACKAGE,
    PROTECTED_PACKAGES,
    PRESETS,
    isAndroid: isAndroidDevice,
    isNativeShell() {
      return !!(getRawNativeBridge() || window.__LOCKEDIN_NATIVE_STATE__?.isNativeShell);
    },
    isProtectedPackage,
    isGuardEnabled,
    setGuardEnabled,
    isStrictWebShameEnabled,
    setStrictWebShameEnabled,
    getAllowlist,
    getAllowlistLabels,
    getFriendlyAppName(pkg) {
      const bridge = getRawNativeBridge();
      const labels = getAllowlistLabels();
      if (labels[pkg]) return labels[pkg];
      if (bridge && typeof bridge.getAppLabel === 'function') {
        try {
          const resolved = String(bridge.getAppLabel(String(pkg || '')) || '').trim();
          if (resolved) {
            saveAllowlistLabels({ [pkg]: resolved });
            return resolved;
          }
        } catch (e) {}
      }
      return getFriendlyAppName(pkg);
    },
    resolveAllowlistLabels() {
      const bridge = getRawNativeBridge();
      const list = getAllowlist();
      if (bridge && typeof bridge.getAppLabelsJson === 'function') {
        try {
          const parsed = JSON.parse(bridge.getAppLabelsJson(JSON.stringify(list)) || '{}');
          if (parsed && typeof parsed === 'object') {
            saveAllowlistLabels(parsed);
            return parsed;
          }
        } catch (e) {}
      }
      return getAllowlistLabels();
    },
    getConfirmedPerms,
    setConfirmedPerm,
    getAllowedChannels,
    saveAllowedChannels,
    getShieldPrefs() {
      const base = getShieldPrefs();
      const injected = typeof window !== 'undefined' ? window.__LOCKEDIN_NATIVE_STATE__?.shieldPrefs : null;
      if (injected && typeof injected === 'object' && !localStorage.getItem(SHIELD_PREFS_KEY)) {
        return { ...base, ...injected };
      }
      return base;
    },
    setShieldPref,

    getNativePermissionStatuses() {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.getPermissionStatuses === 'function') {
        try { return JSON.parse(bridge.getPermissionStatuses()); } catch (e) {}
      }
      const injected = typeof window !== 'undefined' ? window.__LOCKEDIN_NATIVE_STATE__?.permissions : null;
      return injected && typeof injected === 'object' ? injected : null;
    },

    openNativeSystemSettings(screen) {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.openSystemSettings === 'function') {
        try {
          bridge.openSystemSettings(String(screen || ''));
          return true;
        } catch (e) {}
      }
      return false;
    },

    getNativeAppVersion() {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.getAppVersion === 'function') {
        try { return JSON.parse(bridge.getAppVersion()); } catch (e) {}
      }
      const injected = typeof window !== 'undefined' ? window.__LOCKEDIN_NATIVE_STATE__ : null;
      if (injected && injected.versionName) {
        return {
          versionName: injected.versionName,
          versionCode: injected.versionCode,
          packageName: injected.packageName || OWN_PACKAGE
        };
      }
      return null;
    },

    getAppVersion() {
      return api.getNativeAppVersion();
    },

    getAppIconBase64(packageName) {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.getAppIconBase64 === 'function') {
        try { return bridge.getAppIconBase64(String(packageName || '')) || ''; } catch (e) {}
      }
      return '';
    },

    getDailyUsageStats(days = 1) {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.getDailyUsageStats === 'function') {
        try { return JSON.parse(bridge.getDailyUsageStats(Math.max(1, Math.min(7, Number(days) || 1)))); } catch (e) {}
      }
      return null;
    },

    getUsageCategoryOverrides,
    setUsageCategoryOverride,

    checkForAppUpdate() {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.checkForAppUpdate === 'function') {
        try {
          bridge.checkForAppUpdate();
          return true;
        } catch (e) {}
      }
      return false;
    },

    startAppUpdateDownload() {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.startAppUpdateDownload === 'function') {
        try {
          bridge.startAppUpdateDownload();
          return true;
        } catch (e) {}
      }
      return false;
    },

    checkLatestReleaseNative() {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.checkLatestReleaseNative === 'function') {
        try {
          bridge.checkLatestReleaseNative();
          return true;
        } catch (e) {}
      }
      return false;
    },

    downloadAndInstallUpdate(apkUrl, versionLabel) {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.downloadAndInstallUpdate === 'function') {
        try {
          bridge.downloadAndInstallUpdate(String(apkUrl || ''), String(versionLabel || ''));
          return true;
        } catch (e) {}
      }
      return false;
    },

    setSystemBarTheme(hexColor, isLight) {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.setSystemBarTheme === 'function') {
        try {
          bridge.setSystemBarTheme(String(hexColor || '#090B10'), !!isLight);
          return true;
        } catch (e) {}
      }
      return false;
    },

    setKeepScreenOn(keepOn) {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.setKeepScreenOn === 'function') {
        try {
          bridge.setKeepScreenOn(!!keepOn);
          return true;
        } catch (e) {}
      }
      return false;
    },

    saveAndShareReceipt(base64Png, mode = 'both') {
      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.saveAndShareReceipt === 'function') {
        try {
          return !!bridge.saveAndShareReceipt(String(base64Png || ''), String(mode || 'both'));
        } catch (e) {}
      }
      return false;
    },

    startFocusSession(configJson) {
      let cfg = {};
      try {
        cfg = typeof configJson === 'string' ? JSON.parse(configJson) : (configJson || {});
      } catch (e) {}
      const minutes = Math.max(1, Math.min(240, Number(cfg.minutes || 25)));
      const rawSeconds = Number(cfg.seconds);
      const seconds = Math.max(60, Math.min(240 * 60, Math.round(rawSeconds > 0 ? rawSeconds : minutes * 60)));
      const allowlist = Array.isArray(cfg.allowlist) ? saveAllowlist(cfg.allowlist) : getAllowlist();
      const shield = getShieldPrefs();
      const channels = getAllowedChannels();
      writeLocalState({ isFocusing: true, minutes, seconds, allowlist, startedAt: Date.now() });

      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.syncFocusState === 'function') {
        try {
          if (typeof bridge.setYoutubeStudyOnly === 'function') {
            bridge.setYoutubeStudyOnly(!!shield.youtubeStudyOnly);
          }
          bridge.syncFocusState(
            true,
            seconds,
            JSON.stringify(allowlist),
            JSON.stringify(channels),
            !!shield.blockShorts,
            !!shield.blockAdultSites
          );
          return true;
        } catch (e) {}
      }
      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.startFocusSession === 'function') {
        return window.AndroidFocusBridge.startFocusSession(JSON.stringify({ minutes, seconds, allowlist }));
      }
      const allowParam = encodeURIComponent(allowlist.join(','));
      return dispatchDeepLink(`lockedin://focus/start?minutes=${minutes}&seconds=${seconds}&allow=${allowParam}`);
    },

    stopFocusSession() {
      const cur = readLocalState();
      writeLocalState({ ...cur, isFocusing: false });
      const shield = getShieldPrefs();

      const bridge = getRawNativeBridge();
      if (bridge && typeof bridge.syncFocusState === 'function') {
        try {
          bridge.syncFocusState(
            false,
            0,
            JSON.stringify(getAllowlist()),
            JSON.stringify(getAllowedChannels()),
            !!shield.blockShorts,
            !!shield.blockAdultSites
          );
          return true;
        } catch (e) {}
      }
      if (window.AndroidFocusBridge && typeof window.AndroidFocusBridge.stopFocusSession === 'function') {
        return window.AndroidFocusBridge.stopFocusSession();
      }
      return dispatchDeepLink('lockedin://focus/stop');
    },

    // 4.2.3: native presence heartbeat, so roommates can see
    // "connected / studying on YouTube" while LOCKED-IN is backgrounded.
    startPresence(info = {}) {
      if (!isAndroidDevice() && !window.AndroidFocusBridge) return false;
      const cfg = (window.FirebaseSync && typeof window.FirebaseSync.getSavedConfig === 'function')
        ? window.FirebaseSync.getSavedConfig() : null;
      const apiKey = cfg && cfg.apiKey ? String(cfg.apiKey) : '';
      const rawRoom = info.roomId || (window.WebRTCRoom && window.WebRTCRoom.roomId) || '';
      const room = window.normalizeRoomCode
        ? window.normalizeRoomCode(rawRoom, '')
        : String(rawRoom).trim().toUpperCase().replace(/[^A-Z0-9_-]/g, '').slice(0, 24);
      const peer = String(info.peerId || (window.WebRTCRoom && window.WebRTCRoom.peerId) || '')
        .trim().slice(0, 100);
      const name = String(info.displayName || localStorage.getItem('lockedin_display_name') || 'Scholar')
        .trim().slice(0, 50);
      if (!room || !peer || !apiKey) return false;
      return dispatchDeepLink(
        'lockedin://focus/presence-start?room=' + encodeURIComponent(room) +
        '&peer=' + encodeURIComponent(peer) +
        '&name=' + encodeURIComponent(name) +
        '&key=' + encodeURIComponent(apiKey)
      );
    },

    stopPresence() {
      if (!isAndroidDevice() && !window.AndroidFocusBridge) return false;
      return dispatchDeepLink('lockedin://focus/presence-stop');
    },

    setAllowlist(json, options = {}) {
      let list = [];
      try {
        list = typeof json === 'string' ? JSON.parse(json) : (Array.isArray(json) ? json : []);
      } catch (e) {}
      const clean = saveAllowlist(list);
      const cur = readLocalState();
      writeLocalState({ ...cur, allowlist: clean });

      const syncNative = !options || options.syncNative !== false;
      if (!syncNative) return true;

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

    openAppPicker() {
      const selected = encodeURIComponent(getAllowlist().join(','));
      return dispatchDeepLink(`lockedin://focus/pick-apps?selected=${selected}`);
    },

    syncAllowlist() {
      return dispatchDeepLink('lockedin://focus/sync-allowlist');
    },

    syncPermissionStatus() {
      return dispatchDeepLink('lockedin://focus/sync-status');
    },

    openBatterySettings() {
      return dispatchDeepLink('lockedin://focus/permissions?target=battery');
    },

    openSetupGuide() {
      return dispatchDeepLink('lockedin://focus/onboarding');
    },

    openAndroidPermissions(target = '') {
      const q = target ? `?target=${encodeURIComponent(target)}` : '';
      return dispatchDeepLink(`lockedin://focus/permissions${q}`);
    },

    parseAndApplyReturnUrlParams() {
      if (typeof window === 'undefined' || !window.location || !window.location.search) return false;
      const params = new URLSearchParams(window.location.search);
      const keys = ['fg_allowlist', 'fg_allowlist_labels', 'fg_usage', 'fg_overlay', 'fg_battery'];
      if (!keys.some((k) => params.has(k))) return false;

      if (params.has('fg_allowlist')) {
        const pkgs = (params.get('fg_allowlist') || '').split(',').map((s) => s.trim()).filter(Boolean);
        const rawLabels = (params.get('fg_allowlist_labels') || '').split('|');
        if (pkgs.length && rawLabels.length) {
          const map = {};
          pkgs.forEach((pkg, idx) => {
            if (rawLabels[idx]) map[pkg] = rawLabels[idx].trim();
          });
          saveAllowlistLabels(map);
        }
        api.setAllowlist(pkgs, { syncNative: false });
      }

      const curPerms = getConfirmedPerms();
      if (params.has('fg_usage')) curPerms.usage = params.get('fg_usage') === '1';
      if (params.has('fg_overlay')) curPerms.overlay = params.get('fg_overlay') === '1';
      if (params.has('fg_battery')) curPerms.battery = params.get('fg_battery') === '1';
      try { localStorage.setItem(PERMS_KEY, JSON.stringify(curPerms)); } catch (e) {}

      keys.forEach((k) => params.delete(k));
      const nextSearch = params.toString();
      const cleanUrl = window.location.pathname + (nextSearch ? `?${nextSearch}` : '') + (window.location.hash || '');
      try {
        window.history.replaceState(null, '', cleanUrl);
      } catch (e) {}
      return true;
    }
  };

  window.LockedInNative = api;
  api.__isLockedInApi = true;
  api.parseAndApplyReturnUrlParams();
})();
