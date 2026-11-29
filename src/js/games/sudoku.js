/**
 * js/games/sudoku.js
 * 9x9 Sudoku with backtracking generator, Easy/Medium/Hard, pencil marks, hint, undo, keyboard nav.
 */
(function () {
  window.Games = window.Games || {};

  const BEST_KEY = 'lockedin_brain_sudoku_best';
  const DIFF_CLUES = { easy: 42, medium: 34, hard: 27 };

  let container = null;
  let timerId = null;
  let keyListener = null;

  function formatSec(s) {
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  }

  function isValidPlace(board, r, c, n) {
    for (let i = 0; i < 9; i++) {
      if (board[r * 9 + i] === n || board[i * 9 + c] === n) return false;
    }
    const br = Math.floor(r / 3) * 3;
    const bc = Math.floor(c / 3) * 3;
    for (let dr = 0; dr < 3; dr++) {
      for (let dc = 0; dc < 3; dc++) {
        if (board[(br + dr) * 9 + (bc + dc)] === n) return false;
      }
    }
    return true;
  }

  function solveBoard(board, rng = Math.random) {
    const idx = board.indexOf(0);
    if (idx === -1) return true;
    const r = Math.floor(idx / 9);
    const c = idx % 9;
    const nums = [1, 2, 3, 4, 5, 6, 7, 8, 9].sort(() => rng() - 0.5);
    for (const n of nums) {
      if (isValidPlace(board, r, c, n)) {
        board[idx] = n;
        if (solveBoard(board, rng)) return true;
        board[idx] = 0;
      }
    }
    return false;
  }

  function generatePuzzle(diff, seed = null) {
    const rng = (seed && window.Games.seededRandom) ? window.Games.seededRandom(seed) : Math.random;
    const sol = new Array(81).fill(0);
    solveBoard(sol, rng);
    const puzzle = [...sol];
    const targetClues = DIFF_CLUES[diff] || 34;
    const indices = Array.from({ length: 81 }, (_, i) => i).sort(() => rng() - 0.5);
    let filled = 81;
    for (const idx of indices) {
      if (filled <= targetClues) break;
      puzzle[idx] = 0;
      filled--;
    }
    return { puzzle, sol };
  }

  function mount(el, opts = {}) {
    container = el;
    startNew('easy', opts.seed || null, !!opts.isDaily);
  }

  function unmount() {
    if (timerId) { clearInterval(timerId); timerId = null; }
    if (keyListener) { document.removeEventListener('keydown', keyListener); keyListener = null; }
    if (container) container.innerHTML = '';
    container = null;
  }

  function startNew(diff = 'easy', seed = null, isDaily = false) {
    if (timerId) { clearInterval(timerId); timerId = null; }
    if (keyListener) { document.removeEventListener('keydown', keyListener); keyListener = null; }

    const { puzzle, sol } = generatePuzzle(diff, seed);
    const fixed = puzzle.map((v) => v !== 0);
    const values = [...puzzle];
    const notes = Array.from({ length: 81 }, () => new Set());
    const undoStack = [];
    let selected = -1;
    let pencilMode = false;
    let seconds = 0;
    let solved = false;
    const best = JSON.parse(localStorage.getItem(BEST_KEY) || 'null');

    container.innerHTML = `
      <div class="bgym-toolbar">
        <span class="bgym-title">🔢 Sudoku</span>
        <div class="bgym-actions">
          <select id="sdk-diff" class="form-input" aria-label="Sudoku difficulty" style="width:auto; padding:4px 8px; font-size:0.75rem;">
            <option value="easy" ${diff === 'easy' ? 'selected' : ''}>Easy</option>
            <option value="medium" ${diff === 'medium' ? 'selected' : ''}>Medium</option>
            <option value="hard" ${diff === 'hard' ? 'selected' : ''}>Hard</option>
          </select>
          <button type="button" id="sdk-new" class="mod-btn" aria-label="New Sudoku">New</button>
        </div>
      </div>
      <div class="bgym-stats">
        <span id="sdk-time">Time: 0:00</span>
        <span>${best && best[diff] ? `Best (${diff}): ${formatSec(best[diff])}` : `Best (${diff}): —`}</span>
      </div>
      <div id="sdk-grid" class="sdk-grid" role="grid" aria-label="9 by 9 Sudoku board"></div>
      <div class="sdk-controls">
        <button type="button" id="sdk-pencil" class="mod-btn" aria-pressed="false" aria-label="Toggle pencil marks">✏️ Pencil: OFF</button>
        <button type="button" id="sdk-undo" class="mod-btn" aria-label="Undo last move">↩ Undo</button>
        <button type="button" id="sdk-hint" class="mod-btn" aria-label="Reveal a cell hint">💡 Hint</button>
      </div>
      <div id="sdk-numpad" class="sdk-numpad">
        ${[1,2,3,4,5,6,7,8,9].map(n => `<button type="button" class="mod-btn sdk-num-btn" data-num="${n}" aria-label="Place ${n}">${n}</button>`).join('')}
        <button type="button" class="mod-btn sdk-num-btn" data-num="0" aria-label="Clear cell">⌫</button>
      </div>
    `;

    const gridEl = container.querySelector('#sdk-grid');
    const timeEl = container.querySelector('#sdk-time');
    const pencilBtn = container.querySelector('#sdk-pencil');

    timerId = setInterval(() => {
      if (!solved) {
        seconds++;
        if (timeEl) timeEl.textContent = `Time: ${formatSec(seconds)}`;
      }
    }, 1000);

    function renderGrid() {
      gridEl.innerHTML = '';
      for (let i = 0; i < 81; i++) {
        const r = Math.floor(i / 9);
        const c = i % 9;
        const cell = document.createElement('button');
        cell.type = 'button';
        cell.className = 'sdk-cell';
        if (c === 2 || c === 5) cell.classList.add('sdk-br');
        if (r === 2 || r === 5) cell.classList.add('sdk-bb');
        if (fixed[i]) cell.classList.add('sdk-fixed');
        if (i === selected) cell.classList.add('sdk-selected');

        const v = values[i];
        if (v !== 0) {
          cell.textContent = String(v);
          if (!fixed[i]) {
            if (v !== sol[i]) {
              cell.classList.add('sdk-error');
              cell.setAttribute('aria-label', `Row ${r + 1} Col ${c + 1}, ${v}, incorrect`);
            } else {
              cell.classList.add('sdk-ok');
              cell.setAttribute('aria-label', `Row ${r + 1} Col ${c + 1}, ${v}`);
            }
          } else {
            cell.setAttribute('aria-label', `Row ${r + 1} Col ${c + 1}, given ${v}`);
          }
        } else if (notes[i].size > 0) {
          const span = document.createElement('span');
          span.className = 'sdk-notes';
          span.textContent = Array.from(notes[i]).sort().join(' ');
          cell.appendChild(span);
          cell.setAttribute('aria-label', `Row ${r + 1} Col ${c + 1}, notes ${span.textContent}`);
        } else {
          cell.setAttribute('aria-label', `Row ${r + 1} Col ${c + 1}, empty`);
        }

        cell.addEventListener('click', () => {
          selected = i;
          renderGrid();
        });
        gridEl.appendChild(cell);
      }
    }

    function placeNumber(num) {
      if (solved || selected < 0 || fixed[selected]) return;
      if (pencilMode && num > 0) {
        if (notes[selected].has(num)) notes[selected].delete(num);
        else notes[selected].add(num);
        renderGrid();
        return;
      }
      undoStack.push({ idx: selected, prev: values[selected], prevNotes: new Set(notes[selected]) });
      values[selected] = num;
      notes[selected].clear();
      renderGrid();

      if (values.every((v, idx) => v === sol[idx])) {
        solved = true;
        clearInterval(timerId);
        timerId = null;
        const b = JSON.parse(localStorage.getItem(BEST_KEY) || '{}');
        if (!b[diff] || seconds < b[diff]) {
          b[diff] = seconds;
          localStorage.setItem(BEST_KEY, JSON.stringify(b));
        }
        if (isDaily && window.Games.completeDaily) window.Games.completeDaily();
        else window.Games.notifySolved?.('Sudoku');
      }
    }

    function giveHint() {
      if (solved) return;
      const target = (selected >= 0 && values[selected] !== sol[selected])
        ? selected
        : values.findIndex((v, i) => v !== sol[i]);
      if (target < 0) return;
      selected = target;
      undoStack.push({ idx: target, prev: values[target], prevNotes: new Set(notes[target]) });
      values[target] = sol[target];
      notes[target].clear();
      renderGrid();
      if (values.every((v, idx) => v === sol[idx])) {
        solved = true;
        clearInterval(timerId);
        window.Games.notifySolved?.('Sudoku');
      }
    }

    container.querySelector('#sdk-diff').addEventListener('change', (e) => startNew(e.target.value));
    container.querySelector('#sdk-new').addEventListener('click', () => startNew(container.querySelector('#sdk-diff').value));
    pencilBtn.addEventListener('click', () => {
      pencilMode = !pencilMode;
      pencilBtn.textContent = pencilMode ? '✏️ Pencil: ON' : '✏️ Pencil: OFF';
      pencilBtn.setAttribute('aria-pressed', pencilMode ? 'true' : 'false');
      pencilBtn.classList.toggle('active', pencilMode);
    });
    container.querySelector('#sdk-undo').addEventListener('click', () => {
      const last = undoStack.pop();
      if (!last) return;
      values[last.idx] = last.prev;
      notes[last.idx] = last.prevNotes;
      selected = last.idx;
      renderGrid();
    });
    container.querySelector('#sdk-hint').addEventListener('click', giveHint);
    container.querySelectorAll('.sdk-num-btn').forEach((b) => {
      b.addEventListener('click', () => placeNumber(parseInt(b.dataset.num, 10)));
    });

    keyListener = (e) => {
      if (!container || container.closest('.hidden')) return;
      if (document.activeElement && ['INPUT', 'TEXTAREA', 'SELECT'].includes(document.activeElement.tagName)) return;
      if (e.key >= '1' && e.key <= '9') {
        placeNumber(parseInt(e.key, 10));
      } else if (e.key === 'Backspace' || e.key === 'Delete' || e.key === '0') {
        placeNumber(0);
      } else if (e.key.toLowerCase() === 'h') {
        giveHint();
      } else if (selected >= 0 && ['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(e.key)) {
        e.preventDefault();
        let r = Math.floor(selected / 9);
        let c = selected % 9;
        if (e.key === 'ArrowUp') r = (r + 8) % 9;
        if (e.key === 'ArrowDown') r = (r + 1) % 9;
        if (e.key === 'ArrowLeft') c = (c + 8) % 9;
        if (e.key === 'ArrowRight') c = (c + 1) % 9;
        selected = r * 9 + c;
        renderGrid();
      }
    };
    document.addEventListener('keydown', keyListener);
    renderGrid();
  }

  window.Games.sudoku = { mount, unmount };
})();
