/**
 * js/games/nonogram.js
 * 5x5 and 10x10 Nonogram (Picross) with row/column clues, fill/mark-X toggle, hint, undo, daily seed support.
 */
(function () {
  window.Games = window.Games || {};

  const BEST_KEY = 'lockedin_brain_nonogram_best';
  const PUZZLES_5 = [
    { name: 'Heart', grid: [0,1,0,1,0, 1,1,1,1,1, 1,1,1,1,1, 0,1,1,1,0, 0,0,1,0,0] },
    { name: 'Rocket', grid: [0,0,1,0,0, 0,1,1,1,0, 0,1,1,1,0, 1,1,0,1,1, 1,0,1,0,1] },
    { name: 'Smiley', grid: [0,1,0,1,0, 0,1,0,1,0, 0,0,0,0,0, 1,0,0,0,1, 0,1,1,1,0] },
    { name: 'Arrow', grid: [0,0,1,0,0, 0,1,1,1,0, 1,0,1,0,1, 0,0,1,0,0, 0,0,1,0,0] }
  ];

  const PUZZLES_10 = [
    {
      name: 'Crown',
      grid: [
        0,0,0,0,0,0,0,0,0,0,
        0,1,0,0,1,1,0,0,1,0,
        0,1,1,0,1,1,0,1,1,0,
        0,1,1,1,1,1,1,1,1,0,
        0,1,1,1,1,1,1,1,1,0,
        0,1,0,1,1,1,1,0,1,0,
        0,1,1,1,1,1,1,1,1,0,
        0,1,1,1,1,1,1,1,1,0,
        0,0,0,0,0,0,0,0,0,0,
        0,0,0,0,0,0,0,0,0,0
      ]
    },
    {
      name: 'Cup',
      grid: [
        0,0,1,0,1,0,1,0,0,0,
        0,0,0,1,0,1,0,0,0,0,
        0,1,1,1,1,1,1,1,0,0,
        0,1,1,1,1,1,1,1,1,0,
        0,1,1,1,1,1,1,1,0,1,
        0,1,1,1,1,1,1,1,1,0,
        0,0,1,1,1,1,1,0,0,0,
        0,1,1,1,1,1,1,1,0,0,
        0,0,0,0,0,0,0,0,0,0,
        0,0,0,0,0,0,0,0,0,0
      ]
    }
  ];

  let container = null;
  let timerId = null;

  function calcClues(arr) {
    const out = [];
    let run = 0;
    for (const v of arr) {
      if (v === 1) run++;
      else if (run > 0) { out.push(run); run = 0; }
    }
    if (run > 0) out.push(run);
    return out.length ? out.join(' ') : '0';
  }

  function mount(el, opts = {}) {
    container = el;
    const rng = (opts.seed && window.Games.seededRandom) ? window.Games.seededRandom(opts.seed) : Math.random;
    const idx = Math.floor(rng() * PUZZLES_5.length);
    startNew(5, idx, !!opts.isDaily);
  }

  function unmount() {
    if (timerId) { clearInterval(timerId); timerId = null; }
    if (container) container.innerHTML = '';
    container = null;
  }

  function startNew(size = 5, pIdx = 0, isDaily = false) {
    if (timerId) { clearInterval(timerId); timerId = null; }
    const pool = size === 10 ? PUZZLES_10 : PUZZLES_5;
    const puz = pool[pIdx % pool.length];
    const target = puz.grid;
    const total = size * size;
    const state = new Array(total).fill(0);
    const undoStack = [];
    let markXMode = false;
    let seconds = 0;
    let solved = false;

    const rowClues = [];
    const colClues = [];
    for (let r = 0; r < size; r++) rowClues.push(calcClues(target.slice(r * size, r * size + size)));
    for (let c = 0; c < size; c++) {
      const col = [];
      for (let r = 0; r < size; r++) col.push(target[r * size + c]);
      colClues.push(calcClues(col));
    }

    container.innerHTML = `
      <div class="bgym-toolbar">
        <span class="bgym-title">⬛ Nonogram (${size}×${size})${isDaily ? ' (Daily)' : ''}</span>
        <div class="bgym-actions" style="display:flex; gap:4px;">
          <select id="ng-size" class="form-input" aria-label="Nonogram grid size" style="width:auto; padding:4px 8px; font-size:0.75rem;">
            <option value="5" ${size === 5 ? 'selected' : ''}>5×5</option>
            <option value="10" ${size === 10 ? 'selected' : ''}>10×10</option>
          </select>
          <button type="button" id="ng-new" class="mod-btn" aria-label="New Nonogram puzzle">New</button>
        </div>
      </div>
      <div class="bgym-stats">
        <span id="ng-time">Time: 0:00</span>
        <span>Right-click or toggle ✕ to mark empty</span>
      </div>
      <div class="ng-board-wrap ${size === 10 ? 'ng-10' : ''}">
        <div class="ng-corner"></div>
        <div class="ng-col-clues" style="grid-template-columns:repeat(${size},1fr);">${colClues.map(c => `<div class="ng-clue-col">${c.replace(/ /g, '<br>')}</div>`).join('')}</div>
        <div class="ng-row-clues" style="grid-template-rows:repeat(${size},1fr);">${rowClues.map(c => `<div class="ng-clue-row">${c}</div>`).join('')}</div>
        <div id="ng-grid" class="ng-grid" style="grid-template-columns:repeat(${size},1fr);" role="grid" aria-label="${size} by ${size} Nonogram"></div>
      </div>
      <div class="sdk-controls">
        <button type="button" id="ng-mark" class="mod-btn" aria-pressed="false" aria-label="Toggle mark empty mode">✕ Mark Mode: OFF</button>
        <button type="button" id="ng-undo" class="mod-btn" aria-label="Undo last move">↩ Undo</button>
        <button type="button" id="ng-hint" class="mod-btn" aria-label="Reveal one cell">💡 Hint</button>
      </div>
    `;

    const gridEl = container.querySelector('#ng-grid');
    const timeEl = container.querySelector('#ng-time');
    const markBtn = container.querySelector('#ng-mark');

    timerId = setInterval(() => {
      if (!solved) {
        seconds++;
        if (timeEl) timeEl.textContent = `Time: ${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`;
      }
    }, 1000);

    function checkWin() {
      return target.every((v, i) => (v === 1 ? state[i] === 1 : state[i] !== 1));
    }

    function onSolved() {
      solved = true;
      clearInterval(timerId);
      const best = parseInt(localStorage.getItem(BEST_KEY) || '9999', 10);
      if (seconds < best) localStorage.setItem(BEST_KEY, String(seconds));
      if (isDaily && window.Games.completeDaily) window.Games.completeDaily();
      else window.Games.notifySolved?.(`Nonogram (${puz.name})`);
    }

    function render() {
      gridEl.innerHTML = '';
      for (let i = 0; i < total; i++) {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'ng-cell';
        if (state[i] === 1) btn.classList.add('ng-filled');
        if (state[i] === 2) { btn.classList.add('ng-x'); btn.textContent = '✕'; }
        btn.setAttribute('aria-label', `Cell ${i + 1}, ${state[i] === 1 ? 'filled' : state[i] === 2 ? 'marked empty' : 'blank'}`);
        btn.addEventListener('click', () => {
          if (solved) return;
          undoStack.push({ i, prev: state[i] });
          const nextVal = markXMode ? 2 : 1;
          state[i] = state[i] === nextVal ? 0 : nextVal;
          render();
          if (checkWin()) onSolved();
        });
        btn.addEventListener('contextmenu', (e) => {
          e.preventDefault();
          if (solved) return;
          undoStack.push({ i, prev: state[i] });
          state[i] = state[i] === 2 ? 0 : 2;
          render();
        });
        gridEl.appendChild(btn);
      }
    }

    container.querySelector('#ng-size').addEventListener('change', (e) => startNew(parseInt(e.target.value, 10), 0, false));
    container.querySelector('#ng-new').addEventListener('click', () => startNew(size, pIdx + 1, false));
    markBtn.addEventListener('click', () => {
      markXMode = !markXMode;
      markBtn.textContent = markXMode ? '✕ Mark Mode: ON' : '✕ Mark Mode: OFF';
      markBtn.setAttribute('aria-pressed', markXMode ? 'true' : 'false');
      markBtn.classList.toggle('active', markXMode);
    });
    container.querySelector('#ng-undo').addEventListener('click', () => {
      const last = undoStack.pop();
      if (!last) return;
      state[last.i] = last.prev;
      render();
    });
    container.querySelector('#ng-hint').addEventListener('click', () => {
      if (solved) return;
      const idx = target.findIndex((v, i) => v === 1 && state[i] !== 1);
      if (idx >= 0) {
        undoStack.push({ i: idx, prev: state[idx] });
        state[idx] = 1;
        render();
        if (checkWin()) onSolved();
      }
    });

    render();
  }

  window.Games.nonogram = { mount, unmount };
})();
