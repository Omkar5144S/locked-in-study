/**
 * src/js/welcome-setup.js
 * 3-Step First-Run Visual Onboarding Wizard (Regain-style student flow).
 */
(function () {
  const DONE_KEY = 'lockedin_onboarding_v1_done';
  const PROFILE_KEY = 'lockedin_student_profile';
  const EXAM_KEY = 'lockedin_exam_target';

  const EXAM_DEFAULTS = {
    JEE: ['Physics', 'Chemistry', 'Maths'],
    NEET: ['Physics', 'Chemistry', 'Biology'],
    Boards: ['Physics', 'Chemistry', 'Maths', 'English'],
    'Coding / College': ['Computer Science', 'Maths']
  };

  let currentStep = 1;
  let selectedExam = 'JEE';
  let selectedSubjects = new Set(EXAM_DEFAULTS.JEE);

  function markDone() {
    try {
      localStorage.setItem(DONE_KEY, '1');
    } catch (e) {}
  }

  function renderStep(dialog) {
    if (!dialog) return;
    const label = document.getElementById('ws-step-label');
    if (label) label.textContent = `Step ${currentStep} of 3`;

    dialog.querySelectorAll('[data-ws-dot]').forEach((dot) => {
      const n = Number(dot.getAttribute('data-ws-dot'));
      dot.classList.toggle('is-active', n === currentStep);
      dot.classList.toggle('is-done', n < currentStep);
    });

    dialog.querySelectorAll('.ws-pane').forEach((pane) => {
      const stepNum = Number(pane.getAttribute('data-ws-step'));
      pane.classList.toggle('hidden', stepNum !== currentStep);
    });

    if (currentStep === 2) {
      refreshShieldBadges();
    }
  }

  function syncSubjectChips(dialog) {
    dialog.querySelectorAll('#ws-subject-row .ws-chip').forEach((chip) => {
      const subj = chip.getAttribute('data-ws-subj');
      chip.classList.toggle('is-selected', selectedSubjects.has(subj));
    });
  }

  function saveGoalAndSubjects() {
    const subjects = Array.from(selectedSubjects);
    const list = subjects.length ? subjects : ['General'];
    try {
      const existing = JSON.parse(localStorage.getItem(PROFILE_KEY) || '{}') || {};
      localStorage.setItem(PROFILE_KEY, JSON.stringify({
        ...existing,
        exam: selectedExam,
        subjects: list
      }));
      localStorage.setItem('lockedin_active_subject', list[0]);

      const examCfg = JSON.parse(localStorage.getItem(EXAM_KEY) || 'null') || {};
      const defaultDate = new Date();
      defaultDate.setDate(defaultDate.getDate() + 45);
      const y = defaultDate.getFullYear();
      const m = String(defaultDate.getMonth() + 1).padStart(2, '0');
      const d = String(defaultDate.getDate()).padStart(2, '0');
      localStorage.setItem(EXAM_KEY, JSON.stringify({
        name: selectedExam,
        date: examCfg.date || `${y}-${m}-${d}`,
        dailyGoalMins: examCfg.dailyGoalMins || 120
      }));
    } catch (e) {}
  }

  function getShieldState() {
    const native = window.LockedInNative;
    const isNative = Boolean(native?.isNativeShell?.());
    const perms = native?.getNativePermissionStatuses?.() || null;
    const prefs = native?.getShieldPrefs?.() || {};

    const shortsEnabled = prefs.blockShorts !== false || !!prefs.youtubeStudyOnly;
    const shortsActive = isNative ? (Boolean(perms?.accessibility) && shortsEnabled) : Boolean(prefs.youtubeStudyOnly || prefs.blockShorts);

    const guardEnabled = Boolean(native?.isGuardEnabled?.());
    const appGuardActive = isNative ? (Boolean(perms?.usageAccess) && guardEnabled) : guardEnabled;

    return { isNative, perms, shortsActive, appGuardActive };
  }

  function refreshShieldBadges() {
    const { shortsActive, appGuardActive } = getShieldState();

    const shortsCard = document.getElementById('ws-card-shorts');
    const shortsBtn = document.getElementById('ws-btn-shorts');
    if (shortsCard) shortsCard.classList.toggle('is-active', shortsActive);
    if (shortsBtn) shortsBtn.textContent = shortsActive ? 'Active' : 'Enable';

    const guardCard = document.getElementById('ws-card-appguard');
    const guardBtn = document.getElementById('ws-btn-appguard');
    if (guardCard) guardCard.classList.toggle('is-active', appGuardActive);
    if (guardBtn) guardBtn.textContent = appGuardActive ? 'Active' : 'Enable';
  }

  function openWelcomeSetup(forceStep = 1) {
    const dialog = document.getElementById('welcome-setup-dialog');
    if (!dialog) return;
    currentStep = forceStep;
    renderStep(dialog);
    if (!dialog.open) {
      if (typeof dialog.showModal === 'function') {
        dialog.showModal();
      } else {
        dialog.setAttribute('open', '');
      }
    }
  }

  function closeWelcomeSetup() {
    const dialog = document.getElementById('welcome-setup-dialog');
    markDone();
    if (!dialog) return;
    if (typeof dialog.close === 'function' && dialog.open) {
      dialog.close();
    } else {
      dialog.removeAttribute('open');
    }
  }

  function installLightDismissFallback(dialog) {
    if (!dialog || 'closedBy' in HTMLDialogElement.prototype) return;
    const outside = (e) => {
      const r = dialog.getBoundingClientRect();
      return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
    };
    let pressedOutside = false;
    dialog.addEventListener('pointerdown', (e) => { pressedOutside = outside(e); });
    dialog.addEventListener('pointerup', (e) => {
      if (pressedOutside && outside(e)) closeWelcomeSetup();
    });
  }

  function initWelcomeSetup() {
    const dialog = document.getElementById('welcome-setup-dialog');
    if (!dialog) return;

    installLightDismissFallback(dialog);

    dialog.addEventListener('close', () => {
      markDone();
      dialog.returnValue = '';
    });

    document.getElementById('ws-close-btn')?.addEventListener('click', closeWelcomeSetup);
    document.getElementById('ws-skip-1')?.addEventListener('click', closeWelcomeSetup);
    document.getElementById('ws-skip-btn')?.addEventListener('click', closeWelcomeSetup);

    dialog.querySelectorAll('#ws-exam-grid .ws-chip').forEach((btn) => {
      btn.addEventListener('click', () => {
        selectedExam = btn.getAttribute('data-ws-exam') || 'JEE';
        dialog.querySelectorAll('#ws-exam-grid .ws-chip').forEach((b) => {
          b.classList.toggle('is-selected', b === btn);
        });
        selectedSubjects = new Set(EXAM_DEFAULTS[selectedExam] || EXAM_DEFAULTS.JEE);
        syncSubjectChips(dialog);
      });
    });

    dialog.querySelectorAll('#ws-subject-row .ws-chip').forEach((btn) => {
      btn.addEventListener('click', () => {
        const subj = btn.getAttribute('data-ws-subj');
        if (!subj) return;
        if (selectedSubjects.has(subj)) {
          if (selectedSubjects.size > 1) selectedSubjects.delete(subj);
        } else {
          selectedSubjects.add(subj);
        }
        syncSubjectChips(dialog);
      });
    });

    document.getElementById('ws-next-1')?.addEventListener('click', () => {
      saveGoalAndSubjects();
      currentStep = 2;
      renderStep(dialog);
    });

    document.getElementById('ws-back-2')?.addEventListener('click', () => {
      currentStep = 1;
      renderStep(dialog);
    });

    document.getElementById('ws-next-2')?.addEventListener('click', () => {
      currentStep = 3;
      renderStep(dialog);
    });

    document.getElementById('ws-back-3')?.addEventListener('click', () => {
      currentStep = 2;
      renderStep(dialog);
    });

    document.getElementById('ws-btn-shorts')?.addEventListener('click', () => {
      const native = window.LockedInNative;
      native?.setShieldPref?.('blockShorts', true);
      native?.setShieldPref?.('youtubeStudyOnly', true);
      const { isNative, perms } = getShieldState();
      if (isNative && !perms?.accessibility) {
        native?.openNativeSystemSettings?.('accessibility');
      }
      refreshShieldBadges();
    });

    document.getElementById('ws-btn-appguard')?.addEventListener('click', () => {
      const native = window.LockedInNative;
      native?.setGuardEnabled?.(true);
      const { isNative, perms } = getShieldState();
      if (isNative && !perms?.usageAccess) {
        native?.openNativeSystemSettings?.('usage');
      }
      refreshShieldBadges();
    });

    document.getElementById('ws-btn-start-solo')?.addEventListener('click', () => {
      saveGoalAndSubjects();
      closeWelcomeSetup();
      const startBtn = document.getElementById('timer-start-btn');
      if (startBtn) {
        startBtn.click();
      } else if (window.StudyTimer?.startTimer) {
        window.StudyTimer.startTimer();
      }
    });

    document.getElementById('ws-btn-join-squad')?.addEventListener('click', () => {
      saveGoalAndSubjects();
      closeWelcomeSetup();
      const publicRoomList = document.getElementById('public-room-list');
      const firstJoinableRoom = publicRoomList?.querySelector('.au-join-btn:not([disabled])');
      if (firstJoinableRoom) {
        firstJoinableRoom.click();
      } else {
        if (window.showToast) window.showToast('🎧 Pick a live focus room from the Active Rooms list below.', 4000);
        publicRoomList?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      }
    });

    document.getElementById('btn-replay-welcome-setup')?.addEventListener('click', () => {
      document.getElementById('btn-close-settings')?.click();
      openWelcomeSetup(1);
    });

    window.addEventListener('focus', refreshShieldBadges);
    window.addEventListener('lockedin:native-sync', refreshShieldBadges);
    document.addEventListener('visibilitychange', () => {
      if (!document.hidden) refreshShieldBadges();
    });

    window.openWelcomeSetup = openWelcomeSetup;

    let done = false;
    try {
      done = localStorage.getItem(DONE_KEY) === '1';
    } catch (e) {}
    if (!done) {
      setTimeout(() => openWelcomeSetup(1), 350);
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initWelcomeSetup);
  } else {
    initWelcomeSetup();
  }
})();
