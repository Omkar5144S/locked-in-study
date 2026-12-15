/**
 * companion-overlay.js
 * Isolated 3-Pillar AI Study Companion UI Overlay for YouTube / Split-Session Study.
 * Zero edits to Auth, Bento Grid, Timer, Backup, js/feedback/, or Analytics.
 */
(function (root) {
  'use strict';

  const STYLE_ID = 'ai-companion-styles';
  const OVERLAY_ID = 'ai-companion-overlay';
  const LAUNCHER_ID = 'ai-companion-launcher';

  const CSS = `
    #${LAUNCHER_ID} {
      position: fixed;
      right: 16px;
      bottom: 84px;
      z-index: 940;
      display: inline-flex;
      align-items: center;
      gap: 8px;
      padding: 9px 14px;
      border-radius: 9999px;
      border: 1px solid rgba(56, 189, 248, 0.45);
      background: linear-gradient(135deg, rgba(15, 23, 42, 0.94), rgba(30, 27, 75, 0.94));
      color: #f8fafc;
      font-family: inherit;
      font-size: 0.8rem;
      font-weight: 700;
      cursor: pointer;
      box-shadow: 0 10px 28px rgba(2, 6, 23, 0.45);
      backdrop-filter: blur(12px);
      transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
    }
    #${LAUNCHER_ID}:hover { transform: translateY(-2px); border-color: #38bdf8; }
    #${LAUNCHER_ID}.aic-pulse {
      border-color: #34d399;
      box-shadow: 0 0 0 4px rgba(52, 211, 153, 0.25), 0 10px 28px rgba(2, 6, 23, 0.5);
    }
    #${LAUNCHER_ID} .aic-launch-badge {
      padding: 2px 7px;
      border-radius: 999px;
      font-size: 0.68rem;
      background: rgba(52, 211, 153, 0.2);
      color: #6ee7b7;
    }

    #${OVERLAY_ID} {
      position: fixed;
      inset: 0;
      z-index: 1250;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 12px;
      background: rgba(5, 7, 13, 0.78);
      backdrop-filter: blur(14px);
    }
    #${OVERLAY_ID}.hidden { display: none !important; }

    .aic-shell {
      position: relative;
      width: min(1140px, 100%);
      height: min(90vh, 780px);
      display: flex;
      flex-direction: column;
      border-radius: 18px;
      overflow: hidden;
      border: 1px solid rgba(255, 255, 255, 0.12);
      background: var(--bg-card, #111521);
      color: var(--text-primary, #f8fafc);
      box-shadow: 0 24px 64px rgba(0, 0, 0, 0.65);
    }

    .aic-topbar {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
      flex-wrap: wrap;
      padding: 10px 14px;
      border-bottom: 1px solid rgba(255, 255, 255, 0.08);
      background: rgba(15, 23, 42, 0.72);
    }
    .aic-brand { display: flex; align-items: center; gap: 8px; font-weight: 700; font-size: 0.92rem; }
    .aic-pill-tag {
      font-size: 0.68rem; font-weight: 700; padding: 2px 8px; border-radius: 999px;
      background: rgba(56, 189, 248, 0.16); color: #7dd3fc; border: 1px solid rgba(56, 189, 248, 0.3);
    }
    .aic-top-actions { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
    .aic-btn {
      border: 1px solid rgba(255, 255, 255, 0.14);
      background: rgba(255, 255, 255, 0.06);
      color: #f8fafc;
      border-radius: 10px;
      padding: 6px 11px;
      font-size: 0.76rem;
      font-weight: 600;
      cursor: pointer;
      transition: background 0.15s ease, border-color 0.15s ease;
    }
    .aic-btn:hover { background: rgba(255, 255, 255, 0.12); }
    .aic-btn-primary {
      background: linear-gradient(135deg, #2563eb, #4f46e5);
      border-color: rgba(147, 197, 253, 0.35);
    }
    .aic-btn-emerald {
      background: rgba(16, 185, 129, 0.22);
      border-color: rgba(52, 211, 153, 0.45);
      color: #6ee7b7;
    }
    .aic-btn:disabled { opacity: 0.45; cursor: not-allowed; }

    .aic-split-body {
      flex: 1;
      min-height: 0;
      display: grid;
      grid-template-columns: 1.05fr 1fr;
    }
    @media (max-width: 820px) {
      #${OVERLAY_ID} { padding: 0; }
      .aic-shell { width: 100%; height: 100vh; height: 100dvh; border-radius: 0; }
      .aic-split-body { grid-template-columns: 1fr; grid-template-rows: auto 1fr; overflow-y: auto; }
    }

    .aic-video-pane {
      display: flex;
      flex-direction: column;
      gap: 10px;
      padding: 12px;
      border-right: 1px solid rgba(255, 255, 255, 0.08);
      background: rgba(8, 11, 19, 0.7);
      min-height: 0;
      overflow-y: auto;
    }
    @media (max-width: 820px) {
      .aic-video-pane { border-right: none; border-bottom: 1px solid rgba(255, 255, 255, 0.08); overflow-y: visible; }
    }

    .aic-url-row { display: flex; gap: 6px; flex-wrap: wrap; }
    .aic-input {
      flex: 1;
      min-width: 150px;
      padding: 7px 10px;
      border-radius: 10px;
      border: 1px solid rgba(255, 255, 255, 0.14);
      background: rgba(15, 23, 42, 0.88);
      color: #f8fafc;
      font-size: 0.78rem;
      font-family: inherit;
    }
    .aic-preset-row { display: flex; gap: 6px; flex-wrap: wrap; }
    .aic-chip {
      padding: 4px 9px;
      border-radius: 999px;
      font-size: 0.71rem;
      font-weight: 600;
      border: 1px solid rgba(255, 255, 255, 0.14);
      background: rgba(255, 255, 255, 0.05);
      color: #cbd5e1;
      cursor: pointer;
    }
    .aic-chip.active { background: rgba(56, 189, 248, 0.2); border-color: #38bdf8; color: #e0f2fe; }

    .aic-player-box {
      position: relative;
      width: 100%;
      aspect-ratio: 16 / 9;
      border-radius: 12px;
      overflow: hidden;
      background: #020617;
      border: 1px solid rgba(255, 255, 255, 0.1);
    }
    .aic-player-box iframe { width: 100%; height: 100%; border: 0; display: block; }
    .aic-player-fallback {
      position: absolute; inset: 0;
      display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px;
      padding: 14px; text-align: center;
      background: radial-gradient(circle at 30% 20%, rgba(59, 130, 246, 0.22), rgba(2, 6, 23, 0.96));
    }
    .aic-player-fallback.hidden { display: none; }

    .aic-player-meta {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      flex-wrap: wrap;
      font-size: 0.76rem;
      color: #94a3b8;
    }
    .aic-time-badge {
      font-family: var(--font-mono, monospace);
      font-weight: 700;
      padding: 3px 8px;
      border-radius: 8px;
      background: rgba(56, 189, 248, 0.14);
      color: #7dd3fc;
    }

    .aic-guide-pane {
      position: relative;
      display: flex;
      flex-direction: column;
      min-height: 0;
      background: rgba(15, 20, 32, 0.92);
    }
    .aic-tabs {
      display: flex;
      gap: 6px;
      padding: 10px 12px 0;
      border-bottom: 1px solid rgba(255, 255, 255, 0.08);
    }
    .aic-tab-btn {
      padding: 8px 12px;
      border: none;
      border-bottom: 2px solid transparent;
      background: transparent;
      color: #94a3b8;
      font-size: 0.8rem;
      font-weight: 700;
      cursor: pointer;
    }
    .aic-tab-btn.active { color: #f8fafc; border-bottom-color: #38bdf8; }

    .aic-tab-panel { flex: 1; min-height: 0; overflow-y: auto; padding: 12px; }
    .aic-tab-panel.hidden { display: none; }

    /* Roadmap Cards */
    .aic-progress-wrap {
      padding: 10px 12px;
      border-radius: 12px;
      background: rgba(255, 255, 255, 0.04);
      border: 1px solid rgba(255, 255, 255, 0.08);
      margin-bottom: 10px;
    }
    .aic-progress-track {
      height: 6px; border-radius: 999px; background: rgba(255, 255, 255, 0.1); overflow: hidden; margin-top: 6px;
    }
    .aic-progress-fill {
      height: 100%; border-radius: 999px; background: linear-gradient(90deg, #38bdf8, #34d399); transition: width 0.25s ease;
    }
    .aic-roadmap-list { display: flex; flex-direction: column; gap: 8px; }
    .aic-block-card {
      display: flex; align-items: flex-start; gap: 10px;
      padding: 10px; border-radius: 12px;
      border: 1px solid rgba(255, 255, 255, 0.09);
      background: rgba(255, 255, 255, 0.03);
    }
    .aic-block-card.recall {
      border-color: rgba(251, 191, 36, 0.35);
      background: rgba(251, 191, 36, 0.06);
    }
    .aic-block-card.done { opacity: 0.72; border-color: rgba(52, 211, 153, 0.4); }
    .aic-block-title { font-size: 0.82rem; font-weight: 700; color: #f8fafc; }
    .aic-block-sub { font-size: 0.74rem; color: #94a3b8; margin-top: 2px; }
    .aic-block-actions { display: flex; gap: 6px; margin-top: 7px; flex-wrap: wrap; }

    /* Socratic Whiteboard */
    .aic-wb-card {
      border-radius: 14px;
      border: 1px solid rgba(129, 140, 248, 0.3);
      background: rgba(15, 23, 42, 0.92);
      padding: 12px;
      display: flex;
      flex-direction: column;
      gap: 10px;
    }
    .aic-wb-canvas {
      border-radius: 10px;
      background: rgba(2, 6, 23, 0.85);
      border: 1px solid rgba(255, 255, 255, 0.08);
      padding: 6px;
    }
    .aic-wb-svg { width: 100%; max-height: 128px; display: block; }
    .aic-wb-formula {
      font-family: var(--font-mono, monospace);
      font-size: 0.78rem;
      padding: 8px 10px;
      border-radius: 9px;
      background: rgba(56, 189, 248, 0.1);
      border-left: 3px solid #38bdf8;
      color: #e0f2fe;
      overflow-x: auto;
    }
    .aic-gate-box {
      border-radius: 12px;
      padding: 10px;
      background: rgba(99, 102, 241, 0.1);
      border: 1px solid rgba(129, 140, 248, 0.35);
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    .aic-gate-feedback { font-size: 0.76rem; color: #cbd5e1; }
    .aic-gate-feedback.ok { color: #6ee7b7; }
    .aic-hint-box {
      font-size: 0.75rem;
      padding: 7px 9px;
      border-radius: 8px;
    }
    .aic-guide-pane { position: relative; }
    .aic-source-badge {
      display: inline-flex; align-items: center; gap: 4px;
      font-size: 0.68rem; font-weight: 700; padding: 2px 7px; border-radius: 999px;
      border: 1px solid rgba(148, 163, 184, 0.35); color: #94a3b8; background: rgba(15, 23, 42, 0.75);
    }
    .aic-source-badge.live {
      border-color: rgba(52, 211, 153, 0.45); color: #6ee7b7; background: rgba(16, 185, 129, 0.14);
    }
    .aic-header-orb {
      display: inline-flex; align-items: center; justify-content: center;
      width: 28px; height: 28px; border-radius: 999px;
      transition: transform 280ms ease, opacity 220ms ease;
    }
    .aic-header-orb.undocked { opacity: 0.22; transform: scale(0.75); }
    .aic-spatial-orb {
      position: absolute; top: 0; left: 0; z-index: 25;
      width: 36px; height: 36px; border-radius: 999px;
      display: flex; align-items: center; justify-content: center;
      pointer-events: none; opacity: 0;
      background: radial-gradient(circle, rgba(56, 189, 248, 0.24), rgba(15, 23, 42, 0.9));
      border: 1.5px solid rgba(56, 189, 248, 0.75);
      box-shadow: 0 0 18px rgba(56, 189, 248, 0.35);
      transition: transform 420ms cubic-bezier(0.22, 1.28, 0.36, 1), opacity 220ms ease;
    }
    .aic-spatial-orb.active { opacity: 1; }
    .aic-spatial-orb.speaking::after {
      content: ""; position: absolute; inset: -6px; border-radius: 999px;
      border: 1.5px solid rgba(56, 189, 248, 0.65);
      animation: aicAudioWave 1.2s ease-out infinite;
    }
    @keyframes aicAudioWave {
      0% { transform: scale(0.85); opacity: 0.9; }
      100% { transform: scale(1.55); opacity: 0; }
    }
      background: rgba(251, 191, 36, 0.12);
      border: 1px solid rgba(251, 191, 36, 0.32);
      color: #fde68a;
    }

    /* Pillar 1 Roaming Mascot Layer (non-blocking pointer-events) */
    .aic-mascot-layer {
      position: absolute;
      inset: 0;
      pointer-events: none;
      z-index: 20;
      overflow: hidden;
    }
    .aic-mascot-stage {
      position: absolute;
      left: 0;
      top: 0;
      display: flex;
      flex-direction: column;
      align-items: center;
      pointer-events: none;
      will-change: transform;
    }
    .aic-mascot-avatar-btn {
      pointer-events: auto;
      background: transparent;
      border: none;
      padding: 0;
      cursor: pointer;
      filter: drop-shadow(0 8px 14px rgba(0, 0, 0, 0.45));
    }
    .aic-mascot-bubble {
      pointer-events: auto;
      display: flex;
      align-items: center;
      gap: 6px;
      max-width: 230px;
      margin-bottom: 2px;
      padding: 6px 9px;
      border-radius: 12px;
      background: rgba(15, 23, 42, 0.94);
      border: 1px solid rgba(56, 189, 248, 0.45);
      color: #f8fafc;
      font-size: 0.72rem;
      line-height: 1.3;
      box-shadow: 0 8px 20px rgba(0, 0, 0, 0.4);
    }
    .aic-mascot-bubble[data-mood="celebrating"] { border-color: #34d399; }
    .aic-mascot-bubble[data-mood="thinking"] { border-color: #fbbf24; }
    .aic-mascot-dock-btn {
      background: transparent;
      border: none;
      color: #94a3b8;
      cursor: pointer;
      font-size: 0.72rem;
      padding: 0 2px;
    }
    .aic-mascot-pill {
      pointer-events: auto;
      position: absolute;
      right: 12px;
      bottom: 12px;
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 6px 12px;
      border-radius: 999px;
      border: 1px solid rgba(56, 189, 248, 0.45);
      background: rgba(15, 23, 42, 0.92);
      color: #f8fafc;
      font-size: 0.74rem;
      font-weight: 700;
      cursor: pointer;
      box-shadow: 0 6px 18px rgba(0, 0, 0, 0.4);
    }
    .aic-pill-dot {
      width: 7px; height: 7px; border-radius: 50%; background: #34d399;
    }
  `;

  function escapeHtml(str) {
    return String(str || '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;');
  }

  function escapeAttr(str) {
    return escapeHtml(str).replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }

  function ensureStyles() {
    if (typeof document === 'undefined' || document.getElementById(STYLE_ID)) return;
    const style = document.createElement('style');
    style.id = STYLE_ID;
    style.textContent = CSS;
    document.head.appendChild(style);
  }

  function createCompanionApp() {
    let overlayEl = null;
    let launcherEl = null;
    let mascot = null;
    let currentTab = 'roadmap';
    let currentLecture = root.AiVideoRoadmap ? root.AiVideoRoadmap.DEMO_LECTURES[0] : {
      videoId: 'bhiW5wR6n7E',
      title: 'Rotational Motion Complete One-Shot (JEE Physics)',
      subject: 'Physics',
      durationSec: 4680
    };
    let currentRoadmap = null;
    let completedMap = {};
    let wbSession = null;
    let currentSec = 0;
    let isPaused = false;
    let ytCheckTimer = 0;
    let lastObservedYtState = null;

    function getRoadmapApi() { return root.AiVideoRoadmap; }
    function getWhiteboardApi() { return root.AiSocraticWhiteboard; }
    function getMascotApi() { return root.AiCompanionMascot; }

    let spatialTeachingActive = false;

    function getUserStudyProfile() {
      let apiKey = '';
      let examTarget = 'JEE / NEET';
      let weakSubjects = [];
      try {
        apiKey = localStorage.getItem('lockedin_gemini_api_key') || '';
        const examRaw = localStorage.getItem('lockedin_exam_config');
        if (examRaw) {
          const parsed = JSON.parse(examRaw);
          if (parsed && parsed.name) examTarget = String(parsed.name);
        }
        const statsRaw = localStorage.getItem('lockedin_subject_minutes') || localStorage.getItem('lockedin_stats_v1');
        if (statsRaw) {
          const stats = JSON.parse(statsRaw);
          if (stats && typeof stats === 'object') {
            weakSubjects = Object.keys(stats)
              .filter(function (k) { return typeof stats[k] === 'number' && stats[k] < 60; })
              .slice(0, 3);
          }
        }
      } catch (e) { /* noop */ }
      return { apiKey: apiKey, examTarget: examTarget, weakSubjects: weakSubjects };
    }

    function updateSpatialOrb(speaking) {
      if (!overlayEl) return;
      const guidePane = overlayEl.querySelector('.aic-guide-pane');
      const headerOrb = overlayEl.querySelector('#aic-header-orb');
      const spatialOrb = overlayEl.querySelector('#aic-spatial-orb');
      if (!guidePane || !spatialOrb) return;

      const shouldFloat = spatialTeachingActive && currentTab === 'whiteboard';
      if (headerOrb) headerOrb.classList.toggle('undocked', shouldFloat);
      if (!shouldFloat) {
        spatialOrb.classList.remove('active', 'speaking');
        return;
      }

      const anchor = guidePane.querySelector('[data-wb-active-anchor]');
      const paneRect = guidePane.getBoundingClientRect();
      const orbSize = 36;
      const pad = 10;
      let targetX = Math.max(pad, paneRect.width - orbSize - pad);
      let targetY = 56;
      if (anchor && paneRect.width > 0 && paneRect.height > 0) {
        const aRect = anchor.getBoundingClientRect();
        targetX = Math.max(pad, Math.min(paneRect.width - orbSize - pad, aRect.right - paneRect.left - orbSize - 6));
        targetY = Math.max(pad, Math.min(paneRect.height - orbSize - pad, aRect.top - paneRect.top + 6));
      }
      spatialOrb.style.transform = 'translate3d(' + Math.round(targetX) + 'px, ' + Math.round(targetY) + 'px, 0)';
      spatialOrb.classList.add('active');
      spatialOrb.classList.toggle('speaking', !!speaking);
    }

    function buildOrbSvg(size) {
      const s = size || 22;
      return '<svg width="' + s + '" height="' + s + '" viewBox="0 0 28 28" fill="none" aria-hidden="true">' +
        '<circle cx="14" cy="14" r="11" stroke="#818cf8" stroke-width="1.75" opacity="0.65"/>' +
        '<path d="M14 3 A11 11 0 0 1 25 14" stroke="#f59e0b" stroke-width="1.75" stroke-linecap="round"/>' +
        '<polygon points="14,8 20,14 14,20 8,14" fill="rgba(245,158,11,0.2)" stroke="#f59e0b" stroke-width="1.75" stroke-linejoin="round"/>' +
        '</svg>';
    }

    function buildLauncher() {
      if (typeof document === 'undefined' || document.getElementById(LAUNCHER_ID)) return;
      launcherEl = document.createElement('button');
      launcherEl.id = LAUNCHER_ID;
      launcherEl.type = 'button';
      launcherEl.title = 'Open 3-Pillar AI Study Companion (Split Session + Socratic Whiteboard + Roadmap)';
      launcherEl.innerHTML = buildOrbSvg(20) + '<span>AI Guide</span><span class="aic-launch-badge">Split</span>';
      launcherEl.addEventListener('click', function () {
        openCompanion({ summon: true });
      });
      document.body.appendChild(launcherEl);
    }

    function buildOverlay() {
      if (typeof document === 'undefined' || document.getElementById(OVERLAY_ID)) return;
      overlayEl = document.createElement('div');
      overlayEl.id = OVERLAY_ID;
      overlayEl.className = 'hidden';
      overlayEl.setAttribute('role', 'dialog');
      overlayEl.setAttribute('aria-modal', 'true');
      overlayEl.setAttribute('aria-label', 'AI Study Companion Split Session');

      overlayEl.innerHTML =
        '<div class="aic-shell">' +
        '  <div class="aic-topbar">' +
        '    <div class="aic-brand">' +
        '      <span id="aic-header-orb" class="aic-header-orb">' + buildOrbSvg(28) + '</span>' +
        '      <span>AI Study Companion</span>' +
        '      <span class="aic-pill-tag">3-Pillar Split Guide</span>' +
        '    </div>' +
        '    <div class="aic-top-actions">' +
        '      <button type="button" class="aic-btn aic-btn-emerald" id="aic-btn-sim-pause">Pause &amp; Ask Guide</button>' +
        '      <button type="button" class="aic-btn" id="aic-btn-summon-mascot">Hop-On Guide</button>' +
        '      <button type="button" class="aic-btn" id="aic-btn-close" aria-label="Close AI Study Companion">Close</button>' +
        '    </div>' +
        '  </div>' +
        '  <div class="aic-split-body">' +
        '    <section class="aic-video-pane">' +
        '      <div class="aic-url-row">' +
        '        <input type="text" id="aic-yt-input" class="aic-input" placeholder="Paste YouTube lecture link or ID...">' +
        '        <select id="aic-duration-select" class="aic-input" style="flex:0 0 auto; min-width:92px;" aria-label="Lecture duration">' +
        '          <option value="2400">40m</option>' +
        '          <option value="3600">60m</option>' +
        '          <option value="4680" selected>78m</option>' +
        '          <option value="6600">110m</option>' +
        '        </select>' +
        '        <button type="button" id="aic-btn-load-yt" class="aic-btn aic-btn-primary">Slice Lecture</button>' +
        '      </div>' +
        '      <div class="aic-preset-row" id="aic-preset-row"></div>' +
        '      <div class="aic-player-box">' +
        '        <iframe id="aic-yt-iframe" title="YouTube Lecture Split Player" allow="autoplay; encrypted-media; picture-in-picture" allowfullscreen></iframe>' +
        '        <div id="aic-player-fallback" class="aic-player-fallback hidden">' +
        '          <strong style="font-size:0.88rem;">Offline / Local Demo Lecture Mode</strong>' +
        '          <span id="aic-fallback-title" style="font-size:0.76rem; color:#94a3b8;"></span>' +
        '          <button type="button" id="aic-btn-resume-demo" class="aic-btn aic-btn-primary" style="margin-top:4px;">Simulate Play / Pause</button>' +
        '        </div>' +
        '      </div>' +
        '      <div class="aic-player-meta">' +
        '        <span id="aic-video-title" style="font-weight:600; color:#e2e8f0;"></span>' +
        '        <span class="aic-time-badge" id="aic-time-badge" style="font-variant-numeric:tabular-nums;">00:00</span>' +
        '      </div>' +
        '      <div style="display:flex; gap:6px; flex-wrap:wrap;">' +
        '        <button type="button" class="aic-btn" id="aic-btn-open-wb-paused">Explain Current Pause on Whiteboard</button>' +
        '        <button type="button" class="aic-btn" id="aic-btn-jump-next">Jump to Next Incomplete Block</button>' +
        '      </div>' +
        '    </section>' +
        '    <section class="aic-guide-pane">' +
        '      <div class="aic-tabs" role="tablist">' +
        '        <button type="button" class="aic-tab-btn active" data-aictab="roadmap" role="tab" aria-selected="true">Study Roadmap</button>' +
        '        <button type="button" class="aic-tab-btn" data-aictab="whiteboard" role="tab" aria-selected="false">Feynman Whiteboard</button>' +
        '      </div>' +
        '      <div id="aic-panel-roadmap" class="aic-tab-panel"></div>' +
        '      <div id="aic-panel-whiteboard" class="aic-tab-panel hidden"></div>' +
        '      <div id="aic-spatial-orb" class="aic-spatial-orb" aria-hidden="true">' + buildOrbSvg(24) + '</div>' +
        '    </section>' +
        '  </div>' +
        '</div>';

      document.body.appendChild(overlayEl);
      bindOverlayEvents();

      const guidePane = overlayEl.querySelector('.aic-guide-pane');
      const mascotApi = getMascotApi();
      if (mascotApi && guidePane) {
        mascot = mascotApi.createMascotController({
          container: guidePane,
          zone: 'roadmap-next',
          mood: 'idle',
          startDocked: true
        });
      }
    }

    function renderPresets() {
      const row = overlayEl && overlayEl.querySelector('#aic-preset-row');
      const roadmapApi = getRoadmapApi();
      if (!row || !roadmapApi) return;
      row.innerHTML = roadmapApi.DEMO_LECTURES.map(function (lec, idx) {
        const active = lec.videoId === currentLecture.videoId ? ' active' : '';
        return '<button type="button" class="aic-chip' + active + '" data-preset="' + idx + '">' +
          escapeHtml(lec.subject + ' · ' + roadmapApi.formatTimestamp(lec.durationSec)) + '</button>';
      }).join('');
      row.querySelectorAll('[data-preset]').forEach(function (btn) {
        btn.addEventListener('click', function () {
          const lec = roadmapApi.DEMO_LECTURES[Number(btn.getAttribute('data-preset'))];
          if (lec) loadLecture(lec);
        });
      });
    }

    function loadLecture(opts) {
      const roadmapApi = getRoadmapApi();
      const wbApi = getWhiteboardApi();
      if (!roadmapApi) return;
      currentLecture = {
        videoId: opts.videoId || currentLecture.videoId,
        title: opts.title || 'Study Lecture',
        channel: opts.channel || 'YouTube Educator',
        subject: opts.subject || 'Physics',
        durationSec: Number(opts.durationSec) || 3600
      };
      currentSec = 0;
      spatialTeachingActive = false;
      currentRoadmap = roadmapApi.buildLectureBlocks(currentLecture);
      completedMap = roadmapApi.loadCompletedMap(currentLecture.videoId);
      if (wbApi) {
        wbSession = wbApi.createWhiteboardSession(wbApi.buildTopicDeck(currentLecture.title, currentLecture.subject));
      }

      const titleEl = overlayEl.querySelector('#aic-video-title');
      if (titleEl) titleEl.textContent = currentLecture.title;
      updateTimeBadge();
      updateSpatialOrb(false);

      const profile = getUserStudyProfile();
      if (typeof roadmapApi.generateDynamicRoadmap === 'function') {
        roadmapApi.generateDynamicRoadmap({
          videoId: currentLecture.videoId,
          title: currentLecture.title,
          channel: currentLecture.channel,
          subject: currentLecture.subject,
          durationSec: currentLecture.durationSec,
          currentSec: currentSec,
          examTarget: profile.examTarget,
          weakSubjects: profile.weakSubjects,
          apiKey: profile.apiKey
        }).then(function (dynamicMap) {
          if (dynamicMap && dynamicMap.videoId === currentLecture.videoId) {
            currentRoadmap = dynamicMap;
            renderRoadmapPanel();
          }
        }).catch(function () { /* keep offline roadmap */ });
      }
      loadIframeAt(0);
      renderPresets();
      renderRoadmapPanel();
      renderWhiteboardPanel();
      if (mascot) mascot.setZone('roadmap-next', 'roadmap');
    }

    function loadIframeAt(sec) {
      const iframe = overlayEl && overlayEl.querySelector('#aic-yt-iframe');
      const fallback = overlayEl && overlayEl.querySelector('#aic-player-fallback');
      const fbTitle = overlayEl && overlayEl.querySelector('#aic-fallback-title');
      if (!iframe) return;
      const online = typeof navigator === 'undefined' ? true : navigator.onLine !== false;
      if (!online || !currentLecture.videoId) {
        iframe.src = 'about:blank';
        if (fallback) fallback.classList.remove('hidden');
        if (fbTitle) fbTitle.textContent = currentLecture.title + ' (' + getRoadmapApi().formatTimestamp(sec) + ')';
        return;
      }
      if (fallback) fallback.classList.add('hidden');
      const start = Math.max(0, Math.floor(sec));
      iframe.src = 'https://www.youtube-nocookie.com/embed/' + encodeURIComponent(currentLecture.videoId) +
        '?start=' + start + '&rel=0&enablejsapi=1';
    }

    function updateTimeBadge() {
      const el = overlayEl && overlayEl.querySelector('#aic-time-badge');
      const api = getRoadmapApi();
      if (el && api) el.textContent = api.formatTimestamp(currentSec) + (isPaused ? ' · PAUSED' : '');
    }

    function jumpToTimestamp(sec, label) {
      currentSec = Math.max(0, Math.floor(Number(sec) || 0));
      updateTimeBadge();
      loadIframeAt(currentSec);

      // Also seek main audio/YT player if active
      if (root.StudyNoise && root.StudyNoise.ytPlayer && typeof root.StudyNoise.ytPlayer.seekTo === 'function') {
        try { root.StudyNoise.ytPlayer.seekTo(currentSec, true); } catch (e) { /* noop */ }
      }
      try {
        document.dispatchEvent(new CustomEvent('lockedin:ai-seek', {
          detail: { videoId: currentLecture.videoId, seconds: currentSec, label: label || '' }
        }));
      } catch (e) { /* noop */ }
      if (mascot) {
        mascot.summon('video-pause', 'explaining', 'Jumped to ' + getRoadmapApi().formatTimestamp(currentSec) + '! Dhyan se dekho.');
      }
    }

    function switchTab(tabName) {
      currentTab = tabName === 'whiteboard' ? 'whiteboard' : 'roadmap';
      if (!overlayEl) return;
      overlayEl.querySelectorAll('.aic-tab-btn').forEach(function (btn) {
        const active = btn.getAttribute('data-aictab') === currentTab;
        btn.classList.toggle('active', active);
        btn.setAttribute('aria-selected', active ? 'true' : 'false');
      });
      overlayEl.querySelector('#aic-panel-roadmap').classList.toggle('hidden', currentTab !== 'roadmap');
      overlayEl.querySelector('#aic-panel-whiteboard').classList.toggle('hidden', currentTab !== 'whiteboard');
      updateSpatialOrb(spatialTeachingActive);
      if (mascot && !mascot.isDocked()) {
        mascot.setZone(currentTab === 'whiteboard' ? 'whiteboard-step' : 'roadmap-next', currentTab === 'whiteboard' ? 'explaining' : 'roadmap');
      }
    }

    function renderRoadmapPanel() {
      const panel = overlayEl && overlayEl.querySelector('#aic-panel-roadmap');
      const api = getRoadmapApi();
      if (!panel || !api || !currentRoadmap) return;
      const stats = api.computeProgress(currentRoadmap, completedMap);

      const isLive = currentRoadmap.source === 'gemini';
      let html =
        '<div class="aic-progress-wrap">' +
        '  <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; font-size:0.78rem; font-weight:700;">' +
        '    <span>Chunked Lecture Roadmap</span>' +
        '    <span class="aic-source-badge' + (isLive ? ' live' : '') + '">' + (isLive ? 'Gemini Live' : 'Offline Guide') + '</span>' +
        '  </div>' +
        '  <div style="display:flex; justify-content:space-between; font-size:0.74rem; color:#94a3b8; margin-top:4px;">' +
        '    <span>' + escapeHtml(currentRoadmap.summary || '') + '</span>' +
        '    <span style="font-variant-numeric:tabular-nums;">' + stats.done + ' / ' + stats.total + ' (' + stats.percent + '%)</span>' +
        '  </div>' +
        '  <div class="aic-progress-track"><div class="aic-progress-fill" style="width:' + stats.percent + '%;"></div></div>' +
        '</div>' +
        '<div class="aic-roadmap-list">';

      currentRoadmap.blocks.forEach(function (block) {
        const done = !!completedMap[block.id];
        const cls = 'aic-block-card' + (block.type === 'recall' ? ' recall' : '') + (done ? ' done' : '');
        const tag = block.type === 'recall' ? '[Recall]' : '[Video]';
        html +=
          '<div class="' + cls + '">' +
          '  <input type="checkbox" class="aic-block-check" data-block-id="' + escapeAttr(block.id) + '" ' + (done ? 'checked' : '') + ' aria-label="Mark ' + escapeAttr(block.title) + ' complete">' +
          '  <div style="flex:1; min-width:0;">' +
          '    <div class="aic-block-title"><span style="color:#f59e0b;font-size:0.72rem;margin-right:4px;">' + tag + '</span>' + escapeHtml(block.title) + '</div>' +
          '    <div class="aic-block-sub"><strong style="font-variant-numeric:tabular-nums;">' + escapeHtml(block.rangeLabel) + '</strong> · ' + escapeHtml(block.focusHint) + '</div>' +
          '    <div class="aic-block-actions">' +
          (block.type === 'video'
            ? '<button type="button" class="aic-btn aic-btn-primary aic-jump-btn" data-seek="' + block.startSec + '" data-label="' + escapeAttr(block.title) + '">Jump ' + escapeHtml(api.formatTimestamp(block.startSec)) + '</button>'
            : '<button type="button" class="aic-btn aic-btn-emerald aic-recall-open-btn">Open Feynman Gate</button>') +
          '    </div>' +
          '  </div>' +
          '</div>';
      });

      html += '</div>';
      panel.innerHTML = html;

      panel.querySelectorAll('.aic-block-check').forEach(function (cb) {
        cb.addEventListener('change', function () {
          const id = cb.getAttribute('data-block-id');
          completedMap = api.toggleBlockDone(currentLecture.videoId, id, cb.checked);
          renderRoadmapPanel();
          if (cb.checked && mascot) {
            mascot.summon('roadmap-next', 'celebrating', 'Block complete! Ekdum sahi pace chal rahi hai.');
          }
        });
      });

      panel.querySelectorAll('.aic-jump-btn').forEach(function (btn) {
        btn.addEventListener('click', function () {
          jumpToTimestamp(Number(btn.getAttribute('data-seek')), btn.getAttribute('data-label'));
        });
      });

      panel.querySelectorAll('.aic-recall-open-btn').forEach(function (btn) {
        btn.addEventListener('click', function () {
          switchTab('whiteboard');
          if (mascot) mascot.summon('recall-gate', 'thinking');
        });
      });
    }

    function renderWhiteboardPanel() {
      const panel = overlayEl && overlayEl.querySelector('#aic-panel-whiteboard');
      const wbApi = getWhiteboardApi();
      if (!panel || !wbApi || !wbSession) return;

      const step = wbSession.getCurrentStep();
      const gateState = wbSession.getGateState();
      const idx = wbSession.getStepIndex();
      const total = wbSession.getStepCount();
      const escapeReady = wbSession.canEscapeHatch();
      const canNext = wbSession.canAdvance();
      const atEnd = idx === total - 1;

      const deckSource = wbSession.getDeck().source === 'gemini';
      panel.innerHTML =
        '<div class="aic-wb-card">' +
        '  <div style="display:flex; justify-content:space-between; align-items:center; gap:8px; flex-wrap:wrap;">' +
        '    <span class="aic-pill-tag">' + escapeHtml(step.badge) + ' (' + (idx + 1) + '/' + total + ') · ' + escapeHtml(wbSession.getDeck().subject || 'Study') + '</span>' +
        '    <div style="display:flex; align-items:center; gap:6px;">' +
        '      <span class="aic-source-badge' + (deckSource ? ' live' : '') + '">' + (deckSource ? 'Gemini Live' : 'Offline Guide') + '</span>' +
        '      <button type="button" id="aic-wb-ai-refresh" class="aic-btn" style="font-size:0.71rem;">Explain This Moment</button>' +
        '    </div>' +
        '  </div>' +
        '  <div style="display:flex; gap:6px; flex-wrap:wrap;">' +
        '    <input type="text" id="aic-wb-doubt-input" class="aic-input" placeholder="Ask a doubt on this moment (optional)...">' +
        '    <button type="button" id="aic-wb-ask-btn" class="aic-btn aic-btn-primary">Ask AI</button>' +
        '  </div>' +
        '  <strong style="font-size:0.9rem;" data-wb-active-anchor="true">' + escapeHtml(step.title) + '</strong>' +
        '  <div class="aic-wb-canvas">' + wbApi.renderDiagramSvg(step.diagramKind, step.diagramNodes, wbSession.getDeck().subject) + '</div>' +
        '  <div class="aic-wb-formula">' + escapeHtml(step.formula) + '</div>' +
        '  <p style="margin:0; font-size:0.78rem; color:#cbd5e1; line-height:1.45;">' + escapeHtml(step.callout) + '</p>' +
        '  <div class="aic-gate-box">' +
        '    <strong style="font-size:0.78rem; color:#c7d2fe;">Active-Recall Gate (Feynman Check)</strong>' +
        '    <span style="font-size:0.78rem; color:#f8fafc;">' + escapeHtml(step.gate.prompt) + '</span>' +
        '    <div style="display:flex; gap:6px; flex-wrap:wrap;">' +
        '      <input type="text" id="aic-gate-input" class="aic-input" value="' + escapeAttr(gateState.lastAnswer || '') + '" placeholder="Explain in 1 line...">' +
        '      <button type="button" id="aic-gate-submit" class="aic-btn aic-btn-primary">Check</button>' +
        '    </div>' +
        (gateState.feedback
          ? '<div class="aic-gate-feedback' + (gateState.unlocked ? ' ok' : '') + '">' + escapeHtml(gateState.feedback) + '</div>'
          : '') +
        (gateState.hintShown
          ? '<div class="aic-hint-box"><strong>Hint:</strong> ' + escapeHtml(step.gate.hint) + '</div>'
          : '') +
        (gateState.revealed
          ? '<div class="aic-hint-box" style="background:rgba(52,211,153,0.12); border-color:rgba(52,211,153,0.35); color:#a7f3d0;"><strong>Answer:</strong> ' + escapeHtml(step.gate.revealAnswer) + '</div>'
          : '') +
        '    <div style="display:flex; gap:6px; flex-wrap:wrap;">' +
        (escapeReady
          ? '<button type="button" id="aic-gate-hint" class="aic-btn">Show Hint</button>' +
            '<button type="button" id="aic-gate-reveal" class="aic-btn aic-btn-emerald">Reveal &amp; Unlock</button>'
          : '') +
        '    </div>' +
        '  </div>' +
        '  <div style="display:flex; justify-content:space-between; gap:8px;">' +
        '    <button type="button" id="aic-wb-prev" class="aic-btn" ' + (idx === 0 ? 'disabled' : '') + '>Prev Step</button>' +
        (atEnd
          ? '<button type="button" id="aic-wb-finish" class="aic-btn aic-btn-emerald" ' + (canNext ? '' : 'disabled') + '>Finish Concept</button>'
          : '<button type="button" id="aic-wb-next" class="aic-btn aic-btn-primary" ' + (canNext ? '' : 'disabled') + '>Next Step</button>') +
        '  </div>' +
        '</div>';

      const submitBtn = panel.querySelector('#aic-gate-submit');
      const gateInput = panel.querySelector('#aic-gate-input');
      const handleSubmit = function () {
        const res = wbSession.submitAttempt(gateInput ? gateInput.value : '');
        renderWhiteboardPanel();
        if (mascot) {
          if (res.passed) mascot.summon('whiteboard-step', 'celebrating');
          else mascot.summon('recall-gate', 'hint');
        }
      };
      if (submitBtn) submitBtn.addEventListener('click', handleSubmit);
      if (gateInput) {
        gateInput.addEventListener('keydown', function (e) {
          if (e.key === 'Enter') { e.preventDefault(); handleSubmit(); }
        });
      }

      const hintBtn = panel.querySelector('#aic-gate-hint');
      if (hintBtn) {
        hintBtn.addEventListener('click', function () {
          wbSession.showHint();
          renderWhiteboardPanel();
        });
      }
      const revealBtn = panel.querySelector('#aic-gate-reveal');
      if (revealBtn) {
        revealBtn.addEventListener('click', function () {
          wbSession.revealAndUnlock();
          renderWhiteboardPanel();
          if (mascot) mascot.summon('whiteboard-step', 'explaining', 'Answer unlocked! Dekho aur next step pe chalo.');
        });
      }
      const prevBtn = panel.querySelector('#aic-wb-prev');
      if (prevBtn) {
        prevBtn.addEventListener('click', function () {
          if (wbSession.prevStep()) renderWhiteboardPanel();
        });
      }
      const nextBtn = panel.querySelector('#aic-wb-next');
      if (nextBtn) {
        nextBtn.addEventListener('click', function () {
          if (wbSession.nextStep()) {
            spatialTeachingActive = true;
            renderWhiteboardPanel();
            updateSpatialOrb(true);
            if (mascot) mascot.setZone('whiteboard-step', 'explaining');
          }
        });
      }
      const finishBtn = panel.querySelector('#aic-wb-finish');
      if (finishBtn) {
        finishBtn.addEventListener('click', function () {
          spatialTeachingActive = false;
          updateSpatialOrb(false);
          if (mascot) mascot.summon('roadmap-next', 'celebrating', 'Poora whiteboard concept lock ho gaya! Back to roadmap.');
          switchTab('roadmap');
        });
      }
      async function runDynamicWhiteboard(doubtText) {
        const profile = getUserStudyProfile();
        spatialTeachingActive = true;
        updateSpatialOrb(true);
        const nextDeck = await wbApi.maybeEnhanceDeckWithGemini(
          currentLecture.title,
          currentLecture.subject,
          profile.apiKey,
          {
            channel: currentLecture.channel,
            durationSec: currentLecture.durationSec,
            currentSec: currentSec,
            examTarget: profile.examTarget,
            weakSubjects: profile.weakSubjects,
            doubtText: doubtText || ''
          }
        );
        wbSession = wbApi.createWhiteboardSession(nextDeck);
        renderWhiteboardPanel();
        updateSpatialOrb(true);
      }
      const refreshBtn = panel.querySelector('#aic-wb-ai-refresh');
      if (refreshBtn) {
        refreshBtn.addEventListener('click', function () {
          const doubtInput = panel.querySelector('#aic-wb-doubt-input');
          runDynamicWhiteboard(doubtInput ? doubtInput.value : '');
        });
      }
      const askBtn = panel.querySelector('#aic-wb-ask-btn');
      if (askBtn) {
        askBtn.addEventListener('click', function () {
          const doubtInput = panel.querySelector('#aic-wb-doubt-input');
          runDynamicWhiteboard(doubtInput ? doubtInput.value : '');
        });
      }
      updateSpatialOrb(spatialTeachingActive);
    }

    function bindOverlayEvents() {
      overlayEl.querySelector('#aic-btn-close').addEventListener('click', closeCompanion);
      overlayEl.addEventListener('click', function (e) {
        if (e.target === overlayEl) closeCompanion();
      });

      overlayEl.querySelector('#aic-btn-sim-pause').addEventListener('click', function () {
        isPaused = true;
        updateTimeBadge();
        switchTab('whiteboard');
        if (mascot) mascot.summon('video-pause', 'paused');
      });

      overlayEl.querySelector('#aic-btn-summon-mascot').addEventListener('click', function () {
        if (!mascot) return;
        if (mascot.isDocked()) mascot.summon(currentTab === 'whiteboard' ? 'whiteboard-step' : 'roadmap-next', 'explaining');
        else mascot.dock();
      });

      overlayEl.querySelector('#aic-btn-open-wb-paused').addEventListener('click', function () {
        spatialTeachingActive = true;
        switchTab('whiteboard');
        updateSpatialOrb(true);
        if (mascot) mascot.summon('whiteboard-step', 'thinking');
      });

      overlayEl.querySelector('#aic-btn-jump-next').addEventListener('click', function () {
        const api = getRoadmapApi();
        if (!api || !currentRoadmap) return;
        const stats = api.computeProgress(currentRoadmap, completedMap);
        if (stats.nextBlock) {
          jumpToTimestamp(stats.nextBlock.startSec, stats.nextBlock.title);
        }
      });

      overlayEl.querySelector('#aic-btn-resume-demo').addEventListener('click', function () {
        isPaused = !isPaused;
        if (!isPaused) {
          currentSec += 45;
          spatialTeachingActive = false;
          updateSpatialOrb(false);
        }
        updateTimeBadge();
        if (isPaused && mascot) mascot.summon('video-pause', 'paused');
      });

      overlayEl.querySelector('#aic-btn-load-yt').addEventListener('click', function () {
        const api = getRoadmapApi();
        const input = overlayEl.querySelector('#aic-yt-input');
        const durSel = overlayEl.querySelector('#aic-duration-select');
        const vid = api ? api.extractYouTubeId(input ? input.value : '') : '';
        const dur = durSel ? Number(durSel.value) : 4680;
        loadLecture({
          videoId: vid || currentLecture.videoId,
          title: vid ? ('Custom YouTube Lecture (' + vid + ')') : currentLecture.title,
          subject: currentLecture.subject,
          durationSec: dur
        });
      });

      overlayEl.querySelectorAll('.aic-tab-btn').forEach(function (btn) {
        btn.addEventListener('click', function () {
          switchTab(btn.getAttribute('data-aictab'));
        });
      });
    }

    function openCompanion(opts) {
      ensureStyles();
      buildOverlay();
      if (!currentRoadmap) loadLecture(currentLecture);
      overlayEl.classList.remove('hidden');
      if (launcherEl) launcherEl.classList.remove('aic-pulse');
      if (opts && opts.tab) switchTab(opts.tab);
      if (mascot && opts && opts.summon) {
        mascot.summon(currentTab === 'whiteboard' ? 'whiteboard-step' : 'roadmap-next', opts.mood || 'paused');
      }
    }

    function closeCompanion() {
      if (overlayEl) overlayEl.classList.add('hidden');
      if (mascot) mascot.dock();
    }

    function toggleCompanion() {
      if (!overlayEl || overlayEl.classList.contains('hidden')) openCompanion({ summon: true });
      else closeCompanion();
    }

    function startYouTubePauseObserver() {
      if (ytCheckTimer || typeof root.setInterval !== 'function') return;
      ytCheckTimer = root.setInterval(function () {
        const player = root.StudyNoise && root.StudyNoise.ytPlayer;
        if (!player || typeof player.getPlayerState !== 'function') return;
        try {
          const st = player.getPlayerState();
          // YT.PlayerState.PAUSED === 2
          if (st === 2 && lastObservedYtState !== 2) {
            isPaused = true;
            if (typeof player.getCurrentTime === 'function') {
              currentSec = Math.floor(player.getCurrentTime() || 0);
            }
            if (launcherEl) launcherEl.classList.add('aic-pulse');
            try {
              document.dispatchEvent(new CustomEvent('lockedin:ai-youtube-paused', { detail: { seconds: currentSec } }));
            } catch (e) { /* noop */ }
          } else if (st === 1) {
            isPaused = false;
            spatialTeachingActive = false;
            updateSpatialOrb(false);
            if (launcherEl) launcherEl.classList.remove('aic-pulse');
          }
          lastObservedYtState = st;
        } catch (e) { /* noop */ }
      }, 1000);
    }

    function init() {
      if (typeof document === 'undefined') return;
      ensureStyles();
      buildLauncher();
      startYouTubePauseObserver();
      document.addEventListener('lockedin:ai-companion:open', function (e) {
        openCompanion((e && e.detail) || { summon: true });
      });
    }

    return {
      init: init,
      open: openCompanion,
      close: closeCompanion,
      toggle: toggleCompanion,
      loadLecture: loadLecture,
      jumpToTimestamp: jumpToTimestamp,
      switchTab: switchTab,
      summonMascot: function (zone, mood, text) {
        if (!overlayEl || overlayEl.classList.contains('hidden')) openCompanion({ summon: true });
        if (mascot) mascot.summon(zone, mood, text);
      },
      destroy: function () {
        if (ytCheckTimer && typeof root.clearInterval === 'function') root.clearInterval(ytCheckTimer);
        ytCheckTimer = 0;
        if (mascot) mascot.destroy();
        if (overlayEl && overlayEl.parentNode) overlayEl.parentNode.removeChild(overlayEl);
        if (launcherEl && launcherEl.parentNode) launcherEl.parentNode.removeChild(launcherEl);
      }
    };
  }

  const companion = createCompanionApp();
  root.AiStudyCompanion = companion;

  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', companion.init);
    } else {
      companion.init();
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = { createCompanionApp: createCompanionApp, CSS: CSS };
  }
})(typeof window !== 'undefined' ? window : globalThis);
