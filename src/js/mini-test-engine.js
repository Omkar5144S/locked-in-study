/**
 * mini-test-engine.js
 * Pure Phase 8 engine for Timed JEE Mini-Tests (+4 / -1 / 0) and Auto-Mistake Loop.
 * Zero DOM dependencies so it can be unit-tested directly in Node.
 */

export const KEY_MISTAKES = 'lockedin_mistake_book';

export const CLASS11_JEE_QUESTION_BANK = [
  // ---- PHYSICS ----
  {
    id: 'jee11-phy-ud-1',
    subject: 'Physics',
    chapter: 'Units & Dimensions',
    q: 'What are the dimensions of Planck’s constant (h)?',
    opts: ['[M L² T⁻¹]', '[M L² T⁻²]', '[M L T⁻¹]', '[M L² T⁻³]'],
    ans: 0,
    explanation: 'E = hν ⇒ [h] = [E]/[ν] = [M L² T⁻²]/[T⁻¹] = [M L² T⁻¹] (same as angular momentum).'
  },
  {
    id: 'jee11-phy-ud-2',
    subject: 'Physics',
    chapter: 'Units & Dimensions',
    q: 'If percentage errors in mass, length, and time are 1%, 2%, and 3% respectively, what is the maximum percentage error in energy E = (1/2)mv²?',
    opts: ['6%', '9%', '11%', '14%'],
    ans: 2,
    explanation: 'v = L/T ⇒ E ∝ M L² T⁻². Max % error = 1% + 2(2%) + 2(3%) = 11%.'
  },
  {
    id: 'jee11-phy-kin-1',
    subject: 'Physics',
    chapter: 'Kinematics',
    q: 'A projectile is fired at 45° with speed u. What is its speed at the highest point?',
    opts: ['u', 'u / √2', 'u / 2', '0'],
    ans: 1,
    explanation: 'At the peak, vertical velocity is 0; horizontal component u cos(45°) = u/√2 remains.'
  },
  {
    id: 'jee11-phy-kin-2',
    subject: 'Physics',
    chapter: 'Kinematics',
    q: 'A particle starts from rest with uniform acceleration a. What is the ratio of distances covered in the 1st, 2nd, and 3rd seconds?',
    opts: ['1 : 2 : 3', '1 : 4 : 9', '1 : 3 : 5', '1 : 1 : 1'],
    ans: 2,
    explanation: 'Distance in nth second s_n = u + (a/2)(2n - 1). With u = 0, s_1 : s_2 : s_3 = 1 : 3 : 5.'
  },
  {
    id: 'jee11-phy-kin-3',
    subject: 'Physics',
    chapter: 'Kinematics',
    q: 'For two angles of projection θ and (90° - θ) with the same speed u, the horizontal ranges are:',
    opts: ['In ratio 1 : 2', 'Equal', 'In ratio tan θ : 1', 'In ratio sin θ : cos θ'],
    ans: 1,
    explanation: 'R = u² sin(2θ)/g, and sin(2(90° - θ)) = sin(180° - 2θ) = sin(2θ), so ranges are equal.'
  },
  {
    id: 'jee11-phy-lom-1',
    subject: 'Physics',
    chapter: 'Laws of Motion',
    q: 'A block of mass m rests on a rough horizontal surface with coefficient of static friction μ_s. The minimum horizontal force required to just move it is:',
    opts: ['μ_s m g', 'm g / μ_s', 'μ_s m g / 2', 'm g √(1 + μ_s²)'],
    ans: 0,
    explanation: 'Maximum static friction is f_max = μ_s N = μ_s m g.'
  },
  {
    id: 'jee11-phy-lom-2',
    subject: 'Physics',
    chapter: 'Laws of Motion',
    q: 'Two masses m₁ = 2 kg and m₂ = 4 kg are connected by a light string over a frictionless pulley (Atwood machine). What is the acceleration (g = 10 m/s²)?',
    opts: ['10/3 m/s²', '5 m/s²', '20/3 m/s²', '2.5 m/s²'],
    ans: 0,
    explanation: 'a = (m₂ - m₁)g / (m₁ + m₂) = (4 - 2)×10 / 6 = 20/6 = 10/3 m/s².'
  },
  {
    id: 'jee11-phy-wep-1',
    subject: 'Physics',
    chapter: 'Work, Energy & Power',
    q: 'If the kinetic energy of a body increases by 300%, its linear momentum increases by:',
    opts: ['100%', '150%', '200%', '300%'],
    ans: 0,
    explanation: 'K_f = 4 K_i ⇒ p_f = √(2m K_f) = 2 p_i, which is a 100% increase.'
  },
  {
    id: 'jee11-phy-wep-2',
    subject: 'Physics',
    chapter: 'Work, Energy & Power',
    q: 'A spring of stiffness k is stretched by x from its natural length. The work done by the spring force is:',
    opts: ['+½ k x²', '-½ k x²', '+k x²', '-k x²'],
    ans: 1,
    explanation: 'Spring force is restoring (opposite to displacement), so W_spring = -½ k x².'
  },
  {
    id: 'jee11-phy-rot-1',
    subject: 'Physics',
    chapter: 'Rotational Motion',
    q: 'For a body in pure rolling on a horizontal surface with center speed v, what is the speed of the topmost point?',
    opts: ['0', 'v', '√2 v', '2v'],
    ans: 3,
    explanation: 'Topmost point has v_cm + ωR = v + v = 2v.'
  },
  {
    id: 'jee11-phy-rot-2',
    subject: 'Physics',
    chapter: 'Rotational Motion',
    q: 'A solid sphere, a solid cylinder, and a ring of same mass and radius roll down an incline without slipping. Which reaches the bottom first?',
    opts: ['Ring', 'Solid cylinder', 'Solid sphere', 'All reach together'],
    ans: 2,
    explanation: 'Acceleration a = g sinθ / (1 + I/(mR²)). Solid sphere has smallest I/(mR²) = 2/5, hence largest acceleration.'
  },
  {
    id: 'jee11-phy-rot-3',
    subject: 'Physics',
    chapter: 'Rotational Motion',
    q: 'What is the moment of inertia of a thin uniform rod of mass M and length L about an axis through its center perpendicular to its length?',
    opts: ['ML² / 3', 'ML² / 12', 'ML² / 6', 'ML² / 2'],
    ans: 1,
    explanation: 'For a uniform rod about its center perpendicular to length, I = ML²/12.'
  },

  // ---- CHEMISTRY ----
  {
    id: 'jee11-chem-mole-1',
    subject: 'Chemistry',
    chapter: 'Mole Concept',
    q: 'How many moles of H₂O are produced when 2 moles of H₂ react completely with 2 moles of O₂?',
    opts: ['1 mole', '2 moles', '3 moles', '4 moles'],
    ans: 1,
    explanation: '2H₂ + O₂ → 2H₂O. H₂ is the limiting reagent (2 mol H₂ consumes 1 mol O₂) ⇒ 2 mol H₂O.'
  },
  {
    id: 'jee11-chem-mole-2',
    subject: 'Chemistry',
    chapter: 'Mole Concept',
    q: 'What is the molarity of pure water (density = 1 g/mL, molar mass = 18 g/mol)?',
    opts: ['18 M', '55.5 M', '1.0 M', '36.0 M'],
    ans: 1,
    explanation: '1000 g of water in 1 L ⇒ 1000 / 18 ≈ 55.55 M.'
  },
  {
    id: 'jee11-chem-atom-1',
    subject: 'Chemistry',
    chapter: 'Atomic Structure',
    q: 'Which quantum number determines the shape of an atomic orbital?',
    opts: ['Principal (n)', 'Azimuthal (l)', 'Magnetic (m)', 'Spin (s)'],
    ans: 1,
    explanation: 'Azimuthal quantum number l gives orbital shape (s, p, d, f).'
  },
  {
    id: 'jee11-chem-atom-2',
    subject: 'Chemistry',
    chapter: 'Atomic Structure',
    q: 'The total number of radial nodes in a 4p orbital is:',
    opts: ['1', '2', '3', '4'],
    ans: 1,
    explanation: 'Radial nodes = n - l - 1 = 4 - 1 - 1 = 2.'
  },
  {
    id: 'jee11-chem-bond-1',
    subject: 'Chemistry',
    chapter: 'Chemical Bonding',
    q: 'What is the hybridization of the central carbon in ethyne (C₂H₂)?',
    opts: ['sp³', 'sp²', 'sp', 'dsp²'],
    ans: 2,
    explanation: '2 sigma bonds + 0 lone pairs ⇒ sp hybridized (linear, 180°).'
  },
  {
    id: 'jee11-chem-bond-2',
    subject: 'Chemistry',
    chapter: 'Chemical Bonding',
    q: 'According to Molecular Orbital Theory, which of the following species is paramagnetic?',
    opts: ['N₂', 'O₂', 'CO', 'F₂'],
    ans: 1,
    explanation: 'O₂ has 2 unpaired electrons in its degenerate π*2p antibonding orbitals, making it paramagnetic.'
  },
  {
    id: 'jee11-chem-thermo-1',
    subject: 'Chemistry',
    chapter: 'Thermodynamics',
    q: 'For an isothermal reversible expansion of n moles of an ideal gas from V₁ to V₂, ΔU equals:',
    opts: ['nRT ln(V₂/V₁)', '-nRT ln(V₂/V₁)', '0', 'nCvΔT + PΔV'],
    ans: 2,
    explanation: 'For an ideal gas, internal energy U depends only on temperature. Isothermal ⇒ ΔT = 0 ⇒ ΔU = 0.'
  },
  {
    id: 'jee11-chem-thermo-2',
    subject: 'Chemistry',
    chapter: 'Thermodynamics',
    q: 'A reaction is spontaneous at all temperatures when:',
    opts: ['ΔH > 0, ΔS > 0', 'ΔH < 0, ΔS < 0', 'ΔH < 0, ΔS > 0', 'ΔH > 0, ΔS < 0'],
    ans: 2,
    explanation: 'ΔG = ΔH - TΔS. When ΔH < 0 and ΔS > 0, ΔG is negative at every temperature.'
  },
  {
    id: 'jee11-chem-ionic-1',
    subject: 'Chemistry',
    chapter: 'Ionic Equilibrium',
    q: 'What is the pH of a 10⁻⁸ M aqueous HCl solution at 25°C?',
    opts: ['8.0', '7.0', '6.98', '6.0'],
    ans: 2,
    explanation: 'Water auto-ionization contributes ~10⁻⁷ M H⁺; total [H⁺] ≈ 1.05 × 10⁻⁷ M ⇒ pH ≈ 6.98 (just below 7).'
  },
  {
    id: 'jee11-chem-ionic-2',
    subject: 'Chemistry',
    chapter: 'Ionic Equilibrium',
    q: 'Which of the following is the conjugate base of HSO₄⁻?',
    opts: ['H₂SO₄', 'SO₄²⁻', 'H₃O⁺', 'OH⁻'],
    ans: 1,
    explanation: 'Removing one proton (H⁺) from HSO₄⁻ gives its conjugate base SO₄²⁻.'
  },

  // ---- MATHEMATICS ----
  {
    id: 'jee11-math-trig-1',
    subject: 'Mathematics',
    chapter: 'Trigonometry',
    q: 'What is the value of sin(15°) × cos(15°)?',
    opts: ['1/2', '1/4', '√3 / 4', '√3 / 2'],
    ans: 1,
    explanation: 'sin θ cos θ = ½ sin(2θ) ⇒ ½ sin(30°) = ½ × ½ = 1/4.'
  },
  {
    id: 'jee11-math-trig-2',
    subject: 'Mathematics',
    chapter: 'Trigonometry',
    q: 'The maximum value of 3 sin x + 4 cos x for real x is:',
    opts: ['3', '4', '5', '7'],
    ans: 2,
    explanation: 'Max value of a sin x + b cos x is √(a² + b²) = √(3² + 4²) = 5.'
  },
  {
    id: 'jee11-math-quad-1',
    subject: 'Mathematics',
    chapter: 'Quadratic Equations',
    q: 'If α, β are roots of x² - 5x + 6 = 0, what is α² + β²?',
    opts: ['13', '19', '25', '31'],
    ans: 0,
    explanation: '(α + β)² - 2αβ = 25 - 12 = 13.'
  },
  {
    id: 'jee11-math-quad-2',
    subject: 'Mathematics',
    chapter: 'Quadratic Equations',
    q: 'For what values of k does x² - 4x + k = 0 have real and distinct roots?',
    opts: ['k < 4', 'k > 4', 'k ≤ 4', 'k = 4'],
    ans: 0,
    explanation: 'Discriminant D = b² - 4ac = 16 - 4k > 0 ⇒ k < 4.'
  },
  {
    id: 'jee11-math-quad-3',
    subject: 'Mathematics',
    chapter: 'Quadratic Equations',
    q: 'If one root of x² + px + 12 = 0 is 4 while x² + px + q = 0 has equal roots, find q:',
    opts: ['49/4', '12', '4', '49/2'],
    ans: 0,
    explanation: '4² + 4p + 12 = 0 ⇒ p = -7. Equal roots ⇒ p² - 4q = 0 ⇒ q = 49/4.'
  },
  {
    id: 'jee11-math-comp-1',
    subject: 'Mathematics',
    chapter: 'Complex Numbers',
    q: 'What is the modulus of z = (3 + 4i) / (1 - i)?',
    opts: ['5 / √2', '5', '√2 / 5', '5√2'],
    ans: 0,
    explanation: '|z₁ / z₂| = |z₁| / |z₂| = √(3² + 4²) / √(1² + 1²) = 5 / √2.'
  },
  {
    id: 'jee11-math-comp-2',
    subject: 'Mathematics',
    chapter: 'Complex Numbers',
    q: 'If ω is a non-real cube root of unity, then 1 + ω + ω² equals:',
    opts: ['1', '-1', '0', '3'],
    ans: 2,
    explanation: 'Sum of all cube roots of unity is 1 + ω + ω² = 0.'
  },
  {
    id: 'jee11-math-seq-1',
    subject: 'Mathematics',
    chapter: 'Sequences & Series',
    q: 'The sum of an infinite GP with first term a = 4 and common ratio r = 1/2 is:',
    opts: ['4', '6', '8', '16'],
    ans: 2,
    explanation: 'S_∞ = a / (1 - r) = 4 / (1 - 0.5) = 8.'
  },
  {
    id: 'jee11-math-seq-2',
    subject: 'Mathematics',
    chapter: 'Sequences & Series',
    q: 'If the 3rd term of an AP is 7 and the 7th term is 15, what is the 10th term?',
    opts: ['19', '21', '23', '25'],
    ans: 1,
    explanation: '4d = 15 - 7 = 8 ⇒ d = 2. a = 7 - 2(2) = 3 ⇒ a₁₀ = 3 + 9(2) = 21.'
  },
  {
    id: 'jee11-math-seq-3',
    subject: 'Mathematics',
    chapter: 'Sequences & Series',
    q: 'For positive real numbers a and b, the relation between Arithmetic Mean (AM) and Geometric Mean (GM) is:',
    opts: ['AM < GM', 'AM ≥ GM', 'AM = GM always', 'AM ≤ GM'],
    ans: 1,
    explanation: '(a + b)/2 - √(ab) = (√a - √b)² / 2 ≥ 0 ⇒ AM ≥ GM.'
  }
];

