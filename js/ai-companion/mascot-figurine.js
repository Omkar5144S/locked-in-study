/**
 * mascot-figurine.js
 * Pillar 1: Roaming Articulated Mascot Companion ("Hop-On Guide").
 * Hardware-accelerated 3D-shaded SVG humanoid figurine with spring-hopping
 * physics, articulated pointing arms, Hinglish/English micro-cues, and
 * non-blocking dock/minimize mode. Zero WebGL/Three.js dependencies.
 */
(function (root) {
  'use strict';

  const CUES = {
    paused: [
      'Achha, achha! Paused? Chalo is concept ko step-by-step todte hain!',
      'Ruko zara! Dekho yahan main idea kya chal raha hai.',
      'Break liya? Let us lock in this formula before hitting Play!'
    ],
    explaining: [
      'Achha, achha! Dekho yahan diagram mein arrow kahan ja raha hai!',
      'Dhyan se dekho — bas yahi ek step poora question solve kar deta hai.',
      'Focus here! Notice how the boundary condition simplifies everything.'
    ],
    thinking: [
      'Socho zara... 1 line mein batao yeh kyun work karta hai?',
      'Dimag lagao! What happens if we flip the sign or limit here?',
      'Feynman check! Apne words mein explain karo — no textbook jargon.'
    ],
    hint: [
      'Koi baat nahi! Chhota sa hint dekho — answer khud click hoga.',
      'Hint unlocked! Read the nudge, ya Reveal dabake aage badho.'
    ],
    celebrating: [
      'Shabash! Ekdum crisp explanation — next step unlocked!',
      'Arre wah! Solid clarity. Chalo agle milestone pe chalte hain!',
      'Boom! Concept locked in. Ready for the next chunk!'
    ],
    roadmap: [
      'Long lecture? Tension nahi — chhote blocks mein tod diya hai!',
      'Next block pe jump karna hai? Ek tap mein exact timestamp khulega.'
    ],
    idle: [
      'Main yahin hoon! Video pause karo ya kisi step pe tap karo.',
      'Hop-On Guide ready! Ready for a quick Feynman check?'
    ]
  };

  const ZONES = {
    dock: { xPct: 88, yPct: 86, armPose: 'wave' },
    'video-pause': { xPct: 18, yPct: 72, armPose: 'point-up' },
    'whiteboard-step': { xPct: 78, yPct: 22, armPose: 'point-left' },
    'recall-gate': { xPct: 80, yPct: 68, armPose: 'think' },
    'roadmap-next': { xPct: 74, yPct: 34, armPose: 'point-left' }
  };

  function pickCue(mood, indexSeed) {
    const list = CUES[mood] || CUES.idle;
    const idx = Math.abs(indexSeed | 0) % list.length;
    return list[idx];
  }

  function resolveZoneCoords(zone, boundsWidth, boundsHeight) {
    const z = ZONES[zone] || ZONES.dock;
    const w = Math.max(240, Number(boundsWidth) || 360);
    const h = Math.max(200, Number(boundsHeight) || 360);
    const padX = 46;
    const padY = 54;
    const x = Math.max(padX, Math.min(w - padX, (z.xPct / 100) * w));
    const y = Math.max(padY, Math.min(h - padY, (z.yPct / 100) * h));
    return { x: Math.round(x), y: Math.round(y), armPose: z.armPose };
  }

  function computeArmAngles(armPose, phase) {
    const wave = Math.sin(phase * 2.2) * 14;
    switch (armPose) {
      case 'point-left':
        return { leftShoulder: 78, leftElbow: 18, rightShoulder: -18 + wave * 0.25, rightElbow: -12 };
      case 'point-up':
        return { leftShoulder: -24, leftElbow: -15, rightShoulder: -132 + wave * 0.2, rightElbow: -16 };
      case 'think':
        return { leftShoulder: -22, leftElbow: -38, rightShoulder: -118, rightElbow: -88 };
      case 'celebrate':
        return { leftShoulder: 138 + wave * 0.5, leftElbow: 24, rightShoulder: -138 - wave * 0.5, rightElbow: -24 };
      case 'wave':
      default:
        return { leftShoulder: 20, leftElbow: 14, rightShoulder: -115 + wave, rightElbow: -28 + wave * 0.4 };
    }
  }

  function buildMascotSvg(uid) {
    const p = uid || 'aicm';
    return (
      '<svg viewBox="0 0 120 132" width="84" height="92" aria-hidden="true" style="overflow:visible;display:block;">' +
      '  <defs>' +
      '    <radialGradient id="' + p + '-head" cx="38%" cy="30%" r="70%">' +
      '      <stop offset="0%" stop-color="#e0f2fe"/>' +
      '      <stop offset="55%" stop-color="#60a5fa"/>' +
      '      <stop offset="100%" stop-color="#1d4ed8"/>' +
      '    </radialGradient>' +
      '    <linearGradient id="' + p + '-torso" x1="20%" y1="0%" x2="85%" y2="100%">' +
      '      <stop offset="0%" stop-color="#38bdf8"/>' +
      '      <stop offset="55%" stop-color="#4f46e5"/>' +
      '      <stop offset="100%" stop-color="#1e1b4b"/>' +
      '    </linearGradient>' +
      '    <linearGradient id="' + p + '-limb" x1="0%" y1="0%" x2="100%" y2="100%">' +
      '      <stop offset="0%" stop-color="#93c5fd"/>' +
      '      <stop offset="100%" stop-color="#2563eb"/>' +
      '    </linearGradient>' +
      '    <radialGradient id="' + p + '-visor" cx="35%" cy="30%" r="75%">' +
      '      <stop offset="0%" stop-color="#1e293b"/>' +
      '      <stop offset="100%" stop-color="#020617"/>' +
      '    </radialGradient>' +
      '  </defs>' +
      '  <ellipse data-part="shadow" cx="60" cy="123" rx="24" ry="6" fill="rgba(0,0,0,0.42)"/>' +
      '  <g data-part="body-rig" style="transform-origin:60px 84px;">' +
      '    <g data-part="leg-l" style="transform-origin:50px 92px;">' +
      '      <rect x="45" y="90" width="10" height="22" rx="5" fill="url(#' + p + '-limb)"/>' +
      '      <ellipse cx="49" cy="113" rx="7" ry="4" fill="#0f172a" stroke="#60a5fa" stroke-width="1.2"/>' +
      '    </g>' +
      '    <g data-part="leg-r" style="transform-origin:70px 92px;">' +
      '      <rect x="65" y="90" width="10" height="22" rx="5" fill="url(#' + p + '-limb)"/>' +
      '      <ellipse cx="71" cy="113" rx="7" ry="4" fill="#0f172a" stroke="#60a5fa" stroke-width="1.2"/>' +
      '    </g>' +
      '    <g data-part="arm-l" style="transform-origin:40px 62px;">' +
      '      <rect x="33" y="59" width="9" height="21" rx="4.5" fill="url(#' + p + '-limb)"/>' +
      '      <g data-part="forearm-l" style="transform-origin:37.5px 78px;">' +
      '        <rect x="34" y="76" width="8" height="16" rx="4" fill="#bae6fd"/>' +
      '        <circle cx="38" cy="93" r="4.5" fill="#f8fafc" stroke="#38bdf8" stroke-width="1.2"/>' +
      '      </g>' +
      '    </g>' +
      '    <rect x="40" y="54" width="40" height="40" rx="16" fill="url(#' + p + '-torso)" stroke="rgba(255,255,255,0.38)" stroke-width="1.3"/>' +
      '    <ellipse cx="52" cy="63" rx="10" ry="4" fill="rgba(255,255,255,0.22)" transform="rotate(-18 52 63)"/>' +
      '    <circle cx="60" cy="74" r="7.5" fill="#0f172a" stroke="#34d399" stroke-width="1.8"/>' +
      '    <circle data-part="core-glow" cx="60" cy="74" r="3.6" fill="#34d399"/>' +
      '    <g data-part="arm-r" style="transform-origin:80px 62px;">' +
      '      <rect x="78" y="59" width="9" height="21" rx="4.5" fill="url(#' + p + '-limb)"/>' +
      '      <g data-part="forearm-r" style="transform-origin:82.5px 78px;">' +
      '        <rect x="78" y="76" width="8" height="16" rx="4" fill="#bae6fd"/>' +
      '        <circle cx="82" cy="93" r="4.5" fill="#f8fafc" stroke="#38bdf8" stroke-width="1.2"/>' +
      '      </g>' +
      '    </g>' +
      '    <g data-part="head" style="transform-origin:60px 44px;">' +
      '      <line x1="60" y1="14" x2="60" y2="5" stroke="#93c5fd" stroke-width="2.4" stroke-linecap="round"/>' +
      '      <circle data-part="antenna" cx="60" cy="4" r="3.6" fill="#34d399"/>' +
      '      <rect x="34" y="13" width="52" height="41" rx="20" fill="url(#' + p + '-head)" stroke="rgba(255,255,255,0.5)" stroke-width="1.4"/>' +
      '      <ellipse cx="49" cy="20" rx="11" ry="4" fill="rgba(255,255,255,0.32)" transform="rotate(-12 49 20)"/>' +
      '      <rect x="40" y="21" width="40" height="24" rx="11" fill="url(#' + p + '-visor)" stroke="rgba(147,197,253,0.45)" stroke-width="1"/>' +
      '      <ellipse data-part="eye-l" cx="51" cy="31" rx="3.4" ry="4.2" fill="#38bdf8"/>' +
      '      <ellipse data-part="eye-r" cx="69" cy="31" rx="3.4" ry="4.2" fill="#38bdf8"/>' +
      '      <circle cx="52" cy="29.5" r="1.2" fill="#ffffff"/>' +
      '      <circle cx="70" cy="29.5" r="1.2" fill="#ffffff"/>' +
      '      <path data-part="mouth" d="M 54 38 Q 60 42 66 38" fill="none" stroke="#67e8f9" stroke-width="2" stroke-linecap="round"/>' +
      '    </g>' +
      '  </g>' +
      '</svg>'
    );
  }

  function createMascotController(options) {
    const opts = options || {};
    const hostEl = opts.container || null;
    let docked = !!opts.startDocked;
    let mood = opts.mood || 'idle';
    let zone = opts.zone || 'dock';
    let cueIndex = 0;
    let customCue = '';
    let rafId = 0;
    let phase = 0;
    let curX = 240;
    let curY = 220;
    let targetX = 240;
    let targetY = 220;
    let hopArc = 0;
    let destroyed = false;

    const uid = 'aicm_' + Math.random().toString(36).slice(2, 7);
    let rootEl = null;
    let stageEl = null;
    let bubbleEl = null;
    let cueTextEl = null;
    let dockPillEl = null;
    let parts = {};

    function prefersReducedMotion() {
      try {
        return typeof window !== 'undefined' &&
          window.matchMedia &&
          window.matchMedia('(prefers-reduced-motion: reduce)').matches;
      } catch (e) {
        return false;
      }
    }

    function updateTargetFromZone() {
      if (!hostEl) return;
      const rect = hostEl.getBoundingClientRect ? hostEl.getBoundingClientRect() : { width: 380, height: 360 };
      const pos = resolveZoneCoords(zone, rect.width || 380, rect.height || 360);
      targetX = pos.x;
      targetY = pos.y;
    }

    function applyPose(dt) {
      if (!stageEl || destroyed) return;
      const reduced = prefersReducedMotion();
      phase += reduced ? 0.01 : dt * 3.2;

      const dx = targetX - curX;
      const dy = targetY - curY;
      const dist = Math.hypot(dx, dy);
      if (reduced || dist < 0.8) {
        curX = targetX;
        curY = targetY;
        hopArc = Math.max(0, hopArc - dt * 4);
      } else {
        const step = Math.min(1, dt * 8.5);
        curX += dx * step;
        curY += dy * step;
        hopArc = Math.min(1, dist / 65);
      }

      const idleBob = reduced ? 0 : Math.sin(phase * 1.4) * 4;
      const hopLift = reduced ? 0 : Math.abs(Math.sin(phase * 3.8)) * 18 * hopArc;
      const squash = reduced ? 1 : 1 - Math.max(0, Math.sin(phase * 3.8)) * 0.05 * hopArc;

      stageEl.style.transform =
        'translate3d(' + (curX - 42).toFixed(1) + 'px,' + (curY - 82 - hopLift + idleBob).toFixed(1) + 'px,0) ' +
        'scale(' + (1 / squash).toFixed(3) + ',' + squash.toFixed(3) + ')';

      const poseName = mood === 'celebrating'
        ? 'celebrate'
        : mood === 'thinking'
          ? 'think'
          : (ZONES[zone] ? ZONES[zone].armPose : 'wave');
      const angles = computeArmAngles(poseName, phase);

      if (parts.armL) parts.armL.style.transform = 'rotate(' + angles.leftShoulder.toFixed(1) + 'deg)';
      if (parts.forearmL) parts.forearmL.style.transform = 'rotate(' + angles.leftElbow.toFixed(1) + 'deg)';
      if (parts.armR) parts.armR.style.transform = 'rotate(' + angles.rightShoulder.toFixed(1) + 'deg)';
      if (parts.forearmR) parts.forearmR.style.transform = 'rotate(' + angles.rightElbow.toFixed(1) + 'deg)';

      if (parts.head) {
        const tilt = reduced ? 0 : (mood === 'thinking' ? -9 : Math.sin(phase * 0.9) * 4.5);
        parts.head.style.transform = 'rotate(' + tilt.toFixed(1) + 'deg)';
      }

      if (parts.shadow) {
        const shadowScale = Math.max(0.55, 1 - (hopLift + Math.max(0, idleBob)) / 42);
        parts.shadow.setAttribute('rx', (24 * shadowScale).toFixed(1));
      }

      // Blink every ~3.4s
      const blinkWave = (phase % 10.5) > 10.05 ? 0.18 : 1;
      if (parts.eyeL) parts.eyeL.setAttribute('ry', (4.2 * blinkWave).toFixed(2));
      if (parts.eyeR) parts.eyeR.setAttribute('ry', (4.2 * blinkWave).toFixed(2));

      if (parts.mouth) {
        if (mood === 'celebrating') {
          parts.mouth.setAttribute('d', 'M 52 37 Q 60 45 68 37');
        } else if (mood === 'thinking') {
          parts.mouth.setAttribute('d', 'M 55 39 Q 60 37 65 39');
        } else {
          parts.mouth.setAttribute('d', 'M 54 38 Q 60 42 66 38');
        }
      }
      if (parts.coreGlow) {
        parts.coreGlow.setAttribute('fill', mood === 'celebrating' ? '#fbbf24' : mood === 'thinking' ? '#38bdf8' : '#34d399');
      }
    }

    function renderCue() {
      if (!cueTextEl || !bubbleEl) return;
      const text = customCue || pickCue(mood, cueIndex);
      cueTextEl.textContent = text;
      bubbleEl.setAttribute('data-mood', mood);
    }

    function syncDockState() {
      if (!rootEl || !stageEl || !dockPillEl) return;
      stageEl.style.display = docked ? 'none' : 'flex';
      dockPillEl.style.display = docked ? 'inline-flex' : 'none';
      if (!docked) {
        updateTargetFromZone();
        startLoop();
      } else {
        stopLoop();
      }
      if (typeof opts.onDockChange === 'function') opts.onDockChange(docked);
    }

    let lastTs = 0;
    function tick(ts) {
      if (destroyed || docked) return;
      const dt = lastTs ? Math.min(0.05, (ts - lastTs) / 1000) : 0.016;
      lastTs = ts;
      applyPose(dt);
      rafId = root.requestAnimationFrame(tick);
    }

    function startLoop() {
      if (rafId || destroyed || docked || typeof root.requestAnimationFrame !== 'function') return;
      lastTs = 0;
      rafId = root.requestAnimationFrame(tick);
    }

    function stopLoop() {
      if (rafId && typeof root.cancelAnimationFrame === 'function') {
        root.cancelAnimationFrame(rafId);
      }
      rafId = 0;
    }

    function mount() {
      if (!hostEl || typeof document === 'undefined') return;
      rootEl = document.createElement('div');
      rootEl.className = 'aic-mascot-layer';
      rootEl.innerHTML =
        '<div class="aic-mascot-stage" role="region" aria-label="AI Hop-On Guide">' +
        '  <div class="aic-mascot-bubble" data-mood="idle">' +
        '    <span class="aic-mascot-cue"></span>' +
        '    <button type="button" class="aic-mascot-dock-btn" title="Minimize Hop-On Guide" aria-label="Minimize Hop-On Guide">✕</button>' +
        '  </div>' +
        '  <button type="button" class="aic-mascot-avatar-btn" title="Tap Hop-On Guide for next tip">' +
             buildMascotSvg(uid) +
        '  </button>' +
        '</div>' +
        '<button type="button" class="aic-mascot-pill" title="Summon Hop-On Guide">' +
        '  <span class="aic-pill-dot"></span><span>🤖 Hop-On Guide</span>' +
        '</button>';

      hostEl.appendChild(rootEl);
      stageEl = rootEl.querySelector('.aic-mascot-stage');
      bubbleEl = rootEl.querySelector('.aic-mascot-bubble');
      cueTextEl = rootEl.querySelector('.aic-mascot-cue');
      dockPillEl = rootEl.querySelector('.aic-mascot-pill');

      parts = {
        head: rootEl.querySelector('[data-part="head"]'),
        armL: rootEl.querySelector('[data-part="arm-l"]'),
        forearmL: rootEl.querySelector('[data-part="forearm-l"]'),
        armR: rootEl.querySelector('[data-part="arm-r"]'),
        forearmR: rootEl.querySelector('[data-part="forearm-r"]'),
        shadow: rootEl.querySelector('[data-part="shadow"]'),
        eyeL: rootEl.querySelector('[data-part="eye-l"]'),
        eyeR: rootEl.querySelector('[data-part="eye-r"]'),
        mouth: rootEl.querySelector('[data-part="mouth"]'),
        coreGlow: rootEl.querySelector('[data-part="core-glow"]')
      };

      rootEl.querySelector('.aic-mascot-dock-btn').addEventListener('click', function (e) {
        e.stopPropagation();
        docked = true;
        syncDockState();
      });

      dockPillEl.addEventListener('click', function () {
        docked = false;
        cueIndex++;
        customCue = '';
        renderCue();
        syncDockState();
      });

      rootEl.querySelector('.aic-mascot-avatar-btn').addEventListener('click', function () {
        cueIndex++;
        customCue = '';
        renderCue();
        hopArc = 1;
      });

      updateTargetFromZone();
      curX = targetX;
      curY = targetY;
      renderCue();
      syncDockState();
    }

    if (hostEl) mount();

    return {
      summon: function (nextZone, nextMood, text) {
        docked = false;
        if (nextZone) zone = nextZone;
        if (nextMood) mood = nextMood;
        customCue = text || '';
        cueIndex++;
        hopArc = 1;
        renderCue();
        syncDockState();
      },
      setZone: function (nextZone, nextMood, text) {
        if (nextZone) zone = nextZone;
        if (nextMood) mood = nextMood;
        if (typeof text === 'string') customCue = text;
        hopArc = 0.85;
        updateTargetFromZone();
        renderCue();
      },
      dock: function () {
        docked = true;
        syncDockState();
      },
      isDocked: function () { return docked; },
      getState: function () {
        return { docked: docked, mood: mood, zone: zone, x: curX, y: curY, cue: customCue || pickCue(mood, cueIndex) };
      },
      destroy: function () {
        destroyed = true;
        stopLoop();
        if (rootEl && rootEl.parentNode) rootEl.parentNode.removeChild(rootEl);
      }
    };
  }

  const api = {
    CUES: CUES,
    ZONES: ZONES,
    pickCue: pickCue,
    resolveZoneCoords: resolveZoneCoords,
    computeArmAngles: computeArmAngles,
    buildMascotSvg: buildMascotSvg,
    createMascotController: createMascotController
  };

  root.AiCompanionMascot = api;
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
})(typeof window !== 'undefined' ? window : globalThis);
