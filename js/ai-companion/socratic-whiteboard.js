/**
 * socratic-whiteboard.js
 * Pillar 2: Socratic & Feynman Interactive Whiteboard.
 * Step-by-step diagrammatic explanations + formulas + Active-Recall Gate
 * with a smart 1-attempt Hint / Reveal Escape Hatch so students never get soft-locked.
 */
(function (root) {
  'use strict';

  const DEMO_DECKS = [
    {
      id: 'torque-equilibrium',
      subject: 'Physics',
      title: 'Rotational Torque & Rolling Condition',
      steps: [
        {
          badge: 'Step 1 · Visual Setup',
          title: 'Free-Body Diagram on an Incline',
          diagramKind: 'incline',
          formula: 'tau = r x F = R * f_s   and   mg sin(theta) - f_s = m * a',
          callout: 'Gravity pulls the centre of mass down; static friction acts uphill at the contact point to spin the wheel.',
          gate: {
            prompt: 'Explain in 1 line why static friction does ZERO work during pure rolling.',
            keywords: ['zero', 'rest', 'contact', 'velocity', 'instantaneous', 'slip', 'no displacement', 'does not move'],
            hint: 'Check the instantaneous velocity of the bottom-most contact point touching the incline.',
            revealAnswer: 'The contact point is instantaneously at rest (v = 0 relative to ground), so ds = 0 and friction does zero work.'
          }
        },
        {
          badge: 'Step 2 · Rotational Law',
          title: 'Coupling Angular & Linear Acceleration',
          diagramKind: 'couple',
          formula: 'f_s * R = I * alpha   and   a = alpha * R',
          callout: 'No slipping locks translation and rotation together: faster spin requires proportionately higher linear acceleration.',
          gate: {
            prompt: 'If Moment of Inertia I increases (say ring vs solid sphere), does acceleration a increase or decrease?',
            keywords: ['decrease', 'less', 'smaller', 'lower', 'slower', 'inversely'],
            hint: 'Look at a = g sin(theta) / (1 + I / mR^2) — I sits in the denominator!',
            revealAnswer: 'Acceleration decreases because larger I demands more torque from friction, holding back linear motion.'
          }
        },
        {
          badge: 'Step 3 · Exam Shortcut',
          title: 'Universal Incline Acceleration Formula',
          diagramKind: 'graph',
          formula: 'a = (g * sin(theta)) / (1 + k^2 / R^2)',
          callout: 'Sphere (k^2/R^2 = 2/5) beats Cylinder (1/2), which beats Ring (1) — independent of mass and radius!',
          gate: {
            prompt: 'Why did mass m cancel out from the final acceleration formula?',
            keywords: ['proportional', 'cancel', 'both', 'inertia', 'gravity', 'mg', 'mr^2', 'mass'],
            hint: 'Both gravitational force (mg sin theta) and moment of inertia (I = m k^2) contain mass m.',
            revealAnswer: 'Both driving force (mg sin theta) and rotational inertia (m k^2) scale linearly with m, so m cancels.'
          }
        }
      ]
    },
    {
      id: 'gauss-law',
      subject: 'Physics',
      title: 'Electrostatics · Gauss Law Symmetry',
      steps: [
        {
          badge: 'Step 1 · Gaussian Surface',
          title: 'Pick Symmetry Where |E| Is Constant',
          diagramKind: 'sphere',
          formula: 'Flux = integral(E . dA) = Q_enclosed / epsilon_0',
          callout: 'Never integrate blind! Choose a sphere, cylinder, or pillbox where E is either parallel or perpendicular to dA.',
          gate: {
            prompt: 'In 1 line, why do charges OUTSIDE the Gaussian surface not change the net flux?',
            keywords: ['enter', 'exit', 'cancel', 'inward', 'outward', 'zero', 'same'],
            hint: 'Think of field lines from an outside charge entering one side of the closed surface and leaving the other.',
            revealAnswer: 'Every field line from an outside charge that enters the closed surface also exits it, so inward and outward flux cancel to zero.'
          }
        },
        {
          badge: 'Step 2 · Inside vs Outside',
          title: 'Solid Non-Conducting Sphere Field',
          diagramKind: 'graph',
          formula: 'Inside (r < R): E = (rho * r) / (3 * epsilon_0)   |   Outside: E = kQ / r^2',
          callout: 'Inside a uniform sphere, enclosed charge scales as r^3 while area scales as r^2 — leaving E linearly proportional to r!',
          gate: {
            prompt: 'What happens to E at the exact centre r = 0 of a uniformly charged sphere?',
            keywords: ['zero', '0', 'cancel', 'symmetry', 'enclosed'],
            hint: 'Substitute r = 0 into Q_enclosed or think about radial symmetry at the centre.',
            revealAnswer: 'E = 0 at r = 0 because enclosed charge approaches zero (r^3) faster than area (r^2), and vectors cancel symmetrically.'
          }
        }
      ]
    },
    {
      id: 'kings-property',
      subject: 'Maths',
      title: 'Definite Integration · King Property',
      steps: [
        {
          badge: 'Step 1 · Reflection Trick',
          title: 'Mirror Limits with x -> (a + b - x)',
          diagramKind: 'graph',
          formula: 'I = int_a^b f(x) dx = int_a^b f(a + b - x) dx',
          callout: 'Adding the original integral and its mirrored version often collapses messy denominators to 1!',
          gate: {
            prompt: 'Why do we add 2I = int [f(x) + f(a+b-x)] dx instead of evaluating f(a+b-x) directly?',
            keywords: ['denominator', 'same', 'cancel', 'add', 'simplify', '1', 'constant'],
            hint: 'Usually f(x) and f(a+b-x) share the exact same denominator while their numerators sum to that denominator.',
            revealAnswer: 'Adding them combines fractions with the same denominator so numerator + denominator cancel cleanly to 1.'
          }
        },
        {
          badge: 'Step 2 · Symmetry Check',
          title: 'Zero-to-2a Split & Odd/Even Shortcut',
          diagramKind: 'couple',
          formula: 'int_-a^a f(x) dx = 0  if f(-x) = -f(x)   |   2 int_0^a f(x) dx  if even',
          callout: 'Always test f(-x) first on symmetric limits [-a, a] — 30% of JEE definite integral problems vanish to 0!',
          gate: {
            prompt: 'In 1 line, when does int_0^(2a) f(x) dx collapse to zero?',
            keywords: ['f(2a-x)', '-f(x)', 'negative', 'cancel', 'odd', 'opposite'],
            hint: 'Check the relation between f(2a - x) and f(x).',
            revealAnswer: 'When f(2a - x) = -f(x), the second half [a, 2a] exactly cancels the first half [0, a].'
          }
        }
      ]
    }
  ];

  function buildTopicDeck(topicTitle, subject) {
    const clean = String(topicTitle || '').trim();
    const low = clean.toLowerCase();
    if (low.includes('gauss') || low.includes('electrostat') || low.includes('flux')) return DEMO_DECKS[1];
    if (low.includes('integr') || low.includes('king') || low.includes('calculus') || (subject || '').toLowerCase() === 'maths') {
      return DEMO_DECKS[2];
    }
    if (!clean || low.includes('rotat') || low.includes('torque') || low.includes('physics')) {
      return DEMO_DECKS[0];
    }
    return {
      id: 'custom-' + low.replace(/[^a-z0-9]+/g, '-').slice(0, 28),
      subject: subject || 'Study',
      title: clean,
      steps: [
        {
          badge: 'Step 1 · Core Model',
          title: 'Break "' + clean.slice(0, 42) + '" to First Principles',
          diagramKind: 'couple',
          formula: 'Inputs  --->  Governing Law / Invariant  --->  Target Output',
          callout: 'Identify what stays conserved or constant before plugging in numbers.',
          gate: {
            prompt: 'Explain in 1 line: what is the main physical or logical invariant in this topic?',
            keywords: ['constant', 'conserv', 'equal', 'rate', 'law', 'energy', 'mass', 'balance', 'same', 'change', 'proportional'],
            hint: 'Ask yourself: what quantity does NOT change or links the input directly to the output?',
            revealAnswer: 'State the conserved quantity or governing relation (e.g., energy/charge/mass balance or rate law) linking given variables.'
          }
        },
        {
          badge: 'Step 2 · Edge Case & Trap',
          title: 'Check Boundary Conditions & Units',
          diagramKind: 'graph',
          formula: 'Limit check: x -> 0, x -> infinity, and sign convention',
          callout: 'Exam traps live at extreme boundaries and sign flips. Verify units on both sides.',
          gate: {
            prompt: 'Name 1 boundary check or common trap to test before locking your answer.',
            keywords: ['sign', 'unit', 'zero', 'limit', 'infinity', 'dimension', 'direction', 'minus', 'trap', 'boundary'],
            hint: 'Think about extreme values (0 or infinity), sign direction, or dimensional consistency.',
            revealAnswer: 'Check extreme limits (x -> 0 or infinity), direction/sign convention, and dimensional equality on LHS and RHS.'
          }
        }
      ]
    };
  }

  function renderDiagramSvg(kind) {
    if (kind === 'incline') {
      return (
        '<svg viewBox="0 0 280 116" class="aic-wb-svg" role="img" aria-label="Incline free body diagram">' +
        '  <polygon points="24,102 252,102 252,24" fill="rgba(56,189,248,0.12)" stroke="#38bdf8" stroke-width="1.8"/>' +
        '  <circle cx="154" cy="52" r="20" fill="rgba(99,102,241,0.28)" stroke="#a5b4fc" stroke-width="2"/>' +
        '  <circle cx="154" cy="52" r="3" fill="#f8fafc"/>' +
        '  <line x1="154" y1="52" x2="154" y2="96" stroke="#f87171" stroke-width="2" stroke-dasharray="3,2"/>' +
        '  <text x="160" y="94" fill="#fca5a5" font-size="10" font-family="monospace">mg</text>' +
        '  <line x1="162" y1="69" x2="194" y2="57" stroke="#34d399" stroke-width="2.4"/>' +
        '  <text x="196" y="57" fill="#6ee7b7" font-size="10" font-family="monospace">f_s (no slip)</text>' +
        '  <line x1="154" y1="52" x2="112" y2="67" stroke="#fbbf24" stroke-width="2.2"/>' +
        '  <text x="72" y="64" fill="#fde68a" font-size="10" font-family="monospace">a = alpha R</text>' +
        '  <text x="64" y="96" fill="#93c5fd" font-size="10" font-family="monospace">theta</text>' +
        '</svg>'
      );
    }
    if (kind === 'sphere') {
      return (
        '<svg viewBox="0 0 280 116" class="aic-wb-svg" role="img" aria-label="Gaussian surface diagram">' +
        '  <circle cx="140" cy="58" r="24" fill="rgba(251,191,36,0.22)" stroke="#fbbf24" stroke-width="2"/>' +
        '  <circle cx="140" cy="58" r="44" fill="none" stroke="#38bdf8" stroke-width="1.8" stroke-dasharray="5,4"/>' +
        '  <line x1="140" y1="58" x2="210" y2="58" stroke="#34d399" stroke-width="2"/>' +
        '  <line x1="140" y1="58" x2="140" y2="10" stroke="#34d399" stroke-width="2"/>' +
        '  <line x1="140" y1="58" x2="88" y2="96" stroke="#34d399" stroke-width="2"/>' +
        '  <text x="190" y="50" fill="#6ee7b7" font-size="10" font-family="monospace">E || dA</text>' +
        '  <text x="148" y="25" fill="#93c5fd" font-size="10" font-family="monospace">Gaussian r</text>' +
        '  <text x="128" y="62" fill="#fde68a" font-size="10" font-family="monospace">+Q</text>' +
        '</svg>'
      );
    }
    if (kind === 'graph') {
      return (
        '<svg viewBox="0 0 280 116" class="aic-wb-svg" role="img" aria-label="Concept trend graph">' +
        '  <line x1="36" y1="98" x2="254" y2="98" stroke="rgba(255,255,255,0.45)" stroke-width="1.5"/>' +
        '  <line x1="36" y1="16" x2="36" y2="98" stroke="rgba(255,255,255,0.45)" stroke-width="1.5"/>' +
        '  <path d="M 36 98 L 128 30 Q 178 44 246 84" fill="none" stroke="#38bdf8" stroke-width="2.5"/>' +
        '  <line x1="128" y1="18" x2="128" y2="98" stroke="#fbbf24" stroke-width="1.4" stroke-dasharray="4,3"/>' +
        '  <circle cx="128" cy="30" r="4" fill="#34d399"/>' +
        '  <text x="134" y="26" fill="#fde68a" font-size="10" font-family="monospace">Peak / Boundary</text>' +
        '  <text x="176" y="72" fill="#93c5fd" font-size="10" font-family="monospace">Decay / Limit</text>' +
        '</svg>'
      );
    }
    return (
      '<svg viewBox="0 0 280 116" class="aic-wb-svg" role="img" aria-label="Concept cause and effect diagram">' +
      '  <rect x="18" y="34" width="66" height="44" rx="10" fill="rgba(56,189,248,0.18)" stroke="#38bdf8" stroke-width="1.6"/>' +
      '  <text x="51" y="59" text-anchor="middle" fill="#e0f2fe" font-size="10" font-family="monospace">Cause</text>' +
      '  <line x1="86" y1="56" x2="108" y2="56" stroke="#34d399" stroke-width="2.2"/>' +
      '  <rect x="110" y="30" width="70" height="52" rx="12" fill="rgba(99,102,241,0.25)" stroke="#818cf8" stroke-width="1.8"/>' +
      '  <text x="145" y="54" text-anchor="middle" fill="#e0e7ff" font-size="10" font-family="monospace">Core</text>' +
      '  <text x="145" y="67" text-anchor="middle" fill="#a5b4fc" font-size="9" font-family="monospace">Invariant</text>' +
      '  <line x1="182" y1="56" x2="204" y2="56" stroke="#34d399" stroke-width="2.2"/>' +
      '  <rect x="206" y="34" width="58" height="44" rx="10" fill="rgba(52,211,153,0.18)" stroke="#34d399" stroke-width="1.6"/>' +
      '  <text x="235" y="59" text-anchor="middle" fill="#d1fae5" font-size="10" font-family="monospace">Result</text>' +
      '</svg>'
    );
  }

  function evaluateRecallAttempt(gate, answerText) {
    const clean = String(answerText || '').trim();
    const low = clean.toLowerCase();
    if (clean.length < 4) {
      return {
        passed: false,
        feedback: 'Too short — write at least one crisp phrase (or tap Hint / Reveal below after this try).'
      };
    }
    const keywords = Array.isArray(gate && gate.keywords) ? gate.keywords : [];
    const matched = keywords.filter(function (kw) {
      return low.includes(String(kw).toLowerCase());
    });
    if (matched.length >= 1 && clean.split(/\s+/).length >= 3) {
      return {
        passed: true,
        matched: matched,
        feedback: 'Shabash! Key idea spotted (' + matched.slice(0, 2).join(', ') + '). Step unlocked!'
      };
    }
    if (clean.split(/\s+/).length >= 8) {
      return {
        passed: true,
        matched: matched,
        feedback: 'Solid reasoning effort! Next whiteboard step unlocked.'
      };
    }
    return {
      passed: false,
      feedback: 'Close! Connect your 1-liner to the core invariant — Hint & Reveal are now unlocked.'
    };
  }

  function createWhiteboardSession(deck) {
    const activeDeck = deck || DEMO_DECKS[0];
    let stepIndex = 0;
    const stepStates = activeDeck.steps.map(function () {
      return { attempts: 0, unlocked: false, hintShown: false, revealed: false, lastAnswer: '', feedback: '' };
    });

    function currentStep() {
      return activeDeck.steps[stepIndex];
    }

    function currentGateState() {
      return stepStates[stepIndex];
    }

    return {
      getDeck: function () { return activeDeck; },
      getStepIndex: function () { return stepIndex; },
      getStepCount: function () { return activeDeck.steps.length; },
      getCurrentStep: currentStep,
      getGateState: currentGateState,
      canAdvance: function () {
        const st = currentGateState();
        return !!(st && st.unlocked);
      },
      canEscapeHatch: function () {
        const st = currentGateState();
        return !!(st && st.attempts >= 1 && !st.unlocked);
      },
      submitAttempt: function (text) {
        const step = currentStep();
        const st = currentGateState();
        st.attempts += 1;
        st.lastAnswer = String(text || '');
        const verdict = evaluateRecallAttempt(step.gate, st.lastAnswer);
        st.feedback = verdict.feedback;
        if (verdict.passed) {
          st.unlocked = true;
        }
        return {
          passed: verdict.passed,
          attempts: st.attempts,
          escapeHatchReady: !st.unlocked && st.attempts >= 1,
          feedback: st.feedback
        };
      },
      showHint: function () {
        const st = currentGateState();
        if (st.attempts < 1 && !st.unlocked) {
          return { allowed: false, hint: 'Try 1 quick answer first to unlock the Hint.' };
        }
        st.hintShown = true;
        return { allowed: true, hint: currentStep().gate.hint };
      },
      revealAndUnlock: function () {
        const st = currentGateState();
        if (st.attempts < 1 && !st.unlocked) {
          return { allowed: false, answer: '' };
        }
        st.revealed = true;
        st.unlocked = true;
        st.feedback = 'Revealed via Escape Hatch — ready to advance!';
        return { allowed: true, answer: currentStep().gate.revealAnswer };
      },
      nextStep: function () {
        const st = currentGateState();
        if (!st.unlocked) return false;
        if (stepIndex < activeDeck.steps.length - 1) {
          stepIndex += 1;
          return true;
        }
        return false;
      },
      prevStep: function () {
        if (stepIndex > 0) {
          stepIndex -= 1;
          return true;
        }
        return false;
      },
      isCompleted: function () {
        return stepIndex === activeDeck.steps.length - 1 && currentGateState().unlocked;
      }
    };
  }

  async function maybeEnhanceDeckWithGemini(topicTitle, subject, apiKey) {
    if (!apiKey || typeof fetch !== 'function') return buildTopicDeck(topicTitle, subject);
    try {
      const prompt =
        'Create a 3-step Socratic Feynman whiteboard plan for "' + topicTitle + '" (' + (subject || 'STEM') + '). ' +
        'Return strict JSON array of 3 objects with keys: badge, title, formula, callout, prompt, hint, revealAnswer.';
      const endpoint = 'https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=' + encodeURIComponent(apiKey);
      const res = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          contents: [{ role: 'user', parts: [{ text: prompt }] }],
          generationConfig: { temperature: 0.3, maxOutputTokens: 900 }
        })
      });
      if (!res.ok) return buildTopicDeck(topicTitle, subject);
      const data = await res.json();
      const raw = data && data.candidates && data.candidates[0] &&
        data.candidates[0].content && data.candidates[0].content.parts &&
        data.candidates[0].content.parts[0] && data.candidates[0].content.parts[0].text;
      if (!raw) return buildTopicDeck(topicTitle, subject);
      const jsonMatch = raw.match(/\[[\s\S]*\]/);
      if (!jsonMatch) return buildTopicDeck(topicTitle, subject);
      const parsed = JSON.parse(jsonMatch[0]);
      if (!Array.isArray(parsed) || parsed.length === 0) return buildTopicDeck(topicTitle, subject);
      const kinds = ['incline', 'couple', 'graph'];
      return {
        id: 'gemini-' + Date.now(),
        subject: subject || 'AI Guide',
        title: topicTitle,
        steps: parsed.slice(0, 4).map(function (item, idx) {
          return {
            badge: String(item.badge || ('Step ' + (idx + 1))),
            title: String(item.title || ('Concept Step ' + (idx + 1))),
            diagramKind: kinds[idx % kinds.length],
            formula: String(item.formula || ''),
            callout: String(item.callout || ''),
            gate: {
              prompt: String(item.prompt || 'Explain why this step works in 1 line.'),
              keywords: ['because', 'force', 'rate', 'energy', 'law', 'equal', 'change', 'zero', 'same', 'mass', 'charge'],
              hint: String(item.hint || 'Focus on the main physical or mathematical reason.'),
              revealAnswer: String(item.revealAnswer || 'Step holds from the governing invariant above.')
            }
          };
        })
      };
    } catch (e) {
      return buildTopicDeck(topicTitle, subject);
    }
  }

  const api = {
    DEMO_DECKS: DEMO_DECKS,
    buildTopicDeck: buildTopicDeck,
    renderDiagramSvg: renderDiagramSvg,
    evaluateRecallAttempt: evaluateRecallAttempt,
    createWhiteboardSession: createWhiteboardSession,
    maybeEnhanceDeckWithGemini: maybeEnhanceDeckWithGemini
  };

  root.AiSocraticWhiteboard = api;
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
})(typeof window !== 'undefined' ? window : globalThis);
