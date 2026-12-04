/**
 * Living 2.5D Animated Vector Study Pets (GPU-only SVG + CSS keyframes)
 * Supports 5 expressive layered-shading pets:
 *  - cat (Pixel Cat)
 *  - shiba (Sleepy Shiba)
 *  - owl (Study Owl)
 *  - fox (Desk Fox)
 *  - panda / bonsai (Cyber Panda)
 */

export const PET_META = {
  cat: { id: 'cat', name: 'Pixel Cat', accent: '#F59E0B' },
  shiba: { id: 'shiba', name: 'Sleepy Shiba', accent: '#FB923C' },
  owl: { id: 'owl', name: 'Study Owl', accent: '#A855F7' },
  fox: { id: 'fox', name: 'Desk Fox', accent: '#F97316' },
  panda: { id: 'panda', name: 'Cyber Panda', accent: '#22D3EE' },
  bonsai: { id: 'panda', name: 'Cyber Panda', accent: '#22D3EE' }
};

const KEY_PET_FOCUS_MINS = 'lockedin_pet_focus_mins';
const KEY_TOTAL_FOCUS_MINS = 'lockedin_total_focus_mins';

function getPetFocusMap() {
  try {
    return JSON.parse(localStorage.getItem(KEY_PET_FOCUS_MINS) || '{}');
  } catch (e) {
    return {};
  }
}

export function getPetFocusMinutes(petId) {
  const id = (PET_META[petId] || PET_META.cat).id;
  const map = getPetFocusMap();
  const perPet = parseInt(map[id] || '0', 10) || 0;
  const globalMins = parseInt(localStorage.getItem(KEY_TOTAL_FOCUS_MINS) || '0', 10) || 0;
  return Math.max(perPet, globalMins);
}

export function addPetFocusMinutes(mins, petId) {
  const add = Math.max(0, parseInt(mins, 10) || 0);
  if (!add) return;
  const cu = window.Leaderboard?.currentUser;
  const rawId = petId || (cu && (cu.equippedPet || cu.activePet)) || localStorage.getItem('lockedin_active_pet') || 'cat';
  const id = (PET_META[rawId] || PET_META.cat).id;
  try {
    const map = getPetFocusMap();
    map[id] = (parseInt(map[id] || '0', 10) || 0) + add;
    localStorage.setItem(KEY_PET_FOCUS_MINS, JSON.stringify(map));
    const total = (parseInt(localStorage.getItem(KEY_TOTAL_FOCUS_MINS) || '0', 10) || 0) + add;
    localStorage.setItem(KEY_TOTAL_FOCUS_MINS, String(total));
  } catch (e) {}
}

export function getPetEvolution(petId) {
  const mins = getPetFocusMinutes(petId);
  if (mins >= 1200) {
    return {
      tier: 3,
      title: 'Grandmaster',
      badge: 'Lvl 3 Master',
      mins,
      nextMins: 1200,
      progressPct: 100
    };
  }
  if (mins >= 300) {
    return {
      tier: 2,
      title: 'Scholar',
      badge: 'Lvl 2 Scholar',
      mins,
      nextMins: 1200,
      progressPct: Math.min(100, Math.round(((mins - 300) / 900) * 100))
    };
  }
  return {
    tier: 1,
    title: 'Apprentice',
    badge: 'Lvl 1 Apprentice',
    mins,
    nextMins: 300,
    progressPct: Math.min(100, Math.round((mins / 300) * 100))
  };
}

function glassesOverlay() {
  return `
    <g class="pet-glasses" aria-hidden="true">
      <circle cx="38" cy="50" r="8.2" fill="rgba(255,255,255,0.08)" stroke="#E2E8F0" stroke-width="2"/>
      <circle cx="62" cy="50" r="8.2" fill="rgba(255,255,255,0.08)" stroke="#E2E8F0" stroke-width="2"/>
      <path d="M46.2 50 L53.8 50" stroke="#E2E8F0" stroke-width="2" stroke-linecap="round"/>
    </g>
  `;
}

function goldenAuraOverlay() {
  return `
    <g class="pet-gold-aura" aria-hidden="true">
      <circle cx="50" cy="54" r="44" fill="none" stroke="#FBBF24" stroke-width="1.6" stroke-dasharray="6 5" opacity="0.72"/>
    </g>
  `;
}

function headphonesOverlay() {
  return `
    <g class="pet-headphones" aria-hidden="true">
      <path d="M22 46 C22 22, 78 22, 78 46" fill="none" stroke="#38BDF8" stroke-width="5" stroke-linecap="round"/>
      <path d="M24 44 C24 25, 76 25, 76 44" fill="none" stroke="#E0F2FE" stroke-width="1.6" stroke-linecap="round" opacity="0.7"/>
      <rect x="14" y="42" width="11" height="20" rx="5.5" fill="#0F172A" stroke="#38BDF8" stroke-width="2.2"/>
      <rect x="75" y="42" width="11" height="20" rx="5.5" fill="#0F172A" stroke="#38BDF8" stroke-width="2.2"/>
      <circle cx="19.5" cy="52" r="2.2" fill="#38BDF8"/>
      <circle cx="80.5" cy="52" r="2.2" fill="#38BDF8"/>
    </g>
  `;
}