function normalizeText(str) {
  return String(str || '').trim().toLowerCase().replace(/\s+/g, ' ');
}

function normalizeQuestion(item, index = 0) {
  const subject = String(item.subject || item.subj || inferSubjectFromChapter(item.chapter) || 'General').trim();
  const chapter = String(item.chapter || item.topic || 'General').trim();
  const q = String(item.q || '').trim();
  const opts = Array.isArray(item.opts) ? item.opts.map((o) => String(o)) : [];
  const ans = Number.isInteger(item.ans) ? item.ans : parseInt(item.ans, 10) || 0;
  const explanation = String(item.explanation || item.trap || '').trim() ||
    (opts[ans] ? `Correct answer: ${opts[ans]}` : 'Review concept in Formula Vault.');
  const id = item.id || `q-${subject.toLowerCase().replace(/[^a-z0-9]+/g, '')}-${normalizeText(q).slice(0, 24).replace(/[^a-z0-9]+/g, '-')}-${index}`;
  return {
    id,
    subject,
    chapter,
    q,
    opts,
    ans,
    explanation,
    trap: explanation
  };
}

function inferSubjectFromChapter(chapter) {
  const c = String(chapter || '').toLowerCase();
  if (!c) return '';
  if (['physics', 'chemistry', 'mathematics'].includes(c)) {
    return c.charAt(0).toUpperCase() + c.slice(1);
  }
  const match = CLASS11_JEE_QUESTION_BANK.find((q) => q.chapter.toLowerCase() === c);
  return match ? match.subject : '';
}

