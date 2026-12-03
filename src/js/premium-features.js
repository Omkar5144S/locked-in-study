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
    { subj: 'Science', title: 'Rolling Acceleration on Incline', eq: 'a = g sinθ / (1 + I / mR²)', note: 'Solid sphere: 5/7 g sinθ · Solid cyl: 2/3 g sinθ' },
    { subj: 'Science', title: 'Capacitor Energy Loss on Sharing', eq: 'ΔU = ½ · [C₁C₂ / (C₁ + C₂)] · (V₁ - V₂)²', note: 'Zero loss only when V₁ = V₂' },
    { subj: 'Science', title: 'Photoelectric Einstein Equation', eq: 'eV₀ = hc/λ - φ₀ = h(ν - ν₀)', note: 'hc ≈ 1240 eV·nm' },
    { subj: 'Science', title: 'Young Double-Slit Fringe Width', eq: 'β = λD / d', note: 'In medium μ: β′ = β / μ' },
    { subj: 'Science', title: 'Gibbs Free Energy & Equilibrium', eq: 'ΔG° = -RT ln K = -2.303 RT log K', note: 'Also ΔG° = -nFE°cell' },
    { subj: 'Science', title: 'First-Order Half-Life', eq: 't₁/₂ = 0.693 / k', note: 'Independent of initial concentration [A]₀' },
    { subj: 'Science', title: 'Nernst Equation (298 K)', eq: 'E = E° - (0.0591 / n) log Q', note: 'At equilibrium: E = 0, Q = K' },
    { subj: 'Math', title: 'Definite Integral Reflection Property', eq: '∫ₐᵇ f(x) dx = ∫ₐᵇ f(a + b - x) dx', note: 'Add both integrals to cancel symmetric terms' },
    { subj: 'Math', title: 'Shortest Distance (Skew Lines)', eq: 'd = |(a₂ - a₁) · (b₁ × b₂)| / |b₁ × b₂|', note: 'Zero when lines are coplanar/intersecting' },
    { subj: 'Math', title: 'Bayes’ Theorem', eq: 'P(Eᵢ|A) = P(Eᵢ)P(A|Eᵢ) / Σ P(Eⱼ)P(A|Eⱼ)', note: 'Always draw a probability tree first' }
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
      const pomoStats = JSON.parse(localStorage.getItem('lockedin_pomo_stats') || '{"started":0,"completed":0}');
      const compRate = pomoStats.started ? Math.min(100, Math.round((pomoStats.completed / pomoStats.started) * 100)) : 100;
      const bestStreak = parseInt(localStorage.getItem('lockedin_best_streak') || '1', 10) || 1;
      const hrMap = JSON.parse(localStorage.getItem('lockedin_hour_buckets') || '{}');
      let bestHr = null, bestHrVal = 0;
      Object.entries(hrMap).forEach(([h, v]) => { if (v > bestHrVal) { bestHrVal = v; bestHr = parseInt(h, 10); } });
      const hrLabel = bestHr !== null ? `${bestHr % 12 || 12}${bestHr >= 12 ? 'PM' : 'AM'}` : '—';

      const milestones = JSON.parse(localStorage.getItem('lockedin_milestones') || '[]');
      const milestoneBadgesHtml = milestones.map((m) => `<span class="chip-badge" style="color:#f59e0b;">🏅 ${m}d Streak</span>`).join('');

      statsEl.innerHTML = `
        <span class="chip-badge">⏱️ ${hrs}h this week</span>
        <span class="chip-badge">📈 ${avg}m/day</span>
        <span class="chip-badge">✅ ${compRate}% Pomo rate</span>
        <span class="chip-badge">🔥 Best: ${bestStreak}d</span>
        <span class="chip-badge">⚡ Peak: ${hrLabel}</span>
        ${milestoneBadgesHtml}
      `;
    }

    // Subject Balance Bar & Breakdown
    const subjBox = document.getElementById('analytics-subject-bars');
    if (subjBox) {
      const subjMap = JSON.parse(localStorage.getItem('lockedin_subject_minutes') || '{}');
      const entries = Object.entries(subjMap).filter(([, m]) => m > 0).sort((a, b) => b[1] - a[1]).slice(0, 6);
      const totalMins = entries.reduce((sum, [, m]) => sum + m, 0);
      if (!entries.length || !totalMins) {
        subjBox.innerHTML = '<div style="font-size:0.75rem; color:var(--text-muted);">Complete a focus block to see subject balance.</div>';
      } else {
        const colors = ['#22C55E', '#38BDF8', '#A855F7', '#F59E0B', '#F97316', '#94A3B8'];
        const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : s);
        const segBar = entries.map(([name, m], idx) => {
          const pct = Math.max(4, Math.round((m / totalMins) * 100));
          return `<span class="subject-balance-seg" style="width:${pct}%; background:${colors[idx % colors.length]};" title="${esc(name)}: ${m}m"></span>`;
        }).join('');
        const rows = entries.map(([name, m], idx) => {
          const pct = Math.round((m / totalMins) * 100);
          return `
            <div style="margin-bottom:6px;">
              <div style="display:flex; justify-content:space-between; font-size:0.74rem; margin-bottom:2px;">
                <span style="display:inline-flex; align-items:center; gap:6px;"><i style="width:8px; height:8px; border-radius:999px; background:${colors[idx % colors.length]}; display:inline-block;"></i>${esc(name)}</span>
                <span style="font-family:var(--font-mono); font-variant-numeric:tabular-nums;">${m}m (${pct}%)</span>
              </div>
              <div class="todo-progress-track" style="height:5px; margin:0;"><div class="todo-progress-fill" style="width:${pct}%; background:${colors[idx % colors.length]};"></div></div>
            </div>
          `;
        }).join('');
        subjBox.innerHTML = `<div class="subject-balance-bar" style="margin-bottom:10px;">${segBar}</div>${rows}`;
      }
    }

    // Accuracy Trend (Pure SVG sparkline)
    const accBox = document.getElementById('analytics-accuracy-chart');
    if (accBox) {
      const hist = JSON.parse(localStorage.getItem('lockedin_test_history') || '[]');
      if (!hist.length) {
        accBox.innerHTML = '<div style="font-size:0.75rem; color:var(--text-muted);">Complete a Custom Test to track accuracy trend.</div>';
      } else {
        const slice = hist.slice(-8).map((val) => (typeof val === 'number' ? val : (Number(val?.acc) || 0)));
        const pts = slice.map((accVal, idx, arr) => {
          const x = arr.length === 1 ? 90 : Math.round((idx / (arr.length - 1)) * 180);
          const y = Math.round(52 - (accVal / 100) * 44);
          return `${x},${y}`;
        }).join(' ');
        const latest = slice[slice.length - 1];
        accBox.innerHTML = `
          <svg viewBox="0 0 180 60" style="width:100%; height:64px; overflow:visible;">
            <polyline fill="none" stroke="#30d158" stroke-width="2.5" points="${pts}" />
          </svg>
          <div style="font-size:0.74rem; color:var(--text-secondary);">Latest test accuracy: <strong style="color:#30d158;">${latest}%</strong></div>
        `;
      }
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
  const runPremInit = () => {
    try { PremiumFeatures.init(); } catch (err) {
      console.error('[ErrorBoundary] PremiumFeatures.init failed:', err);
      window.showToast?.('This feature is temporarily unavailable', 3000);
    }
  };
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', runPremInit);
  } else {
    runPremInit();
  }
})();