function renderPetBody(id) {
  switch (id) {
    case 'shiba':
      return `
        <ellipse cx="50" cy="84" rx="26" ry="7" fill="rgba(0,0,0,0.28)"/>
        <g class="pet-body-group">
          <path d="M24 42 L18 18 L39 30 Z" fill="#D97706"/>
          <path d="M23 38 L21 24 L34 31 Z" fill="#FEF3C7"/>
          <path d="M76 42 L82 18 L61 30 Z" fill="#D97706"/>
          <path d="M77 38 L79 24 L66 31 Z" fill="#FEF3C7"/>
          <ellipse cx="50" cy="56" rx="28" ry="25" fill="#F59E0B"/>
          <path d="M24 58 C24 44, 36 48, 50 48 C64 48, 76 44, 76 58 C76 72, 65 81, 50 81 C35 81, 24 72, 24 58 Z" fill="#FEF3C7"/>
          <circle cx="38" cy="50" r="3.4" fill="#1E293B"/>
          <circle cx="39" cy="49" r="1.1" fill="#FFFFFF"/>
          <circle cx="62" cy="50" r="3.4" fill="#1E293B"/>
          <circle cx="63" cy="49" r="1.1" fill="#FFFFFF"/>
          <ellipse cx="32" cy="56" rx="4" ry="2.2" fill="#FB7185" opacity="0.45"/>
          <ellipse cx="68" cy="56" rx="4" ry="2.2" fill="#FB7185" opacity="0.45"/>
          <ellipse cx="50" cy="57" rx="4.2" ry="3" fill="#1E293B"/>
          <path d="M45 63 Q50 67 55 63" fill="none" stroke="#78350F" stroke-width="2" stroke-linecap="round"/>
          <rect x="33" y="74" width="34" height="6" rx="3" fill="#EF4444"/>
          <circle cx="50" cy="79" r="3.2" fill="#FBBF24"/>
        </g>
      `;
    case 'owl':
      return `
        <ellipse cx="50" cy="85" rx="24" ry="6.5" fill="rgba(0,0,0,0.28)"/>
        <g class="pet-body-group">
          <path d="M27 32 L21 20 L38 27 Z" fill="#7C3AED"/>
          <path d="M73 32 L79 20 L62 27 Z" fill="#7C3AED"/>
          <ellipse cx="50" cy="54" rx="26" ry="28" fill="#8B5CF6"/>
          <ellipse cx="50" cy="63" rx="18" ry="17" fill="#EDE9FE"/>
          <circle cx="39" cy="46" r="10.5" fill="#F5F3FF" stroke="#5B21B6" stroke-width="2"/>
          <circle cx="61" cy="46" r="10.5" fill="#F5F3FF" stroke="#5B21B6" stroke-width="2"/>
          <circle cx="39" cy="46" r="5" fill="#1E1B4B"/>
          <circle cx="40.5" cy="44.5" r="1.8" fill="#FFFFFF"/>
          <circle cx="61" cy="46" r="5" fill="#1E1B4B"/>
          <circle cx="62.5" cy="44.5" r="1.8" fill="#FFFFFF"/>
          <polygon points="46,53 54,53 50,60" fill="#F59E0B"/>
          <path d="M38 66 Q43 70 48 66 M52 66 Q57 70 62 66" fill="none" stroke="#A78BFA" stroke-width="2" stroke-linecap="round"/>
        </g>
      `;
    case 'fox':
      return `
        <ellipse cx="50" cy="84" rx="26" ry="7" fill="rgba(0,0,0,0.28)"/>
        <g class="pet-body-group">
          <path d="M23 44 L17 15 L42 29 Z" fill="#EA580C"/>
          <path d="M24 38 L21 22 L36 30 Z" fill="#1E293B"/>
          <path d="M77 44 L83 15 L58 29 Z" fill="#EA580C"/>
          <path d="M76 38 L79 22 L64 30 Z" fill="#1E293B"/>
          <ellipse cx="50" cy="56" rx="28" ry="24" fill="#F97316"/>
          <path d="M23 56 C29 66, 40 79, 50 80 C60 79, 71 66, 77 56 C67 52, 57 58, 50 63 C43 58, 33 52, 23 56 Z" fill="#FFF7ED"/>
          <circle cx="38" cy="49" r="3.4" fill="#0F172A"/>
          <circle cx="39" cy="48" r="1.1" fill="#FFFFFF"/>
          <circle cx="62" cy="49" r="3.4" fill="#0F172A"/>
          <circle cx="63" cy="48" r="1.1" fill="#FFFFFF"/>
          <circle cx="50" cy="60" r="3.4" fill="#0F172A"/>
          <path d="M46 66 Q50 69 54 66" fill="none" stroke="#9A3412" stroke-width="1.8" stroke-linecap="round"/>
        </g>
      `;
    case 'panda':
    case 'bonsai':
      return `
        <ellipse cx="50" cy="84" rx="26" ry="7" fill="rgba(0,0,0,0.28)"/>
        <g class="pet-body-group">
          <circle cx="27" cy="29" r="10" fill="#1E293B"/>
          <circle cx="73" cy="29" r="10" fill="#1E293B"/>
          <ellipse cx="50" cy="55" rx="28" ry="25" fill="#F8FAFC"/>
          <ellipse cx="37" cy="50" rx="8.5" ry="10" transform="rotate(-18 37 50)" fill="#1E293B"/>
          <ellipse cx="63" cy="50" rx="8.5" ry="10" transform="rotate(18 63 50)" fill="#1E293B"/>
          <circle cx="38" cy="50" r="3.2" fill="#22D3EE"/>
          <circle cx="39" cy="49" r="1.1" fill="#FFFFFF"/>
          <circle cx="62" cy="50" r="3.2" fill="#22D3EE"/>
          <circle cx="63" cy="49" r="1.1" fill="#FFFFFF"/>
          <ellipse cx="50" cy="59" rx="4" ry="2.8" fill="#1E293B"/>
          <path d="M45 64 Q50 68 55 64" fill="none" stroke="#334155" stroke-width="2" stroke-linecap="round"/>
          <path d="M35 35 L65 35" stroke="#22D3EE" stroke-width="2.2" stroke-linecap="round" opacity="0.8"/>
        </g>
      `;
    case 'cat':
    default:
      return `
        <ellipse cx="50" cy="84" rx="26" ry="7" fill="rgba(0,0,0,0.28)"/>
        <g class="pet-body-group">
          <path d="M24 44 L19 16 L43 30 Z" fill="#334155"/>
          <path d="M25 38 L22 23 L36 31 Z" fill="#F472B6" opacity="0.75"/>
          <path d="M76 44 L81 16 L57 30 Z" fill="#334155"/>
          <path d="M75 38 L78 23 L64 31 Z" fill="#F472B6" opacity="0.75"/>
          <ellipse cx="50" cy="56" rx="28" ry="25" fill="#475569"/>
          <ellipse cx="50" cy="63" rx="20" ry="16" fill="#64748B" opacity="0.55"/>
          <circle cx="38" cy="50" r="4" fill="#FBBF24"/>
          <circle cx="38" cy="50" r="2" fill="#0F172A"/>
          <circle cx="39" cy="49" r="0.9" fill="#FFFFFF"/>
          <circle cx="62" cy="50" r="4" fill="#FBBF24"/>
          <circle cx="62" cy="50" r="2" fill="#0F172A"/>
          <circle cx="63" cy="49" r="0.9" fill="#FFFFFF"/>
          <polygon points="47,57 53,57 50,61" fill="#F472B6"/>
          <path d="M45 63 Q48 66 50 63 Q52 66 55 63" fill="none" stroke="#E2E8F0" stroke-width="1.8" stroke-linecap="round"/>
          <path d="M18 56 L29 58 M17 62 L29 61 M82 56 L71 58 M83 62 L71 61" stroke="#CBD5E1" stroke-width="1.4" stroke-linecap="round" opacity="0.7"/>
        </g>
      `;
  }
}

