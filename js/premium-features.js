/**
 * premium-features.js
 * Implements:
 * 1. Animated 4-7-8 Guided Breathing Break Reset
 * 2. Study Analytics & 7-Day Focus Bar Chart
 * 3. Real-Time Study Buddy Matchmaking (1-tap 2-person room match)
 * 4. Formula & Cheat-Sheet Vault with search & bookmarks
 * 5. Multi-Layer Soundscapes Mixer (Rain + Brown Noise + Alpha 10Hz)
 */

(function () {
  const KEY_FORMULA_BOOKMARKS = 'lockedin_formula_bookmarks';
  const KEY_SUBJECT_MINS = 'lockedin_subject_minutes';

  const FORMULAS = [
    { subj: 'Physics', title: 'Rolling Acceleration on Incline', eq: 'a = g sinθ / (1 + I / mR²)', note: 'Solid sphere: 5/7 g sinθ · Solid cyl: 2/3 g sinθ' },
    { subj: 'Physics', title: 'Capacitor Energy Loss on Sharing', eq: 'ΔU = ½ · [C₁C₂ / (C₁ + C₂)] · (V₁ - V₂)²', note: 'Zero loss only when V₁ = V₂' },
    { subj: 'Physics', title: 'Photoelectric Einstein Equation', eq: 'eV₀ = hc/λ - φ₀ = h(ν - ν₀)', note: 'hc ≈ 1240 eV·nm' },
    { subj: 'Physics', title: 'Young Double-Slit Fringe Width', eq: 'β = λD / d', note: 'In medium μ: β′ = β / μ' },
    { subj: 'Chemistry', title: 'Gibbs Free Energy & Equilibrium', eq: 'ΔG° = -RT ln K = -2.303 RT log K', note: 'Also ΔG° = -nFE°cell' },
    { subj: 'Chemistry', title: 'First-Order Half-Life', eq: 't₁/₂ = 0.693 / k', note: 'Independent of initial concentration [A]₀' },
    { subj: 'Chemistry', title: 'Nernst Equation (298 K)', eq: 'E = E° - (0.0591 / n) log Q', note: 'At equilibrium: E = 0, Q = K' },
    { subj: 'Maths', title: 'King’s Definite Integral Property', eq: '∫ₐᵇ f(x) dx = ∫ₐᵇ f(a + b - x) dx', note: 'Add both integrals to cancel symmetric terms' },
    { subj: 'Maths', title: 'Shortest Distance (Skew Lines)', eq: 'd = |(a₂ - a₁) · (b₁ × b₂)| / |b₁ × b₂|', note: 'Zero when lines are coplanar/intersecting' },
    { subj: 'Maths', title: 'Bayes’ Theorem', eq: 'P(Eᵢ|A) = P(Eᵢ)P(A|Eᵢ) / Σ P(Eⱼ)P(A|Eⱼ)', note: 'Always draw a probability tree first' }
  ];

  // ---- 1. 4-7-8 Guided Breathing ----
  let breatheTimer = null;
  function stopBreathing() {
    if (breatheTimer) { clearInterval(breatheTimer); breatheTimer = null; }
  }

  function startBreathing() {
    stopBreathing();
    const orb = document.getElementById('breathe-orb');
    const phaseEl = document.getElementById('breathe-phase-text');
    const countEl = document.getElementById('breathe-count-text');
    if (!orb || !phaseEl || !countEl) return;

    const phases = [
      { name: 'Inhale Slowly', secs: 4, scale: 'scale(1.45)', color: '#30d158' },
      { name: 'Hold Breath', secs: 7, scale: 'scale(1.45)', color: '#38bdf8' },
      { name: 'Exhale Gently', secs: 8, scale: 'scale(0.88)', color: '#a855f7' }
    ];
    let pIdx = 0;
    let left = phases[0].secs;

    const applyPhase = () => {
      const p = phases[pIdx];
      phaseEl.textContent = p.name;
      countEl.textContent = `${left}s`;
      orb.style.transform = p.scale;
      orb.style.borderColor = p.color;
      orb.style.boxShadow = `0 0 36px ${p.color}55`;
    };
    applyPhase();

    breatheTimer = setInterval(() => {
      left--;
      if (left <= 0) {
        pIdx = (pIdx + 1) % phases.length;
        left = phases[pIdx].secs;
      }
      applyPhase();
    }, 1000);
  }

  // ---- 2. Study Analytics (7-Day Heatmap Chart) ----
  function renderAnalytics() {
    const barsEl = document.getElementById('analytics-7day-bars');
    const statsEl = document.getElementById('analytics-summary-row');
    if (!barsEl) return;

    let map = {};
    try { map = JSON.parse(localStorage.getItem('lockedin_daily_heatmap') || '{}'); } catch (e) {}

    const days = [];
    let totalWeekMins = 0;
    let maxMins = 30;
    for (let i = 6; i >= 0; i--) {
      const d = new Date();
      d.setDate(d.getDate() - i);
      const key = d.toISOString().slice(0, 10);
      const label = d.toLocaleDateString(undefined, { weekday: 'short' });
      const mins = map[key] || 0;
      totalWeekMins += mins;
      if (mins > maxMins) maxMins = mins;
      days.push({ label, mins });
    }

    barsEl.innerHTML = '';
    days.forEach((d) => {
      const pct = Math.max(6, Math.round((d.mins / maxMins) * 100));
      const col = document.createElement('div');
      col.className = 'analytics-bar-col';
      col.innerHTML = `
        <span style="font-size:0.68rem; color:var(--text-muted);">${d.mins}m</span>
        <div class="analytics-bar-track"><div class="analytics-bar-fill" style="height:${pct}%;"></div></div>
        <span style="font-size:0.7rem; color:var(--text-secondary);">${d.label}</span>
      `;
      barsEl.appendChild(col);
    });

    if (statsEl) {
      const hrs = (totalWeekMins / 60).toFixed(1);
      const avg = Math.round(totalWeekMins / 7);
      statsEl.innerHTML = `
        <span class="chip-badge">⏱️ ${hrs}h this week</span>
        <span class="chip-badge">📈 ${avg}m / day avg</span>
      `;
    }
  }

  // ---- 3. Real-Time Study Buddy Matchmaking ----
  async function findStudyBuddy() {
    const toast = (m) => window.showToast && window.showToast(m, 3500);
    toast('🤝 Searching for an open Study Buddy room...');

    let targetCode = null;
    if (window.FirebaseSync && window.FirebaseSync.getActiveRoomsOnce) {
      try {
        const rooms = await window.FirebaseSync.getActiveRoomsOnce();
        const open = (rooms || []).find((r) => !r.hasPasscode && (r.activeCount || 1) < 2 && r.roomId !== 'MAIN-STUDY-HALL');
        if (open) targetCode = open.roomId;
      } catch (e) {}
    }

    if (!targetCode) {
      targetCode = 'BUDDY-' + Math.random().toString(36).substring(2, 6).toUpperCase();
    }

    const input = document.getElementById('input-private-room');
    const joinBtn = document.getElementById('btn-join-private');
    if (input && joinBtn) {
      input.value = targetCode;
      joinBtn.click();
    }
  }

  // ---- 4. Formula & Cheat-Sheet Vault ----
  function renderFormulas() {
    const listEl = document.getElementById('formula-vault-list');
    if (!listEl) return;
    const q = (document.getElementById('formula-search-input')?.value || '').trim().toLowerCase();
    const subj = document.getElementById('formula-subj-filter')?.value || 'All';
    let bookmarks = [];
    try { bookmarks = JSON.parse(localStorage.getItem(KEY_FORMULA_BOOKMARKS) || '[]'); } catch (e) {}

    const filtered = FORMULAS.filter((f) =>
      (subj === 'All' || f.subj === subj) &&
      (!q || f.title.toLowerCase().includes(q) || f.eq.toLowerCase().includes(q) || f.note.toLowerCase().includes(q))
    );

    listEl.innerHTML = '';
    if (!filtered.length) {
      listEl.innerHTML = '<div class="empty-state">No matching formulas found.</div>';
      return;
    }

    filtered.forEach((f) => {
      const starred = bookmarks.includes(f.title);
      const card = document.createElement('div');
      card.className = 'syllabus-chapter-card';
      card.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; margin-bottom:4px;">
          <span class="chip-badge" style="font-size:0.68rem;">${f.subj}</span>
          <button type="button" class="syllabus-star-btn ${starred ? 'starred' : ''}" title="Bookmark formula">${starred ? '⭐' : '☆'}</button>
        </div>
        <div style="font-size:0.82rem; font-weight:700;">${f.title}</div>
        <div style="font-family:var(--font-mono); font-size:0.8rem; color:var(--accent); margin:4px 0;">${f.eq}</div>
        <div style="font-size:0.74rem; color:var(--text-muted);">${f.note}</div>
      `;
      card.querySelector('.syllabus-star-btn').addEventListener('click', () => {
        const idx = bookmarks.indexOf(f.title);
        if (idx >= 0) bookmarks.splice(idx, 1);
        else bookmarks.push(f.title);
        localStorage.setItem(KEY_FORMULA_BOOKMARKS, JSON.stringify(bookmarks));
        renderFormulas();
      });
      listEl.appendChild(card);
    });
  }

  // ---- 5. Multi-Layer Soundscapes Mixer (Web Audio API) ----
  let mixCtx = null;
  const mixNodes = {};

  function updateMixerLayer(layer, vol) {
    if (vol <= 0.01) {
      if (mixNodes[layer]) {
        try { mixNodes[layer].stop(); } catch (e) {}
        delete mixNodes[layer];
      }
      return;
    }
    if (!mixCtx) {
      const Ctx = window.AudioContext || window.webkitAudioContext;
      if (!Ctx) return;
      mixCtx = new Ctx();
    }
    if (mixCtx.state === 'suspended') mixCtx.resume().catch(() => {});

    if (!mixNodes[layer]) {
      const gain = mixCtx.createGain();
      gain.gain.value = vol * 0.25;
      gain.connect(mixCtx.destination);

      if (layer === 'alpha') {
        const o1 = mixCtx.createOscillator();
        const o2 = mixCtx.createOscillator();
        o1.frequency.value = 200;
        o2.frequency.value = 210;
        o1.connect(gain);
        o2.connect(gain);
        o1.start();
        o2.start();
        mixNodes[layer] = { gain, stop: () => { o1.stop(); o2.stop(); } };
      } else {
        const bufSize = mixCtx.sampleRate * 2;
        const buf = mixCtx.createBuffer(1, bufSize, mixCtx.sampleRate);
        const data = buf.getChannelData(0);
        let last = 0;
        for (let i = 0; i < bufSize; i++) {
          const white = Math.random() * 2 - 1;
          if (layer === 'brown') {
            last = (last + 0.02 * white) / 1.02;
            data[i] = last * 3.2;
          } else {
            // Soft Rain filtered noise
            data[i] = white * 0.45;
          }
        }
        const src = mixCtx.createBufferSource();
        src.buffer = buf;
        src.loop = true;
        if (layer === 'rain') {
          const filt = mixCtx.createBiquadFilter();
          filt.type = 'bandpass';
          filt.frequency.value = 1100;
          src.connect(filt);
          filt.connect(gain);
        } else {
          src.connect(gain);
        }
        src.start();
        mixNodes[layer] = { gain, stop: () => src.stop() };
      }
    } else {
      mixNodes[layer].gain.gain.value = vol * 0.25;
    }
  }

  const PremiumFeatures = {
    init() {
      // Breathing Modal
      document.getElementById('btn-open-breathe')?.addEventListener('click', () => {
        document.getElementById('breathe-modal')?.classList.remove('hidden');
        startBreathing();
      });
      document.getElementById('btn-close-breathe')?.addEventListener('click', () => {
        document.getElementById('breathe-modal')?.classList.add('hidden');
        stopBreathing();
      });

      // Study Buddy Matchmaking
      document.getElementById('btn-find-study-buddy')?.addEventListener('click', findStudyBuddy);

      // Hub tabs hook for Analytics & Formulas
      document.querySelectorAll('.hub-tab-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
          const tab = btn.getAttribute('data-hubtab');
          if (tab === 'analytics') renderAnalytics();
          if (tab === 'formulas') renderFormulas();
        });
      });

      document.getElementById('formula-search-input')?.addEventListener('input', renderFormulas);
      document.getElementById('formula-subj-filter')?.addEventListener('change', renderFormulas);

      // Soundscapes Mixer Sliders
      document.querySelectorAll('.mixer-layer-slider').forEach((sl) => {
        sl.addEventListener('input', () => {
          const layer = sl.getAttribute('data-layer');
          const val = parseFloat(sl.value) || 0;
          updateMixerLayer(layer, val);
        });
      });

      renderAnalytics();
      renderFormulas();
    },

    openBreathe() {
      document.getElementById('breathe-modal')?.classList.remove('hidden');
      startBreathing();
    }
  };

  window.PremiumFeatures = PremiumFeatures;
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => PremiumFeatures.init());
  } else {
    PremiumFeatures.init();
  }
})();
