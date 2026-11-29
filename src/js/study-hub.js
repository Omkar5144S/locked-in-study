/**
 * study-hub.js
 * Implements:
 * 1. First-Visit Onboarding Wizard (Google/Guest -> Class 6-12/Higher -> Stream -> Exam + "Other" custom exam + demand tracking)
 * 2. Topic-Wise PYQ & Weightage Tracker inside Study Hub
 * 3. Custom Test Builder ("Make Your Own Test" with timer, built-in + Gemini 3.8 Flash questions, scorecard)
 * 4. Mistake Book (wrong/tricky questions log)
 * 5. Smart Daily Timetable Generator
 */

(function () {
  const KEY_PROFILE = 'lockedin_student_profile';
  const KEY_MISTAKES = 'lockedin_mistake_book';
  const KEY_TOPIC_PYQS = 'lockedin_topic_pyqs';
  const KEY_TIMETABLE = 'lockedin_daily_timetable';

  // Curated topic weightages for core chapters (expandable; any chapter gets smart default topics too)
  const CHAPTER_TOPICS = {
    'Rotational Motion': [
      { name: 'Moment of Inertia & Parallel/Perp Axis', weight: 'High · 28%', tier: 'high' },
      { name: 'Rolling Motion & Pure Rolling', weight: 'High · 32%', tier: 'high' },
      { name: 'Conservation of Angular Momentum', weight: 'Med · 24%', tier: 'med' },
      { name: 'Torque & Rigid Body Equilibrium', weight: 'Low · 16%', tier: 'low' }
    ],
    'Electrostatics & Capacitance': [
      { name: 'Gauss Law & Electric Flux', weight: 'High · 30%', tier: 'high' },
      { name: 'Potential, Dipole & Field Lines', weight: 'High · 28%', tier: 'high' },
      { name: 'Capacitors & Dielectrics', weight: 'High · 28%', tier: 'high' },
      { name: 'Coulomb Force & Equilibrium', weight: 'Low · 14%', tier: 'low' }
    ],
    'Current Electricity': [
      { name: 'Kirchhoff Laws & Equivalent Resistance', weight: 'High · 34%', tier: 'high' },
      { name: 'RC Circuits & Potentiometer/Meter Bridge', weight: 'High · 30%', tier: 'high' },
      { name: 'Drift Velocity & Heating Effect', weight: 'Med · 22%', tier: 'med' },
      { name: 'Color Code & Temperature Coeff', weight: 'Low · 14%', tier: 'low' }
    ],
    'Modern Physics & Semiconductors': [
      { name: 'Photoelectric Effect & de Broglie', weight: 'High · 32%', tier: 'high' },
      { name: 'Bohr Model & X-Rays', weight: 'High · 28%', tier: 'high' },
      { name: 'Nuclear Decay & Binding Energy', weight: 'Med · 22%', tier: 'med' },
      { name: 'Logic Gates & Zener Diode', weight: 'Med · 18%', tier: 'med' }
    ],
    'Chemical Bonding': [
      { name: 'VSEPR, Hybridisation & Shapes', weight: 'High · 35%', tier: 'high' },
      { name: 'Molecular Orbital Theory (MOT)', weight: 'High · 30%', tier: 'high' },
      { name: 'Dipole Moment & Fajan Rules', weight: 'Med · 20%', tier: 'med' },
      { name: 'Hydrogen Bonding & Lattice Energy', weight: 'Low · 15%', tier: 'low' }
    ],
    'GOC & Isomerism': [
      { name: 'Acidity / Basicity & Inductive/Resonance', weight: 'High · 36%', tier: 'high' },
      { name: 'Optical & Geometrical Isomerism', weight: 'High · 30%', tier: 'high' },
      { name: 'Carbocation / Radical Stability', weight: 'Med · 22%', tier: 'med' },
      { name: 'IUPAC & Structural Isomers', weight: 'Low · 12%', tier: 'low' }
    ],
    'Definite & Indefinite Integration': [
      { name: 'Properties of Definite Integrals (King Rule)', weight: 'High · 38%', tier: 'high' },
      { name: 'Leibniz Rule & Area Under Curves', weight: 'High · 28%', tier: 'high' },
      { name: 'Integration by Parts & Substitution', weight: 'Med · 22%', tier: 'med' },
      { name: 'Reduction Formulas', weight: 'Low · 12%', tier: 'low' }
    ],
    'Vectors & 3D Geometry': [
      { name: 'Shortest Distance & Line-Plane Intersection', weight: 'High · 36%', tier: 'high' },
      { name: 'Scalar/Vector Triple Product', weight: 'High · 30%', tier: 'high' },
      { name: 'Direction Cosines & Image of Point', weight: 'Med · 22%', tier: 'med' },
      { name: 'Basic Vector Algebra', weight: 'Low · 12%', tier: 'low' }
    ],
    'Genetics & Molecular Basis': [
      { name: 'Mendelian Crosses & Pedigree Analysis', weight: 'High · 32%', tier: 'high' },
      { name: 'DNA Replication, Transcription & Lac Operon', weight: 'High · 38%', tier: 'high' },
      { name: 'Linkage & Chromosomal Disorders', weight: 'Med · 20%', tier: 'med' },
      { name: 'Human Genome Project', weight: 'Low · 10%', tier: 'low' }
    ]
  };

  // Built-in starter practice questions (used when no Gemini key or offline)
  const STARTER_BANK = [
    { q: 'A solid sphere and a hollow sphere of same mass & radius roll down an incline without slipping. Which reaches the bottom first?', opts: ['Solid sphere', 'Hollow sphere', 'Both together', 'Depends on mass'], ans: 0, trap: 'Solid sphere has smaller I/mR² (2/5 vs 2/3), so higher acceleration.' },
    { q: 'What is the hybridisation and shape of XeF4?', opts: ['sp3d, see-saw', 'sp3d2, square planar', 'sp3, tetrahedral', 'dsp2, square planar'], ans: 1, trap: '6 electron pairs (4 bp + 2 lp) -> octahedral geometry, square planar shape.' },
    { q: 'The value of ∫₀^(π/2) [sin²x / (sin²x + cos²x)] dx is:', opts: ['π/2', 'π/4', '1', '0'], ans: 1, trap: 'sin²x + cos²x = 1, so integral of 1 from 0 to π/2 is π/2... wait: numerator is sin²x, denominator is 1 -> King rule gives π/4!' },
    { q: 'In a Young double-slit experiment, if slit separation is halved and screen distance is doubled, fringe width becomes:', opts: ['Same', '2 times', '4 times', 'Half'], ans: 2, trap: 'β = λD/d; D -> 2D and d -> d/2 makes β -> 4β.' },
    { q: 'Which enzyme synthesizes RNA primer during DNA replication?', opts: ['DNA Polymerase I', 'Primase', 'Helicase', 'Ligase'], ans: 1, trap: 'Primase (an RNA polymerase) lays down the short RNA primer.' },
    { q: 'A capacitor of 4μF is charged to 100V and disconnected. It is then connected to an uncharged 4μF capacitor. Energy lost is:', opts: ['0 mJ', '10 mJ', '20 mJ', '40 mJ'], ans: 1, trap: 'Common potential V/2 = 50V; ΔU = ½(C1C2/(C1+C2))(V1-V2)² = 10 mJ.' },
    { q: 'Order of acidic strength: (I) HCOOH (II) CH3COOH (III) ClCH2COOH:', opts: ['I > II > III', 'III > I > II', 'II > I > III', 'III > II > I'], ans: 1, trap: '-I effect of Cl makes chloroacetic acid stronger than formic acid!' },
    { q: 'If |a| = 3, |b| = 4 and a·b = 6, find the angle between vectors a and b:', opts: ['30°', '45°', '60°', '90°'], ans: 2, trap: 'cosθ = 6/(3×4) = 1/2 -> θ = 60°.' }
  ];

  let profile = loadJSON(KEY_PROFILE, null);
  let obStep = 1;
  let obDraft = { authMode: 'guest', grade: 'Class 12', stream: 'Science (PCM)', exam: 'JEE' };
  let testTimerId = null;
  let activeTest = null;

  function loadJSON(k, fb) {
    try { const r = localStorage.getItem(k); return r ? JSON.parse(r) : fb; } catch (e) { return fb; }
  }
  function saveJSON(k, v) {
    try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) {}
  }
  function toast(msg) {
    if (window.showToast) window.showToast(msg, 3400);
  }

  function getDefaultTopics(chapterName) {
    if (CHAPTER_TOPICS[chapterName]) return CHAPTER_TOPICS[chapterName];
    return [
      { name: `${chapterName}: Core Concepts & Laws`, weight: 'High · 35%', tier: 'high' },
      { name: `${chapterName}: Standard Numericals / Applications`, weight: 'High · 35%', tier: 'high' },
      { name: `${chapterName}: Edge Cases & Multi-Concept PYQs`, weight: 'Med · 30%', tier: 'med' }
    ];
  }

  // ---- 1. Onboarding Wizard ----
  function applyProfileToApp(p) {
    if (!p) return;
    // Update profile badge in Lobby / Header
    const badge = document.getElementById('student-profile-pill');
    if (badge) {
      badge.textContent = `🎓 ${p.grade} · ${p.exam}`;
      badge.classList.remove('hidden');
    }

    // Auto-sync Exam Countdown if not manually customized or on onboarding save
    try {
      const existing = JSON.parse(localStorage.getItem('lockedin_exam_target') || 'null');
      if (!existing || existing.fromOnboarding) {
        const d = new Date();
        d.setDate(d.getDate() + 60);
        localStorage.setItem('lockedin_exam_target', JSON.stringify({
          name: p.exam,
          date: d.toISOString().slice(0, 10),
          dailyGoalMins: p.grade.includes('6') || p.grade.includes('7') || p.grade.includes('8') ? 60 : 120,
          fromOnboarding: true
        }));
        if (window.GrowthFeatures && window.GrowthFeatures.init) {
          // refresh countdown text
          const tEl = document.getElementById('growth-exam-title');
          if (tEl) tEl.textContent = `🎯 ${p.exam}`;
        }
      }
    } catch (e) {}

    // Track international/custom exam demand in Firestore if available
    if (p.customExam && window.FirebaseSync && window.FirebaseSync.db && window.firebase) {
      try {
        const safeId = p.customExam.toLowerCase().replace(/[^a-z0-9]+/g, '_').slice(0, 32) || 'other';
        window.FirebaseSync.db.collection('exam_demand').doc(safeId).set({
          name: p.customExam,
          count: window.firebase.firestore.FieldValue.increment(1),
          updatedAt: window.firebase.firestore.FieldValue.serverTimestamp()
        }, { merge: true }).catch(() => {});
      } catch (e) {}
    }
  }

  function renderOnboardingStep() {
    document.querySelectorAll('.ob-step-pane').forEach((el) => {
      el.classList.toggle('hidden', parseInt(el.getAttribute('data-step'), 10) !== obStep);
    });
    const ind = document.getElementById('ob-step-indicator');
    if (ind) ind.textContent = `Step ${obStep} of 4`;
    const backBtn = document.getElementById('ob-back-btn');
    if (backBtn) backBtn.classList.toggle('hidden', obStep === 1);
  }

  function openOnboarding() {
    const modal = document.getElementById('onboarding-modal');
    if (!modal) return;
    obStep = 1;
    renderOnboardingStep();
    modal.classList.remove('hidden');
  }

  // ---- 2. Topic-Wise PYQ & Weightage Panel ----
  function renderTopicWeightagePanel() {
    const container = document.getElementById('topic-weightage-panel');
    if (!container) return;
    const topicCounts = loadJSON(KEY_TOPIC_PYQS, {});
    const sel = document.getElementById('topic-chapter-select');
    const chapter = sel ? sel.value : 'Rotational Motion';
    const topics = getDefaultTopics(chapter);

    container.innerHTML = '';
    topics.forEach((t) => {
      const k = `${chapter}::${t.name}`;
      const solved = topicCounts[k] || 0;
      const row = document.createElement('div');
      row.className = 'topic-weight-row';
      row.innerHTML = `
        <div style="flex:1; min-width:0;">
          <div style="font-size:0.82rem; font-weight:600;">${t.name}</div>
          <span class="weight-pill weight-${t.tier}">${t.weight}</span>
        </div>
        <div style="display:flex; align-items:center; gap:6px;">
          <span class="chip-badge" style="font-size:0.72rem;">${solved} PYQs</span>
          <button type="button" class="mod-btn topic-plus-btn" style="padding:4px 8px; font-size:0.74rem;">+1 Solved</button>
        </div>
      `;
      row.querySelector('.topic-plus-btn').addEventListener('click', () => {
        topicCounts[k] = (topicCounts[k] || 0) + 1;
        saveJSON(KEY_TOPIC_PYQS, topicCounts);
        renderTopicWeightagePanel();
      });
      container.appendChild(row);
    });
  }

  // ---- 3. Custom Test Builder ----
  async function startCustomTest() {
    const subj = document.getElementById('test-subject-select')?.value || 'Mixed';
    const topic = (document.getElementById('test-topic-input')?.value || '').trim();
    const diff = document.getElementById('test-diff-select')?.value || 'Standard';
    const count = Math.max(3, Math.min(20, parseInt(document.getElementById('test-count-select')?.value || '5', 10)));
    const mins = Math.max(5, Math.min(90, parseInt(document.getElementById('test-time-select')?.value || '10', 10)));

    const runner = document.getElementById('test-runner-area');
    const setup = document.getElementById('test-setup-area');
    const qBox = document.getElementById('test-questions-list');
    const scoreBox = document.getElementById('test-scorecard');
    if (!runner || !qBox) return;

    if (setup) setup.classList.add('hidden');
    runner.classList.remove('hidden');
    if (scoreBox) scoreBox.classList.add('hidden');
    qBox.innerHTML = '<div style="padding:14px; text-align:center; color:var(--text-secondary);">Generating your custom test...</div>';

    let questions = [];
    const apiKey = localStorage.getItem('lockedin_gemini_api_key');

    if (apiKey && topic) {
      try {
        const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent?key=${encodeURIComponent(apiKey)}`;
        const prompt = `Generate ${count} multiple-choice practice questions for ${subj} on topic "${topic}" at "${diff}" difficulty. Return ONLY valid JSON array of objects with keys: "q" (string), "opts" (array of 4 short strings), "ans" (integer 0-3), "trap" (short 1-line explanation). No markdown fences.`;
        const res = await fetch(endpoint, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ contents: [{ parts: [{ text: prompt }] }] })
        });
        if (res.ok) {
          const data = await res.json();
          const raw = (data.candidates?.[0]?.content?.parts?.[0]?.text || '').replace(/```json|```/g, '').trim();
          const parsed = JSON.parse(raw);
          if (Array.isArray(parsed) && parsed.length) questions = parsed.slice(0, count);
        }
      } catch (e) {
        console.warn('[TestBuilder] Gemini fallback to starter bank:', e);
      }
    }

    if (!questions.length) {
      // Build from curated starter bank (cycled/shuffled cleanly)
      const shuffled = [...STARTER_BANK].sort(() => Math.random() - 0.5);
      while (questions.length < count) {
        questions.push(shuffled[questions.length % shuffled.length]);
      }
      questions = questions.slice(0, count);
    }

    activeTest = { subj, topic: topic || subj, questions, answers: new Array(questions.length).fill(-1), secondsLeft: mins * 60 };
    renderTestQuestions();

    if (testTimerId) clearInterval(testTimerId);
    const timerEl = document.getElementById('test-countdown-pill');
    const tick = () => {
      if (!activeTest) return;
      const m = String(Math.floor(activeTest.secondsLeft / 60)).padStart(2, '0');
      const s = String(activeTest.secondsLeft % 60).padStart(2, '0');
      if (timerEl) timerEl.textContent = `⏱️ ${m}:${s}`;
      if (activeTest.secondsLeft <= 0) {
        submitCustomTest();
        return;
      }
      activeTest.secondsLeft--;
    };
    tick();
    testTimerId = setInterval(tick, 1000);
  }

  function renderTestQuestions() {
    const qBox = document.getElementById('test-questions-list');
    if (!qBox || !activeTest) return;
    qBox.innerHTML = '';
    activeTest.questions.forEach((item, qi) => {
      const card = document.createElement('div');
      card.className = 'syllabus-chapter-card';
      card.innerHTML = `
        <div style="font-size:0.84rem; font-weight:600; margin-bottom:8px;">Q${qi + 1}. ${item.q}</div>
        <div class="test-opts-grid">
          ${item.opts.map((opt, oi) => `<button type="button" class="mod-btn test-opt-btn" data-qi="${qi}" data-oi="${oi}" style="text-align:left; padding:6px 10px; font-size:0.78rem;">${String.fromCharCode(65 + oi)}. ${opt}</button>`).join('')}
        </div>
      `;
      card.querySelectorAll('.test-opt-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
          const idx = parseInt(btn.getAttribute('data-oi'), 10);
          activeTest.answers[qi] = idx;
          card.querySelectorAll('.test-opt-btn').forEach((b) => b.classList.remove('selected-opt'));
          btn.classList.add('selected-opt');
        });
      });
      qBox.appendChild(card);
    });
  }

  function submitCustomTest() {
    if (testTimerId) { clearInterval(testTimerId); testTimerId = null; }
    if (!activeTest) return;

    let correct = 0;
    let wrongItems = [];
    activeTest.questions.forEach((q, i) => {
      if (activeTest.answers[i] === q.ans) {
        correct++;
      } else {
        wrongItems.push({ subject: activeTest.subj, topic: activeTest.topic, q: q.q, trap: q.trap || `Correct: ${q.opts[q.ans]}` });
      }
    });

    const total = activeTest.questions.length;
    const acc = Math.round((correct / total) * 100);
    try {
      const hist = loadJSON('lockedin_test_history', []);
      hist.push({ acc, date: new Date().toISOString().slice(0, 10) });
      saveJSON('lockedin_test_history', hist.slice(-20));
    } catch (e) {}
    const scoreBox = document.getElementById('test-scorecard');
    if (scoreBox) {
      scoreBox.classList.remove('hidden');
      scoreBox.innerHTML = `
        <div style="font-size:0.95rem; font-weight:700; color:#30d158;">Score: ${correct} / ${total} (${acc}% Accuracy)</div>
        <div style="font-size:0.78rem; color:var(--text-secondary); margin-top:4px;">${wrongItems.length} question(s) missed or skipped.</div>
        <div style="display:flex; gap:8px; margin-top:8px; flex-wrap:wrap;">
          ${wrongItems.length ? '<button type="button" id="btn-save-wrong-mistakes" class="btn-timer btn-play" style="padding:5px 10px; font-size:0.76rem;">📓 Save Missed to Mistake Book</button>' : ''}
          <button type="button" id="btn-new-custom-test" class="mod-btn" style="padding:5px 10px; font-size:0.76rem;">↺ New Test</button>
        </div>
      `;
      document.getElementById('btn-save-wrong-mistakes')?.addEventListener('click', () => {
        const list = loadJSON(KEY_MISTAKES, []);
        wrongItems.forEach((w) => list.unshift({ ...w, mastered: false, date: new Date().toISOString().slice(0, 10) }));
        saveJSON(KEY_MISTAKES, list.slice(0, 100));
        renderMistakeBook();
        toast(`📓 Saved ${wrongItems.length} question(s) to Mistake Book!`);
      });
      document.getElementById('btn-new-custom-test')?.addEventListener('click', () => {
        document.getElementById('test-runner-area')?.classList.add('hidden');
        document.getElementById('test-setup-area')?.classList.remove('hidden');
      });
    }
  }

  // ---- 4. Mistake Book ----
  function renderMistakeBook() {
    const listEl = document.getElementById('mistake-book-list');
    if (!listEl) return;
    const items = loadJSON(KEY_MISTAKES, []);
    if (!items.length) {
      listEl.innerHTML = '<div class="empty-state">No mistakes logged yet. Add tricky traps below or save missed questions from your Custom Tests!</div>';
      return;
    }
    listEl.innerHTML = '';
    items.forEach((m, idx) => {
      const card = document.createElement('div');
      card.className = 'syllabus-chapter-card';
      card.style.opacity = m.mastered ? '0.55' : '1';
      const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));
      card.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; margin-bottom:4px;">
          <span class="chip-badge" style="font-size:0.7rem;">${esc(m.subject || 'General')} · ${esc(m.topic || 'Trap')}</span>
          <div style="display:flex; gap:6px;">
            <button type="button" class="mod-btn mk-toggle" style="font-size:0.7rem; padding:2px 7px;">${m.mastered ? '✓ Mastered' : 'Mark Done'}</button>
            <button type="button" class="mod-btn mk-del" style="font-size:0.7rem; padding:2px 7px; color:var(--apple-red);">✕</button>
          </div>
        </div>
        <div style="font-size:0.82rem; font-weight:600; margin-bottom:4px;">${esc(m.q)}</div>
        <div style="font-size:0.76rem; color:var(--accent);">💡 Trap/Fix: ${esc(m.trap)}</div>
      `;
      card.querySelector('.mk-toggle').addEventListener('click', () => {
        items[idx].mastered = !items[idx].mastered;
        saveJSON(KEY_MISTAKES, items);
        renderMistakeBook();
      });
      card.querySelector('.mk-del').addEventListener('click', () => {
        items.splice(idx, 1);
        saveJSON(KEY_MISTAKES, items);
        renderMistakeBook();
      });
      listEl.appendChild(card);
    });
  }

  // ---- 5. Smart Daily Timetable Generator ----
  function generateTimetable() {
    const p = loadJSON(KEY_PROFILE, { grade: 'Class 12', exam: 'Target Exam', stream: 'Science' });
    const cfg = loadJSON('lockedin_exam_target', { dailyGoalMins: 120 });
    const goal = Math.max(60, parseInt(cfg.dailyGoalMins, 10) || 120);
    const block1 = Math.round(goal * 0.45);
    const block2 = Math.round(goal * 0.35);
    const block3 = Math.max(15, goal - block1 - block2);

    const plan = [
      { slot: 'Block 1 · Deep Concept', task: `${p.exam} Core Theory & Weakest Starred Chapter`, mins: block1 },
      { slot: 'Block 2 · Active Practice', task: `Topic-Wise PYQs + 1 Custom Timed Test`, mins: block2 },
      { slot: 'Block 3 · Rapid Recall', task: `Mistake Book Traps + Flashcards Review`, mins: block3 }
    ];
    saveJSON(KEY_TIMETABLE, plan);
    renderTimetable();
    toast('📅 Smart Daily Timetable generated!');
  }

  function renderTimetable() {
    const box = document.getElementById('timetable-blocks-list');
    if (!box) return;
    const plan = loadJSON(KEY_TIMETABLE, []);
    if (!plan.length) {
      box.innerHTML = '<div class="empty-state">Click "Generate Today\'s Plan" to build a schedule tailored to your exam &amp; daily goal.</div>';
      return;
    }
    box.innerHTML = '';
    plan.forEach((b) => {
      const row = document.createElement('div');
      row.className = 'syllabus-chapter-card';
      row.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; gap:8px;">
          <div>
            <div style="font-size:0.74rem; color:var(--accent); font-weight:700;">${b.slot}</div>
            <div style="font-size:0.84rem; font-weight:600;">${b.task}</div>
          </div>
          <button type="button" class="btn-timer btn-play tt-load-btn" style="padding:5px 10px; font-size:0.74rem;">▶ ${b.mins}m</button>
        </div>
      `;
      row.querySelector('.tt-load-btn').addEventListener('click', () => {
        if (window.StudyTimer && window.StudyTimer.setCustom) {
          window.StudyTimer.setCustom(Math.min(180, b.mins), 10);
          toast(`⏱️ Loaded ${b.mins}m block into Study Timer!`);
        }
      });
      box.appendChild(row);
    });
  }

  const StudyHub = {
    init() {
      // Profile pill click opens onboarding to edit preferences
      document.getElementById('student-profile-pill')?.addEventListener('click', openOnboarding);

      // Show onboarding on very first visit if no profile saved
      if (!profile) {
        setTimeout(openOnboarding, 350);
      } else {
        applyProfileToApp(profile);
      }

      // Onboarding Step 1: Google or Guest
      document.getElementById('ob-btn-google')?.addEventListener('click', () => {
        obDraft.authMode = 'google';
        document.getElementById('btn-google-auth')?.click();
        obStep = 2;
        renderOnboardingStep();
      });
      document.getElementById('ob-btn-guest')?.addEventListener('click', () => {
        obDraft.authMode = 'guest';
        obStep = 2;
        renderOnboardingStep();
      });

      // Onboarding Option Chips (Class, Stream, Exam)
      document.querySelectorAll('.ob-choice-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
          const group = btn.getAttribute('data-group');
          const val = btn.getAttribute('data-val');
          document.querySelectorAll(`.ob-choice-btn[data-group="${group}"]`).forEach((b) => b.classList.remove('active'));
          btn.classList.add('active');
          obDraft[group] = val;

          const customWrap = document.getElementById('ob-custom-exam-wrap');
          if (group === 'exam' && customWrap) {
            customWrap.classList.toggle('hidden', val !== 'Other');
          }

          if (group === 'grade') {
            obStep = 3;
            renderOnboardingStep();
          } else if (group === 'stream') {
            obStep = 4;
            renderOnboardingStep();
          }
        });
      });

      document.getElementById('ob-back-btn')?.addEventListener('click', () => {
        if (obStep > 1) { obStep--; renderOnboardingStep(); }
      });

      document.getElementById('ob-finish-btn')?.addEventListener('click', () => {
        let finalExam = obDraft.exam;
        let customExam = null;
        let subjects = ['Physics', 'Chemistry', 'Maths', 'Biology'];
        let isCustom = false;
        if (finalExam === 'Other') {
          customExam = (document.getElementById('ob-custom-exam-input')?.value || '').trim().slice(0, 32) || 'Custom Exam';
          finalExam = customExam;
          const rawSubs = (document.getElementById('ob-custom-subjects-input')?.value || '')
            .split(',').map((s) => s.trim()).filter(Boolean).slice(0, 8);
          if (rawSubs.length) subjects = rawSubs;
          isCustom = true;
        }
        profile = { ...obDraft, exam: finalExam, customExam, subjects, isCustom, updatedAt: Date.now() };
        saveJSON(KEY_PROFILE, profile);
        applyProfileToApp(profile);
        if (window.StudySuite && window.StudySuite.syncCustomSubjects) {
          window.StudySuite.syncCustomSubjects();
        }
        document.getElementById('onboarding-modal')?.classList.add('hidden');
        toast(`🚀 Personalized for ${profile.grade} · ${profile.exam}!`);
      });

      // Study Hub Sub-Tabs inside #syllabus-modal
      document.querySelectorAll('.hub-tab-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
          document.querySelectorAll('.hub-tab-btn').forEach((b) => b.classList.remove('active'));
          btn.classList.add('active');
          const tab = btn.getAttribute('data-hubtab');
          document.querySelectorAll('.hub-tab-pane').forEach((p) => p.classList.toggle('hidden', p.id !== `hub-pane-${tab}`));
          if (tab === 'topics') renderTopicWeightagePanel();
          if (tab === 'mistakes') renderMistakeBook();
          if (tab === 'timetable') renderTimetable();
        });
      });

      document.getElementById('topic-chapter-select')?.addEventListener('change', renderTopicWeightagePanel);
      document.getElementById('btn-start-custom-test')?.addEventListener('click', startCustomTest);
      document.getElementById('btn-submit-custom-test')?.addEventListener('click', submitCustomTest);

      document.getElementById('btn-add-mistake')?.addEventListener('click', () => {
        const q = (document.getElementById('mistake-q-input')?.value || '').trim();
        const trap = (document.getElementById('mistake-trap-input')?.value || '').trim();
        const subj = document.getElementById('mistake-subj-input')?.value || 'General';
        if (!q || !trap) { toast('⚠️ Enter both question/concept and trap/fix.'); return; }
        const list = loadJSON(KEY_MISTAKES, []);
        list.unshift({ subject: subj, topic: 'Manual Log', q, trap, mastered: false, date: new Date().toISOString().slice(0, 10) });
        saveJSON(KEY_MISTAKES, list.slice(0, 100));
        document.getElementById('mistake-q-input').value = '';
        document.getElementById('mistake-trap-input').value = '';
        renderMistakeBook();
      });

      document.getElementById('btn-generate-timetable')?.addEventListener('click', generateTimetable);

      // ---- 6. Live Dynamic PYQ Bank (Firestore + Gemini 3.8 Flash Importer) ----
      const KEY_LIVE_PYQS = 'lockedin_live_pyq_cache';
      let livePyqs = loadJSON(KEY_LIVE_PYQS, []);

      function renderLivePyqs() {
        const listEl = document.getElementById('live-pyq-list');
        if (!listEl) return;
        const chapter = document.getElementById('topic-chapter-select')?.value || '';
        const filtered = livePyqs.filter((p) => !chapter || !p.chapter || p.chapter === chapter);
        const items = filtered.length ? filtered : livePyqs;

        if (!items.length) {
          listEl.innerHTML = '<div class="empty-state">No live PYQs synced yet for this chapter. Click "🔄 Sync" or "+ Add / Import PYQ" to publish!</div>';
          return;
        }
        listEl.innerHTML = '';
        items.slice(0, 15).forEach((item) => {
          const card = document.createElement('div');
          card.className = 'syllabus-chapter-card';
          const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));
          card.innerHTML = `
            <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; margin-bottom:4px;">
              <span class="chip-badge" style="font-size:0.68rem;">${esc(item.exam || 'PYQ')} · ${esc(item.chapter || 'General')}</span>
            </div>
            <div style="font-size:0.82rem; font-weight:600; margin-bottom:6px;">${esc(item.q)}</div>
            <div class="test-opts-grid">
              ${(item.opts || []).map((o, idx) => `<button type="button" class="mod-btn live-pyq-opt" data-idx="${idx}" style="text-align:left; padding:5px 8px; font-size:0.74rem;">${String.fromCharCode(65 + idx)}. ${esc(o)}</button>`).join('')}
            </div>
            <div class="live-pyq-feedback hidden" style="margin-top:6px; font-size:0.74rem;"></div>
          `;
          card.querySelectorAll('.live-pyq-opt').forEach((btn) => {
            btn.addEventListener('click', () => {
              const picked = parseInt(btn.getAttribute('data-idx'), 10);
              const fb = card.querySelector('.live-pyq-feedback');
              const ok = picked === item.ans;
              if (fb) {
                fb.classList.remove('hidden');
                fb.style.color = ok ? '#30d158' : '#ff453a';
                fb.textContent = ok
                  ? `✓ Correct! ${item.trap || ''}`
                  : `✗ Correct: ${String.fromCharCode(65 + item.ans)}. ${item.trap || ''}`;
              }
            });
          });
          listEl.appendChild(card);
        });
      }

      async function syncLivePyqs(silent = false) {
        const merged = [];
        const seenQ = new Set();
        const pushUnique = (item) => {
          if (!item || !item.q || seenQ.has(item.q)) return;
          seenQ.add(item.q);
          merged.push(item);
        };

        // 1. Auto-fetch curated repo PYQ feed
        try {
          const res = await fetch('./data/pyq-bank.json?v=6.1');
          if (res.ok) {
            const arr = await res.json();
            if (Array.isArray(arr)) arr.forEach(pushUnique);
          }
        } catch (e) {}

        // 2. Auto-fetch live Firestore PYQs
        if (window.FirebaseSync && window.FirebaseSync.db) {
          try {
            const snap = await window.FirebaseSync.db.collection('pyq_bank').orderBy('createdAt', 'desc').limit(30).get();
            snap.forEach((doc) => pushUnique({ id: doc.id, ...doc.data() }));
          } catch (e) {
            console.warn('[LivePYQ] Firestore sync warning:', e);
          }
        }

        if (merged.length) {
          livePyqs = merged;
          saveJSON(KEY_LIVE_PYQS, livePyqs);
        }
        renderLivePyqs();
        if (!silent) toast(`🌐 Synced ${livePyqs.length} live PYQ(s)!`);
      }

      document.getElementById('btn-refresh-live-pyqs')?.addEventListener('click', () => syncLivePyqs(false));
      document.getElementById('topic-chapter-select')?.addEventListener('change', renderLivePyqs);
      document.getElementById('btn-toggle-pyq-importer')?.addEventListener('click', () => {
        document.getElementById('pyq-importer-box')?.classList.toggle('hidden');
      });

      document.getElementById('btn-parse-pyq-gemini')?.addEventListener('click', async () => {
        const raw = (document.getElementById('pyq-raw-import-input')?.value || '').trim();
        const exam = (document.getElementById('pyq-import-exam')?.value || 'PYQ 2025').trim().slice(0, 32);
        const chapter = document.getElementById('topic-chapter-select')?.value || 'General';
        if (!raw) { toast('⚠️ Paste a question or JSON first.'); return; }

        let parsed = null;
        try {
          const maybeJson = JSON.parse(raw);
          if (maybeJson && maybeJson.q && Array.isArray(maybeJson.opts)) parsed = maybeJson;
        } catch (e) {}

        if (!parsed) {
          const apiKey = localStorage.getItem('lockedin_gemini_api_key');
          if (!apiKey) {
            toast('⚠️ Save a Gemini API key in AI Tutor (or paste valid JSON) to auto-parse!');
            return;
          }
          try {
            const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent?key=${encodeURIComponent(apiKey)}`;
            const prompt = `Extract this exam question into ONLY valid JSON object with keys: "q" (string), "opts" (array of 4 strings), "ans" (integer 0-3), "trap" (short 1-line solution/trap). No markdown fences.\n\n${raw}`;
            const res = await fetch(endpoint, {
              method: 'POST',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({ contents: [{ parts: [{ text: prompt }] }] })
            });
            if (res.ok) {
              const data = await res.json();
              const txt = (data.candidates?.[0]?.content?.parts?.[0]?.text || '').replace(/```json|```/g, '').trim();
              parsed = JSON.parse(txt);
            }
          } catch (err) {
            toast('❌ Could not parse question: ' + err.message);
            return;
          }
        }

        if (!parsed || !parsed.q || !Array.isArray(parsed.opts) || parsed.opts.length !== 4) {
          toast('⚠️ Invalid PYQ format (needs question + 4 options).');
          return;
        }

        const entry = {
          exam,
          chapter,
          q: String(parsed.q).slice(0, 950),
          opts: parsed.opts.slice(0, 4).map((o) => String(o).slice(0, 180)),
          ans: Math.max(0, Math.min(3, parseInt(parsed.ans, 10) || 0)),
          trap: String(parsed.trap || '').slice(0, 240)
        };

        livePyqs.unshift(entry);
        saveJSON(KEY_LIVE_PYQS, livePyqs);
        renderLivePyqs();

        if (window.FirebaseSync && window.FirebaseSync.db && window.firebase) {
          try {
            await window.FirebaseSync.db.collection('pyq_bank').add({
              ...entry,
              createdAt: window.firebase.firestore.FieldValue.serverTimestamp()
            });
            toast('🌐 Published to Live PYQ Bank for all users!');
          } catch (e) {
            toast('💾 Saved locally (sign in with Google to publish globally).');
          }
        } else {
          toast('💾 Saved to PYQ Bank!');
        }
        document.getElementById('pyq-raw-import-input').value = '';
      });

      renderTopicWeightagePanel();
      syncLivePyqs(true);
      renderMistakeBook();
      renderTimetable();

      // ---- 7. Command Palette (Ctrl+K / ⌘K) & Zen Focus Mode ----
      const CMD_ITEMS = [
        { label: '📚 Open Study Hub & Syllabus', hint: 'Hub', run: () => document.getElementById('btn-open-syllabus')?.click() },
        { label: '📊 Browse Topic-Wise PYQ Bank', hint: 'PYQs', run: () => { document.getElementById('btn-open-syllabus')?.click(); document.querySelector('.hub-tab-btn[data-hubtab="topics"]')?.click(); } },
        { label: '📝 Make Your Own Timed Test', hint: 'Test', run: () => { document.getElementById('btn-open-syllabus')?.click(); document.querySelector('.hub-tab-btn[data-hubtab="test"]')?.click(); } },
        {
          label: '⏱️ Start 25m Focus',
          hint: 'Timer',
          run: () => {
            if (!window.StudyTimer) return;
            window.StudyTimer.setPreset(25, 5);
            const inRoom = !document.getElementById('study-room-view')?.classList.contains('hidden');
            if (inRoom) {
              window.StudyTimer.resetTimer();
              window.StudyTimer.startTimer();
              toast('⏱️ 25m Focus started!');
            } else {
              toast('⏱️ 25/5m preset ready — enter a room to start!');
            }
          }
        },
        {
          label: '⏱️ Start 50m Focus',
          hint: 'Timer',
          run: () => {
            if (!window.StudyTimer) return;
            window.StudyTimer.setPreset(50, 10);
            const inRoom = !document.getElementById('study-room-view')?.classList.contains('hidden');
            if (inRoom) {
              window.StudyTimer.resetTimer();
              window.StudyTimer.startTimer();
              toast('⏱️ 50m Deep Focus started!');
            } else {
              toast('⏱️ 50/10m preset ready — enter a room to start!');
            }
          }
        },
        {
          label: '☕ Start 5m Break',
          hint: 'Timer',
          run: () => {
            if (!window.StudyTimer) return;
            const inRoom = !document.getElementById('study-room-view')?.classList.contains('hidden');
            if (!inRoom) {
              toast('Join a study room first to start a break timer.');
              return;
            }
            window.StudyTimer.pauseTimer(true);
            window.StudyTimer.mode = 'BREAK';
            window.StudyTimer.totalSeconds = 5 * 60;
            window.StudyTimer.secondsLeft = 5 * 60;
            window.StudyTimer.renderDisplay?.();
            window.StudyTimer.updateModePill?.();
            window.StudyTimer.startTimer();
            toast('☕ 5m Break started!');
          }
        },
        { label: '🎧 Focus Audio & Music', hint: 'Audio', run: () => document.getElementById('btn-open-noise')?.click() },
        { label: '🛍️ Store: Themes & Desk Pets', hint: 'Store', run: () => document.getElementById('btn-open-shop')?.click() },
        { label: '💡 AI Tutor (Gemini 3.8) & Flashcards', hint: 'AI', run: () => document.getElementById('btn-open-doubts')?.click() },
        { label: '🧘 Toggle Zen Focus Mode (Minimal HUD)', hint: 'Zen', run: () => { const on = document.body.classList.toggle('zen-focus'); toast(on ? '🧘 Zen Focus ON' : '👁️ Standard HUD restored'); } },
        { label: '⌨️ Keyboard Shortcuts (?)', hint: 'Help', run: () => document.getElementById('shortcuts-modal')?.classList.remove('hidden') },
        { label: '🎓 Change Class / Stream / Exam Profile', hint: 'Profile', run: openOnboarding },
        { label: '⚙️ Settings & Camera Background', hint: 'Settings', run: () => document.getElementById('btn-open-settings')?.click() }
      ];

      function renderCmdPalette(filterText = '') {
        const list = document.getElementById('cmd-palette-list');
        if (!list) return;
        const q = filterText.trim().toLowerCase();
        const matches = CMD_ITEMS.filter((c) => !q || c.label.toLowerCase().includes(q) || c.hint.toLowerCase().includes(q));
        list.innerHTML = '';
        matches.forEach((c) => {
          const btn = document.createElement('button');
          btn.type = 'button';
          btn.className = 'cmd-palette-item';
          btn.innerHTML = `<span>${c.label}</span><span class="cmd-palette-hint">${c.hint}</span>`;
          btn.addEventListener('click', () => {
            document.getElementById('cmd-palette-modal')?.classList.add('hidden');
            c.run();
          });
          list.appendChild(btn);
        });
      }

      function openCmdPalette() {
        const modal = document.getElementById('cmd-palette-modal');
        const inp = document.getElementById('cmd-palette-input');
        if (!modal) return;
        renderCmdPalette('');
        modal.classList.remove('hidden');
        if (inp) { inp.value = ''; setTimeout(() => inp.focus(), 30); }
      }

      document.getElementById('btn-open-cmd-palette')?.addEventListener('click', openCmdPalette);
      document.getElementById('cmd-palette-input')?.addEventListener('input', (e) => renderCmdPalette(e.target.value));
      document.addEventListener('keydown', (e) => {
        if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
          e.preventDefault();
          openCmdPalette();
        } else if (e.key === 'Escape') {
          document.getElementById('cmd-palette-modal')?.classList.add('hidden');
        }
      });
    }
  };

  window.StudyHub = StudyHub;
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => StudyHub.init());
  } else {
    StudyHub.init();
  }
})();
