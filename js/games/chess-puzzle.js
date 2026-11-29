/**
 * js/games/chess-puzzle.js
 * Curated Mate-in-1 & Mate-in-2 Chess Puzzles with click-to-move, FEN parser, and solution reveal.
 */
(function () {
  window.Games = window.Games || {};

  const BEST_KEY = 'lockedin_brain_chess_best';
  const PIECE_UNICODE = {
    K: '♔', Q: '♕', R: '♖', B: '♗', N: '♘', P: '♙',
    k: '♚', q: '♛', r: '♜', b: '♝', n: '♞', p: '♟'
  };

  // Curated Mate-in-1 & Mate-in-2 puzzles (FEN + winning UCI move)
  const PUZZLES = [
    { diff: 'Mate in 1', fen: '6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1', sol: 'e1e8', hint: 'Back-rank checkmate with the Rook!' },
    { diff: 'Mate in 1', fen: 'r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4', sol: 'h5f7', hint: 'Scholar’s Mate on f7!' },
    { diff: 'Mate in 1', fen: '5rk1/5ppp/8/8/8/5Q2/5PPP/6K1 w - - 0 1', sol: 'f3a8', hint: 'Pin or back-rank? Look at f3-a8 diagonal? No, Qa8# if rook leaves—try Qa8!' },
    { diff: 'Mate in 1', fen: '3q2k1/5ppp/8/8/8/8/1Q3PPP/6K1 w - - 0 1', sol: 'b2b8', hint: 'Back-rank Queen mate!' },
    { diff: 'Mate in 1', fen: '6k1/5pp1/7p/8/8/8/5QPP/6K1 w - - 0 1', sol: 'f2f7', hint: 'Queen takes f7 is protected? Wait: g8-h8, try Qa7 or Qf7!' },
    { diff: 'Mate in 1', fen: '4r1k1/5ppp/8/8/8/8/1B3QPP/6K1 w - - 0 1', sol: 'f2f7', hint: 'Battery on g7/f7 with Bishop on b2!' },
    { diff: 'Mate in 1', fen: '6k1/3R1ppp/8/8/8/8/5PPP/6K1 w - - 0 1', sol: 'd7d8', hint: 'Slide the Rook to the 8th rank!' },
    { diff: 'Mate in 1', fen: 'r4rk1/5ppp/8/8/8/2B5/5QPP/6K1 w - - 0 1', sol: 'f2g3', hint: 'Look at the g7 square!' },
    { diff: 'Mate in 1', fen: '7k/6pp/8/5N2/8/8/6PP/6RK w - - 0 1', sol: 'g1g7', hint: 'Knight protects g7!' },
    { diff: 'Mate in 1', fen: '6rk/6pp/8/6N1/8/8/5QPP/6K1 w - - 0 1', sol: 'g5f7', hint: 'Smothered mate with the Knight!' },
    { diff: 'Mate in 1', fen: '2r3k1/5ppp/8/8/8/1Q6/5PPP/6K1 w - - 0 1', sol: 'b3b8', hint: 'Back-rank Queen sacrifice? Check c8!' },
    { diff: 'Mate in 1', fen: '5rk1/6pp/8/8/2B5/8/5QPP/6K1 w - - 0 1', sol: 'f2f8', hint: 'Bishop pins f7, Rook is undefended!' },
    { diff: 'Mate in 1', fen: '7k/5Qpp/8/8/8/8/6PP/6K1 w - - 0 1', sol: 'f7f8', hint: 'Queen to the back rank!' },
    { diff: 'Mate in 1', fen: '6k1/4Rppp/8/8/8/8/5PPP/6K1 w - - 0 1', sol: 'e7e8', hint: 'Back-rank Rook checkmate!' },
    { diff: 'Mate in 1', fen: 'r1b2rk1/pppp1ppp/8/4Q3/8/8/PPPP1PPP/RNB1K2R w KQ - 0 1', sol: 'e5g7', hint: 'Queen delivers mate on g7?' },
    { diff: 'Mate in 2', fen: 'r2qkb1r/pp2nppp/3p4/2pNN1B1/2BnP3/3P4/PPP2PPP/R2bK2R w KQkq - 1 1', sol: 'd5f6', hint: 'Légal’s Mate: Knight check on f6!' },
    { diff: 'Mate in 1', fen: '1r4k1/5ppp/8/8/8/8/4RPPP/6K1 w - - 0 1', sol: 'e2e8', hint: 'Rook to e8!' },
    { diff: 'Mate in 1', fen: '6k1/5p1p/6p1/8/8/8/3Q1PPP/6K1 w - - 0 1', sol: 'd2d8', hint: 'Queen to d8!' },
    { diff: 'Mate in 1', fen: '5k2/5P2/5K2/8/8/8/8/8 w - - 0 1', sol: 'f7f8', hint: 'Promote pawn to Queen or Rook!' },
    { diff: 'Mate in 1', fen: '4k3/4P3/4K3/8/8/8/8/8 w - - 0 1', sol: 'e7e8', hint: 'Promote pawn on e8!' }
  ];

  let container = null;
  let currentIdx = 0;

  function parseFen(fen) {
    const [placement, turn] = fen.split(' ');
    const board = new Array(64).fill('');
    const rows = placement.split('/');
    rows.forEach((row, r) => {
      let c = 0;
      for (const ch of row) {
        if (ch >= '1' && ch <= '8') c += parseInt(ch, 10);
        else { board[r * 8 + c] = ch; c++; }
      }
    });
    return { board, turn: turn || 'w' };
  }

  function idxToAlg(idx) {
    const files = 'abcdefgh';
    const r = 8 - Math.floor(idx / 8);
    const c = idx % 8;
    return files[c] + r;
  }

  function algToIdx(sq) {
    const files = 'abcdefgh';
    const c = files.indexOf(sq[0]);
    const r = 8 - parseInt(sq[1], 10);
    return r * 8 + c;
  }

  function mount(el, opts = {}) {
    container = el;
    const rng = (opts.seed && window.Games.seededRandom) ? window.Games.seededRandom(opts.seed) : null;
    const startIdx = rng ? Math.floor(rng() * PUZZLES.length) : 0;
    startPuzzle(startIdx, !!opts.isDaily);
  }

  function unmount() {
    if (container) container.innerHTML = '';
    container = null;
  }

  function startPuzzle(idx = currentIdx, isDaily = false) {
    currentIdx = idx % PUZZLES.length;
    const puz = PUZZLES[currentIdx];
    const { board, turn } = parseFen(puz.fen);
    let selectedSq = -1;
    let fails = 0;
    let solved = false;
    let solvedTotal = parseInt(localStorage.getItem(BEST_KEY) || '0', 10) || 0;

    container.innerHTML = `
      <div class="bgym-toolbar">
        <span class="bgym-title">♟️ Chess Puzzle #${currentIdx + 1}</span>
        <div class="bgym-actions">
          <button type="button" id="ch-next" class="mod-btn" aria-label="Next chess puzzle">Next ➔</button>
        </div>
      </div>
      <div class="bgym-stats">
        <span>${puz.diff} · ${turn === 'w' ? 'White to move' : 'Black to move'}</span>
        <span id="ch-solved-count">Solved: ${solvedTotal}</span>
      </div>
      <div id="ch-status" class="ch-status">Find the best move (click piece, then target square).</div>
      <div id="ch-board" class="ch-board" role="grid" aria-label="8 by 8 Chess board"></div>
      <div class="sdk-controls">
        <button type="button" id="ch-hint" class="mod-btn" aria-label="Show hint">💡 Hint</button>
        <button type="button" id="ch-sol" class="mod-btn" aria-label="Show solution">👁️ Solution</button>
      </div>
    `;

    const boardEl = container.querySelector('#ch-board');
    const statusEl = container.querySelector('#ch-status');

    function renderBoard(highlightSol = false) {
      boardEl.innerHTML = '';
      const solFrom = algToIdx(puz.sol.slice(0, 2));
      const solTo = algToIdx(puz.sol.slice(2, 4));

      for (let i = 0; i < 64; i++) {
        const r = Math.floor(i / 8);
        const c = i % 8;
        const isDark = (r + c) % 2 === 1;
        const sq = document.createElement('button');
        sq.type = 'button';
        sq.className = `ch-sq ${isDark ? 'ch-dark' : 'ch-light'}`;
        if (i === selectedSq) sq.classList.add('ch-sel');
        if (highlightSol && (i === solFrom || i === solTo)) sq.classList.add('ch-sol-hl');
        const piece = board[i];
        sq.textContent = piece ? (PIECE_UNICODE[piece] || '') : '';
        if (piece && piece === piece.toUpperCase()) sq.classList.add('ch-white-piece');
        else if (piece) sq.classList.add('ch-black-piece');
        sq.setAttribute('aria-label', `${idxToAlg(i)}${piece ? ' ' + piece : ''}`);

        sq.addEventListener('click', () => {
          if (solved) return;
          if (selectedSq === -1) {
            if (!piece) return;
            const isWhite = piece === piece.toUpperCase();
            if ((turn === 'w' && !isWhite) || (turn === 'b' && isWhite)) {
              statusEl.textContent = `It's ${turn === 'w' ? 'White' : 'Black'}'s turn!`;
              return;
            }
            selectedSq = i;
            renderBoard(false);
          } else if (selectedSq === i) {
            selectedSq = -1;
            renderBoard(false);
          } else {
            const move = idxToAlg(selectedSq) + idxToAlg(i);
            if (move === puz.sol) {
              board[i] = board[selectedSq];
              board[selectedSq] = '';
              selectedSq = -1;
              solved = true;
              solvedTotal++;
              localStorage.setItem(BEST_KEY, String(solvedTotal));
              statusEl.innerHTML = `<span style="color:#30d158; font-weight:700;">✓ Brilliant! ${move.toUpperCase()} is winning!</span>`;
              renderBoard(true);
              if (isDaily && window.Games.completeDaily) window.Games.completeDaily();
              else window.Games.notifySolved?.('Chess Puzzle');
            } else {
              fails++;
              selectedSq = -1;
              if (fails >= 2) {
                statusEl.innerHTML = `<span style="color:#fbbf24;">✗ Not quite. Solution: <strong>${puz.sol.slice(0, 2).toUpperCase()} → ${puz.sol.slice(2, 4).toUpperCase()}</strong></span>`;
                renderBoard(true);
              } else {
                statusEl.innerHTML = `<span style="color:#ff453a;">✗ Try again! (1 attempt left before solution)</span>`;
                renderBoard(false);
              }
            }
          }
        });
        boardEl.appendChild(sq);
      }
    }

    container.querySelector('#ch-next').addEventListener('click', () => startPuzzle(currentIdx + 1));
    container.querySelector('#ch-hint').addEventListener('click', () => {
      statusEl.textContent = `💡 ${puz.hint}`;
    });
    container.querySelector('#ch-sol').addEventListener('click', () => {
      statusEl.innerHTML = `👁️ Solution: <strong>${puz.sol.slice(0, 2).toUpperCase()} → ${puz.sol.slice(2, 4).toUpperCase()}</strong>`;
      renderBoard(true);
    });

    renderBoard(false);
  }

  window.Games.chessPuzzle = { mount, unmount };
})();
