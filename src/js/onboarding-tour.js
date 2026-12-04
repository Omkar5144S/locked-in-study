/**
 * src/js/onboarding-tour.js
 * Lightweight, non-blocking adaptive onboarding tutorial + contextual feature tooltips.
 */
(function () {
  const TOUR_DONE_KEY = 'lockedin_tour_done';
  const TOUR_INTENT_KEY = 'lockedin_tour_intent';
  const TOOLTIPS_SEEN_KEY = 'lockedin_tooltips_seen';
  const TOOLTIPS_DISABLED_KEY = 'lockedin_tooltips_disabled';

  const INTENT_PATHS = {
    focus: {
      title: '🎯 Focus & Pomodoro Path',
      steps: [
        { selector: '#btn-quick-join-public, #public-room-list', label: 'Start or join a live focus room' },
        { selector: '#timer-start-btn', label: 'Run the Pomodoro timer inside a room' },
        { selector: '#dock-noise-btn, #btn-open-noise', label: 'Turn on focus soundscapes & study audio' }
      ]
    },
    social: {
      title: '👥 Study With Friends Path',
      steps: [
        { selector: '#input-private-room, #btn-join-private', label: 'Enter a friend’s room code to join fast' },
        { selector: '#dock-room-btn', label: 'Open Room Chat, shared To-Do & Duels' },
        { selector: '#btn-open-doubts', label: 'Ask & solve questions on the Doubt Board' }
      ]
    },
    exam: {
      title: '📚 Exam Prep & AI Tools Path',
      steps: [
        { selector: '#btn-open-syllabus', label: 'Track your syllabus, PYQs & flashcards' },
        { selector: '#btn-open-doubts', label: 'Use the AI Tutor & Peer Doubt Board' },
        { selector: '#btn-open-leaderboard', label: 'Monitor streaks & study leaderboards' }
      ]
    },
    gamified: {
      title: '🧠 Mind Breaks & Rewards Path',
      steps: [
        { selector: '#dock-room-btn', label: 'Open Brain Gym inside any room for break puzzles' },
        { selector: '#btn-open-shop', label: 'Spend focus coins on themes & desk pets' },
        { selector: '#user-points-badge', label: 'Earn points, XP & streaks while studying' }
      ]
    }
  };

  const CONTEXTUAL_TOOLTIPS = {
    roomDrawer: {
      icon: '💬',
      text: 'Switch tabs here for Room Chat, To-Do, Duels, Notes & Brain Gym!'
    },
    timerStart: {
      icon: '⏱️',
      text: 'Stay locked in! Completing a focus session earns XP & coins.'
    },
    coins: {
      icon: '🪙',
      text: 'You earned focus coins! Spend them on themes & desk pets in Store.'
    },
    brainGym: {
      icon: '🧠',
      text: 'Structured study break! Pick a puzzle (or swipe left/right on mobile).'
    },
    store: {
      icon: '🛍️',
      text: 'Unlock new themes and study desk pets with your earned coins!'
    }
  };

  let activeHighlights = [];
  let activeStepIndex = 0;
  let activeIntent = null;
  let tooltipTimer = null;

  function hasOpenModal() {
    return !!document.querySelector('.modal:not(.hidden), .modal-backdrop:not(.hidden), [role="dialog"]:not(.hidden)');
  }

  function getSeenTooltips() {
    try {
      return JSON.parse(localStorage.getItem(TOOLTIPS_SEEN_KEY) || '{}') || {};
    } catch (e) {
      return {};
    }
  }

  function markTooltipSeen(key) {
    const seen = getSeenTooltips();
    seen[key] = true;
    try {
      localStorage.setItem(TOOLTIPS_SEEN_KEY, JSON.stringify(seen));
    } catch (e) {}
  }

  function clearHighlights() {
    activeHighlights.forEach((el) => el.classList.remove('tour-highlight-pulse'));
    activeHighlights = [];
  }

  function applyHighlightForStep(selector) {
    clearHighlights();
    if (!selector) return;
    const candidates = Array.from(document.querySelectorAll(selector));
    const visibleTarget = candidates.find((el) => el.offsetParent !== null) || candidates[0];
    if (visibleTarget) {
      visibleTarget.classList.add('tour-highlight-pulse');
      activeHighlights.push(visibleTarget);
      if (visibleTarget.offsetParent !== null) {
        try {
          visibleTarget.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
        } catch (e) {}
      }
    }
  }

  function ensureTourCard() {
    let card = document.getElementById('onboarding-tour-card');
    if (card) return card;
    card = document.createElement('aside');
    card.id = 'onboarding-tour-card';
    card.className = 'onboarding-tour-card hidden';
    card.setAttribute('role', 'region');
    card.setAttribute('aria-label', 'Quick start guide');
    document.body.appendChild(card);
    return card;
  }

  function closeTour(markDone = false) {
    clearHighlights();
    const card = document.getElementById('onboarding-tour-card');
    if (card) card.classList.add('hidden');
    if (markDone) {
      try { localStorage.setItem(TOUR_DONE_KEY, '1'); } catch (e) {}
    }
  }

  function disableAllForever() {
    closeTour(true);
    dismissTooltip();
    try {
      localStorage.setItem(TOOLTIPS_DISABLED_KEY, '1');
    } catch (e) {}
  }

  function renderStepView() {
    if (hasOpenModal()) {
      const card = document.getElementById('onboarding-tour-card');
      if (card) card.classList.add('hidden');
      return;
    }
    const card = ensureTourCard();
    const path = INTENT_PATHS[activeIntent] || INTENT_PATHS.focus;
    const step = path.steps[activeStepIndex];
    if (!step) {
      closeTour(true);
      return;
    }

    applyHighlightForStep(step.selector);

    card.innerHTML = `
      <div class="tour-card-top">
        <span class="tour-badge">${path.title} · ${activeStepIndex + 1}/${path.steps.length}</span>
        <button type="button" class="tour-close-x" aria-label="Skip guide">&times;</button>
      </div>
      <p class="tour-step-desc">${step.label}</p>
      <div class="tour-card-actions">
        <button type="button" class="tour-btn-ghost" data-tour-action="never">Don't show again</button>
        <div style="display:flex; gap:6px;">
          <button type="button" class="tour-btn-ghost" data-tour-action="skip">Skip</button>
          <button type="button" class="tour-btn-primary" data-tour-action="next">${activeStepIndex + 1 < path.steps.length ? 'Next ➔' : 'Done ✓'}</button>
        </div>
      </div>
    `;
    card.classList.remove('hidden');

    card.querySelector('.tour-close-x')?.addEventListener('click', () => closeTour(true));
    card.querySelector('[data-tour-action="skip"]')?.addEventListener('click', () => closeTour(true));
    card.querySelector('[data-tour-action="never"]')?.addEventListener('click', disableAllForever);
    card.querySelector('[data-tour-action="next"]')?.addEventListener('click', () => {
      activeStepIndex += 1;
      if (activeStepIndex >= path.steps.length) {
        closeTour(true);
      } else {
        renderStepView();
      }
    });
  }

  function openTour(force = false) {
    if (!force && localStorage.getItem(TOUR_DONE_KEY) === '1') return;
    const card = ensureTourCard();
    clearHighlights();
    activeIntent = null;
    activeStepIndex = 0;

    card.innerHTML = `
      <div class="tour-card-top">
        <span class="tour-badge">👋 Quick Start</span>
        <button type="button" class="tour-close-x" aria-label="Skip guide">&times;</button>
      </div>
      <h4 class="tour-question">What brings you here?</h4>
      <div class="tour-options-grid">
        <button type="button" class="tour-option-btn" data-intent="focus">🎯 Focus &amp; Pomodoro</button>
        <button type="button" class="tour-option-btn" data-intent="social">👥 Study With Friends</button>
        <button type="button" class="tour-option-btn" data-intent="exam">📚 Exam Prep &amp; AI</button>
        <button type="button" class="tour-option-btn" data-intent="gamified">🧠 Brain Gym &amp; Coins</button>
      </div>
      <div class="tour-card-actions">
        <button type="button" class="tour-btn-ghost" data-tour-action="never">Don't show again</button>
        <button type="button" class="tour-btn-ghost" data-tour-action="skip">Skip</button>
      </div>
    `;
    card.classList.remove('hidden');

    card.querySelector('.tour-close-x')?.addEventListener('click', () => closeTour(true));
    card.querySelector('[data-tour-action="skip"]')?.addEventListener('click', () => closeTour(true));
    card.querySelector('[data-tour-action="never"]')?.addEventListener('click', disableAllForever);

    card.querySelectorAll('.tour-option-btn').forEach((btn) => {
      btn.addEventListener('click', () => {
        activeIntent = btn.getAttribute('data-intent') || 'focus';
        activeStepIndex = 0;
        try { localStorage.setItem(TOUR_INTENT_KEY, activeIntent); } catch (e) {}
        renderStepView();
      });
    });
  }

  function dismissTooltip() {
    if (tooltipTimer) {
      clearTimeout(tooltipTimer);
      tooltipTimer = null;
    }
    const tip = document.getElementById('contextual-feature-tooltip');
    if (tip) tip.classList.add('hidden');
  }

  function triggerTooltip(key) {
    if (!key || !CONTEXTUAL_TOOLTIPS[key] || hasOpenModal()) return;
    if (localStorage.getItem(TOOLTIPS_DISABLED_KEY) === '1') return;
    const seen = getSeenTooltips();
    if (seen[key]) return;
    markTooltipSeen(key);

    let tip = document.getElementById('contextual-feature-tooltip');
    if (!tip) {
      tip = document.createElement('div');
      tip.id = 'contextual-feature-tooltip';
      tip.className = 'contextual-feature-tooltip hidden';
      tip.setAttribute('role', 'status');
      tip.setAttribute('aria-live', 'polite');
      document.body.appendChild(tip);
    }

    const cfg = CONTEXTUAL_TOOLTIPS[key];
    tip.innerHTML = `
      <span class="ctx-tip-icon" aria-hidden="true">${cfg.icon}</span>
      <span class="ctx-tip-text">${cfg.text}</span>
      <div class="ctx-tip-actions">
        <button type="button" class="tour-btn-ghost" data-tip-action="never">Don't show again</button>
        <button type="button" class="tour-btn-primary" data-tip-action="ok">Got it</button>
      </div>
    `;
    tip.classList.remove('hidden');

    tip.querySelector('[data-tip-action="ok"]')?.addEventListener('click', dismissTooltip);
    tip.querySelector('[data-tip-action="never"]')?.addEventListener('click', disableAllForever);

    if (tooltipTimer) clearTimeout(tooltipTimer);
    tooltipTimer = setTimeout(dismissTooltip, 7500);
  }

  const modalObserver = new MutationObserver(() => {
    const open = hasOpenModal();
    if (open === observedModalOpen) return;
    observedModalOpen = open;
    const tourCard = document.getElementById('onboarding-tour-card');
    const tip = document.getElementById('contextual-feature-tooltip');
    if (hasOpenModal()) {
      tourCard?.classList.add('hidden');
      tip?.classList.add('hidden');
    } else if (activeIntent) {
      renderStepView();
    }
  });
  let observedModalOpen = hasOpenModal();
  document.addEventListener('DOMContentLoaded', () => {
    modalObserver.observe(document.body, { subtree: true, attributes: true, attributeFilter: ['class', 'aria-hidden'] });
  }, { once: true });

  function bindContextualTriggers() {
    document.addEventListener('click', (e) => {
      const target = e.target;
      if (!target || !target.closest) return;

      if (target.closest('#dock-room-btn')) {
        setTimeout(() => triggerTooltip('roomDrawer'), 250);
      } else if (target.closest('#timer-start-btn')) {
        setTimeout(() => triggerTooltip('timerStart'), 250);
      } else if (target.closest('.room-drawer-tab-btn[data-roomtab="brain"], .brain-game-chip')) {
        setTimeout(() => triggerTooltip('brainGym'), 250);
      } else if (target.closest('#btn-open-shop, .mobile-menu-item[data-target="btn-open-shop"]')) {
        setTimeout(() => triggerTooltip('store'), 250);
      }
    }, { passive: true });

    // Detect coin earn via custom event or Leaderboard.addCoins hook
    window.addEventListener('lockedin:coins-earned', () => triggerTooltip('coins'));
    const pill = document.getElementById('user-gamification-pill');
    if (pill && 'MutationObserver' in window) {
      let lastText = pill.textContent || '';
      const obs = new MutationObserver(() => {
        const nextText = pill.textContent || '';
        if (nextText !== lastText) {
          const prevMatch = lastText.match(/🪙\s*(\d+)/);
          const nextMatch = nextText.match(/🪙\s*(\d+)/);
          if (prevMatch && nextMatch && Number(nextMatch[1]) > Number(prevMatch[1])) {
            triggerTooltip('coins');
          }
          lastText = nextText;
        }
      });
      obs.observe(pill, { childList: true, characterData: true, subtree: true });
    }
  }

  function scheduleFirstVisitTour() {
    if (localStorage.getItem(TOUR_DONE_KEY) === '1') return;

    const tryShow = () => {
      const obModal = document.getElementById('onboarding-modal');
      if (obModal && !obModal.classList.contains('hidden')) {
        // Wait for profile onboarding modal to close before showing non-blocking quick tour
        const obObserver = new MutationObserver(() => {
          if (obModal.classList.contains('hidden')) {
            obObserver.disconnect();
            setTimeout(() => openTour(false), 350);
          }
        });
        obObserver.observe(obModal, { attributes: true, attributeFilter: ['class'] });
        return;
      }
      openTour(false);
    };

    setTimeout(tryShow, 950);
  }

  function init() {
    bindContextualTriggers();

    // Wire replay button inside Shortcuts modal & Mobile Menu
    document.getElementById('btn-replay-tour')?.addEventListener('click', () => {
      document.getElementById('shortcuts-modal')?.classList.add('hidden');
      document.getElementById('mobile-menu-drawer')?.classList.add('hidden');
      openTour(true);
    });
    document.getElementById('btn-mobile-tour')?.addEventListener('click', () => {
      document.getElementById('mobile-menu-drawer')?.classList.add('hidden');
      openTour(true);
    });

    scheduleFirstVisitTour();
  }

  window.OnboardingTour = {
    open: () => openTour(true),
    close: () => closeTour(false),
    skip: () => closeTour(true),
    triggerTooltip,
    reset: () => {
      localStorage.removeItem(TOUR_DONE_KEY);
      localStorage.removeItem(TOOLTIPS_SEEN_KEY);
      localStorage.removeItem(TOOLTIPS_DISABLED_KEY);
      openTour(true);
    }
  };

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init, { once: true });
  } else {
    init();
  }
})();
