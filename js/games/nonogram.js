/**
 * js/games/nonogram.js
 * 5x5 Nonogram (Picross) with row/column clues, fill/mark-X toggle, hint, undo.
 */
(function () {
  window.Games = window.Games || {};

  const BEST_KEY = 'lockedin_brain_nonogram_best';
  const PUZZLES = [
    { name: 'Heart', grid: [0,1,0,1,0, 1,1,1,1,1, 1,1,1,1,1, 0,1,1,1,0, 0,0,1,0,0] },
    { name: 'Rocket', grid: [0,0,1,0,0, 0,1,1,1,0, 0,1,1,1,0, 1,1,0,1,1, 1,0,1,0,1] },
    { name: 'Smiley', grid: [0,1,0,1,0, 0,1,0,1,0, 0,0,0,0,0, 1,0,0,0,1, 0,1,1,1,0] },
    { name: 'Arrow', grid: [0,0,1,0,0, 0,1,1,1,0, 1,0,1,0,1, 0,0,1,0,0, 0,0,1,0,0] }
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

  function mount(el) {
    container = el;
    startNew(0);
  }

  function unmount() {
    if (timerId) { clearInterval(timerId); timerId = null; }
    if (container) container.innerHTML = '';
    container = null;
  }

  function startNew(pIdx = Math.floor(Math.random() * PUZZLES.length)) {
    if (timerId) { clearInterval(timerId); timerId = null; }
    const puz = PUZZLES[pIdx % PUZZLES.length];
    const target = puz.grid;
    const state = new Array(25).fill(0); // 0 empty, 1 filled, 2 marked X
    const undoStack = [];
    let markXMode = false;
    let seconds = 0;
    let solved = false;

    const rowClues = [];
    const colClues = [];
    for (let r = 0; r < 5; r++) rowClues.push(calcClues(target.slice(r * 5, r * 5 + 5)));
    for (let c = 0; c < 5; c++) colClues.push(calcClues([0,1,2,3,4].map(r => target[r * 5 + c])));

    container.innerHTML = `
      <div class="bgym-toolbar">
        <span class="bgym-title">⬛ Nonogram (5×5)</span>
        <div class="bgym-actions">
          <button type="button" id="ng-new" class="mod-btn" aria-label="New Nonogram puzzle">New</button>
        </div>
      </div>
      <div class="bgym-stats">
        <span id="ng-time">Time: 0:00</span>
        <span>Right-click or toggle ✕ to mark empty</span>
      </div>
      <div class="ng-board-wrap">
        <div class="ng-corner"></div>
        <div class="ng-col-clues">${colClues.map(c => `<div class="ng-clue-col">${c.replace(/ /g, '<br>')}</div>`).join('')}</div>
        <div class="ng-row-clues">${rowClues.map(c => `<div class="ng-clue-row">${c}</div>`).join('')}</div>
        <div id="ng-grid" class="ng-grid" role="grid" aria-label="5 by 5 Nonogram"></div>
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

    function render() {
      gridEl.innerHTML = '';
      for (let i = 0; i < 25; i++) {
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
          if (checkWin()) {
            solved = true;
            clearInterval(timerId);
            const best = parseInt(localStorage.getItem(BEST_KEY) || '9999', 10);
            if (seconds < best) localStorage.setItem(BEST_KEY, String(seconds));
            window.Games.notifySolved?.(`Nonogram (${puz.name})`);
          }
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

    container.querySelector('#ng-new').addEventListener('click', () => startNew(pIdx + 1));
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
        if (checkWin()) {
          solved = true;
          clearInterval(timerId);
          window.Games.notifySolved?.(`Nonogram (${puz.name})`);
        }
      }
    });

    render();
  }

  window.Games.nonogram = { mount, unmount };
})();
