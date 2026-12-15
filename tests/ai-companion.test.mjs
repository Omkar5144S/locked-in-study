import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';

const ROOT = process.cwd();
const DIR = 'js/ai-companion';
const FILES = [
  'mascot-figurine.js',
  'socratic-whiteboard.js',
  'video-roadmap.js',
  'companion-overlay.js',
  'index.js'
];

function loadCompanionModules() {
  const store = new Map();
  const sandbox = {
    console,
    URL,
    Date,
    Math,
    JSON,
    setTimeout,
    clearTimeout,
    localStorage: {
      getItem: (k) => (store.has(k) ? store.get(k) : null),
      setItem: (k, v) => store.set(k, String(v)),
      removeItem: (k) => store.delete(k),
      clear: () => store.clear()
    }
  };
  sandbox.window = sandbox;
  sandbox.globalThis = sandbox;
  const ctx = vm.createContext(sandbox);
  for (const f of ['mascot-figurine.js', 'socratic-whiteboard.js', 'video-roadmap.js']) {
    const code = fs.readFileSync(path.join(ROOT, DIR, f), 'utf8');
    vm.runInContext(code, ctx, { filename: `${DIR}/${f}` });
  }
  return sandbox;
}

const { AiCompanionMascot: mascot, AiSocraticWhiteboard: whiteboard, AiVideoRoadmap: roadmap } = loadCompanionModules();

test('ai-companion files stay isolated inside js/ai-companion and wire once in index.html', () => {
  for (const f of FILES) {
    assert.ok(fs.existsSync(path.join(ROOT, DIR, f)), `missing ${DIR}/${f}`);
  }
  const actual = fs.readdirSync(path.join(ROOT, DIR)).sort();
  assert.deepEqual(actual, [...FILES].sort());

  const html = fs.readFileSync(path.join(ROOT, 'index.html'), 'utf8');
  assert.equal((html.match(/js\/ai-companion\/index\.js/g) || []).length, 1);
});

test('Pillar 1 mascot builds lightweight SVG figurine, Hinglish cues, and clamped zone coordinates', () => {
  const svg = mascot.buildMascotSvg('test');
  assert.match(svg, /<svg[^>]+viewBox="0 0 120 132"/);
  assert.match(svg, /data-part="arm-r"/);
  assert.match(svg, /data-part="head"/);
  assert.doesNotMatch(svg, /WebGL|THREE/i);

  const pausedCue = mascot.pickCue('paused', 0);
  assert.match(pausedCue, /Achha|Ruko|Break/i);

  const coords = mascot.resolveZoneCoords('whiteboard-step', 400, 320);
  assert.ok(coords.x >= 46 && coords.x <= 354);
  assert.ok(coords.y >= 54 && coords.y <= 266);
  assert.equal(coords.armPose, 'point-left');

  const angles = mascot.computeArmAngles('celebrate', 0.5);
  assert.ok(angles.leftShoulder > 100);
  assert.ok(angles.rightShoulder < -100);
});

test('Pillar 2 whiteboard gates next step until recall check or 1-attempt Hint/Reveal escape hatch', () => {
  const deck = whiteboard.buildTopicDeck('Rotational Motion Rolling', 'Physics');
  const session = whiteboard.createWhiteboardSession(deck);

  assert.equal(session.getStepIndex(), 0);
  assert.equal(session.canAdvance(), false);
  assert.equal(session.nextStep(), false);
  assert.equal(session.showHint().allowed, false, 'hint requires 1 attempt first');
  assert.equal(session.revealAndUnlock().allowed, false, 'reveal requires 1 attempt first');

  // 1st weak attempt unlocks Hint & Reveal Escape Hatch so student is never soft-locked
  const attempt1 = session.submitAttempt('no');
  assert.equal(attempt1.passed, false);
  assert.equal(session.canEscapeHatch(), true);
  assert.equal(session.showHint().allowed, true);
  assert.ok(session.revealAndUnlock().allowed);
  assert.equal(session.canAdvance(), true);
  assert.equal(session.nextStep(), true);
  assert.equal(session.getStepIndex(), 1);

  // Strong reasoning attempt unlocks immediately
  const attempt2 = session.submitAttempt('Acceleration decreases because larger moment of inertia demands more torque');
  assert.equal(attempt2.passed, true);
  assert.equal(session.canAdvance(), true);
});

