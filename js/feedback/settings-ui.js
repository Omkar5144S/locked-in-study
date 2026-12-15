/**
 * settings-ui.js — isolated Preferences panel for feedback + reminders + shortcuts.
 * Self-injects a small launcher; never edits the existing Settings modal or any core file.
 */
(function (global) {
  'use strict';

  var PANEL_ID = 'lockedin-feedback-preferences';
  var LAUNCHER_ID = 'lockedin-feedback-launcher';

  function ready(fn) {
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', fn, { once: true });
    else fn();
  }

  /** @param {string} s */
  function escapeHtml(s) {
    return String(s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }

  function row(label, hint, control) {
    return '<label style="display:flex;justify-content:space-between;align-items:center;gap:12px;' +
      'padding:10px 0;border-top:1px solid rgba(255,255,255,0.06);cursor:pointer;">' +
      '<span style="display:flex;flex-direction:column;gap:2px;">' +
        '<strong style="font-size:0.88rem;">' + label + '</strong>' +
        '<span style="font-size:0.74rem;color:var(--text-muted);">' + hint + '</span>' +
      '</span>' + control + '</label>';
  }

  function toggle(id, checked) {
    return '<input type="checkbox" id="' + id + '" ' + (checked ? 'checked' : '') +
      ' style="width:18px;height:18px;accent-color:#30d158;flex:0 0 auto;">';
  }

  function markup() {
    var s = global.SoundHaptics ? global.SoundHaptics.getState() : { sound: true, haptics: true, volume: 0.7 };
    var n = global.StudyNotifications || null;
    var dailyOn = n && n.isDailyEnabled && n.isDailyEnabled();
    var breakOn = n ? (n.areBreakAlertsEnabled ? n.areBreakAlertsEnabled() : true) : true;
    var time = n && n.getDailyTime ? n.getDailyTime() : '09:00';
    var status = n && n.status ? n.status() : 'unsupported';
    var statusText = {
      granted: '✅ Enabled', denied: '⛔ Denied — enable in site settings',
      default: '⚪ Not requested', unsupported: '⚪ Not supported here'
    }[status] || status;
    var shortcutRows = global.ShortcutHelper
      ? global.ShortcutHelper.list().map(function (x) { return { keys: x.keys, label: x.label }; })
      : [];

    return '' +
      '<div class="modal-backdrop" data-fb-panel-backdrop>' +
        '<div class="modal-window" role="dialog" aria-modal="true" aria-labelledby="fb-panel-title" style="max-width:min(94vw,520px);">' +
          '<div class="modal-header">' +
            '<h3 id="fb-panel-title">🔔 Feedback &amp; Reminders</h3>' +
            '<button type="button" class="drawer-close-btn" data-fb-panel-close aria-label="Close">&times;</button>' +
          '</div>' +
          '<div class="modal-body">' +
            '<div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">' +
              '<strong style="font-size:0.8rem;">Notification permission</strong>' +
              '<span id="fb-notif-status" role="status" aria-live="polite" style="font-size:0.75rem;">' + escapeHtml(statusText) + '</span>' +
            '</div>' +
            '<div style="display:flex;gap:8px;flex-wrap:wrap;margin:10px 0 4px;">' +
              '<button type="button" class="mod-btn" id="fb-request-perm" style="font-size:0.76rem;">Enable notifications</button>' +
              '<button type="button" class="mod-btn" id="fb-test-cue" style="font-size:0.76rem;">🔊 Test sound &amp; haptic</button>' +
              '<button type="button" class="mod-btn" id="fb-test-notif" style="font-size:0.76rem;">🔔 Test reminder</button>' +
            '</div>' +

            row('🔊 Sound effects', 'Offline synthesized UI cues', toggle('fb-sound', s.sound)) +
            row('📳 Haptics', 'Native vibration where supported', toggle('fb-haptics', s.haptics)) +
            '<div style="padding:10px 0;border-top:1px solid rgba(255,255,255,0.06);">' +
              '<div style="display:flex;justify-content:space-between;font-size:0.84rem;">' +
                '<strong>Master volume</strong><span id="fb-volume-val">' + Math.round(s.volume * 100) + '%</span>' +
              '</div>' +
              '<input type="range" id="fb-volume" min="0" max="100" value="' + Math.round(s.volume * 100) + '" ' +
                'style="width:100%;accent-color:#30d158;margin-top:8px;">' +
            '</div>' +

            row('📚 Daily study reminder', 'Gentle nudge at the time below', toggle('fb-daily', dailyOn)) +
            '<div style="padding:10px 0;border-top:1px solid rgba(255,255,255,0.06);display:flex;' +
              'justify-content:space-between;align-items:center;gap:10px;">' +
              '<strong style="font-size:0.88rem;">Reminder time</strong>' +
              '<input type="time" id="fb-daily-time" value="' + escapeHtml(time) + '" class="form-input" ' +
                'style="width:auto;padding:6px 10px;font-size:0.84rem;">' +
            '</div>' +
            row('☕ Break alerts', 'Soft notification when a break starts', toggle('fb-breaks', breakOn)) +

            '<div style="padding-top:12px;border-top:1px solid rgba(255,255,255,0.06);">' +
              '<strong style="font-size:0.84rem;">⌨️ Shortcuts</strong>' +
              '<div style="display:flex;flex-wrap:wrap;gap:8px;margin-top:8px;">' +
                shortcutRows.map(function (r) {
                  return '<span style="font-size:0.74rem;padding:4px 8px;border:1px solid rgba(255,255,255,0.14);' +
                    'border-radius:8px;background:rgba(255,255,255,0.05);"><kbd>' + escapeHtml(r.keys) +
                    '</kbd> ' + escapeHtml(r.label) + '</span>';
                }).join('') +
              '</div>' +
            '</div>' +
          '</div>' +
        '</div>' +
      '</div>';
  }

  function close() {
    var el = document.getElementById(PANEL_ID);
    if (el && el.parentNode) el.parentNode.removeChild(el);
  }

  function open() {
    if (document.getElementById(PANEL_ID)) { close(); return; }
    var host = document.createElement('div');
    host.id = PANEL_ID;
    host.innerHTML = markup();
    (document.body || document.documentElement).appendChild(host);

    var backdrop = host.querySelector('[data-fb-panel-backdrop]');
    var x = host.querySelector('[data-fb-panel-close]');
    if (backdrop) backdrop.addEventListener('click', function (e) {
      if (e.target === backdrop || e.target === x) close();
    });
    if (x) x.addEventListener('click', close);

    var sh = global.SoundHaptics;
    var sn = global.StudyNotifications;

    var sound = host.querySelector('#fb-sound');
    var haptics = host.querySelector('#fb-haptics');
    var volume = host.querySelector('#fb-volume');
    var volumeVal = host.querySelector('#fb-volume-val');
    var daily = host.querySelector('#fb-daily');
    var dailyTime = host.querySelector('#fb-daily-time');
    var breaks = host.querySelector('#fb-breaks');
    var status = host.querySelector('#fb-notif-status');

    function updateStatus(value) {
      if (!status) return;
      status.textContent = {
        granted: '✅ Enabled', denied: '⛔ Denied — enable in site settings',
        default: '⚪ Not requested', unsupported: '⚪ Not supported here'
      }[value] || String(value);
    }

    if (sn && sn.onStatusChange) sn.onStatusChange(updateStatus);

    if (sound) sound.addEventListener('change', function () {
      if (sh) sh.setSoundEnabled(sound.checked);
      if (sh && sound.checked) sh.play('buttonClick');
    });
    if (haptics) haptics.addEventListener('change', function () {
      if (sh) sh.setHapticsEnabled(haptics.checked);
      if (sh && haptics.checked) sh.play('buttonClick');
    });
    if (volume) volume.addEventListener('input', function () {
      var v = Number(volume.value) / 100;
      if (volumeVal) volumeVal.textContent = volume.value + '%';
      if (sh) sh.setVolume(v);
    });
    if (daily) daily.addEventListener('change', function () { if (sn) sn.setDailyEnabled(daily.checked); });
    if (dailyTime) dailyTime.addEventListener('change', function () { if (sn) sn.setDailyTime(dailyTime.value); });
    if (breaks) breaks.addEventListener('change', function () {
      if (sn) sn.setBreakAlertsEnabled(breaks.checked);
    });

    var request = host.querySelector('#fb-request-perm');
    if (request) request.addEventListener('click', function () {
      if (!sn) { updateStatus('unsupported'); return; }
      sn.requestPermission().then(function (value) {
        updateStatus(value);
        if (sh) sh.play(value === 'granted' ? 'taskCheck' : 'buttonClick');
      });
    });

    var testCue = host.querySelector('#fb-test-cue');
    if (testCue) testCue.addEventListener('click', function () {
      if (sh) sh.play('sessionComplete');
    });

    var testNotif = host.querySelector('#fb-test-notif');
    if (testNotif) testNotif.addEventListener('click', function () {
      if (!sn) return;
      if (sn.status && sn.status() !== 'granted') {
        requestPermissionFlow(sn, updateStatus);
      } else {
        sn.dailyAlert();
      }
    });

    function requestPermissionFlow(api, onStatus) {
      api.requestPermission().then(function (value) {
        onStatus(value);
        if (value === 'granted') api.dailyAlert();
      });
    }
  }

  function mountLauncher() {
    if (document.getElementById(LAUNCHER_ID)) return;
    var host = document.getElementById('feedback-preferences-host');
    if (host) {
      host.innerHTML = '<button type="button" id="' + LAUNCHER_ID + '" class="mod-btn">' +
        '🔔 Feedback &amp; Reminders</button>';
      host.querySelector('#' + LAUNCHER_ID).addEventListener('click', open);
      return;
    }
    var btn = document.createElement('button');
    btn.type = 'button';
    btn.id = LAUNCHER_ID;
    btn.setAttribute('aria-label', 'Sound, reminders and shortcuts preferences');
    btn.title = 'Sound, reminders & shortcuts';
    btn.textContent = '🔔';
    btn.style.cssText = 'position:fixed;right:14px;bottom:14px;z-index:9000;width:42px;height:42px;' +
      'border-radius:50%;border:1px solid rgba(255,255,255,0.16);background:rgba(28,31,38,0.92);' +
      'color:#fff;font-size:1.05rem;cursor:pointer;box-shadow:0 8px 24px rgba(0,0,0,0.4);';
    btn.addEventListener('click', open);
    (document.body || document.documentElement).appendChild(btn);
  }

  global.FeedbackPreferences = {
    open: open,
    close: close,
    isOpen: function () { return !!document.getElementById(PANEL_ID); }
  };

  ready(mountLauncher);
})(typeof window !== 'undefined' ? window : globalThis);
