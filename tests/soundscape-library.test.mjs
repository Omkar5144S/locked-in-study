import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

import {
  SOUNDSCAPE_LIBRARY,
  SOUNDSCAPE_IDS,
  SOUNDSCAPE_CATEGORIES,
  SOUNDSCAPE_ALIASES,
  resolveSoundscapeId,
  getSoundscape,
  getSoundscapesByCategory
} from '../src/js/soundscape-library.js';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

const EXPECTED_LABELS = [
  'Brown Noise',
  'Pink Noise',
  'White Noise',
  'Heavy Rain',
  'Distant Thunder',
  'Crackling Fireplace',
  'Deep Space Drone',
  'Library Ambience',
  'Forest Wind',
  'Ocean Waves',
  'Tibetan Singing Bowl',
  'Binaural 40Hz Gamma Focus',
  'Coffee Shop Murmur',
  'Night Crickets'
];

test('all 14 procedural soundscapes are registered with unique ids', () => {
  assert.equal(SOUNDSCAPE_LIBRARY.length, 14);
  assert.equal(SOUNDSCAPE_IDS.length, 14);
  assert.equal(new Set(SOUNDSCAPE_IDS).size, 14, 'ids must be unique');
  assert.deepEqual(SOUNDSCAPE_LIBRARY.map((entry) => entry.label), EXPECTED_LABELS);
});

test('every soundscape exposes valid UI metadata and a renderable engine', () => {
  for (const entry of SOUNDSCAPE_LIBRARY) {
    assert.match(entry.id, /^[a-z0-9]+(-[a-z0-9]+)*$/, `slug id: ${entry.id}`);
    assert.ok(entry.label && entry.label.trim().length >= 3, `label for ${entry.id}`);
    assert.ok(SOUNDSCAPE_CATEGORIES.includes(entry.category), `category for ${entry.id}`);
    assert.match(entry.engine, /^play[A-Z][A-Za-z0-9]+$/, `engine for ${entry.id}`);
    assert.ok(entry.targetGain > 0 && entry.targetGain <= 1, `targetGain for ${entry.id}`);
    assert.ok(entry.description && entry.description.length >= 20, `description for ${entry.id}`);
  }
  assert.equal(getSoundscapesByCategory('noise').length, 3);
  assert.equal(getSoundscapesByCategory('binaural').length, 1);
  assert.equal(getSoundscapesByCategory('nature').length, 6);
  assert.equal(getSoundscapesByCategory('ambient').length, 4);
});

test('legacy preset ids resolve to the current library entries', () => {
  for (const [alias, target] of Object.entries(SOUNDSCAPE_ALIASES)) {
    assert.ok(SOUNDSCAPE_IDS.includes(target), `${alias} -> ${target}`);
    assert.equal(resolveSoundscapeId(alias), target);
    assert.equal(getSoundscape(alias)?.id, target);
  }
  assert.equal(resolveSoundscapeId('rain'), 'heavy-rain');
  assert.equal(resolveSoundscapeId('green'), 'forest-wind');
  assert.equal(resolveSoundscapeId('gamma'), 'gamma-binaural');
  assert.equal(resolveSoundscapeId('heavy-rain'), 'heavy-rain');
  assert.equal(resolveSoundscapeId('  PINK  '), 'pink');
  assert.equal(resolveSoundscapeId('not-a-sound'), '');
  assert.equal(getSoundscape('not-a-sound'), null);
});

