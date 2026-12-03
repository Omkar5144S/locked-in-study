/**
 * study-hub.js
 * Implements:
 * 1. Universal First-Visit Onboarding Wizard (Account/Guest -> Study Category -> Level -> Track -> Study Goal)
 * 2. Practice Questions & Topic Weightage Tracker inside Study Hub
 * 3. Custom Test Builder ("Make Your Own Test" with timer, user bank + Gemini 3.8 Flash questions, scorecard)
 * 4. Mistake Book (wrong/tricky questions log)
 * 5. Smart Daily Timetable Generator
 */

import {
  CLASS11_JEE_QUESTION_BANK,
  getMiniTestChapters,
  selectMiniTestQuestions,
  scoreMiniTest,
  logMistakesFromTest,
  getActiveMistakesForRedrill,
  recordRedrillAttempt
} from './mini-test-engine.js';

(function () {
  const KEY_PROFILE = 'lockedin_student_profile';
  const KEY_MISTAKES = 'lockedin_mistake_book';
  const KEY_TOPIC_PYQS = 'lockedin_topic_pyqs';
  const KEY_TIMETABLE = 'lockedin_daily_timetable';
  const DEFAULT_SUBJECTS = ['Math', 'Science', 'Language', 'Other'];

  const CHAPTER_TOPICS = {};
  const CURRICULUM_PRESETS = {
    jee11: {
      label: 'Class 11 JEE',
      subjects: ['Physics', 'Chemistry', 'Mathematics'],
      chapters: {
        Physics: ['Units & Dimensions', 'Kinematics', 'Laws of Motion', 'Work, Energy & Power', 'Rotational Motion', 'Gravitation', 'Thermodynamics', 'Oscillations & Waves'],
        Chemistry: ['Mole Concept', 'Atomic Structure', 'Chemical Bonding', 'Thermodynamics', 'Chemical Equilibrium', 'Ionic Equilibrium', 'General Organic Chemistry (GOC)', 'Hydrocarbons'],
        Mathematics: ['Sets, Relations & Functions', 'Trigonometry', 'Quadratic Equations', 'Complex Numbers', 'Sequences & Series', 'Permutations & Combinations', 'Straight Lines & Circles', 'Conic Sections']
      },
      questions: [
        { exam: 'Class 11 JEE', chapter: 'Physics', q: 'A projectile is fired at 45° with speed u. What is its speed at the highest point?', opts: ['u', 'u / √2', 'u / 2', '0'], ans: 1, trap: 'At peak, vertical velocity is 0; horizontal component u cos(45°) = u/√2 remains.' },
        { exam: 'Class 11 JEE', chapter: 'Physics', q: 'For a body in pure rolling on a horizontal surface with center speed v, what is the speed of the topmost point?', opts: ['0', 'v', '√2 v', '2v'], ans: 3, trap: 'Topmost point has v_cm + ωR = v + v = 2v.' },
        { exam: 'Class 11 JEE', chapter: 'Chemistry', q: 'Which quantum number determines the shape of an atomic orbital?', opts: ['Principal (n)', 'Azimuthal (l)', 'Magnetic (m)', 'Spin (s)'], ans: 1, trap: 'Azimuthal quantum number l gives orbital shape (s, p, d, f).' },
        { exam: 'Class 11 JEE', chapter: 'Chemistry', q: 'What is the hybridization of the central carbon in ethyne (C2H2)?', opts: ['sp3', 'sp2', 'sp', 'dsp2'], ans: 2, trap: '2 sigma bonds + 0 lone pairs => sp hybridized (linear, 180°).' },
        { exam: 'Class 11 JEE', chapter: 'Mathematics', q: 'If α, β are roots of x² - 5x + 6 = 0, what is α² + β²?', opts: ['13', '19', '25', '31'], ans: 0, trap: '(α+β)² - 2αβ = 25 - 12 = 13.' },
        { exam: 'Class 11 JEE', chapter: 'Mathematics', q: 'The sum of an infinite GP with first term a = 4 and common ratio r = 1/2 is:', opts: ['4', '6', '8', '16'], ans: 2, trap: 'S∞ = a / (1 - r) = 4 / (1 - 0.5) = 8.' }
      ]
    },
    jee12: {
      label: 'Class 12 JEE',
      subjects: ['Physics', 'Chemistry', 'Mathematics'],
      chapters: {
        Physics: ['Electrostatics', 'Current Electricity', 'Magnetism & EMI', 'Alternating Current', 'Ray & Wave Optics', 'Modern Physics', 'Semiconductors'],
        Chemistry: ['Solutions', 'Electrochemistry', 'Chemical Kinetics', 'Coordination Compounds', 'Haloalkanes & Haloarenes', 'Aldehydes, Ketones & Acids', 'Amines'],
        Mathematics: ['Relations & Functions', 'Matrices & Determinants', 'Continuity & Differentiability', 'Applications of Derivatives', 'Definite Integration', 'Differential Equations', 'Vectors & 3D Geometry', 'Probability']
      },
      questions: [
        { exam: 'Class 12 JEE', chapter: 'Physics', q: 'The SI unit of magnetic flux is:', opts: ['Tesla', 'Weber', 'Henry', 'Gauss'], ans: 1, trap: 'Magnetic flux Φ = B·A is measured in Weber (Wb).' },
        { exam: 'Class 12 JEE', chapter: 'Chemistry', q: 'For a first-order reaction, half-life t1/2 is:', opts: ['Proportional to [A]0', 'Independent of [A]0', 'Inversely proportional to [A]0', 'Proportional to [A]0²'], ans: 1, trap: 't1/2 = ln(2)/k, independent of initial concentration.' },
        { exam: 'Class 12 JEE', chapter: 'Mathematics', q: 'What is the derivative of ln(x²) with respect to x (x > 0)?', opts: ['1/x', '2/x', '2x', '1/x²'], ans: 1, trap: 'd/dx (2 ln x) = 2/x.' }
      ]
    },
    neet: {
      label: 'NEET UG',
      subjects: ['Physics', 'Chemistry', 'Biology'],
      chapters: {
        Physics: ['Kinematics', 'Laws of Motion', 'Thermodynamics', 'Electrostatics', 'Optics', 'Modern Physics'],
        Chemistry: ['Mole Concept', 'Chemical Bonding', 'Equilibrium', 'GOC', 'Electrochemistry', 'Coordination Compounds'],
        Biology: ['Cell: The Unit of Life', 'Biomolecules', 'Cell Cycle & Division', 'Plant Physiology', 'Human Physiology', 'Genetics & Evolution', 'Biotechnology', 'Ecology']
      },
      questions: [
        { exam: 'NEET UG', chapter: 'Biology', q: 'Which organelle is known as the powerhouse of the cell for ATP synthesis?', opts: ['Golgi apparatus', 'Lysosome', 'Mitochondria', 'Ribosome'], ans: 2, trap: 'Mitochondria produce ATP via oxidative phosphorylation.' },
        { exam: 'NEET UG', chapter: 'Biology', q: 'Okazaki fragments are formed during DNA replication on the:', opts: ['Leading strand', 'Lagging strand', 'Template RNA', 'Telomere only'], ans: 1, trap: 'DNA polymerase synthesizes 5′→3′, so the lagging strand is made discontinuously.' },
        { exam: 'NEET UG', chapter: 'Physics', q: 'Escape velocity from Earth surface (approx.) is:', opts: ['7.9 km/s', '9.8 km/s', '11.2 km/s', '15.0 km/s'], ans: 2, trap: 've = √(2gR) ≈ 11.2 km/s.' }
      ]
    },
    sat: {
      label: 'SAT',
      subjects: ['Math', 'Reading & Writing'],
      chapters: {
        Math: ['Linear Equations & Inequalities', 'Quadratic & Exponential Functions', 'Ratios, Rates & Percentages', 'Geometry & Trigonometry', 'Data Analysis & Probability'],
        'Reading & Writing': ['Craft & Structure', 'Information & Ideas', 'Standard English Conventions', 'Expression of Ideas']
      },
      questions: [
        { exam: 'SAT', chapter: 'Math', q: 'If 3x + 7 = 22, what is the value of 6x - 4?', opts: ['11', '26', '30', '34'], ans: 1, trap: '3x = 15 => x = 5 => 6(5) - 4 = 26.' },
        { exam: 'SAT', chapter: 'Reading & Writing', q: 'Which punctuation correctly joins two independent clauses without a conjunction?', opts: ['Comma', 'Semicolon', 'Hyphen', 'Apostrophe'], ans: 1, trap: 'Use a semicolon (;) or period between two independent clauses.' }
      ]
    },
    cs: {
      label: 'CS / Coding',
      subjects: ['DSA', 'Operating Systems', 'DBMS', 'System Design'],
      chapters: {
        DSA: ['Arrays & Hashing', 'Two Pointers & Sliding Window', 'Trees & Graphs', 'Dynamic Programming', 'Greedy & Backtracking'],
        'Operating Systems': ['Processes & Threads', 'CPU Scheduling', 'Deadlocks', 'Virtual Memory & Paging'],
        DBMS: ['Normalization', 'SQL & Indexing', 'ACID & Transactions', 'Concurrency Control'],
        'System Design': ['Load Balancing & Caching', 'Sharding & Replication', 'Queues & Rate Limiting']
      },
      questions: [
        { exam: 'CS / Coding', chapter: 'DSA', q: 'What is the worst-case time complexity of binary search on a sorted array of size n?', opts: ['O(1)', 'O(log n)', 'O(n)', 'O(n log n)'], ans: 1, trap: 'Search space halves each step: O(log n).' },
        { exam: 'CS / Coding', chapter: 'DBMS', q: 'Which ACID property ensures a committed transaction survives power loss?', opts: ['Atomicity', 'Consistency', 'Isolation', 'Durability'], ans: 3, trap: 'Durability persists committed state to non-volatile storage.' }
      ]
    }
  };

  function matchCurriculumPreset(rawText) {
    const t = String(rawText || '').toLowerCase();
    if (!t.trim()) return null;
    if (t.includes('neet')) return CURRICULUM_PRESETS.neet;
    if (t.includes('jee') && (t.includes('12') || t.includes('xii') || t.includes('drop'))) return CURRICULUM_PRESETS.jee12;
    if (t.includes('jee') || t.includes('iit')) return CURRICULUM_PRESETS.jee11;
    if (t.includes('sat')) return CURRICULUM_PRESETS.sat;
    if (t.includes('cs') || t.includes('cod') || t.includes('dsa') || t.includes('program')) return CURRICULUM_PRESETS.cs;
    if (t.includes('12') || t.includes('xii')) return CURRICULUM_PRESETS.jee12;
    if (t.includes('11') || t.includes('xi') || t.includes('board')) return CURRICULUM_PRESETS.jee11;
    return null;
  }

  const STARTER_BANK = [
    ...CURRICULUM_PRESETS.jee11.questions,
    ...CURRICULUM_PRESETS.neet.questions,
    ...CURRICULUM_PRESETS.sat.questions,
    ...CURRICULUM_PRESETS.cs.questions
  ];

  let profile = loadJSON(KEY_PROFILE, null);
  let obStep = 1;
  let obDraft = { authMode: 'guest', category: 'School/University', grade: 'Higher / Uni', stream: 'General', exam: 'General Study' };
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
      { name: `${chapterName}: Core Concepts & Definitions`, weight: 'High · 35%', tier: 'high' },
      { name: `${chapterName}: Applied Practice & Problems`, weight: 'High · 35%', tier: 'high' },
      { name: `${chapterName}: Edge Cases & Review Questions`, weight: 'Med · 30%', tier: 'med' }
    ];
  }

  // ---- 1. Onboarding Wizard ----
  function applyProfileToApp(p) {
    if (!p) return;
    // Update profile badge in Lobby / Header
    const badge = document.getElementById('student-profile-pill');
    if (badge) {
      badge.innerHTML = `${window.iconSvg ? window.iconSvg('award') : ''} ${p.grade} · ${p.exam}`;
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
          if (tEl) tEl.innerHTML = `${window.iconSvg ? window.iconSvg('target') : ''} ${p.exam}`;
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
    if (ind) ind.textContent = `Step ${obStep} of 5`;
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

  function syncTopicChapterOptions() {
    const sel = document.getElementById('topic-chapter-select');
    if (!sel) return;
    const p = loadJSON(KEY_PROFILE, null);
    const subjects = (p && Array.isArray(p.subjects) && p.subjects.length) ? p.subjects : DEFAULT_SUBJECTS;
    const syl = loadJSON('lockedin_syllabus_progress', {});
    const opts = ['General Practice'];
    subjects.forEach((s) => {
      if (!opts.includes(s)) opts.push(s);
      const customChaps = syl[`custom::${s}`];
      if (Array.isArray(customChaps)) {
        customChaps.forEach((c) => {
          const full = `${s}: ${c}`;
          if (!opts.includes(full)) opts.push(full);
        });
      }
    });
    const prev = sel.value;
    const esc = (str) => (window.escapeHtml ? window.escapeHtml(str) : String(str || ''));
    sel.innerHTML = opts.map((o) => `<option value="${esc(o)}">${esc(o)}</option>`).join('');
    if (opts.includes(prev)) sel.value = prev;
  }

  // ---- 2. Topic-Wise Practice Questions & Weightage Panel ----
  function renderTopicWeightagePanel() {
    syncTopicChapterOptions();
    const container = document.getElementById('topic-weightage-panel');
    if (!container) return;
    if (container.dataset.delegated !== '1') {
      container.dataset.delegated = '1';
      container.addEventListener('click', (e) => {
        const btn = e.target.closest('.topic-plus-btn');
        if (!btn) return;
        const k = btn.getAttribute('data-topic-key');
        if (!k) return;
        const topicCounts = loadJSON(KEY_TOPIC_PYQS, {});
        topicCounts[k] = (topicCounts[k] || 0) + 1;
        saveJSON(KEY_TOPIC_PYQS, topicCounts);
        renderTopicWeightagePanel();
      });
    }
    const topicCounts = loadJSON(KEY_TOPIC_PYQS, {});
    const sel = document.getElementById('topic-chapter-select');
    const chapter = sel ? sel.value : 'General Practice';
    const topics = getDefaultTopics(chapter);
    const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));

    container.innerHTML = '';
    const frag = document.createDocumentFragment();
    topics.forEach((t) => {
      const k = `${chapter}::${t.name}`;
      const solved = topicCounts[k] || 0;
      const row = document.createElement('div');
      row.className = 'topic-weight-row';
      row.innerHTML = `
        <div style="flex:1; min-width:0;">
          <div style="font-size:0.82rem; font-weight:600;">${esc(t.name)}</div>
          <span class="weight-pill weight-${esc(t.tier)}">${esc(t.weight)}</span>
        </div>
        <div style="display:flex; align-items:center; gap:6px;">
          <span class="chip-badge" style="font-size:0.72rem;">${solved} Solved</span>
          <button type="button" class="mod-btn topic-plus-btn" data-topic-key="${esc(k)}" style="padding:4px 8px; font-size:0.74rem;">+1 Solved</button>
        </div>
      `;
      frag.appendChild(row);
    });
    container.appendChild(frag);
  }

  // ---- 3. Timed JEE Mini-Test Runner ----
  function syncTestChapterOptions() {
    const subjSel = document.getElementById('test-subject-select');
    const chapSel = document.getElementById('test-chapter-select');
    if (!chapSel) return;
    const subj = subjSel ? subjSel.value : 'Mixed';
    const userBank = loadJSON('lockedin_live_pyq_cache', []);
    const combined = [...CLASS11_JEE_QUESTION_BANK, ...(Array.isArray(userBank) ? userBank : [])];
    const chapters = getMiniTestChapters(subj, combined);
    const prev = chapSel.value || 'All';
    const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));
    chapSel.innerHTML = `<option value="All">All Chapters</option>` +
      chapters.map((c) => `<option value="${esc(c)}">${esc(c)}</option>`).join('');
    if (prev === 'All' || chapters.includes(prev)) chapSel.value = prev;
  }

  function formatDurationMMSS(totalSeconds) {
    const sec = Math.max(0, Math.floor(Number(totalSeconds) || 0));
    const m = String(Math.floor(sec / 60)).padStart(2, '0');
    const s = String(sec % 60).padStart(2, '0');
    return `${m}:${s}`;
  }

  function renderTestPalette() {
    const palEl = document.getElementById('test-question-palette');
    if (!palEl || !activeTest) return;
    palEl.innerHTML = activeTest.questions.map((_, idx) => {
      const answered = activeTest.answers[idx] >= 0;
      const marked = !!activeTest.marked[idx];
      let cls = 'palette-pill';
      if (marked) cls += ' palette-marked';
      else if (answered) cls += ' palette-answered';
      return `<button type="button" class="${cls}" data-qidx="${idx}" title="Question ${idx + 1}">${idx + 1}${marked ? '⚑' : ''}</button>`;
    }).join('');
    palEl.querySelectorAll('.palette-pill').forEach((btn) => {
      btn.addEventListener('click', () => {
        const idx = parseInt(btn.getAttribute('data-qidx'), 10);
        const target = document.getElementById(`mini-test-q-${idx}`);
        if (target) target.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
      });
    });
  }

  async function startCustomTest() {
    const subj = document.getElementById('test-subject-select')?.value || 'Mixed';
    const chapter = document.getElementById('test-chapter-select')?.value || 'All';
    const count = Math.max(5, Math.min(15, parseInt(document.getElementById('test-count-select')?.value || '5', 10)));
    const mins = Math.max(5, Math.min(45, parseInt(document.getElementById('test-time-select')?.value || '10', 10)));

    const runner = document.getElementById('test-runner-area');
    const setup = document.getElementById('test-setup-area');
    const qBox = document.getElementById('test-questions-list');
    const scoreBox = document.getElementById('test-scorecard');
    const submitBtn = document.getElementById('btn-submit-custom-test');
    if (!runner || !qBox) return;

    if (setup) setup.classList.add('hidden');
    runner.classList.remove('hidden');
    if (scoreBox) scoreBox.classList.add('hidden');
    if (submitBtn) submitBtn.disabled = false;

    const userBank = loadJSON('lockedin_live_pyq_cache', []);
    const questions = selectMiniTestQuestions({
      subject: subj,
      chapter,
      count,
      userBank,
      builtinBank: CLASS11_JEE_QUESTION_BANK,
      shuffle: true
    });

    if (!questions.length) {
      if (runner) runner.classList.add('hidden');
      if (setup) setup.classList.remove('hidden');
      toast('📝 No questions found for that selection.');
      return;
    }

    const durationSeconds = mins * 60;
    activeTest = {
      subj,
      chapter,
      questions,
      answers: new Array(questions.length).fill(-1),
      marked: new Array(questions.length).fill(false),
      durationSeconds,
      secondsLeft: durationSeconds,
      submitted: false
    };

    renderTestPalette();
    renderTestQuestions();

    if (testTimerId) clearInterval(testTimerId);
    const timerEl = document.getElementById('test-countdown-pill');
    const tick = () => {
      if (!activeTest || activeTest.submitted) return;
      if (timerEl) {
        timerEl.innerHTML = `${window.iconSvg ? window.iconSvg('clock') : ''} ${formatDurationMMSS(activeTest.secondsLeft)}`;
        timerEl.style.color = activeTest.secondsLeft <= 60 ? '#fbbf24' : '';
      }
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
    const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));
    qBox.innerHTML = '';
    activeTest.questions.forEach((item, qi) => {
      const card = document.createElement('div');
      card.className = 'syllabus-chapter-card';
      card.id = `mini-test-q-${qi}`;
      const isSubmitted = !!activeTest.submitted;
      const userAns = activeTest.answers[qi];
      card.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; margin-bottom:6px;">
          <span class="chip-badge" style="font-size:0.68rem;">${esc(item.subject)} · ${esc(item.chapter)}</span>
          ${!isSubmitted ? `<button type="button" class="mod-btn test-mark-btn" style="font-size:0.7rem; padding:2px 8px;">${activeTest.marked[qi] ? '⚑ Marked' : 'Mark Review'}</button>` : ''}
        </div>
        <div style="font-size:0.84rem; font-weight:600; margin-bottom:8px;">Q${qi + 1}. ${esc(item.q)}</div>
        <div class="test-opts-grid">
          ${item.opts.map((opt, oi) => {
            let extraCls = '';
            if (userAns === oi) extraCls += ' selected-opt';
            if (isSubmitted) {
              if (oi === item.ans) extraCls += ' correct-opt';
              else if (userAns === oi && userAns !== item.ans) extraCls += ' wrong-opt';
            }
            return `<button type="button" class="mod-btn test-opt-btn${extraCls}" data-qi="${qi}" data-oi="${oi}" ${isSubmitted ? 'disabled' : ''} style="text-align:left; padding:6px 10px; font-size:0.78rem;">${String.fromCharCode(65 + oi)}. ${esc(opt)}</button>`;
          }).join('')}
        </div>
        ${isSubmitted ? `<div style="margin-top:8px; font-size:0.76rem; color:var(--accent);">💡 ${esc(item.explanation || item.trap)}</div>` : ''}
      `;
      if (!isSubmitted) {
        card.querySelectorAll('.test-opt-btn').forEach((btn) => {
          btn.addEventListener('click', () => {
            const idx = parseInt(btn.getAttribute('data-oi'), 10);
            activeTest.answers[qi] = idx;
            card.querySelectorAll('.test-opt-btn').forEach((b) => b.classList.remove('selected-opt'));
            btn.classList.add('selected-opt');
            renderTestPalette();
          });
        });
        card.querySelector('.test-mark-btn')?.addEventListener('click', (e) => {
          activeTest.marked[qi] = !activeTest.marked[qi];
          e.currentTarget.textContent = activeTest.marked[qi] ? '⚑ Marked' : 'Mark Review';
          renderTestPalette();
        });
      }
      qBox.appendChild(card);
    });
  }

  function submitCustomTest() {
    if (testTimerId) { clearInterval(testTimerId); testTimerId = null; }
    if (!activeTest || activeTest.submitted) return;
    activeTest.submitted = true;

    const submitBtn = document.getElementById('btn-submit-custom-test');
    if (submitBtn) submitBtn.disabled = true;

    const result = scoreMiniTest({
      questions: activeTest.questions,
      answers: activeTest.answers,
      durationSeconds: activeTest.durationSeconds,
      secondsLeft: activeTest.secondsLeft
    });

    // Auto-Mistake Loop: automatically log every incorrectly answered question to Mistakes
    const { logged } = logMistakesFromTest({
      questions: activeTest.questions,
      answers: activeTest.answers,
      storage: localStorage,
      key: KEY_MISTAKES
    });

    try {
      const hist = loadJSON('lockedin_test_history', []);
      hist.push({
        acc: result.accuracy,
        score: result.score,
        maxMarks: result.maxMarks,
        date: new Date().toISOString().slice(0, 10)
      });
      saveJSON('lockedin_test_history', hist.slice(-20));
    } catch (e) {}

    renderTestQuestions();
    renderMistakeBook();

    const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));
    const scoreBox = document.getElementById('test-scorecard');
    if (scoreBox) {
      scoreBox.classList.remove('hidden');
      const breakdownHtml = result.subjectBreakdown.map((b) =>
        `<span class="chip-badge" style="font-size:0.72rem;">${esc(b.subject)}: ${b.score}/${b.maxMarks} (${b.correct}✓ ${b.incorrect}✕)</span>`
      ).join('');
      scoreBox.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:6px;">
          <div style="font-size:1rem; font-weight:700; color:#30d158;">Score: ${result.score} / ${result.maxMarks}</div>
          <span class="chip-badge" style="font-size:0.75rem;">Accuracy: ${result.accuracy}% · Time: ${formatDurationMMSS(result.timeTakenSeconds)}</span>
        </div>
        <div style="font-size:0.78rem; color:var(--text-secondary); margin-top:4px;">
          ✓ ${result.correct} Correct (+${result.correct * 4}) · ✕ ${result.incorrect} Wrong (-${result.incorrect}) · ○ ${result.unattempted} Skipped (0)
        </div>
        <div style="display:flex; gap:6px; flex-wrap:wrap; margin-top:6px;">${breakdownHtml}</div>
        ${logged.length ? `<div style="font-size:0.76rem; color:#fbbf24; margin-top:6px;">⚡ Auto-logged ${logged.length} wrong question(s) to Mistakes for Re-Drill.</div>` : ''}
        <div style="display:flex; gap:8px; margin-top:8px; flex-wrap:wrap;">
          ${logged.length ? '<button type="button" id="btn-goto-redrill" class="btn-timer btn-play" style="padding:5px 12px; font-size:0.76rem;">⚡ Re-Drill Mistakes</button>' : ''}
          <button type="button" id="btn-new-custom-test" class="mod-btn" style="padding:5px 10px; font-size:0.76rem;">↺ New Test</button>
        </div>
      `;
      document.getElementById('btn-goto-redrill')?.addEventListener('click', () => {
        document.querySelector('.hub-tab-btn[data-hubtab="mistakes"]')?.click();
        startMistakeRedrill();
      });
      document.getElementById('btn-new-custom-test')?.addEventListener('click', () => {
        activeTest = null;
        document.getElementById('test-runner-area')?.classList.add('hidden');
        document.getElementById('test-setup-area')?.classList.remove('hidden');
      });
    }

    if (logged.length) {
      toast(`⚡ ${logged.length} wrong answer(s) auto-logged to Mistakes!`);
    }
  }

  // ---- 4. Mistake Book & Re-Drill Loop ----
  let redrillSession = null;

  function renderRedrillCard() {
    const area = document.getElementById('mistake-redrill-area');
    if (!area) return;
    if (!redrillSession || !redrillSession.queue.length) {
      area.classList.add('hidden');
      area.innerHTML = '';
      redrillSession = null;
      return;
    }

    const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));
    const current = redrillSession.queue[redrillSession.index];
    if (!current) {
      area.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center;">
          <strong style="color:#30d158; font-size:0.9rem;">✓ Re-Drill Complete!</strong>
          <button type="button" id="btn-close-redrill" class="mod-btn" style="padding:4px 10px; font-size:0.74rem;">Close</button>
        </div>
        <p style="font-size:0.78rem; color:var(--text-secondary); margin:6px 0 0;">
          Mastered this session: ${redrillSession.masteredCount}. Answer any mistake correctly twice in a row to master it.
        </p>
      `;
      document.getElementById('btn-close-redrill')?.addEventListener('click', () => {
        redrillSession = null;
        area.classList.add('hidden');
      });
      return;
    }

    const hasMcq = Array.isArray(current.opts) && current.opts.length >= 2 && Number.isInteger(current.ans);
    const streakLabel = `${current.streak || 0}/2 to Master`;

    area.classList.remove('hidden');
    area.innerHTML = `
      <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; margin-bottom:6px; flex-wrap:wrap;">
        <span class="chip-badge" style="font-size:0.7rem;">Re-Drill ${redrillSession.index + 1}/${redrillSession.queue.length} · ${esc(current.subject || 'General')}</span>
        <div style="display:flex; gap:6px; align-items:center;">
          <span class="chip-badge" style="font-size:0.7rem; color:#818cf8;">Streak: ${streakLabel}</span>
          <button type="button" id="btn-close-redrill" class="mod-btn" style="padding:2px 8px; font-size:0.7rem;">✕</button>
        </div>
      </div>
      <div style="font-size:0.86rem; font-weight:600; margin-bottom:8px;">${esc(current.q)}</div>
      ${hasMcq ? `
        <div class="test-opts-grid">
          ${current.opts.map((opt, oi) => `<button type="button" class="mod-btn redrill-opt-btn" data-oi="${oi}" style="text-align:left; padding:6px 10px; font-size:0.78rem;">${String.fromCharCode(65 + oi)}. ${esc(opt)}</button>`).join('')}
        </div>
      ` : `
        <div id="redrill-selfcheck-answer" class="hidden" style="font-size:0.78rem; color:var(--accent); margin-bottom:8px;">💡 ${esc(current.explanation || current.trap)}</div>
        <div style="display:flex; gap:8px; flex-wrap:wrap;">
          <button type="button" id="btn-redrill-reveal" class="mod-btn" style="padding:5px 10px; font-size:0.76rem;">Show Fix</button>
          <button type="button" id="btn-redrill-gotit" class="btn-timer btn-play" style="padding:5px 10px; font-size:0.76rem;">✓ Got It</button>
          <button type="button" id="btn-redrill-missed" class="mod-btn" style="padding:5px 10px; font-size:0.76rem; color:var(--apple-red);">✕ Missed</button>
        </div>
      `}
      <div id="redrill-feedback" class="hidden" style="margin-top:8px; font-size:0.78rem;"></div>
    `;

    document.getElementById('btn-close-redrill')?.addEventListener('click', () => {
      redrillSession = null;
      area.classList.add('hidden');
    });

    const handleOutcome = (isCorrect) => {
      const all = loadJSON(KEY_MISTAKES, []);
      const res = recordRedrillAttempt({
        mistakes: all,
        mistakeId: current.id || current.q,
        isCorrect
      });
      saveJSON(KEY_MISTAKES, res.mistakes);
      if (res.justMastered) redrillSession.masteredCount += 1;
      renderMistakeBook();

      const fb = document.getElementById('redrill-feedback');
      if (fb) {
        fb.classList.remove('hidden');
        fb.innerHTML = isCorrect
          ? `<span style="color:#30d158; font-weight:600;">${res.justMastered ? '🎉 Mastered (2/2 in a row)!' : '✓ Correct! Streak 1/2 — one more to Master.'}</span> <div style="color:var(--text-secondary); margin-top:4px;">${esc(current.explanation || current.trap)}</div>`
          : `<span style="color:#f87171; font-weight:600;">✕ Missed — streak reset to 0.</span> <div style="color:var(--text-secondary); margin-top:4px;">💡 ${esc(current.explanation || current.trap)}</div>`;
      }
      setTimeout(() => {
        if (!redrillSession) return;
        redrillSession.index += 1;
        renderRedrillCard();
      }, 1250);
    };

    if (hasMcq) {
      area.querySelectorAll('.redrill-opt-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
          const oi = parseInt(btn.getAttribute('data-oi'), 10);
          const isCorrect = oi === current.ans;
          area.querySelectorAll('.redrill-opt-btn').forEach((b) => { b.disabled = true; });
          btn.classList.add(isCorrect ? 'correct-opt' : 'wrong-opt');
          handleOutcome(isCorrect);
        });
      });
    } else {
      document.getElementById('btn-redrill-reveal')?.addEventListener('click', () => {
        document.getElementById('redrill-selfcheck-answer')?.classList.remove('hidden');
      });
      document.getElementById('btn-redrill-gotit')?.addEventListener('click', () => handleOutcome(true));
      document.getElementById('btn-redrill-missed')?.addEventListener('click', () => handleOutcome(false));
    }
  }

  function startMistakeRedrill() {
    const items = loadJSON(KEY_MISTAKES, []);
    const active = getActiveMistakesForRedrill(items);
    if (!active.length) {
      toast('✓ All mistakes are mastered! Take a Mini-Test or log a trap to drill.');
      return;
    }
    redrillSession = {
      queue: [...active].sort(() => Math.random() - 0.5),
      index: 0,
      masteredCount: 0
    };
    renderRedrillCard();
  }

  function renderMistakeBook() {
    const listEl = document.getElementById('mistake-book-list');
    const statsPill = document.getElementById('mistakes-stats-pill');
    const redrillBtn = document.getElementById('btn-redrill-mistakes');
    const items = loadJSON(KEY_MISTAKES, []);
    const activeCount = items.filter((m) => !m.mastered).length;
    const masteredCount = items.length - activeCount;

    if (statsPill) statsPill.textContent = `${activeCount} Active · ${masteredCount} Mastered`;
    if (redrillBtn) redrillBtn.disabled = activeCount === 0;

    if (!listEl) return;
    if (!items.length) {
      listEl.innerHTML = `<div class="empty-state"><div class="empty-state-art">${window.iconSvg ? window.iconSvg('book-open', 'li-icon-lg') : ''}</div><p>No mistakes yet. Wrong answers from Timed Mini-Tests appear here automatically!</p></div>`;
      return;
    }
    listEl.innerHTML = '';
    items.forEach((m, idx) => {
      const card = document.createElement('div');
      card.className = 'syllabus-chapter-card';
      card.style.opacity = m.mastered ? '0.62' : '1';
      const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));
      const missCount = Number(m.missCount) || 1;
      const streak = Number(m.streak) || 0;
      const lastDate = (m.lastMissedAt || m.date || '').slice(0, 10);
      card.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; margin-bottom:4px; flex-wrap:wrap;">
          <div style="display:flex; gap:6px; align-items:center; flex-wrap:wrap;">
            <span class="chip-badge" style="font-size:0.7rem;">${esc(m.subject || 'General')} · ${esc(m.chapter || m.topic || 'Trap')}</span>
            <span class="chip-badge" style="font-size:0.68rem; color:#f87171;">Missed ×${missCount}</span>
            <span class="chip-badge" style="font-size:0.68rem; color:${m.mastered ? '#30d158' : '#818cf8'};">${m.mastered ? '✓ Mastered' : `Streak ${streak}/2`}</span>
          </div>
          <div style="display:flex; gap:6px;">
            <button type="button" class="mod-btn mk-toggle" style="font-size:0.7rem; padding:2px 7px;">${m.mastered ? '✓ Mastered' : 'Mark Done'}</button>
            <button type="button" class="mod-btn mk-del" style="font-size:0.7rem; padding:2px 7px; color:var(--apple-red);">✕</button>
          </div>
        </div>
        <div style="font-size:0.82rem; font-weight:600; margin-bottom:4px;">${esc(m.q)}</div>
        ${m.userAnswer ? `<div style="font-size:0.74rem; color:#fca5a5;">Your Answer: ${esc(m.userAnswer)} · Correct: ${esc(m.correctAnswer || '')}</div>` : ''}
        <div style="font-size:0.76rem; color:var(--accent); margin-top:2px;">💡 ${esc(m.explanation || m.trap)}${lastDate ? ` <span style="color:var(--text-muted);">(${esc(lastDate)})</span>` : ''}</div>
      `;
      card.querySelector('.mk-toggle').addEventListener('click', () => {
        items[idx].mastered = !items[idx].mastered;
        if (items[idx].mastered) items[idx].streak = 2;
        else items[idx].streak = 0;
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
    const p = loadJSON(KEY_PROFILE, { grade: 'Higher / Uni', exam: 'General Study', stream: 'General' });
    const cfg = loadJSON('lockedin_exam_target', { dailyGoalMins: 120 });
    const goal = Math.max(60, parseInt(cfg.dailyGoalMins, 10) || 120);
    const block1 = Math.round(goal * 0.45);
    const block2 = Math.round(goal * 0.35);
    const block3 = Math.max(15, goal - block1 - block2);

    const plan = [
      { slot: 'Block 1 · Deep Concept', task: `${p.exam || 'Core'} Concepts & Starred Topics`, mins: block1 },
      { slot: 'Block 2 · Active Practice', task: `Practice Questions + 1 Custom Timed Test`, mins: block2 },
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

      // Onboarding Option Chips (Category, Class/Level, Track, Goal)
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

          if (group === 'category') {
            obStep = 3;
            renderOnboardingStep();
          } else if (group === 'grade') {
            obStep = 4;
            renderOnboardingStep();
          } else if (group === 'stream') {
            obStep = 5;
            renderOnboardingStep();
          }
        });
      });

      document.getElementById('ob-back-btn')?.addEventListener('click', () => {
        if (obStep > 1) { obStep--; renderOnboardingStep(); }
      });

      function applyCurriculumPreset(rawLabel, announce = true) {
        const preset = matchCurriculumPreset(rawLabel);
        if (!preset) {
          if (announce) toast('⚠️ Try "Class 11 JEE", "Class 12 JEE", "NEET UG", "SAT", or "CS / Coding".');
          return false;
        }
        const cur = loadJSON(KEY_PROFILE, { ...obDraft, subjects: [...preset.subjects], isCustom: true });
        cur.subjects = [...preset.subjects];
        cur.exam = preset.label;
        cur.isCustom = true;
        profile = cur;
        saveJSON(KEY_PROFILE, cur);
        applyProfileToApp(cur);

        const syl = loadJSON('lockedin_syllabus_progress', {});
        Object.entries(preset.chapters).forEach(([subj, chaps]) => {
          const k = `custom::${subj}`;
          const existing = Array.isArray(syl[k]) ? syl[k] : [];
          syl[k] = Array.from(new Set([...existing, ...chaps]));
        });
        saveJSON('lockedin_syllabus_progress', syl);

        const existingPyqs = loadJSON(KEY_LIVE_PYQS, []);
        const seen = new Set(existingPyqs.map((q) => q.q));
        const mergedPyqs = [...existingPyqs];
        preset.questions.forEach((q) => {
          if (!seen.has(q.q)) {
            seen.add(q.q);
            mergedPyqs.unshift(q);
          }
        });
        livePyqs = mergedPyqs;
        saveJSON(KEY_LIVE_PYQS, mergedPyqs);

        renderSettingsSubjects();
        window.StudySuite?.syncCustomSubjects?.();
        syncTopicChapterOptions();
        renderTopicWeightagePanel();
        renderLivePyqs();
        const presetInp = document.getElementById('input-academic-preset');
        if (presetInp) presetInp.value = preset.label;
        if (announce) toast(`⚡ Loaded ${preset.label} syllabus, topics & practice questions!`);
        return true;
      }

      document.getElementById('btn-apply-academic-preset')?.addEventListener('click', () => {
        const val = document.getElementById('input-academic-preset')?.value || '';
        applyCurriculumPreset(val, true);
      });
      document.getElementById('input-academic-preset')?.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') {
          e.preventDefault();
          applyCurriculumPreset(e.target.value, true);
        }
      });

      document.getElementById('ob-finish-btn')?.addEventListener('click', () => {
        let finalExam = obDraft.exam || 'General Study';
        let customExam = null;
        let subjects = [...DEFAULT_SUBJECTS];
        const rawSubs = (document.getElementById('ob-custom-subjects-input')?.value || '')
          .split(',').map((s) => s.trim()).filter(Boolean).slice(0, 8);
        if (rawSubs.length) subjects = rawSubs;

        if (finalExam === 'Other') {
          customExam = (document.getElementById('ob-custom-exam-input')?.value || '').trim().slice(0, 32) || 'Custom Goal';
          finalExam = customExam;
        }
        profile = { ...obDraft, exam: finalExam, customExam, subjects, isCustom: true, updatedAt: Date.now() };
        saveJSON(KEY_PROFILE, profile);
        applyProfileToApp(profile);
        if (!rawSubs.length) {
          applyCurriculumPreset(`${profile.grade || ''} ${finalExam}`, false);
        } else {
          renderSettingsSubjects();
          if (window.StudySuite && window.StudySuite.syncCustomSubjects) {
            window.StudySuite.syncCustomSubjects();
          }
          syncTopicChapterOptions();
        }
        document.getElementById('onboarding-modal')?.classList.add('hidden');
        toast(`🚀 Personalized for ${profile.category || profile.grade} · ${profile.exam}!`);
      });

      // Settings -> Study Profile User-Defined Subjects Manager
      function renderSettingsSubjects() {
        const box = document.getElementById('settings-subjects-chips');
        if (!box) return;
        const p = loadJSON(KEY_PROFILE, null);
        const list = (p && Array.isArray(p.subjects)) ? p.subjects : [...DEFAULT_SUBJECTS];
        const esc = (str) => (window.escapeHtml ? window.escapeHtml(str) : String(str || ''));
        if (!list.length) {
          box.innerHTML = '<small style="color:var(--text-muted);">No subjects yet — add one below.</small>';
          return;
        }
        box.innerHTML = list.map((s) => `
          <span class="chip-badge" style="display:inline-flex; align-items:center; gap:6px; padding:4px 8px;">
            ${esc(s)}
            <button type="button" class="settings-del-subj" data-subj="${esc(s)}" aria-label="Remove ${esc(s)}" style="background:none; border:none; color:inherit; cursor:pointer; padding:0; font-size:0.8rem;">&times;</button>
          </span>
        `).join('');
        box.querySelectorAll('.settings-del-subj').forEach((btn) => {
          btn.addEventListener('click', () => {
            const target = btn.getAttribute('data-subj');
            const cur = loadJSON(KEY_PROFILE, { ...obDraft, subjects: [...DEFAULT_SUBJECTS], isCustom: true });
            cur.subjects = (Array.isArray(cur.subjects) ? cur.subjects : [...DEFAULT_SUBJECTS]).filter((x) => x !== target);
            cur.isCustom = true;
            profile = cur;
            saveJSON(KEY_PROFILE, cur);
            renderSettingsSubjects();
            window.StudySuite?.syncCustomSubjects?.();
            syncTopicChapterOptions();
          });
        });
      }
      renderSettingsSubjects();

      const addSettingsSubjBtn = document.getElementById('btn-settings-add-subject');
      const settingsSubjInp = document.getElementById('settings-subject-input');
      const handleAddSettingsSubj = () => {
        const val = (settingsSubjInp?.value || '').trim().slice(0, 32);
        if (!val) return;
        const cur = loadJSON(KEY_PROFILE, { ...obDraft, subjects: [...DEFAULT_SUBJECTS], isCustom: true });
        if (!Array.isArray(cur.subjects)) cur.subjects = [...DEFAULT_SUBJECTS];
        if (!cur.subjects.includes(val) && cur.subjects.length < 12) {
          cur.subjects.push(val);
        }
        cur.isCustom = true;
        profile = cur;
        saveJSON(KEY_PROFILE, cur);
        if (settingsSubjInp) settingsSubjInp.value = '';
        renderSettingsSubjects();
        window.StudySuite?.syncCustomSubjects?.();
        syncTopicChapterOptions();
        toast(`✓ Added subject "${val}"`);
      };
      addSettingsSubjBtn?.addEventListener('click', handleAddSettingsSubj);
      settingsSubjInp?.addEventListener('keydown', (e) => { if (e.key === 'Enter') { e.preventDefault(); handleAddSettingsSubj(); } });

      // Study Hub Sub-Tabs inside #syllabus-modal
      document.querySelectorAll('.hub-tab-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
          document.querySelectorAll('.hub-tab-btn').forEach((b) => b.classList.remove('active'));
          btn.classList.add('active');
          const tab = btn.getAttribute('data-hubtab');
          document.querySelectorAll('.hub-tab-pane').forEach((p) => p.classList.toggle('hidden', p.id !== `hub-pane-${tab}`));
          if (tab === 'topics') renderTopicWeightagePanel();
          if (tab === 'test') syncTestChapterOptions();
          if (tab === 'mistakes') renderMistakeBook();
          if (tab === 'timetable') renderTimetable();
        });
      });

      document.getElementById('topic-chapter-select')?.addEventListener('change', renderTopicWeightagePanel);
      document.getElementById('test-subject-select')?.addEventListener('change', syncTestChapterOptions);
      syncTestChapterOptions();
      document.getElementById('btn-start-custom-test')?.addEventListener('click', startCustomTest);
      document.getElementById('btn-submit-custom-test')?.addEventListener('click', submitCustomTest);
      document.getElementById('btn-redrill-mistakes')?.addEventListener('click', startMistakeRedrill);

      document.getElementById('btn-add-mistake')?.addEventListener('click', () => {
        const q = (document.getElementById('mistake-q-input')?.value || '').trim();
        const trap = (document.getElementById('mistake-trap-input')?.value || '').trim();
        const subj = document.getElementById('mistake-subj-input')?.value || 'General';
        if (!q || !trap) { toast('⚠️ Enter both question/concept and trap/fix.'); return; }
        const list = loadJSON(KEY_MISTAKES, []);
        list.unshift({
          id: `manual-${Date.now()}`,
          subject: subj,
          chapter: 'Manual Log',
          topic: 'Manual Log',
          q,
          explanation: trap,
          trap,
          missCount: 1,
          streak: 0,
          mastered: false,
          lastMissedAt: new Date().toISOString(),
          date: new Date().toISOString().slice(0, 10)
        });
        saveJSON(KEY_MISTAKES, list.slice(0, 150));
        document.getElementById('mistake-q-input').value = '';
        document.getElementById('mistake-trap-input').value = '';
        renderMistakeBook();
      });

      document.getElementById('btn-generate-timetable')?.addEventListener('click', generateTimetable);

      // ---- 6. Live Practice Questions Bank (Firestore + Gemini 3.8 Flash Importer) ----
      const KEY_LIVE_PYQS = 'lockedin_live_pyq_cache';
      let livePyqs = loadJSON(KEY_LIVE_PYQS, []);

      function renderLivePyqs() {
        const listEl = document.getElementById('live-pyq-list');
        if (!listEl) return;
        const chapter = document.getElementById('topic-chapter-select')?.value || '';
        const filtered = livePyqs.filter((p) => !chapter || !p.chapter || p.chapter === chapter);
        const items = filtered.length ? filtered : livePyqs;

        if (!items.length) {
          listEl.innerHTML = '<div class="empty-state">No practice questions yet for this topic. Click "🔄 Sync" or "+ Add / Import Question" to create your own!</div>';
          return;
        }
        listEl.innerHTML = '';
        items.slice(0, 15).forEach((item) => {
          const card = document.createElement('div');
          card.className = 'syllabus-chapter-card';
          const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));
          card.innerHTML = `
            <div style="display:flex; justify-content:space-between; align-items:center; gap:6px; margin-bottom:4px;">
              <span class="chip-badge" style="font-size:0.68rem;">${esc(item.exam || 'Practice')} · ${esc(item.chapter || 'General')}</span>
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

        // Preserve any local user questions
        livePyqs.forEach(pushUnique);

        // Auto-fetch community/Firestore Practice Questions
        if (window.FirebaseSync && window.FirebaseSync.db) {
          try {
            const snap = await window.FirebaseSync.db.collection('pyq_bank').orderBy('createdAt', 'desc').limit(30).get();
            snap.forEach((doc) => pushUnique({ id: doc.id, ...doc.data() }));
          } catch (e) {
            // 4.2.1: stale/unpublished Firestore rules must not spam the console.
            // Keep local questions working and only surface real sync errors.
            const msg = `${String(e?.code || '')} ${String(e?.message || '')}`;
            const denied = /permission[-_ ]?denied|insufficient permissions/i.test(msg);
            if (denied) {
              window.RoomHealth?.recordError('room-sync', e);
            } else {
              console.warn('[PracticeBank] Firestore sync warning:', e);
            }
          }
        }

        if (merged.length) {
          livePyqs = merged;
          saveJSON(KEY_LIVE_PYQS, livePyqs);
        }
        renderLivePyqs();
        if (!silent) toast(`🌐 Synced ${livePyqs.length} practice question(s)!`);
      }

      document.getElementById('btn-refresh-live-pyqs')?.addEventListener('click', () => syncLivePyqs(false));
      document.getElementById('topic-chapter-select')?.addEventListener('change', renderLivePyqs);
      document.getElementById('btn-toggle-pyq-importer')?.addEventListener('click', () => {
        document.getElementById('pyq-importer-box')?.classList.toggle('hidden');
      });

      document.getElementById('btn-parse-pyq-gemini')?.addEventListener('click', async () => {
        const raw = (document.getElementById('pyq-raw-import-input')?.value || '').trim();
        const exam = (document.getElementById('pyq-import-exam')?.value || 'Practice Set').trim().slice(0, 32);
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
            const prompt = `Extract this study question (any subject) into ONLY valid JSON object with keys: "q" (string), "opts" (array of 4 strings), "ans" (integer 0-3), "trap" (short 1-line explanation). No markdown fences.\n\n${raw}`;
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
          toast('⚠️ Invalid format (needs question + 4 options).');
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
            toast('🌐 Published to Live Practice Questions for all users!');
          } catch (e) {
            toast('💾 Saved locally (sign in with Google to publish globally).');
          }
        } else {
          toast('💾 Saved to Practice Questions!');
        }
        document.getElementById('pyq-raw-import-input').value = '';
      });

      document.getElementById('btn-save-manual-pq')?.addEventListener('click', () => {
        const q = (document.getElementById('pq-manual-q')?.value || '').trim().slice(0, 950);
        const o0 = (document.getElementById('pq-manual-a')?.value || '').trim().slice(0, 180);
        const o1 = (document.getElementById('pq-manual-b')?.value || '').trim().slice(0, 180);
        const o2 = (document.getElementById('pq-manual-c')?.value || '').trim().slice(0, 180);
        const o3 = (document.getElementById('pq-manual-d')?.value || '').trim().slice(0, 180);
        const ans = Math.max(0, Math.min(3, parseInt(document.getElementById('pq-manual-ans')?.value || '0', 10) || 0));
        const trap = (document.getElementById('pq-manual-note')?.value || '').trim().slice(0, 240);
        if (!q || !o0 || !o1 || !o2 || !o3) {
          toast('⚠️ Enter the question and all 4 options.');
          return;
        }
        const chapter = document.getElementById('topic-chapter-select')?.value || 'General Practice';
        const exam = (document.getElementById('pyq-import-exam')?.value || 'Custom Set').trim().slice(0, 32);
        livePyqs.unshift({ exam, chapter, q, opts: [o0, o1, o2, o3], ans, trap });
        saveJSON(KEY_LIVE_PYQS, livePyqs);
        renderLivePyqs();
        ['pq-manual-q', 'pq-manual-a', 'pq-manual-b', 'pq-manual-c', 'pq-manual-d', 'pq-manual-note'].forEach((id) => {
          const el = document.getElementById(id);
          if (el) el.value = '';
        });
        toast('💾 Saved custom practice question!');
      });

      renderTopicWeightagePanel();
      syncLivePyqs(true);
      renderMistakeBook();
      renderTimetable();

      // ---- 7. Command Palette (Ctrl+K / ⌘K) & Zen Focus Mode ----
      const CMD_ITEMS = [
        { label: '📚 Open Study Hub & Syllabus', hint: 'Hub', run: () => document.getElementById('btn-open-syllabus')?.click() },
        { label: '📊 Browse Practice Questions', hint: 'Practice', run: () => { document.getElementById('btn-open-syllabus')?.click(); document.querySelector('.hub-tab-btn[data-hubtab="topics"]')?.click(); } },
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
  const runHubInit = () => {
    try { StudyHub.init(); } catch (err) {
      console.error('[ErrorBoundary] StudyHub.init failed:', err);
      window.showToast?.('This feature is temporarily unavailable', 3000);
    }
  };
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', runHubInit);
  } else {
    runHubInit();
  }
})();