/**
 * Return unique sorted chapter names for the given subject (or all chapters for 'Mixed').
 */
export function getMiniTestChapters(subject = 'Mixed', bank = CLASS11_JEE_QUESTION_BANK) {
  const normalizedSubj = String(subject || 'Mixed').trim().toLowerCase();
  const chapters = [];
  bank.forEach((raw) => {
    const q = normalizeQuestion(raw);
    if (normalizedSubj === 'mixed' || q.subject.toLowerCase() === normalizedSubj) {
      if (q.chapter && !chapters.includes(q.chapter)) {
        chapters.push(q.chapter);
      }
    }
  });
  return chapters;
}

/**
 * Merge user Practice Bank questions with the built-in Class 11 JEE bank,
 * filter by Subject and Chapter, and select up to `count` questions.
 */
export function selectMiniTestQuestions({
  subject = 'Mixed',
  chapter = 'All',
  count = 5,
  userBank = [],
  builtinBank = CLASS11_JEE_QUESTION_BANK,
  shuffle = true
} = {}) {
  const targetCount = Math.max(1, Math.min(30, parseInt(count, 10) || 5));
  const mergedMap = new Map();

  const addAll = (list) => {
    if (!Array.isArray(list)) return;
    list.forEach((item, idx) => {
      if (!item || !item.q || !Array.isArray(item.opts) || item.opts.length < 2) return;
      const norm = normalizeQuestion(item, idx);
      const dedupeKey = normalizeText(norm.q);
      if (!mergedMap.has(dedupeKey)) {
        mergedMap.set(dedupeKey, norm);
      }
    });
  };

  // User-created questions take precedence if identical text exists
  addAll(userBank);
  addAll(builtinBank);

  const allQuestions = Array.from(mergedMap.values());
  const normSubj = String(subject || 'Mixed').trim().toLowerCase();
  const normChap = String(chapter || 'All').trim().toLowerCase();

  let pool = allQuestions.filter((item) => {
    const subjMatch = normSubj === 'mixed' || item.subject.toLowerCase() === normSubj;
    const chapMatch = normChap === 'all' || normChap === 'all chapters' || item.chapter.toLowerCase() === normChap;
    return subjMatch && chapMatch;
  });

  // Fallback to subject-level pool if specific chapter has fewer questions
  if (!pool.length && normSubj !== 'mixed') {
    pool = allQuestions.filter((item) => item.subject.toLowerCase() === normSubj);
  }
  if (!pool.length) {
    pool = allQuestions;
  }

  const ordered = shuffle ? [...pool].sort(() => Math.random() - 0.5) : [...pool];
  return ordered.slice(0, Math.min(targetCount, ordered.length));
}

