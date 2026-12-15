/**
 * socratic-whiteboard.js
 * Pillar 2: Socratic & Feynman Interactive Whiteboard (v2.2.0).
 * Subject-aware diagrammatic explanations (Biology, Organic/Physical/Inorganic Chemistry,
 * Physics, Maths, IP/Coding) + strict non-empty diagram nodes + Active-Recall Gate.
 */
(function (root) {
  'use strict';

  const DEFAULT_GEMINI_MODEL = (root && root.LOCKEDIN_GEMINI_MODEL) || 'gemini-2.5-flash';

  function buildGeminiEndpoint(apiKey, model) {
    const safeModel = encodeURIComponent(String(model || DEFAULT_GEMINI_MODEL).trim() || DEFAULT_GEMINI_MODEL);
    const safeKey = encodeURIComponent(String(apiKey || '').trim());
    return 'https://generativelanguage.googleapis.com/v1beta/models/' + safeModel + ':generateContent?key=' + safeKey;
  }

  const FALLBACK_NODES = {
    'Biology': ['Precursor / Stimulus', 'Physiological Pathway', 'NCERT Output'],
    'Organic Chemistry': ['Substrate + Reagent', 'Intermediate / TS', 'Major Product'],
    'Physical Chemistry': ['Initial State', 'Governing Law', 'Equilibrium / Yield'],
    'Inorganic Chemistry': ['Valence / Ligands', 'Orbital / CFT Split', 'Geometry & Trend'],
    'Physics': ['Forces / Field', 'Conservation Law', 'Target Quantity'],
    'Maths': ['Domain & Setup', 'Key Transform', 'Exact Solution'],
    'IP / Coding': ['Input / Schema', 'Logic / Query', 'Output & Complexity']
  };

  const BIO_TERMS = [
    'biolog', 'neet', 'botan', 'zoolog', 'respirat', 'alveol', 'hemoglobin',
    'oxyhemoglobin', 'breathing', 'gas exchange', 'photosynth', 'calvin', 'krebs',
    'glycolys', 'nephron', 'cardiac', 'synapse', 'neuron', 'mitosis', 'meiosis',
    'dna', 'rna', 'transcript', 'translat', 'genetics', 'mendel', 'enzyme',
    'endocrine', 'hormone', 'kidney', 'heart', 'circulation', 'digestion',
    'plant physio', 'human physio', 'ecology', 'biomolecul', 'cell cycle', 'ncert bio'
  ];
  const ORGANIC_TERMS = [
    'organic', 'goc', 'hydrocarbon', 'alkane', 'alkene', 'alkyne', 'haloa',
    'alcohol', 'phenol', 'ether', 'aldehyde', 'ketone', 'carboxyl', 'amine',
    'isomer', 'sn1', 'sn2', 'aldol', 'cannizzaro', 'carbocation', 'resonance',
    'inductive', 'aromatic', 'benzene', 'iupac', 'grignard', 'reaction mech'
  ];
  const INORGANIC_TERMS = [
    'inorganic', 'periodic', 'p-block', 'd-block', 'f-block', 's-block',
    'coordination', 'ligand', 'vsepr', 'hybridiz', 'metallurg', 'chemical bonding',
    'crystal field', 'molecular orbital'
  ];
  const PHYSICAL_CHEM_TERMS = [
    'physical chem', 'enthalpy', 'entropy', 'gibbs', 'equilibr', 'electrochem',
    'nernst', 'kinetics', 'rate law', 'arrhenius', 'mole concept', 'stoichiometr',
    'atomic structure', 'colligative', 'raoult', 'solid state', 'surface chem',
    'thermochemistry', 'ionic eq'
  ];
  const CODING_TERMS = [
    'informatics', 'python', 'pandas', 'dataframe', 'sql', 'mysql', 'database',
    'coding', 'programming', 'algorithm', 'data structure', 'binary search',
    'recursion', 'linked list', 'stack', 'queue', 'computer science', 'kotlin', 'javascript'
  ];
  const MATHS_TERMS = [
    'math', 'calcul', 'integr', 'different', 'algebra', 'matrix', 'matrices',
    'determinant', 'vector', '3d geom', 'conic', 'parabola', 'ellipse',
    'hyperbola', 'trigon', 'probab', 'permut', 'combinat', 'complex number',
    'quadratic', 'sequence', 'series', 'continuity', 'king property'
  ];
  const PHYSICS_TERMS = [
    'phys', 'rotat', 'torque', 'rolling', 'gauss', 'electrostat', 'flux',
    'kinematic', 'newton', 'gravitat', 'fluid', 'optic', 'magnet', 'semiconductor',
    'current elec', 'capacit', 'induct', 'moment of inertia'
  ];

  function hasAny(haystack, terms) {
    for (let i = 0; i < terms.length; i++) {
      if (haystack.indexOf(terms[i]) !== -1) return true;
    }
    return false;
  }

  function detectSubject(title, category, tags) {
    const tagText = Array.isArray(tags) ? tags.join(' ') : String(tags || '');
    const titleAndTags = (String(title || '') + ' ' + tagText).toLowerCase();
    const catLow = String(category || '').trim().toLowerCase();

    if (hasAny(titleAndTags, BIO_TERMS)) return 'Biology';
    if (hasAny(titleAndTags, ORGANIC_TERMS)) return 'Organic Chemistry';
    if (hasAny(titleAndTags, INORGANIC_TERMS)) return 'Inorganic Chemistry';
    if (hasAny(titleAndTags, PHYSICAL_CHEM_TERMS)) return 'Physical Chemistry';
    if (hasAny(titleAndTags, CODING_TERMS)) return 'IP / Coding';
    if (hasAny(titleAndTags, MATHS_TERMS)) return 'Maths';
    if (hasAny(titleAndTags, PHYSICS_TERMS)) return 'Physics';

    if (catLow.indexOf('bio') !== -1 || catLow.indexOf('botan') !== -1 || catLow.indexOf('zool') !== -1) return 'Biology';
    if (catLow.indexOf('organic') !== -1) return 'Organic Chemistry';
    if (catLow.indexOf('inorganic') !== -1) return 'Inorganic Chemistry';
    if (catLow.indexOf('chem') !== -1 || titleAndTags.indexOf('chem') !== -1) return 'Physical Chemistry';
    if (catLow.indexOf('informatic') !== -1 || catLow.indexOf('cod') !== -1 || catLow.indexOf('comp') !== -1 || catLow === 'ip') return 'IP / Coding';
    if (catLow.indexOf('math') !== -1) return 'Maths';
    return 'Physics';
  }

  function validateDiagramNodes(nodes, subject) {
    const fallback = FALLBACK_NODES[subject] || FALLBACK_NODES.Physics;
    const list = Array.isArray(nodes) ? nodes : [];
    const out = [];
    for (let i = 0; i < 3; i++) {
      const candidate = String(list[i] || '').trim();
      out.push(candidate || fallback[i]);
    }
    return out;
  }

  function normalizeDeck(deck) {
    const subj = deck.subject || 'Physics';
    return {
      schemaVersion: 1,
      source: deck.source || 'offline',
      id: deck.id,
      subject: subj,
      title: deck.title,
      steps: (deck.steps || []).map(function (st) {
        return Object.assign({}, st, {
          diagramNodes: validateDiagramNodes(st.diagramNodes, subj),
          edges: Array.isArray(st.edges) ? st.edges : []
        });
      })
    };
  }

  const DEMO_DECKS = [
    normalizeDeck({
      id: 'torque-equilibrium',
      subject: 'Physics',
      title: 'Rotational Torque & Rolling Condition',
      steps: [
        {
          badge: 'Step 1 · Visual Setup',
          title: 'Free-Body Diagram on an Incline',
          diagramKind: 'incline',
          diagramNodes: ['mg sin(theta)', 'Static Friction f_s', 'Pure Rolling v = wR'],
          formula: 'tau = r x F = R * f_s   and   mg sin(theta) - f_s = m * a',
          callout: 'Gravity pulls the centre of mass down; static friction acts uphill at the contact point to spin the wheel.',
          gate: {
            prompt: 'Explain in 1 line why static friction does ZERO work during pure rolling.',
            keywords: ['zero', 'rest', 'contact', 'velocity', 'instantaneous', 'slip', 'no displacement', 'does not move'],
            hint: 'Check the instantaneous velocity of the bottom-most contact point touching the incline.',
            revealAnswer: 'The contact point is instantaneously at rest (v = 0 relative to ground), so ds = 0 and friction does zero work.'
          }
        },
        {
          badge: 'Step 2 · Rotational Law',
          title: 'Coupling Angular & Linear Acceleration',
          diagramKind: 'couple',
          diagramNodes: ['Torque = f_s * R', 'I * alpha Coupling', 'Linear a = alpha * R'],
          formula: 'f_s * R = I * alpha   and   a = alpha * R',
          callout: 'No slipping locks translation and rotation together: faster spin requires proportionately higher linear acceleration.',
          gate: {
            prompt: 'If Moment of Inertia I increases (say ring vs solid sphere), does acceleration a increase or decrease?',
            keywords: ['decrease', 'less', 'smaller', 'lower', 'slower', 'inversely'],
            hint: 'Look at a = g sin(theta) / (1 + I / mR^2) — I sits in the denominator!',
            revealAnswer: 'Acceleration decreases because larger I demands more torque from friction, holding back linear motion.'
          }
        },
        {
          badge: 'Step 3 · Exam Shortcut',
          title: 'Universal Incline Acceleration Formula',
          diagramKind: 'graph',
          diagramNodes: ['Sphere (2/5)', 'Cylinder (1/2)', 'Ring (1)'],
          formula: 'a = (g * sin(theta)) / (1 + k^2 / R^2)',
          callout: 'Sphere (k^2/R^2 = 2/5) beats Cylinder (1/2), which beats Ring (1) — independent of mass and radius!',
          gate: {
            prompt: 'Why did mass m cancel out from the final acceleration formula?',
            keywords: ['proportional', 'cancel', 'both', 'inertia', 'gravity', 'mg', 'mr^2', 'mass'],
            hint: 'Both gravitational force (mg sin theta) and moment of inertia (I = m k^2) contain mass m.',
            revealAnswer: 'Both driving force (mg sin theta) and rotational inertia (m k^2) scale linearly with m, so m cancels.'
          }
        }
      ]
    }),
    normalizeDeck({
      id: 'gauss-law',
      subject: 'Physics',
      title: 'Electrostatics · Gauss Law Symmetry',
      steps: [
        {
          badge: 'Step 1 · Gaussian Surface',
          title: 'Pick Symmetry Where |E| Is Constant',
          diagramKind: 'sphere',
          diagramNodes: ['+Q Enclosed', 'Gaussian Surface', 'Flux = Q / eps_0'],
          formula: 'Flux = integral(E . dA) = Q_enclosed / epsilon_0',
          callout: 'Never integrate blind! Choose a sphere, cylinder, or pillbox where E is either parallel or perpendicular to dA.',
          gate: {
            prompt: 'In 1 line, why do charges OUTSIDE the Gaussian surface not change the net flux?',
            keywords: ['enter', 'exit', 'cancel', 'inward', 'outward', 'zero', 'same'],
            hint: 'Think of field lines from an outside charge entering one side of the closed surface and leaving the other.',
            revealAnswer: 'Every field line from an outside charge that enters the closed surface also exits it, so inward and outward flux cancel to zero.'
          }
        },
        {
          badge: 'Step 2 · Inside vs Outside',
          title: 'Solid Non-Conducting Sphere Field',
          diagramKind: 'graph',
          diagramNodes: ['Inside: E ~ r', 'Surface: kQ/R^2', 'Outside: E ~ 1/r^2'],
          formula: 'Inside (r < R): E = (rho * r) / (3 * epsilon_0)   |   Outside: E = kQ / r^2',
          callout: 'Inside a uniform sphere, enclosed charge scales as r^3 while area scales as r^2 — leaving E linearly proportional to r!',
          gate: {
            prompt: 'What happens to E at the exact centre r = 0 of a uniformly charged sphere?',
            keywords: ['zero', '0', 'cancel', 'symmetry', 'enclosed'],
            hint: 'Substitute r = 0 into Q_enclosed or think about radial symmetry at the centre.',
            revealAnswer: 'E = 0 at r = 0 because enclosed charge approaches zero (r^3) faster than area (r^2), and vectors cancel symmetrically.'
          }
        }
      ]
    }),
    normalizeDeck({
      id: 'kings-property',
      subject: 'Maths',
      title: 'Definite Integration · King Property',
      steps: [
        {
          badge: 'Step 1 · Reflection Trick',
          title: 'Mirror Limits with x -> (a + b - x)',
          diagramKind: 'graph',
          diagramNodes: ['f(x) on [a, b]', 'Mirror f(a + b - x)', '2I = int 1 dx'],
          formula: 'I = int_a^b f(x) dx = int_a^b f(a + b - x) dx',
          callout: 'Adding the original integral and its mirrored version often collapses messy denominators to 1!',
          gate: {
            prompt: 'Why do we add 2I = int [f(x) + f(a+b-x)] dx instead of evaluating f(a+b-x) directly?',
            keywords: ['denominator', 'same', 'cancel', 'add', 'simplify', '1', 'constant'],
            hint: 'Usually f(x) and f(a+b-x) share the exact same denominator while their numerators sum to that denominator.',
            revealAnswer: 'Adding them combines fractions with the same denominator so numerator + denominator cancel cleanly to 1.'
          }
        },
        {
          badge: 'Step 2 · Symmetry Check',
          title: 'Zero-to-2a Split & Odd/Even Shortcut',
          diagramKind: 'couple',
          diagramNodes: ['Test f(2a - x)', 'Check Odd / Even', 'Collapse or Double'],
          formula: 'int_-a^a f(x) dx = 0  if f(-x) = -f(x)   |   2 int_0^a f(x) dx  if even',
          callout: 'Always test f(-x) first on symmetric limits [-a, a] — 30% of JEE definite integral problems vanish to 0!',
          gate: {
            prompt: 'In 1 line, when does int_0^(2a) f(x) dx collapse to zero?',
            keywords: ['f(2a-x)', '-f(x)', 'negative', 'cancel', 'odd', 'opposite'],
            hint: 'Check the relation between f(2a - x) and f(x).',
            revealAnswer: 'When f(2a - x) = -f(x), the second half [a, 2a] exactly cancels the first half [0, a].'
          }
        }
      ]
    }),
    normalizeDeck({
      id: 'bio-respiration',
      subject: 'Biology',
      title: 'Breathing & Exchange of Gases (NCERT)',
      steps: [
        {
          badge: 'Step 1 · Physiological Pathway',
          title: 'Alveolar Diffusion & Oxygen Binding',
          diagramKind: 'couple',
          diagramNodes: ['Alveolar Air', 'Partial Pressure Gradient', 'Oxyhemoglobin'],
          formula: 'pO2: Alveoli (104 mmHg) ---> Blood (40 mmHg)  |  Hb + 4 O2 <-> Hb(O2)4',
          callout: 'Oxygen diffuses across the 3-layer respiratory membrane down its partial pressure gradient to form oxyhemoglobin.',
          gate: {
            prompt: 'In 1 line, what drives O2 diffusion from alveoli into pulmonary capillary blood?',
            keywords: ['partial', 'pressure', 'gradient', '104', '40', 'high', 'low', 'diffuse', 'alveoli'],
            hint: 'Compare pO2 in alveolar air (104 mmHg) vs deoxygenated blood (40 mmHg).',
            revealAnswer: 'A steep partial pressure gradient (pO2 104 mmHg in alveoli vs 40 mmHg in blood) drives passive diffusion.'
          }
        },
        {
          badge: 'Step 2 · NCERT Curve Check',
          title: 'Bohr Effect & Dissociation Shift',
          diagramKind: 'graph',
          diagramNodes: ['High pCO2 & H+', 'Right Shift of Hb', 'O2 Tissue Release'],
          formula: 'High pCO2 + Low pH + High Temp  --->  Right Shift (O2 Dissociation)',
          callout: 'Active tissues produce CO2 and H+, reducing hemoglobin affinity for O2 so tissues receive more oxygen.',
          gate: {
            prompt: 'Which way does the oxygen-hemoglobin curve shift during intense exercise, and why?',
            keywords: ['right', 'unload', 'release', 'co2', 'acid', 'ph', 'bohr', 'affinity'],
            hint: 'Active muscles elevate pCO2 and H+, reducing Hb affinity for O2.',
            revealAnswer: 'It shifts right (Bohr effect) because high pCO2 and H+ lower Hb affinity for O2, promoting tissue unloading.'
          }
        }
      ]
    })
  ];

  function buildBiologyDeck(cleanTitle) {
    const low = cleanTitle.toLowerCase();
    if (low.includes('respirat') || low.includes('breath') || low.includes('alveol') || low.includes('gas') || low.includes('hemoglobin')) {
      return DEMO_DECKS[3];
    }
    let nodes1 = ['Stimulus / Substrate', 'Enzyme / Receptor Step', 'NCERT Output'];
    let nodes2 = ['Normal Homeostasis', 'Hormonal / Feedback', 'NCERT Exception'];
    if (low.includes('photosynth') || low.includes('calvin')) {
      nodes1 = ['Photosystem II & I', 'ATP & NADPH Synth', 'Calvin Cycle (RuBisCO)'];
      nodes2 = ['RuBP + CO2 Fixation', '3-PGA Reduction', 'Glucose + RuBP Regen'];
    } else if (low.includes('dna') || low.includes('rna') || low.includes('transcript') || low.includes('genetic')) {
      nodes1 = ['DNA Template (3->5)', 'RNA Polymerase', 'mRNA Transcript'];
      nodes2 = ['Promoter Binding', '5-Cap & Splicing', 'Ribosome Translation'];
    }
    return normalizeDeck({
      id: 'bio-' + low.replace(/[^a-z0-9]+/g, '-').slice(0, 24),
      subject: 'Biology',
      title: cleanTitle,
      steps: [
        {
          badge: 'Step 1 · Physiological Pathway',
          title: 'NCERT Sequence: ' + cleanTitle.slice(0, 34),
          diagramKind: 'couple',
          diagramNodes: nodes1,
          formula: nodes1[0] + '  --->  ' + nodes1[1] + '  --->  ' + nodes1[2],
          callout: 'Map each biological structure, enzyme, and directional transport step strictly as stated in NCERT.',
          gate: {
            prompt: 'Explain in 1 line the key biological trigger or regulatory step in this pathway.',
            keywords: ['enzyme', 'hormone', 'receptor', 'gradient', 'membrane', 'cell', 'atp', 'signal', 'blood', 'transport', 'active', 'passive', 'ncert', 'tissue'],
            hint: 'Name the enzyme, membrane gradient, or hormonal signal connecting the first and final node.',
            revealAnswer: 'Identify the regulatory enzyme, membrane gradient, or signaling hormone driving ' + nodes1[1] + ' toward ' + nodes1[2] + '.'
          }
        },
        {
          badge: 'Step 2 · NCERT Checkpoint',
          title: 'Feedback Control & Exam Exceptions',
          diagramKind: 'couple',
          diagramNodes: nodes2,
          formula: 'Check: Enzyme optimum, cofactor/ion & NCERT bold-line exception',
          callout: 'NEET questions hinge on exact NCERT exceptions, anatomical locations, and feedback direction.',
          gate: {
            prompt: 'Name 1 NCERT exception, cofactor, or feedback trap tested in this chapter.',
            keywords: ['exception', 'feedback', 'inhibit', 'activate', 'ph', 'temp', 'ion', 'negative', 'positive', 'location', 'ncert', 'absent', 'only'],
            hint: 'Think of negative feedback direction, anatomical site, or an organism/enzyme exception.',
            revealAnswer: 'Verify the exact anatomical location, cofactor/pH optimum, and negative-feedback rule from NCERT.'
          }
        }
      ]
    });
  }

  function buildSubjectDeck(cleanTitle, detectedSubject) {
    const low = cleanTitle.toLowerCase();
    const slug = low.replace(/[^a-z0-9]+/g, '-').slice(0, 24) || 'topic';
    if (detectedSubject === 'Biology') return buildBiologyDeck(cleanTitle);

    if (detectedSubject === 'Organic Chemistry') {
      return normalizeDeck({
        id: 'org-' + slug,
        subject: detectedSubject,
        title: cleanTitle,
        steps: [
          {
            badge: 'Step 1 · Mechanism Flow',
            title: 'Reagent & Intermediate: ' + cleanTitle.slice(0, 30),
            diagramKind: 'couple',
            diagramNodes: ['Substrate + Reagent', 'Carbocation / TS', 'Major Product'],
            formula: 'Nucleophile / Electrophile  --->  Most Stable Intermediate  --->  Major Product',
            callout: 'Compare +I, +M/Resonance, and hyperconjugation before choosing the reaction pathway.',
            gate: {
              prompt: 'In 1 line, which electronic effect or intermediate stability decides the major product?',
              keywords: ['resonance', 'carbocation', 'stability', 'inductive', 'steric', 'nucleophile', 'electrophile', 'hyperconjugation', 'leaving'],
              hint: 'Check whether resonance, hyperconjugation, or steric hindrance stabilizes the key intermediate.',
              revealAnswer: 'The pathway proceeds through the most resonance/hyperconjugation-stabilized intermediate with minimal steric clash.'
            }
          },
          {
            badge: 'Step 2 · Selectivity Trap',
            title: 'Regio- & Stereochemistry Check',
            diagramKind: 'couple',
            diagramNodes: ['Solvent / Temp', 'Syn / Anti / Inversion', 'Rearrangement Check'],
            formula: 'Polar Protic (SN1/E1) vs Polar Aprotic (SN2)  |  Check 1,2-Hydride Shift',
            callout: 'Test for carbocation rearrangement and Walden inversion before locking answers.',
            gate: {
              prompt: 'Name 1 stereochemical or rearrangement check to run before picking the product.',
              keywords: ['shift', 'rearrange', 'inversion', 'racemic', 'anti', 'syn', 'markovnikov', 'solvent', 'aprotic', 'protic'],
              hint: 'Ask: can the carbocation undergo a 1,2-hydride/methyl shift, or does SN2 invert configuration?',
              revealAnswer: 'Check for 1,2-hydride/methyl rearrangement in carbocations and inversion/anti geometry in concerted steps.'
            }
          }
        ]
      });
    }

    if (detectedSubject === 'Physical Chemistry') {
      return normalizeDeck({
        id: 'pchem-' + slug,
        subject: detectedSubject,
        title: cleanTitle,
        steps: [
          {
            badge: 'Step 1 · Governing Law',
            title: 'State & Units: ' + cleanTitle.slice(0, 34),
            diagramKind: 'couple',
            diagramNodes: ['Initial State (P,V,T)', 'Delta G / Rate Law', 'Equilibrium / Yield'],
            formula: 'Check Units (K, J/mol, L-atm)  |  R = 8.314 J/mol-K vs 0.0821 L-atm/mol-K',
            callout: 'Most Physical Chemistry errors come from mismatched R constants or Celsius instead of Kelvin.',
            gate: {
              prompt: 'In 1 line, what sign convention or unit trap must you verify in this formula?',
              keywords: ['kelvin', 'unit', 'sign', 'joule', 'atm', 'log', 'ln', 'molar', 'standard', 'negative', 'positive'],
              hint: 'Check temperature in Kelvin, work/heat sign convention, or R = 8.314 vs 0.0821.',
              revealAnswer: 'Convert temperature to Kelvin, match R units with pressure/energy, and verify IUPAC sign convention.'
            }
          },
          {
            badge: 'Step 2 · Approximation & Graph',
            title: 'Limiting Curves & Small-x Check',
            diagramKind: 'graph',
            diagramNodes: ['Low Conc / T Limit', 'Slope / Intercept', '5% Approx Check'],
            formula: 'Linearize y = mx + c  |  Valid approximation when x / C < 0.05',
            callout: 'Verify whether the 5% dilution/dissociation approximation holds before skipping the quadratic.',
            gate: {
              prompt: 'When must you drop the small-x approximation and solve the full quadratic?',
              keywords: ['5%', '0.05', 'large', 'dilute', 'quadratic', 'comparable', 'fail', 'alpha'],
              hint: 'Check the ratio of dissociated x (or alpha) relative to initial concentration C.',
              revealAnswer: 'Drop the small-x shortcut whenever alpha > 5% (0.05) or concentration is very dilute.'
            }
          }
        ]
      });
    }

    if (detectedSubject === 'Inorganic Chemistry') {
      return normalizeDeck({
        id: 'inorg-' + slug,
        subject: detectedSubject,
        title: cleanTitle,
        steps: [
          {
            badge: 'Step 1 · Structure & Bonding',
            title: 'Electronic Config: ' + cleanTitle.slice(0, 32),
            diagramKind: 'couple',
            diagramNodes: ['Valence e- / Ligands', 'Hybridization / CFT', 'Geometry & Magnetism'],
            formula: 'Steric Number = sigma + LP  |  Strong Field Ligand -> Pairing (Low Spin)',
            callout: 'Count valence electrons and ligand field strength before predicting geometry or magnetism.',
            gate: {
              prompt: 'In 1 line, how do lone pairs or strong-field ligands alter geometry or spin?',
              keywords: ['lone', 'pair', 'repulsion', 'ligand', 'strong', 'spin', 'hybrid', 'unpaired', 'geometry', 'd-orbital'],
              hint: 'Recall VSEPR lone-pair repulsion or spectrochemical series pairing energy vs Delta_o.',
              revealAnswer: 'Lone pairs compress bond angles (VSEPR) and strong-field ligands increase Delta_o > P to pair electrons.'
            }
          },
          {
            badge: 'Step 2 · NCERT Exceptions',
            title: 'Anomalous Trends & Colour Tests',
            diagramKind: 'couple',
            diagramNodes: ['Group Trend', 'd/f Shielding Effect', 'NCERT Exception'],
            formula: 'Lanthanoid Contraction / Inert Pair Effect  --->  Lower Oxidation State Stability',
            callout: 'Heavy p-block elements favour lower oxidation states due to poor s-orbital shielding.',
            gate: {
              prompt: 'Name 1 periodic exception (inert pair, back-bonding, or contraction) relevant here.',
              keywords: ['inert', 'pair', 'contraction', 'shield', 'back', 'bonding', 'size', 'ionization', 'exception', 'oxidation'],
              hint: 'Think of inert pair effect down p-block, lanthanoid contraction, or back-bonding.',
              revealAnswer: 'Poor d/f shielding causes lanthanoid contraction and stabilizes lower oxidation states via inert pair effect.'
            }
          }
        ]
      });
    }

    if (detectedSubject === 'IP / Coding') {
      return normalizeDeck({
        id: 'code-' + slug,
        subject: detectedSubject,
        title: cleanTitle,
        steps: [
          {
            badge: 'Step 1 · Data & Control Flow',
            title: 'Trace Logic: ' + cleanTitle.slice(0, 34),
            diagramKind: 'couple',
            diagramNodes: ['Input / SQL Schema', 'Filter / Loop Transform', 'Output & O(n)'],
            formula: 'SQL Order: FROM -> WHERE -> GROUP BY -> HAVING -> SELECT -> ORDER BY',
            callout: 'Trace data types, index bounds, and query execution order step-by-step on a 3-row sample.',
            gate: {
              prompt: 'In 1 line, why does data order or filtering BEFORE grouping matter in this logic?',
              keywords: ['where', 'having', 'group', 'filter', 'before', 'after', 'aggregate', 'complexity', 'index', 'loop', 'null'],
              hint: 'Think about filtering individual rows before aggregation or avoiding nested O(n^2) scans.',
              revealAnswer: 'Filtering rows early (WHERE / pre-check) reduces work before aggregation or inner loops.'
            }
          },
          {
            badge: 'Step 2 · Edge-Case Audit',
            title: 'NULLs, Empty Inputs & Off-by-One',
            diagramKind: 'couple',
            diagramNodes: ['NULL / Empty Input', 'Boundary Index [0..n-1]', 'Verified Dry-Run'],
            formula: 'Guard: len == 0, NULL != 0, and range(start, stop) excludes stop',
            callout: 'Board & coding bugs hide in NULL comparisons (IS NULL), empty collections, and off-by-one slices.',
            gate: {
              prompt: 'Name 1 edge case (NULL, empty input, or slice bound) to test before finalizing.',
              keywords: ['null', 'empty', 'zero', 'index', 'bound', 'slice', 'duplicate', 'overflow', 'off-by-one', 'nan'],
              hint: 'Consider how COUNT(*), NaN/NULL, or Python exclusive end-index behaves on edge inputs.',
              revealAnswer: 'Test empty/NULL rows (IS NULL), duplicate keys, and exclusive upper slice bounds on a dry-run.'
            }
          }
        ]
      });
    }

    if (detectedSubject === 'Maths') {
      return normalizeDeck({
        id: 'math-' + slug,
        subject: detectedSubject,
        title: cleanTitle,
        steps: [
          {
            badge: 'Step 1 · Domain & Form',
            title: 'Structure: ' + cleanTitle.slice(0, 36),
            diagramKind: 'graph',
            diagramNodes: ['Domain & Constraints', 'Identity / Transform', 'Exact Solution'],
            formula: 'Check Domain (denom != 0, log arg > 0, sqrt >= 0) BEFORE simplifying',
            callout: 'Always lock the domain first so algebraic squaring never introduces extraneous roots.',
            gate: {
              prompt: 'In 1 line, what domain restriction or symmetry check simplifies this problem?',
              keywords: ['domain', 'zero', 'positive', 'symmetry', 'odd', 'even', 'substitute', 'identity', 'root', 'range'],
              hint: 'Check denominator != 0, positivity inside log/sqrt, or odd/even symmetry.',
              revealAnswer: 'Enforce domain constraints first and apply symmetry or substitution to reduce degree.'
            }
          },
          {
            badge: 'Step 2 · Boundary Check',
            title: 'Endpoints & Extraneous Roots',
            diagramKind: 'couple',
            diagramNodes: ['Candidate Roots', 'Endpoint / Equality Test', 'Final Solution Set'],
            formula: 'Verify endpoints (<= vs <) and substitute back into original equation',
            callout: 'JEE options intentionally include extraneous roots from squaring or missed boundary equalities.',
            gate: {
              prompt: 'Name 1 boundary check to verify before locking your final answer.',
              keywords: ['endpoint', 'extraneous', 'square', 'equality', 'zero', 'infinity', 'sign', 'plug', 'boundary'],
              hint: 'Think of plugging roots back in or testing open vs closed interval endpoints.',
              revealAnswer: 'Substitute candidate roots into the original equation and check open/closed boundary endpoints.'
            }
          }
        ]
      });
    }

    return normalizeDeck({
      id: 'phys-' + slug,
      subject: 'Physics',
      title: cleanTitle,
      steps: [
        {
          badge: 'Step 1 · Core Model',
          title: 'First Principles: ' + cleanTitle.slice(0, 34),
          diagramKind: 'couple',
          diagramNodes: ['Free-Body / Forces', 'Conservation Law', 'Target Kinematics'],
          formula: 'Identify System  --->  Check Net External Force / Torque  --->  Solve',
          callout: 'Spot whether energy, linear momentum, or angular momentum is conserved before writing equations.',
          gate: {
            prompt: 'Explain in 1 line: what stays conserved or constant in this physical system?',
            keywords: ['constant', 'conserv', 'equal', 'rate', 'law', 'energy', 'momentum', 'charge', 'flux', 'balance', 'zero'],
            hint: 'Ask what quantity does NOT change when external force or torque is zero.',
            revealAnswer: 'Identify the conserved quantity (energy, momentum, or charge) when net external impulse/flux vanishes.'
          }
        },
        {
          badge: 'Step 2 · Trap Check',
          title: 'Boundary Conditions & Units',
          diagramKind: 'graph',
          diagramNodes: ['Limit x -> 0', 'Sign & Direction', 'Dimension Check'],
          formula: 'Limit check: x -> 0, x -> infinity, and dimensional consistency',
          callout: 'Exam traps live at extreme boundaries and sign flips. Verify dimensions on both sides.',
          gate: {
            prompt: 'Name 1 boundary check or common trap to test before locking your answer.',
            keywords: ['sign', 'unit', 'zero', 'limit', 'infinity', 'dimension', 'direction', 'minus', 'trap', 'boundary'],
            hint: 'Think about extreme values (0 or infinity), vector direction, or dimensional consistency.',
            revealAnswer: 'Check extreme limits (x -> 0 or infinity), direction/sign convention, and dimensional equality on LHS and RHS.'
          }
        }
      ]
    });
  }

  function buildTopicDeck(topicTitle, subject, tags) {
    const clean = String(topicTitle || '').trim();
    const low = clean.toLowerCase();
    const detected = detectSubject(clean, subject, tags);

    if (detected === 'Physics') {
      if (low.includes('gauss') || low.includes('electrostat') || low.includes('flux')) return DEMO_DECKS[1];
      if (!clean || low.includes('rotat') || low.includes('torque') || low.includes('rolling')) return DEMO_DECKS[0];
    }
    if (detected === 'Maths' && (low.includes('integr') || low.includes('king') || low.includes('calculus'))) {
      return DEMO_DECKS[2];
    }
    return buildSubjectDeck(clean || detected, detected);
  }

  function escapeSvgText(s) {
    return String(s || '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;');
  }

  function renderDiagramSvg(kind, nodes, subject) {
    const safeNodes = validateDiagramNodes(nodes, subject || 'Physics');
    if (kind === 'incline') {
      return (
        '<svg viewBox="0 0 280 116" class="aic-wb-svg" role="img" aria-label="Incline free body diagram">' +
        '  <polygon points="24,102 252,102 252,24" fill="rgba(56,189,248,0.12)" stroke="#38bdf8" stroke-width="1.8"/>' +
        '  <circle cx="154" cy="52" r="20" fill="rgba(99,102,241,0.28)" stroke="#a5b4fc" stroke-width="2"/>' +
        '  <circle cx="154" cy="52" r="3" fill="#f8fafc"/>' +
        '  <line x1="154" y1="52" x2="154" y2="96" stroke="#f87171" stroke-width="2" stroke-dasharray="3,2"/>' +
        '  <text x="160" y="94" fill="#fca5a5" font-size="10" font-family="monospace">mg</text>' +
        '  <line x1="162" y1="69" x2="194" y2="57" stroke="#34d399" stroke-width="2.4"/>' +
        '  <text x="196" y="57" fill="#6ee7b7" font-size="10" font-family="monospace">f_s (no slip)</text>' +
        '  <line x1="154" y1="52" x2="112" y2="67" stroke="#fbbf24" stroke-width="2.2"/>' +
        '  <text x="72" y="64" fill="#fde68a" font-size="10" font-family="monospace">a = alpha R</text>' +
        '  <text x="64" y="96" fill="#93c5fd" font-size="10" font-family="monospace">theta</text>' +
        '</svg>'
      );
    }
    if (kind === 'sphere') {
      return (
        '<svg viewBox="0 0 280 116" class="aic-wb-svg" role="img" aria-label="Gaussian surface diagram">' +
        '  <circle cx="140" cy="58" r="24" fill="rgba(251,191,36,0.22)" stroke="#fbbf24" stroke-width="2"/>' +
        '  <circle cx="140" cy="58" r="44" fill="none" stroke="#38bdf8" stroke-width="1.8" stroke-dasharray="5,4"/>' +
        '  <line x1="140" y1="58" x2="210" y2="58" stroke="#34d399" stroke-width="2"/>' +
        '  <line x1="140" y1="58" x2="140" y2="10" stroke="#34d399" stroke-width="2"/>' +
        '  <line x1="140" y1="58" x2="88" y2="96" stroke="#34d399" stroke-width="2"/>' +
        '  <text x="190" y="50" fill="#6ee7b7" font-size="10" font-family="monospace">E || dA</text>' +
        '  <text x="148" y="25" fill="#93c5fd" font-size="10" font-family="monospace">Gaussian r</text>' +
        '  <text x="128" y="62" fill="#fde68a" font-size="10" font-family="monospace">+Q</text>' +
        '</svg>'
      );
    }
    if (kind === 'graph') {
      return (
        '<svg viewBox="0 0 280 116" class="aic-wb-svg" role="img" aria-label="Concept trend graph">' +
        '  <line x1="36" y1="90" x2="254" y2="90" stroke="rgba(255,255,255,0.45)" stroke-width="1.5"/>' +
        '  <line x1="36" y1="14" x2="36" y2="90" stroke="rgba(255,255,255,0.45)" stroke-width="1.5"/>' +
        '  <path d="M 36 90 L 128 28 Q 178 42 246 78" fill="none" stroke="#38bdf8" stroke-width="2.5"/>' +
        '  <line x1="128" y1="16" x2="128" y2="90" stroke="#fbbf24" stroke-width="1.4" stroke-dasharray="4,3"/>' +
        '  <circle cx="128" cy="28" r="4" fill="#34d399"/>' +
        '  <text x="134" y="24" fill="#fde68a" font-size="9" font-family="monospace">' + escapeSvgText(safeNodes[1].slice(0, 22)) + '</text>' +
        '  <text x="40" y="106" fill="#93c5fd" font-size="8.5" font-family="monospace">' + escapeSvgText(safeNodes[0].slice(0, 18)) + ' -> ' + escapeSvgText(safeNodes[2].slice(0, 18)) + '</text>' +
        '</svg>'
      );
    }
    const n1 = escapeSvgText(safeNodes[0].slice(0, 16));
    const n2 = escapeSvgText(safeNodes[1].slice(0, 18));
    const n3 = escapeSvgText(safeNodes[2].slice(0, 16));
    return (
      '<svg viewBox="0 0 280 116" class="aic-wb-svg" role="img" aria-label="Concept pathway diagram">' +
      '  <rect x="8" y="34" width="76" height="44" rx="10" fill="rgba(56,189,248,0.18)" stroke="#38bdf8" stroke-width="1.6"/>' +
      '  <text x="46" y="60" text-anchor="middle" fill="#e0f2fe" font-size="8.5" font-family="monospace">' + n1 + '</text>' +
      '  <line x1="86" y1="56" x2="100" y2="56" stroke="#34d399" stroke-width="2.2"/>' +
      '  <rect x="102" y="30" width="80" height="52" rx="12" fill="rgba(99,102,241,0.25)" stroke="#818cf8" stroke-width="1.8"/>' +
      '  <text x="142" y="60" text-anchor="middle" fill="#e0e7ff" font-size="8.5" font-family="monospace">' + n2 + '</text>' +
      '  <line x1="184" y1="56" x2="198" y2="56" stroke="#34d399" stroke-width="2.2"/>' +
      '  <rect x="200" y="34" width="72" height="44" rx="10" fill="rgba(52,211,153,0.18)" stroke="#34d399" stroke-width="1.6"/>' +
      '  <text x="236" y="60" text-anchor="middle" fill="#d1fae5" font-size="8.5" font-family="monospace">' + n3 + '</text>' +
      '</svg>'
    );
  }

  function evaluateRecallAttempt(gate, answerText) {
    const clean = String(answerText || '').trim();
    const low = clean.toLowerCase();
    if (clean.length < 4) {
      return {
        passed: false,
        feedback: 'Too short — write at least one crisp phrase (or tap Hint / Reveal below after this try).'
      };
    }
    const keywords = Array.isArray(gate && gate.keywords) ? gate.keywords : [];
    const matched = keywords.filter(function (kw) {
      return low.includes(String(kw).toLowerCase());
    });
    if (matched.length >= 1 && clean.split(/\s+/).length >= 3) {
      return {
        passed: true,
        matched: matched,
        feedback: 'Shabash! Key idea spotted (' + matched.slice(0, 2).join(', ') + '). Step unlocked!'
      };
    }
    if (clean.split(/\s+/).length >= 8) {
      return {
        passed: true,
        matched: matched,
        feedback: 'Solid reasoning effort! Next whiteboard step unlocked.'
      };
    }
    return {
      passed: false,
      feedback: 'Close! Connect your 1-liner to the core concept — Hint & Reveal are now unlocked.'
    };
  }

  function createWhiteboardSession(deck) {
    const activeDeck = normalizeDeck(deck || DEMO_DECKS[0]);
    let stepIndex = 0;
    const stepStates = activeDeck.steps.map(function () {
      return { attempts: 0, unlocked: false, hintShown: false, revealed: false, lastAnswer: '', feedback: '' };
    });

    function currentStep() {
      return activeDeck.steps[stepIndex];
    }

    function currentGateState() {
      return stepStates[stepIndex];
    }

    return {
      getDeck: function () { return activeDeck; },
      getStepIndex: function () { return stepIndex; },
      getStepCount: function () { return activeDeck.steps.length; },
      getCurrentStep: currentStep,
      getGateState: currentGateState,
      canAdvance: function () {
        const st = currentGateState();
        return !!(st && st.unlocked);
      },
      canEscapeHatch: function () {
        const st = currentGateState();
        return !!(st && st.attempts >= 1 && !st.unlocked);
      },
      submitAttempt: function (text) {
        const step = currentStep();
        const st = currentGateState();
        st.attempts += 1;
        st.lastAnswer = String(text || '');
        const verdict = evaluateRecallAttempt(step.gate, st.lastAnswer);
        st.feedback = verdict.feedback;
        if (verdict.passed) {
          st.unlocked = true;
        }
        return {
          passed: verdict.passed,
          attempts: st.attempts,
          escapeHatchReady: !st.unlocked && st.attempts >= 1,
          feedback: st.feedback
        };
      },
      showHint: function () {
        const st = currentGateState();
        if (st.attempts < 1 && !st.unlocked) {
          return { allowed: false, hint: 'Try 1 quick answer first to unlock the Hint.' };
        }
        st.hintShown = true;
        return { allowed: true, hint: currentStep().gate.hint };
      },
      revealAndUnlock: function () {
        const st = currentGateState();
        if (st.attempts < 1 && !st.unlocked) {
          return { allowed: false, answer: '' };
        }
        st.revealed = true;
        st.unlocked = true;
        st.feedback = 'Revealed via Escape Hatch — ready to advance!';
        return { allowed: true, answer: currentStep().gate.revealAnswer };
      },
      nextStep: function () {
        const st = currentGateState();
        if (!st.unlocked) return false;
        if (stepIndex < activeDeck.steps.length - 1) {
          stepIndex += 1;
          return true;
        }
        return false;
      },
      prevStep: function () {
        if (stepIndex > 0) {
          stepIndex -= 1;
          return true;
        }
        return false;
      },
      isCompleted: function () {
        return stepIndex === activeDeck.steps.length - 1 && currentGateState().unlocked;
      }
    };
  }

  function parseDynamicWhiteboardJson(rawJson, meta) {
    const opts = meta || {};
    const topicTitle = String(opts.title || 'Concept').trim();
    const detected = detectSubject(topicTitle, opts.subject, opts.tags);
    try {
      const cleaned = typeof rawJson === 'string'
        ? rawJson.replace(/```json|```/gi, '').trim()
        : '';
      const parsed = typeof rawJson === 'string' ? JSON.parse(cleaned) : rawJson;
      if (!parsed || typeof parsed !== 'object') return null;
      if (Number(parsed.schemaVersion) !== 1) return null;
      if (!Array.isArray(parsed.steps) || parsed.steps.length === 0) return null;

      const kinds = ['couple', 'graph', 'couple'];
      const steps = [];
      parsed.steps.slice(0, 4).forEach(function (item, idx) {
        if (!item || typeof item !== 'object') return;
        const stepTitle = String(item.title || '').trim();
        if (!stepTitle) return;
        const rawNodes = Array.isArray(item.nodes) ? item.nodes : [];
        const validNodeLabels = [];
        for (let i = 0; i < rawNodes.length; i++) {
          const n = rawNodes[i];
          if (n && typeof n === 'object') {
            const nid = String(n.id || '').trim();
            const nlabel = String(n.label || '').trim();
            if (nid && nlabel) validNodeLabels.push(nlabel);
          } else if (typeof n === 'string' && n.trim()) {
            validNodeLabels.push(n.trim());
          }
        }
        if (validNodeLabels.length === 0) return;
        const edges = Array.isArray(item.edges)
          ? item.edges.filter(function (e) {
              return e && typeof e === 'object' && String(e.from || '').trim() && String(e.to || '').trim();
            }).map(function (e) {
              return {
                from: String(e.from).trim(),
                to: String(e.to).trim(),
                relation: String(e.relation || 'leads to').trim()
              };
            })
          : [];
        const keywords = Array.isArray(item.acceptableKeywords) && item.acceptableKeywords.length
          ? item.acceptableKeywords.map(function (k) { return String(k || '').trim().toLowerCase(); }).filter(Boolean)
          : ['because', 'rate', 'law', 'equal', 'change', 'zero', 'same', 'gradient', 'enzyme', 'resonance'];

        steps.push({
          badge: 'Step ' + (steps.length + 1) + ' · AI Live',
          title: stepTitle,
          diagramKind: kinds[idx % kinds.length],
          diagramNodes: validateDiagramNodes(validNodeLabels, detected),
          edges: edges,
          formula: String(item.keyFormulaOrPathway || item.formula || '').trim() || ('Core principle: ' + stepTitle),
          callout: [
            String(item.explanation || item.callout || '').trim(),
            item.examTrap ? ('Exam Trap: ' + String(item.examTrap).trim()) : ''
          ].filter(Boolean).join(' '),
          examTrap: String(item.examTrap || '').trim(),
          gate: {
            prompt: String(item.recallQuestion || item.prompt || 'Explain why this step works in 1 line.').trim(),
            keywords: keywords,
            hint: String(item.hint || 'Focus on the governing pathway or equation above.').trim(),
            revealAnswer: String(item.expectedAnswer || item.revealAnswer || 'Step holds from the governing principle above.').trim()
          }
        });
      });

      if (steps.length === 0) return null;
      return normalizeDeck({
        source: 'gemini',
        id: 'gemini-' + Date.now(),
        subject: detected,
        title: String(parsed.conceptTitle || topicTitle).trim() || topicTitle,
        steps: steps
      });
    } catch (e) {
      return null;
    }
  }

  async function maybeEnhanceDeckWithGemini(topicTitle, subject, apiKey, contextMeta) {
    const meta = Object.assign({ title: topicTitle, subject: subject }, contextMeta || {});
    const fallback = buildTopicDeck(topicTitle, subject, meta.tags);
    const key = String(apiKey || '').trim();
    if (!key || typeof fetch !== 'function') return fallback;
    const detected = detectSubject(topicTitle, subject, meta.tags);
    try {
      const weakSubjects = Array.isArray(meta.weakSubjects) && meta.weakSubjects.length
        ? meta.weakSubjects.join(', ')
        : 'None flagged';
      const examTarget = String(meta.examTarget || 'JEE / NEET').trim();
      const channel = String(meta.channel || 'YouTube Educator').trim();
      const currentSec = Math.max(0, Math.floor(Number(meta.currentSec) || 0));
      const doubtText = String(meta.doubtText || '').trim();
      const prompt = [
        'Return ONLY valid JSON matching schemaVersion 1.',
        'Schema: {"schemaVersion":1,"conceptTitle":"string","steps":[{"title":"string","explanation":"concise 1-2 line explanation","nodes":[{"id":"n1","label":"non-empty label"},{"id":"n2","label":"non-empty label"},{"id":"n3","label":"non-empty label"}],"edges":[{"from":"n1","to":"n2","relation":"verb"}],"keyFormulaOrPathway":"formula or pathway","examTrap":"common trap","recallQuestion":"1-line check","hint":"1-line hint","expectedAnswer":"concise answer","acceptableKeywords":["kw1","kw2"]}]}.',
        'Topic: "' + topicTitle + '" (' + detected + ') | Channel: "' + channel + '" | TimestampSec: ' + currentSec + '.',
        'Student profile: Target=' + examTarget + ', WeakSubjects=' + weakSubjects + '.',
        doubtText ? ('Specific student doubt: "' + doubtText + '"') : 'Explain this exact lecture moment clearly with 2-3 steps.'
      ].join('\n');

      const endpoint = buildGeminiEndpoint(key, meta.model || DEFAULT_GEMINI_MODEL);
      const res = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          contents: [{ role: 'user', parts: [{ text: prompt }] }],
          generationConfig: {
            temperature: 0.3,
            maxOutputTokens: 1400,
            responseMimeType: 'application/json'
          }
        })
      });
      if (!res.ok) return fallback;
      const data = await res.json();
      const raw = data && data.candidates && data.candidates[0] &&
        data.candidates[0].content && data.candidates[0].content.parts &&
        data.candidates[0].content.parts[0] && data.candidates[0].content.parts[0].text;
      const parsed = parseDynamicWhiteboardJson(raw, meta);
      return parsed || fallback;
    } catch (e) {
      return fallback;
    }
  }

  const api = {
    DEFAULT_GEMINI_MODEL: DEFAULT_GEMINI_MODEL,
    DEMO_DECKS: DEMO_DECKS,
    detectSubject: detectSubject,
    validateDiagramNodes: validateDiagramNodes,
    buildGeminiEndpoint: buildGeminiEndpoint,
    buildTopicDeck: buildTopicDeck,
    parseDynamicWhiteboardJson: parseDynamicWhiteboardJson,
    renderDiagramSvg: renderDiagramSvg,
    evaluateRecallAttempt: evaluateRecallAttempt,
    createWhiteboardSession: createWhiteboardSession,
    maybeEnhanceDeckWithGemini: maybeEnhanceDeckWithGemini
  };

  root.AiSocraticWhiteboard = api;
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
})(typeof window !== 'undefined' ? window : globalThis);