test('soundscape library is fully offline (no network or file sources)', () => {
  const src = read('src/js/soundscape-library.js');
  assert.doesNotMatch(src, /https?:\/\//);
  assert.doesNotMatch(src, /new Audio\(|\.mp3|\.wav|fetch\(/);
});

test('StudyNoise registers all 14 soundscapes and exposes their engines', async () => {
  globalThis.document = {
    addEventListener() {},
    removeEventListener() {},
    getElementById() { return null; },
    querySelector() { return null; },
    hidden: false,
    readyState: 'complete'
  };
  globalThis.localStorage = {
    getItem() { return null; },
    setItem() {},
    removeItem() {}
  };
  globalThis.window = {
    addEventListener() {},
    removeEventListener() {},
    localStorage: globalThis.localStorage
  };

  await import('../src/js/noise-generator.js');

  const noise = globalThis.window.StudyNoise;
  assert.ok(noise, 'window.StudyNoise should be constructed');
  assert.equal(noise.soundscapes.length, 14);
  assert.equal(noise.getSoundscapes().length, 14);

  for (const entry of SOUNDSCAPE_LIBRARY) {
    assert.equal(typeof noise[entry.engine], 'function', `${entry.id} engine ${entry.engine} must exist`);
  }
  // getSoundscapes() hands out copies so UI code cannot mutate the registry.
  const copy = noise.getSoundscapes();
  copy[0].label = 'mutated';
  assert.equal(noise.soundscapes[0].label, 'Brown Noise');
});

test('every soundscape engine fades its gain in and out instead of hard-starting', () => {
  const src = read('src/js/noise-generator.js');
  assert.match(src, /_fadeInGain\(target, rampSeconds = 0\.35\)/);
  assert.match(src, /exponentialRampToValueAtTime\(0\.0001, now \+ 0\.2\)/);
  assert.match(src, /_createLoop\(seconds, fill\)/);
  assert.match(src, /_startLoop\(buffer, \{/);

  for (const entry of SOUNDSCAPE_LIBRARY) {
    const body = src.match(new RegExp(`\\n  ${entry.engine}\\([^)]*\\) \\{([\\s\\S]*?)\\n  \\}`));
    assert.ok(body, `${entry.engine} body should be present`);
    assert.match(body[1], /_fadeInGain\(|_startLoop\(|_startBinaural\(/, `${entry.id} must use a ramped gain`);
  }
});

test('both binaural presets share one stereo panner path and the mixer follows the master volume', () => {
  const noise = read('src/js/noise-generator.js');
  assert.equal((noise.match(/createStereoPanner\(\)/g) || []).length, 2, 'only _startBinaural may pan');
  assert.match(noise, /_startBinaural\(hzLeft, hzRight\) \{/);

  const beats = noise.match(/\n  playBinauralBeats\(.*?\) \{([\s\S]*?)\n  \}/);
  assert.ok(beats, 'playBinauralBeats body');
  assert.match(beats[1], /this\._startBinaural\(baseHz, baseHz \+ beatHz\)/);

  const gamma = noise.match(/\n  playGammaBinaural\(\) \{([\s\S]*?)\n  \}/);
  assert.ok(gamma, 'playGammaBinaural body');
  assert.match(gamma[1], /this\._startBinaural\(200, 240\)/);

  assert.match(noise, /_emitAudioEvent\('study-noise:volume'/);
  assert.match(noise, /_emitAudioEvent\('study-noise:stop'\)/);

  const premium = read('src/js/premium-features.js');
  assert.match(premium, /gain\.connect\(mixMaster\)/, 'mixer layers route through the master gain');
  assert.match(premium, /function mixerMasterLevel\(\) \{[\s\S]*?noise\.volume/, 'master level comes from StudyNoise.volume');
  assert.match(premium, /addEventListener\('study-noise:volume'/);
  assert.match(premium, /addEventListener\('study-noise:stop'/);
  assert.match(premium, /gain\.gain\.value = vol \* 0\.25 \* mixerMasterLevel\(\)/);
});

test('soundscape markup renders exactly the 14 registered presets', () => {
  const html = read('src/index.html');
  const dataNoise = [...html.matchAll(/class="btn-noise-preset" data-noise="([^"]+)"/g)].map((m) => m[1]);
  assert.equal(dataNoise.length, 14);
  assert.equal(new Set(dataNoise).size, 14);
  assert.deepEqual([...dataNoise].sort(), [...SOUNDSCAPE_IDS].sort());
  assert.match(html, /14 procedural Web Audio soundscapes/);

  const sliders = [...html.matchAll(/class="mixer-layer-slider" data-layer="([^"]+)"/g)].map((m) => m[1]);
  assert.equal(sliders.length, 2, 'dual-layer mixer needs two independent sliders');
  assert.deepEqual(sliders, ['heavy-rain', 'brown']);
  assert.equal((html.match(/aria-label="[^"]*layer volume"/g) || []).length, 2);
});

test('responsive Obsidian polish guarantees no horizontal overflow and 44px touch targets', () => {
  const css = read('src/styles/main.css');
  assert.match(css, /#audio-tab-soundscapes,[\s\S]*?overflow-x: hidden;/);
  assert.match(css, /\.btn-noise-preset \{\n  min-height: 44px;/);
  assert.match(css, /\.mixer-layer-row \.mixer-layer-slider \{[\s\S]*?min-height: 44px;/);
  assert.match(css, /\[data-theme="dark"\] \.noise-panel-box \{\n  background: #121620;/);
  assert.match(css, /--bg-base: #090B10;/);
  assert.match(css, /@media \(max-width: 420px\) \{[\s\S]*?\.noise-buttons-grid \{\n    grid-template-columns: 1fr;/);
});