/**
 * Score a completed Mini-Test using JEE marking (+4 correct, -1 incorrect, 0 unattempted).
 */
export function scoreMiniTest({ questions = [], answers = [], durationSeconds = 600, secondsLeft = 0 } = {}) {
  const total = questions.length;
  const maxMarks = total * 4;
  let correct = 0;
  let incorrect = 0;
  let unattempted = 0;
  let score = 0;
  const subjectMap = {};

  questions.forEach((q, idx) => {
    const subj = q.subject || 'General';
    if (!subjectMap[subj]) {
      subjectMap[subj] = { subject: subj, total: 0, correct: 0, incorrect: 0, unattempted: 0, score: 0, maxMarks: 0 };
    }
    const bucket = subjectMap[subj];
    bucket.total += 1;
    bucket.maxMarks += 4;

    const userAns = typeof answers[idx] === 'number' ? answers[idx] : -1;
    if (userAns < 0) {
      unattempted += 1;
      bucket.unattempted += 1;
    } else if (userAns === q.ans) {
      correct += 1;
      score += 4;
      bucket.correct += 1;
      bucket.score += 4;
    } else {
      incorrect += 1;
      score -= 1;
      bucket.incorrect += 1;
      bucket.score -= 1;
    }
  });

  const attempted = correct + incorrect;
  const accuracy = attempted > 0 ? Math.round((correct / attempted) * 100) : 0;
  const timeTakenSeconds = Math.max(0, (Number(durationSeconds) || 0) - Math.max(0, Number(secondsLeft) || 0));

  return {
    total,
    attempted,
    correct,
    incorrect,
    unattempted,
    score,
    maxMarks,
    accuracy,
    timeTakenSeconds,
    subjectBreakdown: Object.values(subjectMap)
  };
}

