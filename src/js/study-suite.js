/**
 * study-suite.js
 * Implements:
 * 1. User-Defined Syllabus & Practice Question Progress Tracker
 * 2. 1-Tap Flashcards & Break Revision (with Gemini 3.8 Flash save hook)
 * 3. Desktop/Mobile Focus End Alerts & Gentle Web Audio Bell Chime
 * 4. Session Scratchpad (📝 Notes tab in Room Drawer)
 */

(function () {
  const KEY_SYLLABUS = 'lockedin_syllabus_progress';
  const KEY_FLASHCARDS = 'lockedin_flashcards';
  const KEY_NOTES = 'lockedin_scratchpad_notes';

  const DEFAULT_SUBJECTS = ['Math', 'Science', 'Language', 'Other'];

  let activeSubject = '';
  let syllabusState = loadJSON(KEY_SYLLABUS, {});
  let flashcards = loadJSON(KEY_FLASHCARDS, []);
  let currentCardIdx = 0;
  let isCardFlipped = false;

  function loadJSON(key, fallback) {
    try {
      const raw = localStorage.getItem(key);
      return raw ? JSON.parse(raw) : fallback;
    } catch (e) {
      return fallback;
    }
  }

  function saveJSON(key, val) {
    try {
      localStorage.setItem(key, JSON.stringify(val));
    } catch (e) {}
  }

  function toast(msg) {
    if (window.showToast) window.showToast(msg, 3200);
  }

  // ---- 1. Gentle Web Audio Chime + Browser Notification ----
  function playFocusChime(isBreakOver = false) {
    try {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (!AudioCtx) return;
      const ctx = new AudioCtx();
      const notes = isBreakOver ? [523.25, 659.25] : [659.25, 880, 1046.5];
      notes.forEach((freq, i) => {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = 'sine';
        osc.frequency.value = freq;
        const start = ctx.currentTime + i * 0.14;
        gain.gain.setValueAtTime(0.001, start);
        gain.gain.exponentialRampToValueAtTime(0.14, start + 0.03);
        gain.gain.exponentialRampToValueAtTime(0.001, start + 0.55);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(start);
        osc.stop(start + 0.56);
      });
      setTimeout(() => ctx.close().catch(() => {}), 1200);
    } catch (e) {}
  }

  function sendTimerNotification(title, body) {
    if (!('Notification' in window)) return;
    if (Notification.permission === 'granted') {
      try {
        new Notification(title, { body });
      } catch (e) {}
    }
  }

  function requestNotificationPermissionOnce() {
    if ('Notification' in window && Notification.permission === 'default') {
      Notification.requestPermission().catch(() => {});
    }
  }

  function getUserSubjects() {
    let profile = null;
    try { profile = JSON.parse(localStorage.getItem('lockedin_student_profile') || 'null'); } catch (e) {}
    if (profile && Array.isArray(profile.subjects)) return profile.subjects;
    return [...DEFAULT_SUBJECTS];
  }

  function syncCustomSubjects() {
    syllabusState = loadJSON(KEY_SYLLABUS, {});
    const subjects = getUserSubjects();
    const esc = (s) => (window.escapeHtml ? window.escapeHtml(s) : String(s || ''));

    // Update Syllabus subject buttons
    const subjRow = document.getElementById('syllabus-subjects-row') || document.querySelector('#hub-pane-syllabus > div:first-child');
    if (subjRow) {
      if (!subjects.length) {
        subjRow.innerHTML = '';
        activeSubject = '';
      } else {
        if (!activeSubject || !subjects.includes(activeSubject)) activeSubject = subjects[0];
        const subjectIconName = (subj) => {
          const low = String(subj || '').toLowerCase();
          if (low.includes('phys')) return 'atom';
          if (low.includes('chem')) return 'flask';
          if (low.includes('math') || low.includes('calc') || low.includes('alg')) return 'sigma';
          if (low.includes('bio') || low.includes('botany') || low.includes('zoology')) return 'leaf';
          if (low.includes('code') || low.includes('cs') || low.includes('python') || low.includes('ip')) return 'monitor';
          if (low.includes('eng') || low.includes('lang') || low.includes('lit')) return 'book-open';
          return 'sparkles';
        };
        subjRow.innerHTML = subjects.map((s) => {
          const ico = window.iconSvg ? window.iconSvg(subjectIconName(s)) : '';
          return `<button type="button" class="filter-chip syllabus-subj-btn ${s === activeSubject ? 'active' : ''}" data-subject="${esc(s)}">${ico} ${esc(s)}</button>`;
        }).join('');
        if (subjRow.dataset.delegated !== '1') {
          subjRow.dataset.delegated = '1';
          subjRow.addEventListener('click', (e) => {
            const btn = e.target.closest('.syllabus-subj-btn');
            if (!btn) return;
            subjRow.querySelectorAll('.syllabus-subj-btn').forEach((b) => b.classList.remove('active'));
            btn.classList.add('active');
            activeSubject = btn.getAttribute('data-subject') || getUserSubjects()[0];
            renderSyllabus();
          });
        }
      }
    }

    const effective = subjects.length ? subjects : ['General'];
    // Populate Test, Mistake, Formula & Flashcard subject dropdowns
    const testSubj = document.getElementById('test-subject-select');
    if (testSubj) {
      const testSubjects = Array.from(new Set(['Physics', 'Chemistry', 'Mathematics', ...effective]));
      const prevTestSubj = testSubj.value || 'Mixed';
      testSubj.innerHTML = `<option value="Mixed">Mixed (PCM)</option>` +
        testSubjects.map((s) => `<option value="${esc(s)}">${esc(s)}</option>`).join('');
      if (prevTestSubj === 'Mixed' || testSubjects.includes(prevTestSubj)) {
        testSubj.value = prevTestSubj;
      }
      testSubj.dispatchEvent(new Event('change'));
    }
    const mkSubj = document.getElementById('mistake-subj-input');
    if (mkSubj) {
      mkSubj.innerHTML = [...effective, ...(effective.includes('General') ? [] : ['General'])].map((s) =>
        `<option value="${esc(s)}">${esc(s)}</option>`
      ).join('');
    }
    const fmSubj = document.getElementById('formula-subj-filter');
    if (fmSubj) {
      const vaultSubjects = Array.from(new Set(['Physics', 'Chemistry', 'Mathematics', ...effective]));
      fmSubj.innerHTML = `<option value="All">All Subjects</option>` +
        vaultSubjects.map((s) => `<option value="${esc(s)}">${esc(s)}</option>`).join('');
    }
    const fcSubj = document.getElementById('fc-input-subj');
    if (fcSubj) {
      fcSubj.innerHTML = ['General', ...subjects].map((s) =>
        `<option value="${esc(s)}">${esc(s)}</option>`
      ).join('');
    }
    renderSyllabus();
  }

  // ---- 2. Syllabus & Practice Tracker ----
  function getChapterKey(subj, name) {
    return `${subj}::${name}`;
  }

  function getChapterData(subj, name) {
    const k = getChapterKey(subj, name);
    return syllabusState[k] || { theory: false, formulas: false, traps: false, pyq: false, star: false, pyqCount: 0 };
  }

  function renderSyllabus() {
    const listEl = document.getElementById('syllabus-chapter-list');
    const summaryEl = document.getElementById('syllabus-subject-summary');
    if (!listEl) return;

    const subjects = getUserSubjects();
    if (!subjects.length || !activeSubject) {
      listEl.innerHTML = `
        <div class="empty-state">
          <div class="empty-state-art">${window.iconSvg ? window.iconSvg('book-open', 'li-icon-lg') : ''}</div>
          <p>${window.t ? window.t('empty.subjects') : 'Add your subjects in Settings → Study Profile'}</p>
          <button type="button" id="btn-empty-open-profile" class="mod-btn" style="margin-top:8px;">⚙️ Open Settings → Study Profile</button>
        </div>
      `;
      document.getElementById('btn-empty-open-profile')?.addEventListener('click', () => {
        document.getElementById('syllabus-modal')?.classList.add('hidden');
        document.getElementById('btn-open-settings')?.click();
        setTimeout(() => document.getElementById('settings-study-profile-box')?.scrollIntoView({ behavior: 'smooth' }), 120);
      });
      if (summaryEl) summaryEl.textContent = 'No subjects configured yet';
      return;
    }

    const customKey = `custom::${activeSubject}`;
    const chapters = Array.isArray(syllabusState[customKey]) ? syllabusState[customKey] : [];

    let totalDone = 0;
    const totalChecks = chapters.length * 4;

    listEl.innerHTML = '';
    if (!chapters.length) {
      listEl.innerHTML = `<div class="empty-state"><div class="empty-state-art">${window.iconSvg ? window.iconSvg('pen-tool', 'li-icon-lg') : ''}</div><p>No topics added for ${window.escapeHtml ? window.escapeHtml(activeSubject) : activeSubject} yet. Add your first chapter/module above!</p></div>`;
    }
    chapters.forEach((chName) => {
      const data = getChapterData(activeSubject, chName);
      const doneCount = [data.theory, data.formulas, data.traps, data.pyq].filter(Boolean).length;
      totalDone += doneCount;
      const pct = Math.round((doneCount / 4) * 100);

      const row = document.createElement('div');
      row.className = 'syllabus-chapter-card';
      row.innerHTML = `
        <div class="syllabus-ch-top">
          <div style="display:flex; align-items:center; gap:6px;">
            <button type="button" class="syllabus-star-btn ${data.star ? 'starred' : ''}" title="Star High-Priority Topic">${data.star ? '⭐' : '☆'}</button>
            <strong style="font-size:0.86rem;">${(window.escapeHtml ? window.escapeHtml(chName) : chName)}</strong>
          </div>
          <span class="chip-badge" style="font-size:0.7rem; padding:2px 7px;">${pct}% · ${data.pyqCount || 0} Qs</span>
        </div>
        <div class="todo-progress-track" style="height:5px; margin:6px 0;">
          <div class="todo-progress-fill" style="width:${pct}%;"></div>
        </div>
        <div class="syllabus-checks-row">
          <label class="syl-check"><input type="checkbox" data-field="theory" ${data.theory ? 'checked' : ''}> Concepts</label>
          <label class="syl-check"><input type="checkbox" data-field="formulas" ${data.formulas ? 'checked' : ''}> Notes</label>
          <label class="syl-check"><input type="checkbox" data-field="traps" ${data.traps ? 'checked' : ''}> Review</label>
          <label class="syl-check"><input type="checkbox" data-field="pyq" ${data.pyq ? 'checked' : ''}> Practice</label>
          <button type="button" class="mod-btn syl-pyq-plus" style="margin-left:auto; font-size:0.7rem; padding:2px 7px;">+5 Qs</button>
        </div>
      `;

      const k = getChapterKey(activeSubject, chName);
      row.querySelector('.syllabus-star-btn').addEventListener('click', () => {
        const cur = getChapterData(activeSubject, chName);
        cur.star = !cur.star;
        syllabusState[k] = cur;
        saveJSON(KEY_SYLLABUS, syllabusState);
        renderSyllabus();
      });

      row.querySelectorAll('input[type="checkbox"]').forEach((cb) => {
        cb.addEventListener('change', () => {
          const cur = getChapterData(activeSubject, chName);
          cur[cb.getAttribute('data-field')] = cb.checked;
          syllabusState[k] = cur;
          saveJSON(KEY_SYLLABUS, syllabusState);
          renderSyllabus();
        });
      });

      row.querySelector('.syl-pyq-plus').addEventListener('click', () => {
        const cur = getChapterData(activeSubject, chName);
        cur.pyqCount = (cur.pyqCount || 0) + 5;
        if (cur.pyqCount >= 20) cur.pyq = true;
        syllabusState[k] = cur;
        saveJSON(KEY_SYLLABUS, syllabusState);
        renderSyllabus();
      });

      listEl.appendChild(row);
    });

    if (summaryEl) {
      const overallPct = totalChecks ? Math.round((totalDone / totalChecks) * 100) : 0;
      summaryEl.textContent = `${activeSubject} Mastery: ${overallPct}% (${totalDone}/${totalChecks} milestones)`;
    }
  }

  // ---- 3. Flashcards ----
  function renderFlashcards() {
    const frontEl = document.getElementById('fc-card-front');
    const backEl = document.getElementById('fc-card-back');
    const counterEl = document.getElementById('fc-counter');
    if (!frontEl || !backEl) return;

    if (!flashcards.length) {
      frontEl.textContent = 'No cards yet. Add your first one! 🗂️';
      backEl.textContent = 'Tap to flip once you add cards.';
      if (counterEl) counterEl.textContent = '0 / 0';
      return;
    }

    if (currentCardIdx >= flashcards.length) currentCardIdx = 0;
    if (currentCardIdx < 0) currentCardIdx = flashcards.length - 1;
    const card = flashcards[currentCardIdx];
    frontEl.textContent = card.q;
    backEl.textContent = card.a;
    frontEl.classList.toggle('hidden', isCardFlipped);
    backEl.classList.toggle('hidden', !isCardFlipped);
    if (counterEl) counterEl.textContent = `${currentCardIdx + 1} / ${flashcards.length}`;
  }

  function addFlashcard(q, a) {
    const cleanQ = (q || '').trim().slice(0, 220);
    const cleanA = (a || '').trim().slice(0, 800);
    if (!cleanQ || !cleanA) return;
    flashcards.unshift({ q: cleanQ, a: cleanA, createdAt: Date.now() });
    if (flashcards.length > 80) flashcards.pop();
    saveJSON(KEY_FLASHCARDS, flashcards);
    currentCardIdx = 0;
    isCardFlipped = false;
    renderFlashcards();
    toast('🗂️ Saved to Flashcards!');
  }

  // ---- 4. Session Scratchpad ----
  function initScratchpad() {
    const area = document.getElementById('room-scratchpad-input');
    const countEl = document.getElementById('scratchpad-char-count');
    const copyBtn = document.getElementById('btn-copy-scratchpad');
    const downloadBtn = document.getElementById('btn-download-scratchpad');
    if (!area) return;

    area.value = localStorage.getItem(KEY_NOTES) || '';
    const updateCount = () => {
      if (countEl) countEl.textContent = `${area.value.length} chars`;
    };
    updateCount();

    area.addEventListener('input', () => {
      localStorage.setItem(KEY_NOTES, area.value);
      updateCount();
    });

    if (copyBtn) {
      copyBtn.addEventListener('click', () => {
        navigator.clipboard?.writeText(area.value).then(() => toast('📋 Notes copied!')).catch(() => {});
      });
    }

    if (downloadBtn) {
      downloadBtn.addEventListener('click', () => {
        const blob = new Blob([area.value || ''], { type: 'text/plain;charset=utf-8' });
        const a = document.createElement('a');
        a.href = URL.createObjectURL(blob);
        a.download = `locked-in-notes-${new Date().toISOString().slice(0, 10)}.txt`;
        a.click();
        URL.revokeObjectURL(a.href);
        toast('⬇️ Notes exported!');
      });
    }
  }

  // ---- 5. PWA Service Worker (registered automatically by vite-plugin-pwa) ----
  function registerSW() {}

  const StudySuite = {
    getUserSubjects,
    syncCustomSubjects,
    init() {
      registerSW();
      initScratchpad();
      syncCustomSubjects();
      renderFlashcards();

      // Syllabus Modal Open/Close
      const openSylBtn = document.getElementById('btn-open-syllabus');
      const closeSylBtn = document.getElementById('btn-close-syllabus');
      const sylModal = document.getElementById('syllabus-modal');
      if (openSylBtn && sylModal) {
        openSylBtn.addEventListener('click', () => {
          sylModal.classList.remove('hidden');
          renderSyllabus();
        });
      }
      if (closeSylBtn && sylModal) {
        closeSylBtn.addEventListener('click', () => sylModal.classList.add('hidden'));
      }

      document.querySelectorAll('.syllabus-subj-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
          document.querySelectorAll('.syllabus-subj-btn').forEach((b) => b.classList.remove('active'));
          btn.classList.add('active');
          activeSubject = btn.getAttribute('data-subject') || getUserSubjects()[0] || 'General';
          renderSyllabus();
        });
      });

      const addChBtn = document.getElementById('btn-add-custom-chapter');
      const addChInput = document.getElementById('input-custom-chapter');
      if (addChBtn && addChInput) {
        addChBtn.addEventListener('click', () => {
          const name = (addChInput.value || '').trim().slice(0, 48);
          if (!name) return;
          const customKey = `custom::${activeSubject}`;
          if (!Array.isArray(syllabusState[customKey])) syllabusState[customKey] = [];
          if (!syllabusState[customKey].includes(name)) {
            syllabusState[customKey].push(name);
            saveJSON(KEY_SYLLABUS, syllabusState);
            renderSyllabus();
          }
          addChInput.value = '';
        });
      }

      // Flashcards UI
      const fcCard = document.getElementById('fc-card-box');
      if (fcCard) {
        fcCard.addEventListener('click', () => {
          if (!flashcards.length) return;
          isCardFlipped = !isCardFlipped;
          renderFlashcards();
        });
      }
      document.getElementById('fc-prev-btn')?.addEventListener('click', () => {
        currentCardIdx--;
        isCardFlipped = false;
        renderFlashcards();
      });
      document.getElementById('fc-next-btn')?.addEventListener('click', () => {
        currentCardIdx++;
        isCardFlipped = false;
        renderFlashcards();
      });
      document.getElementById('fc-delete-btn')?.addEventListener('click', () => {
        if (!flashcards.length) return;
        flashcards.splice(currentCardIdx, 1);
        saveJSON(KEY_FLASHCARDS, flashcards);
        isCardFlipped = false;
        renderFlashcards();
      });
      document.getElementById('btn-add-flashcard')?.addEventListener('click', () => {
        const q = document.getElementById('fc-input-q')?.value || '';
        const a = document.getElementById('fc-input-a')?.value || '';
        if (!q.trim() || !a.trim()) {
          toast('⚠️ Enter both Question and Answer.');
          return;
        }
        addFlashcard(q, a);
        document.getElementById('fc-input-q').value = '';
        document.getElementById('fc-input-a').value = '';
      });
      document.getElementById('btn-save-ai-flashcard')?.addEventListener('click', () => {
        const q = document.getElementById('ai-tutor-question')?.value || 'AI Study Note';
        const a = document.getElementById('ai-tutor-output')?.textContent || '';
        if (!a.trim()) {
          toast('⚠️ Generate an AI answer first.');
          return;
        }
        addFlashcard(q, a);
      });

      // Ask notification permission when user starts timer
      document.getElementById('timer-start-btn')?.addEventListener('click', requestNotificationPermissionOnce);
    },

    onTimerEnd(mode) {
      const quiet = !!(window.isQuietHoursActive && window.isQuietHoursActive());
      if (mode === 'FOCUS') {
        if (!quiet) {
          playFocusChime(false);
          sendTimerNotification('🏆 Focus Block Complete!', 'Time for a well-earned break. Check your coins & streak!');
        }
      } else {
        if (!quiet) {
          playFocusChime(true);
          sendTimerNotification('🔔 Break Over!', 'Ready to lock back in? Click Start Focus.');
        }
      }
    }
  };

  window.StudySuite = StudySuite;
  const runSuiteInit = () => {
    try { StudySuite.init(); } catch (err) {
      console.error('[ErrorBoundary] StudySuite.init failed:', err);
      window.showToast?.('This feature is temporarily unavailable', 3000);
    }
  };
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', runSuiteInit);
  } else {
    runSuiteInit();
  }
})();