export function getPetSvg(petId, { size = 84, withHeadphones = false, tier = 1 } = {}) {
  const meta = PET_META[petId] || PET_META.cat;
  const showGlasses = tier >= 2;
  const showHeadphones = withHeadphones || tier >= 3;
  const showAura = tier >= 3;
  return `
    <svg class="study-pet-svg" width="${size}" height="${size}" viewBox="0 0 100 100" aria-hidden="true">
      ${showAura ? goldenAuraOverlay() : ''}
      ${renderPetBody(meta.id)}
      ${showGlasses ? glassesOverlay() : ''}
      ${showHeadphones ? headphonesOverlay() : ''}
    </svg>
  `;
}

let _speechTimer = null;
let _tapTimer = null;

function getContextualPetMessage() {
  const timer = window.StudyTimer;
  if (timer && timer.isRunning && timer.mode !== 'BREAK') {
    const minsLeft = Math.max(1, Math.ceil((timer.secondsLeft || 0) / 60));
    const runningMsgs = [
      `${minsLeft}m left — stay locked in!`,
      'You are building serious momentum.',
      'Deep breath. One problem at a time.'
    ];
    return runningMsgs[Math.floor(Math.random() * runningMsgs.length)];
  }
  const idleMsgs = [
    'Need a quick Jarvis check-in?',
    'Ready for a clean 25m focus sprint?',
    'Every focused minute compounds.'
  ];
  return idleMsgs[Math.floor(Math.random() * idleMsgs.length)];
}