function loadMistakesFromStorage(storage, key = KEY_MISTAKES) {
  try {
    const raw = storage?.getItem?.(key);
    const parsed = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? parsed : [];
  } catch (e) {
    return [];
  }
}

function saveMistakesToStorage(storage, list, key = KEY_MISTAKES) {
  try {
    storage?.setItem?.(key, JSON.stringify(list.slice(0, 150)));
  } catch (e) {}
}

/**
 * Automatically log every incorrectly answered question from a Mini-Test
 * into Mistakes (deduplicated by question ID, incrementing missCount).
 */
export function logMistakesFromTest({
  questions = [],
  answers = [],
  storage = typeof localStorage !== 'undefined' ? localStorage : null,
  key = KEY_MISTAKES,
  nowIso = new Date().toISOString()
} = {}) {
  const existing = loadMistakesFromStorage(storage, key);
  const logged = [];

  questions.forEach((rawQ, idx) => {
    const userAns = typeof answers[idx] === 'number' ? answers[idx] : -1;
    // Only log incorrectly answered questions (not unattempted, not correct)
    if (userAns < 0 || userAns === rawQ.ans) return;

    const q = normalizeQuestion(rawQ, idx);
    const userAnswerText = q.opts[userAns] !== undefined ? q.opts[userAns] : `Option ${String.fromCharCode(65 + userAns)}`;
    const correctAnswerText = q.opts[q.ans] !== undefined ? q.opts[q.ans] : `Option ${String.fromCharCode(65 + q.ans)}`;

    const matchIdx = existing.findIndex(
      (m) => (m.id && m.id === q.id) || normalizeText(m.q) === normalizeText(q.q)
    );

    if (matchIdx >= 0) {
      const prev = existing[matchIdx];
      const updated = {
        ...prev,
        id: prev.id || q.id,
        subject: q.subject,
        chapter: q.chapter,
        topic: q.chapter,
        q: q.q,
        opts: q.opts,
        ans: q.ans,
        userAnswer: userAnswerText,
        correctAnswer: correctAnswerText,
        explanation: q.explanation,
        trap: q.explanation,
        missCount: (Number(prev.missCount) || 1) + 1,
        streak: 0,
        mastered: false,
        lastMissedAt: nowIso,
        date: nowIso.slice(0, 10)
      };
      existing.splice(matchIdx, 1);
      existing.unshift(updated);
      logged.push(updated);
    } else {
      const created = {
        id: q.id,
        subject: q.subject,
        chapter: q.chapter,
        topic: q.chapter,
        q: q.q,
        opts: q.opts,
        ans: q.ans,
        userAnswer: userAnswerText,
        correctAnswer: correctAnswerText,
        explanation: q.explanation,
        trap: q.explanation,
        missCount: 1,
        streak: 0,
        mastered: false,
        lastMissedAt: nowIso,
        date: nowIso.slice(0, 10)
      };
      existing.unshift(created);
      logged.push(created);
    }
  });

  if (storage) {
    saveMistakesToStorage(storage, existing, key);
  }

  return { logged, mistakes: existing };
}

