/**
 * index.js — single bootstrap for the 3-Pillar AI Study Companion module.
 * Loads mascot, Socratic whiteboard, video roadmap, and isolated overlay
 * in dependency order so root index.html requires only one script tag.
 */
(function () {
  'use strict';
  var base = 'js/ai-companion/';
  var version = '?v=2.0.8';
  var files = [
    'mascot-figurine.js',
    'socratic-whiteboard.js',
    'video-roadmap.js',
    'companion-overlay.js'
  ];

  function load(i) {
    if (i >= files.length) {
      try {
        document.dispatchEvent(new CustomEvent('lockedin:ai-companion-ready'));
      } catch (e) { /* noop */ }
      return;
    }
    var s = document.createElement('script');
    s.src = base + files[i] + version;
    s.onload = function () { load(i + 1); };
    s.onerror = function () { load(i + 1); };
    (document.head || document.documentElement).appendChild(s);
  }

  load(0);
})();
