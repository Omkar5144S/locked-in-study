/**
 * notifications.js — standalone study reminder + break alert scheduler.
 * Supports Browser Notifications and Capacitor LocalNotifications when present.
 * Denied/unsupported states resolve to a status string; never throw to callers.
 */
(function (global) {
  'use strict';

  /** @typedef {'unsupported'|'default'|'granted'|'denied'} PermissionStatus */

  var KEYS = {
    dailyEnabled: 'lockedin_fb_daily_reminder',
    dailyTime: 'lockedin_fb_daily_time', // "HH:MM" local time
    breakAlerts: 'lockedin_fb_break_alerts'
  };

  var DEFAULT_TIME = '09:00';
  var timer = null;
  var statusListeners = [];

  /** @param {string} key @param {string} fallback @returns {string} */
  function read(key, fallback) {
    try {
      var v = global.localStorage && global.localStorage.getItem(key);
      return v === null || v === undefined ? fallback : String(v);
    } catch (e) {
      return fallback;
    }
  }

  /** @param {string} key @param {string} value */
  function write(key, value) {
    try {
      if (global.localStorage) global.localStorage.setItem(key, String(value));
    } catch (e) { /* storage disabled — keep in-memory config */ }
  }

  /** @returns {object|null} */
  function localNotificationsPlugin() {
    var c = global.Capacitor;
    return (c && c.Plugins && c.Plugins.LocalNotifications) || global.LocalNotifications || null;
  }

  /** @returns {PermissionStatus} */
  function currentStatus() {
    var p = localNotificationsPlugin();
    if (p) {
      // Capacitor permission state is only reliable after a request; cached result below.
      return cachedCapacitorStatus || 'default';
    }
    if (!('Notification' in global)) return 'unsupported';
    try {
      var perm = global.Notification.permission;
      return perm === 'granted' || perm === 'denied' || perm === 'default' ? perm : 'default';
    } catch (e) {
      return 'unsupported';
    }
  }

  /** @type {PermissionStatus|null} */
  var cachedCapacitorStatus = null;

  /** @param {PermissionStatus} value */
  function emitStatus(value) {
    statusListeners.forEach(function (fn) {
      try { fn(value); } catch (e) { /* listener must not break scheduler */ }
    });
    try {
      global.dispatchEvent(new CustomEvent('lockedin:notification-status', { detail: { status: value } }));
    } catch (e) { /* CustomEvent unavailable in very old browsers */ }
  }

  /**
   * Ask for permission. Capacitor first, then browser API.
   * @returns {Promise<PermissionStatus>} always resolves
   */
  function requestPermission() {
    var plugin = localNotificationsPlugin();
    if (plugin && typeof plugin.requestPermissions === 'function') {
      try {
        return Promise.resolve(plugin.requestPermissions()).then(function (res) {
          var granted = false;
          if (res && res.results && res.results.LocalNotifications) {
            granted = String(res.results.LocalNotifications) === 'granted';
          } else if (res && res.LocalNotifications) {
            granted = String(res.LocalNotifications) === 'granted';
          } else if (res === 'granted') {
            granted = true;
          }
          cachedCapacitorStatus = granted ? 'granted' : 'denied';
          emitStatus(cachedCapacitorStatus);
          return cachedCapacitorStatus;
        }).catch(function () {
          cachedCapacitorStatus = 'denied';
          emitStatus(cachedCapacitorStatus);
          return cachedCapacitorStatus;
        });
      } catch (e) {
        cachedCapacitorStatus = 'denied';
        emitStatus(cachedCapacitorStatus);
        return Promise.resolve(cachedCapacitorStatus);
      }
    }

    if (!('Notification' in global)) {
      emitStatus('unsupported');
      return Promise.resolve('unsupported');
    }

    try {
      var maybe = global.Notification.requestPermission(function (perm) {
        emitStatus(/** @type {PermissionStatus} */ (perm));
      });
      if (maybe && typeof maybe.then === 'function') {
        return maybe.then(function (perm) {
          var s = /** @type {PermissionStatus} */ (perm);
          emitStatus(s);
          return s;
        }).catch(function () {
          emitStatus('denied');
          return 'denied';
        });
      }
      // Legacy callback-only API: status arrives via the callback above.
      return Promise.resolve(currentStatus());
    } catch (e) {
      emitStatus('denied');
      return Promise.resolve('denied');
    }
  }

  /** @param {string} title @param {string} body */
  function show(title, body) {
    var plugin = localNotificationsPlugin();
    if (plugin && typeof plugin.schedule === 'function') {
      try {
        var r = plugin.schedule({
          notifications: [{
            id: Date.now() % 100000,
            title: title,
            body: body,
            schedule: { at: new Date(Date.now() + 1000) }
          }]
        });
        if (r && typeof r.catch === 'function') r.catch(function () {});
        return;
      } catch (e) { /* fall through to browser notification */ }
    }
    if ('Notification' in global && global.Notification.permission === 'granted') {
      try {
        if (global.navigator && global.navigator.serviceWorker && global.navigator.serviceWorker.ready) {
          global.navigator.serviceWorker.ready.then(function (reg) {
            try { reg.showNotification(title, { body: body }); } catch (e) { /* noop */ }
          }).catch(function () {
            try { new global.Notification(title, { body: body }); } catch (e) { /* noop */ }
          });
          return;
        }
        new global.Notification(title, { body: body });
      } catch (e) { /* notification blocked by platform */ }
    }
  }

  /** @returns {Date|null} next local occurrence of the configured HH:MM. */
  function nextOccurrence() {
    var parts = read(KEYS.dailyTime, DEFAULT_TIME).split(':');
    var hour = parseInt(parts[0], 10);
    var minute = parseInt(parts[1], 10);
    if (!isFinite(hour) || !isFinite(minute) || hour < 0 || hour > 23 || minute < 0 || minute > 59) return null;
    var now = new Date();
    var at = new Date(now.getFullYear(), now.getMonth(), now.getDate(), hour, minute, 0, 0);
    if (at <= now) at.setDate(at.getDate() + 1);
    return at;
  }

  /** Schedule/replace the daily study reminder. */
  function scheduleDaily() {
    clearTimer();
    if (read(KEYS.dailyEnabled, 'false') !== 'true') return;
    var status = currentStatus();
    if (status !== 'granted') return;

    var plugin = localNotificationsPlugin();
    if (plugin && typeof plugin.schedule === 'function') {
      try {
        var r = plugin.schedule({
          notifications: [{
            id: 424242,
            title: '📚 Locked-In study reminder',
            body: 'Your daily focus block is waiting. Lock in.',
            schedule: { at: nextOccurrence() || new Date(Date.now() + 3600000), repeats: true, every: 'day' }
          }]
        });
        if (r && typeof r.catch === 'function') r.catch(function () {});
        return;
      } catch (e) { /* fall back to in-page timer */ }
    }

    var at = nextOccurrence();
    if (!at) return;
    var delay = at.getTime() - Date.now();
    if (delay < 0 || delay > 2147483647) return; // setTimeout limit
    timer = global.setTimeout(function () {
      show('📚 Locked-In study reminder', 'Your daily focus block is waiting. Lock in.');
      scheduleDaily(); // roll to next day
    }, delay);
  }

  function clearTimer() {
    if (timer !== null) {
      try { global.clearTimeout(timer); } catch (e) { /* noop */ }
      timer = null;
    }
  }

  var StudyNotifications = {
    /** @returns {PermissionStatus} */
    status: currentStatus,
    requestPermission: requestPermission,
    /** @param {(status: PermissionStatus) => void} fn @returns {() => void} unsubscribe */
    onStatusChange: function (fn) {
      if (typeof fn !== 'function') return function () {};
      statusListeners.push(fn);
      return function () {
        var i = statusListeners.indexOf(fn);
        if (i > -1) statusListeners.splice(i, 1);
      };
    },
    isDailyEnabled: function () { return read(KEYS.dailyEnabled, 'false') === 'true'; },
    /** @param {boolean} value */
    setDailyEnabled: function (value) {
      write(KEYS.dailyEnabled, value ? 'true' : 'false');
      if (value && currentStatus() === 'default') {
        requestPermission().then(scheduleDaily);
      } else {
        scheduleDaily();
      }
    },
    getDailyTime: function () { return read(KEYS.dailyTime, DEFAULT_TIME); },
    /** @param {string} value HH:MM */
    setDailyTime: function (value) {
      if (/^([01]\d|2[0-3]):[0-5]\d$/.test(String(value))) write(KEYS.dailyTime, String(value));
      scheduleDaily();
    },
    areBreakAlertsEnabled: function () { return read(KEYS.breakAlerts, 'true') !== 'false'; },
    /** @param {boolean} value */
    setBreakAlertsEnabled: function (value) { write(KEYS.breakAlerts, value ? 'true' : 'false'); },
    /** Gentle break alert. @param {string} [body] */
    breakAlert: function (body) {
      if (!StudyNotifications.areBreakAlertsEnabled()) return;
      show('☕ Break time', body || 'Stand up, stretch, hydrate. Focus resumes soon.');
    },
    /** Immediate study reminder (test / manual). */
    dailyAlert: function () {
      show('📚 Locked-In study reminder', 'Your daily focus block is waiting. Lock in.');
    },
    scheduleDaily: scheduleDaily,
    isCapacitorAvailable: function () { return !!localNotificationsPlugin(); }
  };

  global.addEventListener('lockedin:reminder', function (e) {
    var d = e && e.detail;
    if (!d || typeof d.type !== 'string') return;
    if (d.type === 'break') StudyNotifications.breakAlert(d.body);
    else if (d.type === 'daily') StudyNotifications.dailyAlert();
  });

  global.addEventListener('load', scheduleDaily);
  if (document.readyState === 'complete') scheduleDaily();

  global.StudyNotifications = StudyNotifications;
})(typeof window !== 'undefined' ? window : globalThis);
