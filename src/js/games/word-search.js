/**
 * js/games/word-search.js
 * 8x8 Word Search with study-themed words, click-drag & keyboard selection, timer & best time.
 */
(function () {
  window.Games = window.Games || {};

  const BEST_KEY = 'lockedin_brain_wordsearch_best';
  const WORD_POOL = ['FOCUS', 'STUDY', 'BRAIN', 'CALM', 'LOGIC', 'RECALL', 'NOTES', 'FLOW', 'QUIZ', 'GOAL'];
  const SIZE = 8;

  let container = null;
  let timerId = null;

  function formatSec(s) {
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  }

  function buildGrid(rng) {
    const grid = new Array(SIZE * SIZE).fill('');
    const words = [...WORD_POOL].sort(() => rng() - 0.5).slice(0, 6);
    const placed = [];
    const dirs = [
      [0, 1],  // horizontal
      [1, 0],  // vertical
      [1, 1]   // diagonal
    ];

    for (const w of words) {
      let ok = false;
      for (let attempt = 0; attempt < 60 && !ok; attempt++) {
        const [dr, dc] = dirs[Math.floor(rng() * dirs.length)];
        const r0 = Math.floor(rng() * SIZE);
        const c0 = Math.floor(rng() * SIZE);
        const rEnd = r0 + dr * (w.length - 1);
        const cEnd = c0 + dc * (w.length - 1);
        if (rEnd < 0 || rEnd >= SIZE || cEnd < 0 || cEnd >= SIZE) continue;

        let canPlace = true;
        for (let i = 0; i < w.length; i++) {
          const ch = grid[(r0 + dr * i) * SIZE + (c0 + dc * i)];
          if (ch !== '' && ch !== w[i]) { canPlace = false; break; }
        }
        if (canPlace) {
          const cells = [];
          for (let i = 0; i < w.length; i++) {
            const idx = (r0 + dr * i) * SIZE + (c0 + dc * i);
            grid[idx] = w[i];
            cells.push(idx);
          }
          placed.push({ word: w, cells, found: false });
          ok = true;
        }
      }
    }

    const alpha = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
    for (let i = 0; i < grid.length; i++) {
      if (!grid[i]) grid[i] = alpha[Math.floor(rng() * alpha.length)];
    }
    return { grid, placed };
  }

  function mount(el, opts = {}) {
    container = el;
    startNew(opts.seed || null, !!opts.isDaily);
  }

  function unmount() {
    if (timerId) { clearInterval(timerId); timerId = null; }
    if (container) container.innerHTML = '';
    container = null;
  }

  function startNew(seed = null, isDaily = false) {
    if (timerId) { clearInterval(timerId); timerId = null; }
    const rng = (seed && window.Games.seededRandom) ? window.Games.seededRandom(seed) : Math.random;
    const { grid, placed } = buildGrid(rng);
    const foundCells = new Set();
    let dragging = false;
    let startIdx = -1;
    let selected = [];
    let seconds = 0;
    let solved = false;
    const best = localStorage.getItem(BEST_KEY);

    container.innerHTML = `
      <div class="bgym-toolbar">
        <span class="bgym-title">🔤 Word Search${isDaily ? ' (Daily)' : ''}</span>
        <div class="bgym-actions">
          <button type="button" id="ws-new" class="mod-btn" aria-label="New Word Search">New</button>
        </div>
      </div>
      <div class="bgym-stats">
        <span id="ws-time">Time: 0:00</span>
        <span>${best ? `Best: ${formatSec(parseInt(best, 10))}` : 'Best: —'}</span>
      </div>
      <div id="ws-words" class="ws-words-row"></div>
      <div id="ws-grid" class="ws-grid" role="grid" aria-label="8 by 8 Word Search grid"></div>
    `;

    const gridEl = container.querySelector('#ws-grid');
    const wordsEl = container.querySelector('#ws-words');
    const timeEl = container.querySelector('#ws-time');

    timerId = setInterval(() => {
      if (!solved) {
        seconds++;
        if (timeEl) timeEl.textContent = `Time: ${formatSec(seconds)}`;
      }
    }, 1000);

    function renderWords() {
      wordsEl.innerHTML = placed.map((p) =>
        `<span class="ws-word-chip ${p.found ? 'ws-word-found' : ''}">${p.word}</span>`
      ).join('');
    }

    function getLineIndices(a, b) {
      const r1 = Math.floor(a / SIZE), c1 = a % SIZE;
      const r2 = Math.floor(b / SIZE), c2 = b % SIZE;
      const dr = r2 - r1, dc = c2 - c1;
      if (dr !== 0 && dc !== 0 && Math.abs(dr) !== Math.abs(dc)) return [a];
      const steps = Math.max(Math.abs(dr), Math.abs(dc));
      if (steps === 0) return [a];
      const sr = Math.sign(dr), sc = Math.sign(dc);
      const out = [];
      for (let i = 0; i <= steps; i++) out.push((r1 + sr * i) * SIZE + (c1 + sc * i));
      return out;
    }

    function checkSelection(indices) {
      const str = indices.map((i) => grid[i]).join('');
      const match = placed.find((p) => !p.found && p.word === str);
      if (match) {
        match.found = true;
        indices.forEach((i) => foundCells.add(i));
        renderWords();
        if (placed.every((p) => p.found)) {
          solved = true;
          clearInterval(timerId);
          timerId = null;
          const prev = parseInt(localStorage.getItem(BEST_KEY) || '99999', 10);
          if (seconds < prev) localStorage.setItem(BEST_KEY, String(seconds));
          if (isDaily && window.Games.completeDaily) window.Games.completeDaily();
          else window.Games.notifySolved?.('Word Search');
        }
      }
    }

    function updateGridClasses() {
      const selSet = new Set(selected);
      gridEl.querySelectorAll('.ws-cell').forEach((btn, idx) => {
        btn.classList.toggle('ws-sel', selSet.has(idx));
        btn.classList.toggle('ws-found', foundCells.has(idx));
      });
    }

    grid.forEach((ch, idx) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'ws-cell';
      btn.textContent = ch;
      btn.setAttribute('aria-label', `Row ${Math.floor(idx / SIZE) + 1} Col ${(idx % SIZE) + 1}, ${ch}`);

      btn.addEventListener('pointerdown', (e) => {
        if (solved) return;
        e.preventDefault();
        dragging = true;
        startIdx = idx;
        selected = [idx];
        updateGridClasses();
      });
      btn.addEventListener('pointerenter', () => {
        if (!dragging || solved) return;
        selected = getLineIndices(startIdx, idx);
        updateGridClasses();
      });
      btn.addEventListener('keydown', (e) => {
        if (e.key === ' ' || e.key === 'Enter') {
          e.preventDefault();
          if (startIdx === -1) {
            startIdx = idx;
            selected = [idx];
          } else {
            selected = getLineIndices(startIdx, idx);
            checkSelection(selected);
            startIdx = -1;
            selected = [];
          }
          updateGridClasses();
        }
      });
      gridEl.appendChild(btn);
    });

    const endDrag = () => {
      if (!dragging) return;
      dragging = false;
      checkSelection(selected);
      selected = [];
      startIdx = -1;
      updateGridClasses();
    };
    window.addEventListener('pointerup', endDrag, { once: false });

    container.querySelector('#ws-new').addEventListener('click', () => startNew(null, false));
    renderWords();
  }

  window.Games.wordSearch = { mount, unmount };
})();
