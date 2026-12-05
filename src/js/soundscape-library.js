/**
 * src/js/soundscape-library.js
 * Single source of truth for the 14 procedural offline soundscapes.
 *
 * Every entry is synthesized at runtime with pure WebAudio nodes (noise buffers,
 * oscillators and biquad filters) — zero MP3s, zero network fetches. This module
 * is intentionally dependency-free so Node unit tests can import it directly.
 *
 * `engine` names the StudyNoiseManager method that renders the soundscape.
 */

export const SOUNDSCAPE_CATEGORIES = ['noise', 'nature', 'ambient', 'binaural'];

export const SOUNDSCAPE_LIBRARY = [
  {
    id: 'brown',
    label: 'Brown Noise',
    category: 'noise',
    engine: 'playBrownNoise',
    targetGain: 0.45,
    description: 'Deep brownian rumble that masks low-frequency distractions.'
  },
  {
    id: 'pink',
    label: 'Pink Noise',
    category: 'noise',
    engine: 'playPinkNoise',
    targetGain: 0.35,
    description: 'Balanced 1/f noise with equal energy per octave.'
  },
  {
    id: 'white',
    label: 'White Noise',
    category: 'noise',
    engine: 'playWhiteNoise',
    targetGain: 0.25,
    description: 'Flat broadband hiss for blocking sharp, sudden sounds.'
  },
  {
    id: 'heavy-rain',
    label: 'Heavy Rain',
    category: 'nature',
    engine: 'playHeavyRain',
    targetGain: 0.38,
    description: 'Steady downpour with soft droplets hitting a window.'
  },
  {
    id: 'thunder',
    label: 'Distant Thunder',
    category: 'nature',
    engine: 'playDistantThunder',
    targetGain: 0.55,
    description: 'Low rolling rumble from a storm several kilometres away.'
  },
  {
    id: 'fireplace',
    label: 'Crackling Fireplace',
    category: 'nature',
    engine: 'playFireplaceCrackle',
    targetGain: 0.45,
    description: 'Warm low embers with sparse randomized crackle pops.'
  },
  {
    id: 'space-drone',
    label: 'Deep Space Drone',
    category: 'ambient',
    engine: 'playDeepSpaceDrone',
    targetGain: 0.22,
    description: 'Detuned sub-bass drones drifting through a slow filter sweep.'
  },
  {
    id: 'library',
    label: 'Library Ambience',
    category: 'ambient',
    engine: 'playLibraryAmbience',
    targetGain: 0.18,
    description: 'Quiet reading-room hush with occasional page turns.'
  },
  {
    id: 'forest-wind',
    label: 'Forest Wind',
    category: 'nature',
    engine: 'playForestWind',
    targetGain: 0.35,
    description: 'Breeze moving through leaves with distant bird chirps.'
  },
  {
    id: 'ocean-waves',
    label: 'Ocean Waves',
    category: 'nature',
    engine: 'playOceanWaves',
    targetGain: 0.45,
    description: 'Slow swells of surf rolling in and pulling back out.'
  },
  {
    id: 'singing-bowl',
    label: 'Tibetan Singing Bowl',
    category: 'ambient',
    engine: 'playSingingBowl',
    targetGain: 0.16,
    description: 'Beating harmonic overtones from a struck brass bowl.'
  },
  {
    id: 'gamma-binaural',
    label: 'Binaural 40Hz Gamma Focus',
    category: 'binaural',
    engine: 'playGammaBinaural',
    targetGain: 0.22,
    description: '200Hz / 240Hz stereo pair producing a 40Hz gamma beat.'
  },
  {
    id: 'coffee-shop',
    label: 'Coffee Shop Murmur',
    category: 'ambient',
    engine: 'playCoffeeShop',
    targetGain: 0.28,
    description: 'Soft café chatter with the occasional cup and saucer clink.'
  },
  {
    id: 'night-crickets',
    label: 'Night Crickets',
    category: 'nature',
    engine: 'playNightCrickets',
    targetGain: 0.3,
    description: 'Rhythmic high-frequency cricket chirps on a warm night.'
  }
];

// Older builds stored preset keys in localStorage and in the markup; keep them
// pointing at the current library entries instead of dropping user preferences.
export const SOUNDSCAPE_ALIASES = {
  rain: 'heavy-rain',
  'soft-rain': 'heavy-rain',
  wind: 'forest-wind',
  'midnight-wind': 'forest-wind',
  green: 'forest-wind',
  gamma: 'gamma-binaural',
  binaural: 'gamma-binaural',
  crickets: 'night-crickets',
  coffee: 'coffee-shop',
  space: 'space-drone',
  bowl: 'singing-bowl',
  thunderstorm: 'thunder'
};

export const SOUNDSCAPE_IDS = SOUNDSCAPE_LIBRARY.map((entry) => entry.id);

export function resolveSoundscapeId(id) {
  const key = String(id || '').trim().toLowerCase();
  if (!key) return '';
  if (SOUNDSCAPE_IDS.includes(key)) return key;
  return SOUNDSCAPE_ALIASES[key] || '';
}

export function getSoundscape(id) {
  const key = resolveSoundscapeId(id);
  return key ? SOUNDSCAPE_LIBRARY.find((entry) => entry.id === key) || null : null;
}

export function getSoundscapesByCategory(category) {
  return SOUNDSCAPE_LIBRARY.filter((entry) => entry.category === category);
}
