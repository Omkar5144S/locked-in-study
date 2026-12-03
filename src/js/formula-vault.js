/**
 * formula-vault.js
 * Class 11 JEE Quick Formula & Key-Concept Vault + Desk Pin helpers.
 * Pure ES module so both the browser UI and Node unit tests can import it directly.
 */

export const KEY_FORMULA_BOOKMARKS = 'lockedin_formula_bookmarks';
export const KEY_CUSTOM_FORMULAS = 'lockedin_custom_formulas';
export const KEY_PINNED_FORMULAS = 'lockedin_pinned_formulas';

export const JEE_CHAPTERS = {
  Physics: [
    'Units & Dimensions',
    'Kinematics',
    'Laws of Motion',
    'Work, Energy & Power',
    'Rotational Motion'
  ],
  Chemistry: [
    'Mole Concept',
    'Atomic Structure',
    'Chemical Bonding',
    'Thermodynamics',
    'Ionic Equilibrium'
  ],
  Mathematics: [
    'Sets & Functions',
    'Trigonometry',
    'Quadratic Equations',
    'Complex Numbers',
    'Sequences & Series'
  ]
};

export const JEE_FORMULAS = [
  // ---- PHYSICS ----
  { id: 'phys-ud-1', subj: 'Physics', chapter: 'Units & Dimensions', title: 'Relative & Percentage Error', eq: 'ΔZ/Z = a(ΔA/A) + b(ΔB/B) + c(ΔC/C)', note: 'For Z = Aᵃ Bᵇ / Cᶜ; errors always add up' },
  { id: 'phys-ud-2', subj: 'Physics', chapter: 'Units & Dimensions', title: 'Vernier Callipers Least Count', eq: 'LC = 1 MSD − 1 VSD = (1 − m/n) MSD', note: 'Reading = MSR + (VSR × LC) − Zero Error' },
  { id: 'phys-ud-3', subj: 'Physics', chapter: 'Units & Dimensions', title: 'Screw Gauge Least Count', eq: 'LC = Pitch / Total Circular Scale Divisions', note: 'Pitch = distance moved in 1 full rotation' },

  { id: 'phys-kin-1', subj: 'Physics', chapter: 'Kinematics', title: 'Projectile Range & Max Height', eq: 'R = u² sin(2θ) / g   |   H = u² sin²(θ) / (2g)', note: 'R_max at θ = 45°; R = 4H cot(θ)' },
  { id: 'phys-kin-2', subj: 'Physics', chapter: 'Kinematics', title: 'Equation of Trajectory', eq: 'y = x tan(θ) − g x² / (2 u² cos²θ)', note: 'Also y = x tan(θ) (1 − x/R)' },
  { id: 'phys-kin-3', subj: 'Physics', chapter: 'Kinematics', title: 'River-Boat Shortest Time', eq: 't_min = d / v_br   (θ = 0° perpendicular)', note: 'Drift x = v_r · (d / v_br); shortest path needs v_br > v_r' },

  { id: 'phys-lom-1', subj: 'Physics', chapter: 'Laws of Motion', title: 'Limiting & Kinetic Friction', eq: 'f_max = μ_s N   |   f_k = μ_k N', note: 'Angle of repose: tan(α) = μ_s' },
  { id: 'phys-lom-2', subj: 'Physics', chapter: 'Laws of Motion', title: 'Banking of Roads (With Friction)', eq: 'v_max = √[ rg (μ + tanθ) / (1 − μ tanθ) ]', note: 'Frictionless banking: v = √(rg tanθ)' },
  { id: 'phys-lom-3', subj: 'Physics', chapter: 'Laws of Motion', title: 'Atwood Machine Acceleration', eq: 'a = (m₁ − m₂)g / (m₁ + m₂)   |   T = 2m₁m₂g / (m₁ + m₂)', note: 'Valid for ideal massless string & frictionless pulley' },

  { id: 'phys-wep-1', subj: 'Physics', chapter: 'Work, Energy & Power', title: 'Work-Energy Theorem', eq: 'W_all = W_c + W_nc + W_ext = ΔK = K_f − K_i', note: 'Holds in both inertial and non-inertial frames (include pseudo work)' },
  { id: 'phys-wep-2', subj: 'Physics', chapter: 'Work, Energy & Power', title: 'Vertical Circular Motion (String)', eq: 'v_bottom ≥ √(5gR)   |   v_top ≥ √(gR)', note: 'Tension difference: T_bottom − T_top = 6mg' },
  { id: 'phys-wep-3', subj: 'Physics', chapter: 'Work, Energy & Power', title: 'Spring Potential & Power', eq: 'U = ½ k x²   |   P_inst = F · v = dW/dt', note: 'For conservative force: F = −dU/dx' },

  { id: 'phys-rot-1', subj: 'Physics', chapter: 'Rotational Motion', title: 'Parallel & Perpendicular Axis Theorems', eq: 'I = I_cm + M d²   |   I_z = I_x + I_y', note: 'Perpendicular axis theorem applies only to planar laminas' },
  { id: 'phys-rot-2', subj: 'Physics', chapter: 'Rotational Motion', title: 'Rolling Acceleration on Incline', eq: 'a = g sinθ / (1 + I / mR²)', note: 'Solid sphere: 5/7 g sinθ · Solid cylinder: 2/3 g sinθ' },
  { id: 'phys-rot-3', subj: 'Physics', chapter: 'Rotational Motion', title: 'Angular Momentum & Torque', eq: 'τ = r × F = dL/dt = Iα   |   L = Iω = m(r × v)', note: 'If τ_ext = 0, total angular momentum L is conserved' },

  // ---- CHEMISTRY ----
  { id: 'chem-mole-1', subj: 'Chemistry', chapter: 'Mole Concept', title: 'Mole Relations & STP Volume', eq: 'n = w / M = N / N_A = V_STP / 22.4 L', note: 'N_A = 6.022 × 10²³; at 1 bar & 273 K use 22.7 L' },
  { id: 'chem-mole-2', subj: 'Chemistry', chapter: 'Mole Concept', title: 'Molarity, Molality & Dilution', eq: 'M = n / V(L)   |   m = n / W_solvent(kg)   |   M₁V₁ = M₂V₂', note: 'Molality (m) is temperature independent' },
  { id: 'chem-mole-3', subj: 'Chemistry', chapter: 'Mole Concept', title: 'Molarity–Molality Conversion', eq: 'm = 1000 M / (1000 d − M · M_solute)', note: 'd = density of solution in g/mL' },

  { id: 'chem-atom-1', subj: 'Chemistry', chapter: 'Atomic Structure', title: 'Bohr Radius & Energy (H-like)', eq: 'r_n = 0.529 (n²/Z) Å   |   E_n = −13.6 (Z²/n²) eV', note: 'Velocity v_n = 2.18 × 10⁶ (Z/n) m/s' },
  { id: 'chem-atom-2', subj: 'Chemistry', chapter: 'Atomic Structure', title: 'de Broglie & Heisenberg Principle', eq: 'λ = h / mv = h / √(2m·KE)   |   Δx · Δp ≥ h / 4π', note: 'For electron across V volts: λ ≈ 12.27 / √V Å' },
  { id: 'chem-atom-3', subj: 'Chemistry', chapter: 'Atomic Structure', title: 'Rydberg Formula & Spectral Lines', eq: '1/λ = R_H Z² (1/n₁² − 1/n₂²)', note: 'Max lines from n₂ to n₁: (n₂ − n₁)(n₂ − n₁ + 1)/2' },

  { id: 'chem-bond-1', subj: 'Chemistry', chapter: 'Chemical Bonding', title: 'Bond Order (MOT) & Formal Charge', eq: 'BO = ½ (N_b − N_a)   |   FC = V − L − ½B', note: 'Higher BO ⇒ shorter bond length & higher bond energy' },
  { id: 'chem-bond-2', subj: 'Chemistry', chapter: 'Chemical Bonding', title: 'Dipole Moment & % Ionic Character', eq: 'μ = q × d (1 D = 3.336 × 10⁻³⁰ C·m)', note: '% Ionic = (μ_obs / μ_calc) × 100' },
  { id: 'chem-bond-3', subj: 'Chemistry', chapter: 'Chemical Bonding', title: 'Fajan’s Rules (Covalent Character)', eq: 'Polarizing power ∝ Charge / Radius²', note: 'Small cation + large anion + pseudo-noble gas config ⇒ high covalent character' },

  { id: 'chem-thermo-1', subj: 'Chemistry', chapter: 'Thermodynamics', title: 'First Law & Enthalpy Relation', eq: 'ΔU = q + w   |   ΔH = ΔU + Δn_g RT', note: 'IUPAC sign: heat absorbed q > 0, work done ON system w > 0' },
  { id: 'chem-thermo-2', subj: 'Chemistry', chapter: 'Thermodynamics', title: 'Isothermal Reversible Work', eq: 'w_rev = −2.303 nRT log(V₂/V₁) = −2.303 nRT log(P₁/P₂)', note: 'For isothermal ideal gas: ΔU = 0, ΔH = 0' },
  { id: 'chem-thermo-3', subj: 'Chemistry', chapter: 'Thermodynamics', title: 'Gibbs Free Energy & Equilibrium', eq: 'ΔG = ΔH − TΔS   |   ΔG° = −2.303 RT log K', note: 'Spontaneous process at constant T, P when ΔG < 0' },

  { id: 'chem-ionic-1', subj: 'Chemistry', chapter: 'Ionic Equilibrium', title: 'Ostwald Dilution & Weak Acid pH', eq: 'α = √(K_a / C)   |   pH = ½(pK_a − log C)', note: 'Valid when α < 0.1; otherwise solve quadratic Cα²/(1−α) = K_a' },
  { id: 'chem-ionic-2', subj: 'Chemistry', chapter: 'Ionic Equilibrium', title: 'Henderson-Hasselbalch (Buffer)', eq: 'pH = pK_a + log([Salt] / [Acid])', note: 'Max buffer capacity when [Salt] = [Acid] (pH = pK_a)' },
  { id: 'chem-ionic-3', subj: 'Chemistry', chapter: 'Ionic Equilibrium', title: 'Solubility Product (A_x B_y)', eq: 'K_sp = xˣ yʸ S^(x+y)', note: 'Precipitation occurs when ionic product Q_sp > K_sp' },

  // ---- MATHEMATICS ----
  { id: 'math-sets-1', subj: 'Mathematics', chapter: 'Sets & Functions', title: 'Inclusion-Exclusion & De Morgan', eq: 'n(A∪B) = n(A) + n(B) − n(A∩B)   |   (A∪B)′ = A′∩B′', note: 'Total relations from A(m) to B(n): 2^(mn)' },
  { id: 'math-sets-2', subj: 'Mathematics', chapter: 'Sets & Functions', title: 'Logarithm Base Change & Domain', eq: 'log_b(a) = log_c(a) / log_c(b)   |   a^(log_a x) = x', note: 'Domain of log_a(x): x > 0, a > 0, a ≠ 1' },

  { id: 'math-trig-1', subj: 'Mathematics', chapter: 'Trigonometry', title: 'Compound & Double Angle Identities', eq: 'sin(2θ) = 2tanθ/(1+tan²θ)   |   cos(2θ) = 1 − 2sin²θ = 2cos²θ − 1', note: '1 + cos2θ = 2cos²θ; 1 − cos2θ = 2sin²θ' },
  { id: 'math-trig-2', subj: 'Mathematics', chapter: 'Trigonometry', title: 'Sum-to-Product & General Solution', eq: 'sin C + sin D = 2 sin((C+D)/2) cos((C−D)/2)', note: 'sinθ = sinα ⇒ θ = nπ + (−1)ⁿα, n ∈ ℤ' },
  { id: 'math-trig-3', subj: 'Mathematics', chapter: 'Trigonometry', title: 'Range of a sinθ + b cosθ', eq: '−√(a² + b²) ≤ a sinθ + b cosθ ≤ √(a² + b²)', note: 'Used constantly in JEE extrema problems' },

  { id: 'math-quad-1', subj: 'Mathematics', chapter: 'Quadratic Equations', title: 'Roots & Vieta’s Relations', eq: 'α + β = −b/a   |   αβ = c/a   |   |α − β| = √D / |a|', note: 'D = b² − 4ac; common root condition: (c₁a₂−c₂a₁)² = (b₁c₂−b₂c₁)(a₁b₂−a₂b₁)' },
  { id: 'math-quad-2', subj: 'Mathematics', chapter: 'Quadratic Equations', title: 'Location of Roots (k between α, β)', eq: 'a · f(k) < 0', note: 'Both roots > k: D ≥ 0, a·f(k) > 0, −b/2a > k' },

  { id: 'math-comp-1', subj: 'Mathematics', chapter: 'Complex Numbers', title: 'Euler Form & De Moivre’s Theorem', eq: 'z = r e^(iθ) = r(cosθ + i sinθ)   |   zⁿ = rⁿ e^(inθ)', note: 'arg(z₁z₂) = arg(z₁) + arg(z₂) (mod 2π)' },
  { id: 'math-comp-2', subj: 'Mathematics', chapter: 'Complex Numbers', title: 'Cube Roots of Unity & Triangle Ineq.', eq: '1 + ω + ω² = 0,  ω³ = 1   |   ||z₁|−|z₂|| ≤ |z₁+z₂| ≤ |z₁|+|z₂|', note: 'ω = (−1 + i√3)/2; z·z̄ = |z|²' },

  { id: 'math-seq-1', subj: 'Mathematics', chapter: 'Sequences & Series', title: 'AP & GP Sum Formulas', eq: 'S_AP = (n/2)[2a + (n−1)d]   |   S_∞(GP) = a / (1 − r)', note: 'Infinite GP converges only for |r| < 1' },
  { id: 'math-seq-2', subj: 'Mathematics', chapter: 'Sequences & Series', title: 'AM-GM-HM & Sum of Squares', eq: 'AM ≥ GM ≥ HM   |   Σk² = n(n+1)(2n+1) / 6', note: 'Equality holds iff all positive terms are equal' }
];