test('Pillar 3 video roadmap extracts YouTube IDs, slices long lectures, and tracks completion', () => {
  assert.equal(roadmap.extractYouTubeId('https://www.youtube.com/watch?v=bhiW5wR6n7E&t=120s'), 'bhiW5wR6n7E');
  assert.equal(roadmap.extractYouTubeId('https://youtu.be/8p1z7xM2q9K'), '8p1z7xM2q9K');
  assert.equal(roadmap.formatTimestamp(4680), '1:18:00');
  assert.equal(roadmap.formatTimestamp(1455), '24:15');

  const plan = roadmap.buildLectureBlocks({
    videoId: 'bhiW5wR6n7E',
    title: 'Rotational Motion One-Shot',
    subject: 'Physics',
    durationSec: 4680
  });
  // 4 video chunks + 4 active recall checkpoints = 8 blocks
  assert.equal(plan.blocks.length, 8);
  assert.equal(plan.blocks[0].type, 'video');
  assert.equal(plan.blocks[0].startSec, 0);
  assert.equal(plan.blocks[1].type, 'recall');

  const doneAfterToggle = roadmap.toggleBlockDone('bhiW5wR6n7E', 'bhiW5wR6n7E_part_1', true);
  assert.equal(doneAfterToggle.bhiW5wR6n7E_part_1, true);

  const summary = roadmap.computeProgress(plan, { bhiW5wR6n7E_part_1: true, bhiW5wR6n7E_recall_1: true });
  assert.equal(summary.done, 2);
  assert.equal(summary.total, 8);
  assert.equal(summary.percent, 25);
  assert.equal(summary.nextBlock.id, 'bhiW5wR6n7E_part_2');
});

test('Sprint B subject-aware whiteboard and roadmap detect Biology, Chemistry, Coding and forbid blank nodes', () => {
  const bioDeck = whiteboard.buildTopicDeck('Breathing & Exchange of Gases (NEET)', 'Science');
  assert.equal(bioDeck.subject, 'Biology');
  assert.ok(bioDeck.steps.length >= 2);
  for (const step of bioDeck.steps) {
    assert.equal(step.diagramNodes.length, 3);
    assert.ok(step.diagramNodes.every((n) => typeof n === 'string' && n.trim().length > 0));
    assert.doesNotMatch(step.formula, /mg sin|conservation/i);
    assert.doesNotMatch(step.gate.prompt, /physical system/i);
  }
  assert.match(bioDeck.steps[0].diagramNodes.join(' '), /Alveolar Air/);
  assert.match(bioDeck.steps[0].diagramNodes.join(' '), /Oxyhemoglobin/);

  const svg = whiteboard.renderDiagramSvg('couple', bioDeck.steps[0].diagramNodes, 'Biology');
  assert.match(svg, /Alveolar Air/);
  assert.match(svg, /Oxyhemoglobin/);

  const validatedBlank = whiteboard.validateDiagramNodes(['', '  ', ''], 'Biology');
  assert.equal(validatedBlank.length, 3);
  assert.ok(validatedBlank.every((n) => n.trim().length > 0));

  const cases = [
    ['SN1 vs SN2 Reaction Mechanism', 'Organic Chemistry'],
    ['Electrochemistry Nernst Equation', 'Physical Chemistry'],
    ['Coordination Compounds VSEPR', 'Inorganic Chemistry'],
    ['SQL GROUP BY & Pandas DataFrame', 'IP / Coding'],
    ['Definite Integration Properties', 'Maths']
  ];
  for (const [title, expected] of cases) {
    const d = whiteboard.buildTopicDeck(title, '');
    assert.equal(d.subject, expected);
    for (const s of d.steps) {
      assert.ok(s.diagramNodes.every((n) => n.trim().length > 0), `blank node in ${title}`);
    }
  }

  const bioPlan = roadmap.buildLectureBlocks({
    videoId: 'bio999',
    title: 'Human Respiration & Alveolar Exchange',
    subject: 'Biology',
    durationSec: 3600
  });
  assert.equal(bioPlan.subject, 'Biology');
  assert.ok(bioPlan.blocks.some((b) => /NCERT/i.test(b.title) || /NCERT/i.test(b.focusHint)));
  assert.ok(bioPlan.blocks.every((b) => !/free-body/i.test(b.focusHint)));
});

