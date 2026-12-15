/**
 * video-roadmap.js
 * Pillar 3: Smart Long-Video Cutter & Study Roadmap Maker (v2.2.0).
 * Subject-aware slicing for Biology, Chemistry, Physics, Maths, and IP/Coding lectures.
 */
(function (root) {
  'use strict';

  const STORAGE_KEY = 'lockedin_ai_companion_roadmap_v1';

  const DEMO_LECTURES = [
    {
      videoId: 'bhiW5wR6n7E',
      title: 'Rotational Motion Complete One-Shot (JEE Physics)',
      subject: 'Physics',
      durationSec: 4680 // 1h 18m
    },
    {
      videoId: '8p1z7xM2q9K',
      title: 'Breathing & Exchange of Gases One-Shot (NEET Biology)',
      subject: 'Biology',
      durationSec: 3240 // 54m
    },
    {
      videoId: '3vK9pL4mN2Q',
      title: 'Definite Integration & King Property Masterclass',
      subject: 'Maths',
      durationSec: 3900 // 1h 05m
    }
  ];

  const PHASE_MAP = {
    'Biology': [
      { tag: 'NCERT Core Terms & Organelles', focus: 'Map definitions, structures & NCERT lines', q: 'Summarize this biological mechanism in 1 line without looking.' },
      { tag: 'Physiological Pathway & Steps', focus: 'Trace substrate -> intermediate -> output flow', q: 'Which enzyme, gradient, or hormone drives this step?' },
      { tag: 'NCERT Diagrams & Exceptions', focus: 'Label diagrams, cofactors & bold NCERT facts', q: 'Name 1 NCERT exception or regulatory site from this block.' },
      { tag: 'NEET PYQ & Assertion-Reason', focus: 'Eliminate distractors & check NCERT wording', q: 'Which NCERT fact directly resolves the assertion trap?' }
    ],
    'Organic Chemistry': [
      { tag: 'Reagents & Electronic Effects', focus: 'Track +M/-M, +I/-I & steric hindrance', q: 'Which nucleophile or electrophile drives this reaction?' },
      { tag: 'Mechanism & Intermediates', focus: 'Follow arrow pushing & carbocation stability', q: 'What intermediate forms and can it rearrange?' },
      { tag: 'Stereo & Regioselectivity', focus: 'Check R/S inversion, syn/anti & Markovnikov', q: 'How does stereochemistry decide the major product?' },
      { tag: 'Named Reactions & Conversions', focus: 'Chain multi-step synthetic pathways', q: 'Which selective reagent prevents unwanted side products?' }
    ],
    'Physical Chemistry': [
      { tag: 'System Setup & Sign Convention', focus: 'Verify state variables, units & standard states', q: 'State the governing equation and sign convention here.' },
      { tag: 'Derivations & Approximations', focus: 'Track ideal limits & small-x conditions', q: 'When does the small-x approximation fail here?' },
      { tag: 'Graphs, Units & R Constants', focus: 'Check Kelvin, J/mol & L-atm unit swaps', q: 'What unit conversion trap appears most in this topic?' },
      { tag: 'Numerical & PYQ Sprint', focus: 'Fast ratio & log estimation drills', q: 'What ratio shortcut sped up the solved numerical?' }
    ],
    'Inorganic Chemistry': [
      { tag: 'Periodic & Bonding Basics', focus: 'Track size, electronegativity & oxidation state', q: 'Explain the core periodic or hybridization rule in 1 line.' },
      { tag: 'Coordination & CFT Split', focus: 'Count d-electrons, ligand strength & spin', q: 'How does ligand strength change pairing and magnetism?' },
      { tag: 'NCERT Reactions & Exceptions', focus: 'Flag anomalous trends, colours & ores', q: 'Name 1 classic NCERT exception or colour test here.' },
      { tag: 'Direct NCERT PYQ Recall', focus: 'Rapid elimination by oxidation & stability', q: 'Which trend exception settled the PYQ?' }
    ],
    'Maths': [
      { tag: 'Domain & Visual Intuition', focus: 'Sketch curve, check domain & symmetry', q: 'What domain restriction or symmetry applies first?' },
      { tag: 'Standard Forms & Identities', focus: 'Spot algebraic substitutions & transforms', q: 'Which substitution collapses the expression fastest?' },
      { tag: 'Boundary & Extraneous Traps', focus: 'Check endpoints, division by zero & squaring', q: 'Name 1 boundary check where extraneous roots appear.' },
      { tag: 'JEE Pattern & Shortcut Sprint', focus: 'Apply symmetry & graphical shortcuts', q: 'What pattern signaled the fastest solution method?' }
    ],
    'IP / Coding': [
      { tag: 'Spec, Types & Schema', focus: 'Check input types, keys & constraints', q: 'What data structure or SQL key models this problem?' },
      { tag: 'Core Logic, Loops & Queries', focus: 'Trace clause order, joins & state updates', q: 'Trace what changes on each loop step or query clause.' },
      { tag: 'Edge Cases & Complexity', focus: 'Test NULLs, empty inputs & index bounds', q: 'Name 1 edge case (NULL, empty, off-by-one) that breaks naive code.' },
      { tag: 'Dry-Run Output & Debug', focus: 'Predict exact output & Big-O complexity', q: 'What is the time complexity and exact dry-run output?' }
    ],
    'Physics': [
      { tag: 'Theory & Core Intuition', focus: 'Build mental model & free-body setup', q: 'Summarize the core law from this block in 1 line.' },
      { tag: 'Derivations & Key Formulas', focus: 'Track assumptions & boundary conditions', q: 'Which variable cancels out or stays conserved in this derivation?' },
      { tag: 'Edge Cases & Conceptual Traps', focus: 'Spot sign flips & non-ideal cases', q: 'Name one common exam trap shown in this section.' },
      { tag: 'PYQ Sprint & Mixed Problems', focus: 'Timed application & speed checks', q: 'What was the fastest shortcut used in the solved PYQ?' }
    ]
  };

  function detectSubject(title, subject, tags) {
    if (root.AiSocraticWhiteboard && typeof root.AiSocraticWhiteboard.detectSubject === 'function') {
      return root.AiSocraticWhiteboard.detectSubject(title, subject, tags);
    }
    const low = (String(title || '') + ' ' + String(subject || '')).toLowerCase();
    if (low.includes('bio') || low.includes('neet') || low.includes('alveol') || low.includes('respirat')) return 'Biology';
    if (low.includes('organic')) return 'Organic Chemistry';
    if (low.includes('inorganic')) return 'Inorganic Chemistry';
    if (low.includes('chem')) return 'Physical Chemistry';
    if (low.includes('python') || low.includes('sql') || low.includes('coding') || low.includes('informatics')) return 'IP / Coding';
    if (low.includes('math') || low.includes('integr') || low.includes('calcul')) return 'Maths';
    return 'Physics';
  }

  function extractYouTubeId(input) {
    const raw = String(input || '').trim();
    if (!raw) return '';
    if (/^[a-zA-Z0-9_-]{11}$/.test(raw)) return raw;
    try {
      const normalized = raw.startsWith('http') ? raw : 'https://' + raw;
      const u = new URL(normalized);
      if (u.hostname.includes('youtu.be')) {
        return (u.pathname.split('/').filter(Boolean)[0] || '').slice(0, 11);
      }
      const v = u.searchParams.get('v');
      if (v) return v.slice(0, 11);
      const parts = u.pathname.split('/').filter(Boolean);
      const idx = parts.findIndex(function (p) { return p === 'embed' || p === 'live' || p === 'shorts'; });
      if (idx >= 0 && parts[idx + 1]) return parts[idx + 1].slice(0, 11);
    } catch (e) {
      const m = raw.match(/(?:v=|youtu\.be\/|embed\/|live\/)([a-zA-Z0-9_-]{11})/);
      if (m) return m[1];
    }
    return '';
  }

  function formatTimestamp(totalSeconds) {
    const sec = Math.max(0, Math.floor(Number(totalSeconds) || 0));
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    const s = sec % 60;
    const pad = function (n) { return n < 10 ? '0' + n : String(n); };
    if (h > 0) return h + ':' + pad(m) + ':' + pad(s);
    return pad(m) + ':' + pad(s);
  }

  function buildLectureBlocks(options) {
    const opts = options || {};
    const videoId = opts.videoId || DEMO_LECTURES[0].videoId;
    const title = String(opts.title || DEMO_LECTURES[0].title).trim();
    const detectedSubject = detectSubject(title, opts.subject || '', opts.tags || []);
    const durationSec = Math.max(600, Number(opts.durationSec) || 3600);

    // Choose 2 chunks for <25m, 3 chunks for 25-70m, 4 chunks for >70m
    const chunkCount = durationSec >= 4200 ? 4 : (durationSec >= 1500 ? 3 : 2);
    const phaseLabels = PHASE_MAP[detectedSubject] || PHASE_MAP.Physics;

    const blocks = [];
    const slice = Math.floor(durationSec / chunkCount);
    for (let i = 0; i < chunkCount; i++) {
      const startSec = i * slice;
      const endSec = i === chunkCount - 1 ? durationSec : (i + 1) * slice;
      const meta = phaseLabels[i % phaseLabels.length];
      const partNum = i + 1;

      blocks.push({
        id: videoId + '_part_' + partNum,
        type: 'video',
        partNumber: partNum,
        title: 'Part ' + partNum + ': ' + meta.tag,
        rangeLabel: formatTimestamp(startSec) + ' - ' + formatTimestamp(endSec),
        startSec: startSec,
        endSec: endSec,
        focusHint: meta.focus,
        topicTitle: title,
        subject: detectedSubject
      });

      blocks.push({
        id: videoId + '_recall_' + partNum,
        type: 'recall',
        partNumber: partNum,
        title: '5-min Active Recall & Practice Check',
        rangeLabel: 'Checkpoint #' + partNum,
        startSec: endSec,
        endSec: endSec,
        focusHint: meta.q,
        topicTitle: title,
        subject: detectedSubject
      });
    }

    return {
      videoId: videoId,
      title: title,
      subject: detectedSubject,
      durationSec: durationSec,
      blocks: blocks
    };
  }

  function safeReadStore() {
    try {
      if (root.StorageGuard && typeof root.StorageGuard.safeGet === 'function') {
        const res = root.StorageGuard.safeGet(STORAGE_KEY);
        return res && res.ok && res.value ? JSON.parse(res.value) : {};
      }
      if (typeof localStorage !== 'undefined') {
        const raw = localStorage.getItem(STORAGE_KEY);
        return raw ? JSON.parse(raw) : {};
      }
    } catch (e) { /* noop */ }
    return {};
  }

  function safeWriteStore(data) {
    try {
      const serialized = JSON.stringify(data || {});
      if (root.StorageGuard && typeof root.StorageGuard.safeSet === 'function') {
        root.StorageGuard.safeSet(STORAGE_KEY, serialized);
        return true;
      }
      if (typeof localStorage !== 'undefined') {
        localStorage.setItem(STORAGE_KEY, serialized);
        return true;
      }
    } catch (e) { /* noop */ }
    return false;
  }

  function loadCompletedMap(videoId) {
    const store = safeReadStore();
    const list = store && Array.isArray(store[videoId]) ? store[videoId] : [];
    const map = {};
    list.forEach(function (id) { map[id] = true; });
    return map;
  }

  function toggleBlockDone(videoId, blockId, forceState) {
    const store = safeReadStore();
    const current = Array.isArray(store[videoId]) ? store[videoId].slice() : [];
    const exists = current.indexOf(blockId) !== -1;
    const nextDone = typeof forceState === 'boolean' ? forceState : !exists;
    if (nextDone && !exists) current.push(blockId);
    if (!nextDone && exists) current.splice(current.indexOf(blockId), 1);
    store[videoId] = current;
    safeWriteStore(store);
    const map = {};
    current.forEach(function (id) { map[id] = true; });
    return map;
  }

  function computeProgress(roadmap, completedMap) {
    const blocks = (roadmap && roadmap.blocks) || [];
    if (!blocks.length) return { done: 0, total: 0, percent: 0, nextBlock: null };
    let done = 0;
    let nextBlock = null;
    for (let i = 0; i < blocks.length; i++) {
      if (completedMap && completedMap[blocks[i].id]) {
        done++;
      } else if (!nextBlock) {
        nextBlock = blocks[i];
      }
    }
    return {
      done: done,
      total: blocks.length,
      percent: Math.round((done / blocks.length) * 100),
      nextBlock: nextBlock || blocks[blocks.length - 1]
    };
  }

  const api = {
    DEMO_LECTURES: DEMO_LECTURES,
    detectSubject: detectSubject,
    extractYouTubeId: extractYouTubeId,
    formatTimestamp: formatTimestamp,
    buildLectureBlocks: buildLectureBlocks,
    loadCompletedMap: loadCompletedMap,
    toggleBlockDone: toggleBlockDone,
    computeProgress: computeProgress
  };

  root.AiVideoRoadmap = api;
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
})(typeof window !== 'undefined' ? window : globalThis);