function getStorage(storage) {
  if (storage) return storage;
  try {
    return globalThis.localStorage || null;
  } catch (e) {
    return null;
  }
}

export function loadCustomFormulas(storage) {
  const s = getStorage(storage);
  if (!s) return [];
  try {
    const raw = JSON.parse(s.getItem(KEY_CUSTOM_FORMULAS) || '[]');
    return Array.isArray(raw) ? raw : [];
  } catch (e) {
    return [];
  }
}

export function addCustomFormula({ subj, chapter, title, eq, note }, storage) {
  const cleanTitle = String(title || '').trim();
  const cleanEq = String(eq || '').trim();
  if (!cleanTitle || !cleanEq) return null;
  const entry = {
    id: `custom-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
    subj: String(subj || 'Physics').trim() || 'Physics',
    chapter: String(chapter || 'Custom').trim() || 'Custom',
    title: cleanTitle,
    eq: cleanEq,
    note: String(note || '').trim(),
    isCustom: true
  };
  const s = getStorage(storage);
  const existing = loadCustomFormulas(s);
  const next = [entry, ...existing];
  try { s?.setItem(KEY_CUSTOM_FORMULAS, JSON.stringify(next)); } catch (e) {}
  return entry;
}

export function deleteCustomFormula(id, storage) {
  const s = getStorage(storage);
  const existing = loadCustomFormulas(s);
  const next = existing.filter((f) => f.id !== id);
  try { s?.setItem(KEY_CUSTOM_FORMULAS, JSON.stringify(next)); } catch (e) {}
  return next;
}

export function getAllFormulas(storage) {
  return [...loadCustomFormulas(storage), ...JEE_FORMULAS];
}

export function getFormulaChapters(formulas = JEE_FORMULAS, subject = 'All') {
  const subj = String(subject || 'All');
  const set = new Set();
  (formulas || []).forEach((f) => {
    if (subj === 'All' || f.subj === subj) {
      if (f.chapter) set.add(f.chapter);
    }
  });
  return Array.from(set);
}

export function searchFormulas(formulas = JEE_FORMULAS, { subject = 'All', chapter = 'All', query = '' } = {}) {
  const q = String(query || '').trim().toLowerCase();
  const subj = String(subject || 'All');
  const chap = String(chapter || 'All');
  return (formulas || []).filter((f) => {
    if (subj !== 'All' && f.subj !== subj) return false;
    if (chap !== 'All' && f.chapter !== chap) return false;
    if (!q) return true;
    return (
      String(f.title || '').toLowerCase().includes(q) ||
      String(f.eq || '').toLowerCase().includes(q) ||
      String(f.note || '').toLowerCase().includes(q) ||
      String(f.chapter || '').toLowerCase().includes(q) ||
      String(f.subj || '').toLowerCase().includes(q)
    );
  });
}

export function loadPinnedFormulaIds(storage) {
  const s = getStorage(storage);
  if (!s) return [];
  try {
    const raw = JSON.parse(s.getItem(KEY_PINNED_FORMULAS) || '[]');
    return Array.isArray(raw) ? raw : [];
  } catch (e) {
    return [];
  }
}

export function togglePinnedFormula(formulaId, storage) {
  if (!formulaId) return loadPinnedFormulaIds(storage);
  const s = getStorage(storage);
  const list = [...loadPinnedFormulaIds(s)];
  const idx = list.indexOf(formulaId);
  if (idx >= 0) {
    list.splice(idx, 1);
  } else {
    list.unshift(formulaId);
    if (list.length > 8) list.pop();
  }
  try { s?.setItem(KEY_PINNED_FORMULAS, JSON.stringify(list)); } catch (e) {}
  return list;
}

export function getPinnedFormulas(storage) {
  const ids = loadPinnedFormulaIds(storage);
  if (!ids.length) return [];
  const all = getAllFormulas(storage);
  const byId = new Map(all.map((f) => [f.id, f]));
  return ids.map((id) => byId.get(id)).filter(Boolean);
}

if (typeof window !== 'undefined') {
  window.FormulaVault = {
    JEE_CHAPTERS,
    JEE_FORMULAS,
    loadCustomFormulas,
    addCustomFormula,
    deleteCustomFormula,
    getAllFormulas,
    getFormulaChapters,
    searchFormulas,
    loadPinnedFormulaIds,
    togglePinnedFormula,
    getPinnedFormulas
  };
}
