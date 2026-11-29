/**
 * js/games/memory-match.js
 * 4x4 Memory Match (8 emoji pairs), 3D flip, move counter, timer, best record.
 */
(function () {
  window.Games = window.Games || {};

  const PAIRS = ['🧠', '⚡', '🔭', '🧬', '📐', '🎧', '🪐', '🍵'];
  const BEST_KEY = 'lockedin_brain_memory_best';

  let container = null;
  let timerId = null;
  let lockBoard = false;

  function formatSec(s) {
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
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
    lockBoard = false;

    const rng = (seed && window.Games.seededRandom) ? window.Games.seededRandom(seed) : Math.random;
    const deck = [...PAIRS, ...PAIRS].sort(() => rng() - 0.5);
    let flipped = [];
    let matchedCount = 0;
    let moves = 0;
    let seconds = 0;
    let started = false;
    const best = JSON.parse(localStorage.getItem(BEST_KEY) || 'null');

    container.innerHTML = `
      <div class="bgym-toolbar">
        <span class="bgym-title">🃏 Memory Match (4×4)</span>
        <div class="bgym-actions">
          <button type="button" class="mod-btn bgym-new-btn" aria-label="Start new Memory Match game">New Game</button>
        </div>
      </div>
      <div class="bgym-stats">
        <span id="mem-moves">Moves: 0</span>
        <span id="mem-time">Time: 0:00</span>
        <span>${best ? `Best: ${best.moves}m · ${formatSec(best.sec)}` : 'Best: —'}</span>
      </div>
      <div class="mem-grid" role="grid" aria-label="Memory Match 4 by 4 grid"></div>
    `;

    container.querySelector('.bgym-new-btn').addEventListener('click', startNew);
    const grid = container.querySelector('.mem-grid');
    const movesEl = container.querySelector('#mem-moves');
    const timeEl = container.querySelector('#mem-time');

    deck.forEach((emoji, idx) => {
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'mem-card';
      btn.setAttribute('aria-label', 'Card, face down');
      btn.dataset.emoji = emoji;
      btn.dataset.idx = String(idx);
      btn.innerHTML = `
        <span class="mem-card-inner">
          <span class="mem-face mem-front">?</span>
          <span class="mem-face mem-back">${emoji}</span>
        </span>
      `;
      btn.addEventListener('click', () => {
        if (lockBoard || btn.classList.contains('flipped') || btn.classList.contains('matched')) return;
        if (!started) {
          started = true;
          timerId = setInterval(() => {
            seconds++;
            if (timeEl) timeEl.textContent = `Time: ${formatSec(seconds)}`;
          }, 1000);
        }

        btn.classList.add('flipped');
        btn.setAttribute('aria-label', `Card: ${emoji}`);
        flipped.push(btn);

        if (flipped.length === 2) {
          moves++;
          if (movesEl) movesEl.textContent = `Moves: ${moves}`;
          const [a, b] = flipped;
          if (a.dataset.emoji === b.dataset.emoji) {
            a.classList.add('matched');
            b.classList.add('matched');
            matchedCount += 2;
            flipped = [];
            if (matchedCount === deck.length) {
              clearInterval(timerId);
              timerId = null;
              if (!best || moves < best.moves || (moves === best.moves && seconds < best.sec)) {
                localStorage.setItem(BEST_KEY, JSON.stringify({ moves, sec: seconds }));
              }
              if (isDaily && window.Games.completeDaily) window.Games.completeDaily();
              else window.Games.notifySolved?.('Memory Match');
            }
          } else {
            lockBoard = true;
            setTimeout(() => {
              a.classList.remove('flipped');
              b.classList.remove('flipped');
              a.setAttribute('aria-label', 'Card, face down');
              b.setAttribute('aria-label', 'Card, face down');
              flipped = [];
              lockBoard = false;
            }, 800);
          }
        }
      });
      grid.appendChild(btn);
    });
  }

  window.Games.memoryMatch = { mount, unmount };
})();
