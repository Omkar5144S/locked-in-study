/**
 * index.js — single bootstrap for the feedback utility layer.
 * Loads modules in dependency order so root index.html needs only one script tag.
 */
(function () {
  'use strict';
  var base = 'js/feedback/';
  var version = '?v=2.0.8';
  var files = ['sound-haptics.js', 'notifications.js', 'shortcuts.js', 'settings-ui.js'];

  function load(i) {
    if (i >= files.length) {
      try {
        document.dispatchEvent(new CustomEvent('lockedin:feedback-ready'));
      } catch (e) { /* noop */ }
      return;
    }
    var s = document.createElement('script');
    s.src = base + files[i] + version;
    s.onload = function () { load(i + 1); };
    s.onerror = function () { load(i + 1); }; // one bad module must not block the rest
    (document.head || document.documentElement).appendChild(s);
  }

  load(0);
})();
