/**
 * video-roadmap.js
 * Pillar 3: Smart Long-Video Cutter & Study Roadmap Maker.
 * Slices long YouTube lectures into digestible concept blocks + 5-min
 * Active-Recall checkpoints, tracks completion, and jumps to exact timestamps.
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
      title: 'Electrostatics & Gauss Law Deep Dive',
      subject: 'Physics',
      durationSec: 3240 // 54m
    },
    {
      videoId: '3vK9pL4mN2Q',
      title: 'Definite Integration & King Property Masterclass',
      subject: 'Maths',
      durationSec: 3900 // 1h 05m
    }
  ];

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
    const subject = String(opts.subject || 'Study').trim();
    const durationSec = Math.max(600, Number(opts.durationSec) || 3600);

    // Choose 2 chunks for <25m, 3 chunks for 25-70m, 4 chunks for >70m
    const chunkCount = durationSec >= 4200 ? 4 : (durationSec >= 1500 ? 3 : 2);
    const phaseLabels = [
      { tag: 'Theory & Core Intuition', focus: 'Build mental model & free-body setup', q: 'Summarize the core law from this block in 1 line.' },
      { tag: 'Derivations & Key Formulas', focus: 'Track assumptions & boundary conditions', q: 'Which variable cancels out or stays conserved in this derivation?' },
      { tag: 'Edge Cases & Conceptual Traps', focus: 'Spot sign flips & non-ideal cases', q: 'Name one common exam trap shown in this section.' },
      { tag: 'PYQ Sprint & Mixed Problems', focus: 'Timed application & speed checks', q: 'What was the fastest shortcut used in the solved PYQ?' }
    ];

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
        subject: subject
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
        subject: subject
      });
    }

    return {
      videoId: videoId,
      title: title,
      subject: subject,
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