test('Sprint C dynamic Gemini roadmap & whiteboard schema parsing, offline fallback, zero blank nodes, and unified model endpoint', async () => {
  assert.equal(roadmap.DEFAULT_GEMINI_MODEL, 'gemini-2.5-flash');
  assert.equal(whiteboard.DEFAULT_GEMINI_MODEL, 'gemini-2.5-flash');

  const endpointUrl = whiteboard.buildGeminiEndpoint('test_key_123');
  const parsedUrl = new URL(endpointUrl);
  assert.equal(parsedUrl.hostname, 'generativelanguage.googleapis.com');
  assert.match(parsedUrl.pathname, /\/v1beta\/models\/gemini-2\.5-flash:generateContent$/);
  assert.equal(parsedUrl.searchParams.get('key'), 'test_key_123');

  // Verify no stale gemini-3.8-flash references remain in app.js or study-hub.js
  const appJs = fs.readFileSync(path.join(ROOT, 'js/app.js'), 'utf8');
  const studyHubJs = fs.readFileSync(path.join(ROOT, 'js/study-hub.js'), 'utf8');
  assert.doesNotMatch(appJs, /gemini-3\.8-flash/);
  assert.doesNotMatch(studyHubJs, /gemini-3\.8-flash/);

  // 1. Valid Gemini JSON schema parsing for Roadmap
  const validRoadmapJson = JSON.stringify({
    schemaVersion: 1,
    videoId: 'bio_123',
    summary: 'Tailored NCERT alveolar exchange roadmap',
    blocks: [
      { id: 'p1', title: 'Partial Pressure Gradient', startSec: 0, endSec: 900, concept: 'pO2 104 vs 40 mmHg', focusPrompt: 'Why does O2 diffuse?' },
      { id: 'p2', title: 'Bohr Effect', startSec: 900, endSec: 1800, concept: 'Right shift with pCO2', focusPrompt: 'Which way does Hb curve shift?' }
    ]
  });
  const parsedMap = roadmap.parseDynamicRoadmapJson(validRoadmapJson, {
    videoId: 'bio_123',
    title: 'Breathing & Exchange of Gases',
    subject: 'Biology',
    durationSec: 1800
  });
  assert.ok(parsedMap);
  assert.equal(parsedMap.source, 'gemini');
  assert.equal(parsedMap.blocks.length, 4);

  // 2. Valid Gemini JSON schema parsing for Whiteboard + zero blank nodes even if 1 node label is blank
  const validWbJson = JSON.stringify({
    schemaVersion: 1,
    conceptTitle: 'Bohr Effect',
    steps: [
      {
        title: 'CO2 & H+ Shift',
        explanation: 'High pCO2 lowers pH and unloads O2.',
        nodes: [
          { id: 'n1', label: 'High Tissue pCO2' },
          { id: 'n2', label: '   ' },
          { id: 'n3', label: 'O2 Unloading' }
        ],
        edges: [{ from: 'n1', to: 'n3', relation: 'triggers' }],
        keyFormulaOrPathway: 'CO2 + H2O <-> H+ + HCO3-',
        examTrap: 'Bohr vs Haldane',
        recallQuestion: 'Which way does Hb curve shift?',
        hint: 'Check pH.',
        expectedAnswer: 'Right shift',
        acceptableKeywords: ['right', 'bohr']
      }
    ]
  });
  const parsedDeck = whiteboard.parseDynamicWhiteboardJson(validWbJson, {
    title: 'Breathing & Exchange of Gases',
    subject: 'Biology'
  });
  assert.ok(parsedDeck);
  assert.equal(parsedDeck.source, 'gemini');
  assert.equal(parsedDeck.steps.length, 1);
  assert.equal(parsedDeck.steps[0].diagramNodes.length, 3);
  assert.ok(parsedDeck.steps[0].diagramNodes.every((n) => typeof n === 'string' && n.trim().length > 0));

  // 3. Graceful fallback on malformed JSON or missing API key
  assert.equal(roadmap.parseDynamicRoadmapJson('{bad json', { videoId: 'x', title: 'Test', durationSec: 1200 }), null);
  assert.equal(whiteboard.parseDynamicWhiteboardJson('{bad json', { title: 'Test', subject: 'Physics' }), null);

  const offlineMap = await roadmap.generateDynamicRoadmap({
    videoId: 'offline_v1',
    title: 'Rotational Motion',
    subject: 'Physics',
    durationSec: 1800,
    apiKey: ''
  });
  assert.equal(offlineMap.source, 'offline');
  assert.ok(offlineMap.blocks.length > 0);

  const offlineDeck = await whiteboard.maybeEnhanceDeckWithGemini('Rotational Motion', 'Physics', '');
  assert.equal(offlineDeck.source, 'offline');
  assert.ok(offlineDeck.steps.every((s) => s.diagramNodes.every((n) => n.trim().length > 0)));
});