/**
 * Return unmastered mistakes for the Re-Drill Mistakes rapid-recall quiz.
 */
export function getActiveMistakesForRedrill(mistakes = []) {
  if (!Array.isArray(mistakes)) return [];
  return mistakes.filter((m) => !m.mastered);
}

/**
 * Record an answer during Re-Drill Mistakes.
 * Answering correctly twice in a row (streak >= 2) marks the mistake as Mastered.
 */
export function recordRedrillAttempt({
  mistakes = [],
  mistakeId,
  isCorrect,
  nowIso = new Date().toISOString()
} = {}) {
  const next = mistakes.map((m) => ({ ...m }));
  const idx = next.findIndex((m) => m.id === mistakeId || normalizeText(m.q) === normalizeText(mistakeId));
  if (idx < 0) return { mistakes: next, updated: null, justMastered: false };

  const item = next[idx];
  let justMastered = false;
  if (isCorrect) {
    const newStreak = (Number(item.streak) || 0) + 1;
    item.streak = newStreak;
    item.lastReviewedAt = nowIso;
    if (newStreak >= 2) {
      item.mastered = true;
      justMastered = true;
    }
  } else {
    item.streak = 0;
    item.mastered = false;
    item.missCount = (Number(item.missCount) || 1) + 1;
    item.lastMissedAt = nowIso;
  }

  return { mistakes: next, updated: item, justMastered };
}
