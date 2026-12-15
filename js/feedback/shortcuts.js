/**
 * shortcuts.js — non-intrusive global keyboard shortcuts + `?` cheat sheet.
 * Ignores typing contexts and modified key combos. Standalone; no core edits.
 */
(function (global) {
  'use strict';

  var SHEET_ID = 'lockedin-shortcut-sheet';
  var registrations = {};

  /** @typedef {{id: string, keys: string, label: string, action: Function}} Shortcut */

  /** @param {KeyboardEvent} e @returns {boolean} */
  function isTypingContext(e) {
    var t = e.target;
    if (!t || typeof t.closest !== 'function') return false;
    return !!t.closest('input, textarea, select, [contenteditable="true"], [role="textbox"]');
  }

  /** @param {KeyboardEvent} e @returns {string} normalized key token */
  function keyToken(e) {
    if (e.key === '?' || (e.key === '/' && e.shiftKey)) return '?';
    return (e.key || '').length === 1 ? e.key.toLowerCase() : e.key;
  }

  /** @param {string} markup */
  function sheetHtml(rows) {
    return '' +
      '<div class="modal-backdrop" data-fb-sheet-backdrop>' +
        '<div class="modal-window" role="dialog" aria-modal="true" aria-labelledby="fb-sheet-title" ' +
             'style="max-width:min(92vw,460px);">' +
          '<div class="modal-header">' +
            '<h3 id="fb-sheet-title">⌨️ Keyboard Shortcuts</h3>' +
            '<button type="button" class="drawer-close-btn" data-fb-sheet-close aria-label="Close">&times;</button>' +
          '</div>' +
          '<div class="modal-body">' +
            '<p style="font-size:0.8rem;color:var(--text-muted);margin:0 0 12px;">' +
              'Shortcuts pause while you type in a field.</p>' +
            '<div style="display:flex;flex-direction:column;gap:8px;">' +
              rows.map(function (r) {
                return '<div style="display:flex;justify-content:space-between;align-items:center;gap:12px;">' +
                  '<span style="font-size:0.88rem;">' + escapeHtml(r.label) + '</span>' +
                  '<kbd style="font-family:var(--font-mono,monospace);font-size:0.78rem;padding:3px 8px;' +
                    'border:1px solid rgba(255,255,255,0.18);border-radius:6px;background:rgba(255,255,255,0.06);">' +
                    escapeHtml(r.keys) + '</kbd></div>';
              }).join('') +
            '</div>' +
          '</div>' +
        '</div>' +
      '</div>';
  }

  /** @param {string} s */
  function escapeHtml(s) {
    return String(s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }

  /** @returns {Shortcut[]} */
  function list() {
    return [
      { id: 'help', keys: '?', label: 'Show this shortcut sheet', action: toggleSheet },
      { id: 'close', keys: 'Esc', label: 'Close this sheet', action: hideSheet }
    ].concat(Object.keys(registrations).map(function (k) { return registrations[k]; }));
  }

  function hideSheet() {
    var el = document.getElementById(SHEET_ID);
    if (el && el.parentNode) el.parentNode.removeChild(el);
  }

  function toggleSheet() {
    if (document.getElementById(SHEET_ID)) { hideSheet(); return; }
    var host = document.createElement('div');
    host.id = SHEET_ID;
    host.innerHTML = sheetHtml(list().map(function (s) { return { keys: s.keys, label: s.label }; }));
    (document.body || document.documentElement).appendChild(host);

    var backdrop = host.querySelector('[data-fb-sheet-backdrop]');
    var close = host.querySelector('[data-fb-sheet-close]');
    if (backdrop) backdrop.addEventListener('click', function (e) {
      if (e.target === backdrop || e.target === close) hideSheet();
    });
    if (close) close.addEventListener('click', hideSheet);
  }

  document.addEventListener('keydown', function (e) {
    if (e.defaultPrevented || e.isComposing || e.ctrlKey || e.metaKey || e.altKey) return;
    if (isTypingContext(e)) return;
    var token = keyToken(e);
    if (token === '?') {
      e.preventDefault();
      toggleSheet();
      return;
    }
    var found = null;
    Object.keys(registrations).some(function (id) {
      var s = registrations[id];
      if (s.keys.toLowerCase() === token.toLowerCase()) { found = s; return true; }
      return false;
    });
    if (found) {
      e.preventDefault();
      try { found.action(); } catch (err) { /* shortcut must never crash the app */ }
      global.dispatchEvent(new CustomEvent('lockedin:shortcut', { detail: { id: found.id } }));
    }
  });

  var ShortcutHelper = {
    showCheatSheet: function () {
      if (!document.getElementById(SHEET_ID)) toggleSheet();
    },
    hideCheatSheet: hideSheet,
    /** @param {Shortcut} shortcut */
    register: function (shortcut) {
      if (shortcut && shortcut.id && shortcut.keys && typeof shortcut.action === 'function') {
        registrations[shortcut.id] = shortcut;
      }
    },
    /** @param {string} id */
    unregister: function (id) { delete registrations[id]; },
    list: list
  };

  global.ShortcutHelper = ShortcutHelper;
})(typeof window !== 'undefined' ? window : globalThis);