export function triggerPetTapReaction() {
  const stage = document.getElementById('local-desk-pet-stage');
  const speech = document.getElementById('local-pet-speech');
  if (!stage) return;

  const reducedMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches;
  const batterySaver = document.body.classList.contains('battery-saver');

  if (!document.hidden && !reducedMotion && !batterySaver) {
    stage.classList.remove('is-tapped');
    void stage.offsetWidth;
    stage.classList.add('is-tapped');
    clearTimeout(_tapTimer);
    _tapTimer = setTimeout(() => stage.classList.remove('is-tapped'), 240);
  }

  if (speech) {
    speech.textContent = getContextualPetMessage();
    speech.classList.remove('hidden');
    clearTimeout(_speechTimer);
    _speechTimer = setTimeout(() => speech.classList.add('hidden'), 3500);
  }
}

export function renderDeskPet() {
  const cu = window.Leaderboard?.currentUser;
  const rawId = (cu && (cu.equippedPet || cu.activePet)) || localStorage.getItem('lockedin_active_pet') || 'cat';
  const meta = PET_META[rawId] || PET_META.cat;
  const evo = getPetEvolution(meta.id);
  const isFocusing = !!(window.StudyTimer?.isRunning && window.StudyTimer?.mode !== 'BREAK');
  const isAudioPlaying = Boolean(
    window.NoiseGenerator?.isPlaying ||
    document.getElementById('btn-focus-music-toggle')?.getAttribute('aria-pressed') === 'true'
  );

  // 1. Update Desk Mode center stage
  const stage = document.getElementById('local-desk-pet-stage');
  if (stage) {
    stage.classList.toggle('is-focusing', isFocusing);
    stage.classList.toggle('is-master-tier', evo.tier >= 3);
    stage.innerHTML = getPetSvg(meta.id, { size: 78, withHeadphones: isAudioPlaying, tier: evo.tier });
    if (!stage.dataset.petBound) {
      stage.dataset.petBound = '1';
      stage.addEventListener('click', triggerPetTapReaction);
      stage.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          triggerPetTapReaction();
        }
      });
    }
  }

  // 2. Update Desk Pill HUD (#study-pet-hud) with crisp custom SVG pet icon
  const petHud = document.getElementById('study-pet-hud');
  if (petHud) {
    petHud.innerHTML = `<span class="pet-icon">${getPetSvg(meta.id, { size: 18, withHeadphones: false, tier: evo.tier })}</span> <span class="pet-name">${meta.name}</span> <span class="pet-lvl-tag">${evo.badge}</span>`;
    petHud.title = `${meta.name} • ${evo.badge} (${Math.floor(evo.mins / 60)}h ${evo.mins % 60}m focused)`;
  }

  // 2b. Sync prominent Study Pet Card beside the Focus Ring (#room-focus-pet-card)
  const roomPetCard = document.getElementById('room-focus-pet-card');
  if (roomPetCard) {
    const iconEl = document.getElementById('room-focus-pet-icon');
    const nameEl = document.getElementById('room-focus-pet-name');
    const levelEl = document.getElementById('room-focus-pet-level');
    if (iconEl) iconEl.innerHTML = getPetSvg(meta.id, { size: 24, withHeadphones: isStudying, tier: evo.tier });
    if (nameEl) nameEl.textContent = meta.name;
    if (levelEl) levelEl.textContent = evo.badge;
    roomPetCard.title = `${meta.name} • ${evo.badge} (${Math.floor(evo.mins / 60)}h ${evo.mins % 60}m focused)`;
    if (roomPetCard.dataset.tapBound !== '1') {
      roomPetCard.dataset.tapBound = '1';
      roomPetCard.addEventListener('click', () => triggerPetTapReaction());
    }
  }

  // 3. Update Recap badge if present
  const recapPet = document.getElementById('recap-pet-badge');
  if (recapPet) {
    recapPet.innerHTML = `${getPetSvg(meta.id, { size: 16, withHeadphones: false, tier: evo.tier })} <span>${meta.name}</span>`;
  }
}

if (typeof document !== 'undefined') {
  document.addEventListener('visibilitychange', () => {
    document.body.classList.toggle('page-hidden', document.hidden);
  });
}

if (typeof window !== 'undefined') {
  window.StudyPets = {
    PET_META,
    getPetSvg,
    getPetEvolution,
    getPetFocusMinutes,
    addPetFocusMinutes,
    triggerPetTapReaction,
    renderDeskPet
  };
}
