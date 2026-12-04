/**
 * youtube-helpers.js
 * Pure helpers for YouTube Study Player URL/ID parsing, embed URL construction,
 * curated Lo-Fi / Ambient presets, and error handling.
 */

export const STUDY_TUBE_PRESETS = [
  {
    id: 'lofi-girl',
    label: 'Lofi Girl',
    title: 'Lofi Girl — Compilations & Mixes',
    url: 'https://www.youtube.com/playlist?list=PL6NdkXsPL07KN01gH2vucrHCEyyNmVEx4',
    playlistId: 'PL6NdkXsPL07KN01gH2vucrHCEyyNmVEx4',
    videoId: 'n61ULEU7CO0'
  },
  {
    id: 'synthwave',
    label: 'Synthwave',
    title: 'Lofi Girl — Synthwave & Focus Radios',
    url: 'https://www.youtube.com/playlist?list=PL6NdkXsPL07Il2hEQGcLI4dg_LTg7xA2L',
    playlistId: 'PL6NdkXsPL07Il2hEQGcLI4dg_LTg7xA2L',
    videoId: '-FlxM_0S2lA'
  },
  {
    id: 'classical',
    label: 'Classical',
    title: 'Classical Music for Studying & Concentration',
    url: 'https://www.youtube.com/watch?v=mIYzp5rcTvU',
    videoId: 'mIYzp5rcTvU'
  },
  {
    id: 'ambient-study',
    label: 'Ambient Study',
    title: '1 A.M Study Session — Lofi Hip Hop Mix',
    url: 'https://www.youtube.com/watch?v=lTRiuFIWV54',
    videoId: 'lTRiuFIWV54'
  }
];

/**
 * Pick the next untried preset when an embed fails to load.
 */
export function getNextFallbackPreset(currentIdOrUrl = '', triedIds = new Set()) {
  const needle = String(currentIdOrUrl || '').toLowerCase();
  const currentIdx = STUDY_TUBE_PRESETS.findIndex((p) =>
    p.id === needle ||
    (p.playlistId && needle.includes(p.playlistId.toLowerCase())) ||
    (p.videoId && needle.includes(p.videoId.toLowerCase()))
  );
  const start = currentIdx >= 0 ? currentIdx + 1 : 0;
  for (let offset = 0; offset < STUDY_TUBE_PRESETS.length; offset++) {
    const candidate = STUDY_TUBE_PRESETS[(start + offset) % STUDY_TUBE_PRESETS.length];
    if (!triedIds.has(candidate.id)) {
      return candidate;
    }
  }
  return null;
}

const YOUTUBE_ID_RE = /^[A-Za-z0-9_-]{11}$/;
const PLAYLIST_ID_RE = /^[A-Za-z0-9_-]{10,64}$/;

/**
 * Parse a YouTube URL, ID, or search query into a structured descriptor.
 * Supports watch?v=, youtu.be/, /live/, /shorts/, /embed/, and playlist?list=.
 */
export function parseYouTubeInput(input, { allowShorts = false } = {}) {
  const clean = String(input || '').trim();
  if (!clean) return null;

  // Bare 11-character video ID
  if (YOUTUBE_ID_RE.test(clean)) {
    return { type: 'video', id: clean, label: 'Study Tube Lecture' };
  }

  const lower = clean.toLowerCase();
  const looksLikeYtUrl =
    lower.includes('youtube.com') ||
    lower.includes('youtu.be') ||
    lower.includes('youtube-nocookie.com');

  if (looksLikeYtUrl) {
    try {
      const normalized = /^https?:\/\//i.test(clean) ? clean : `https://${clean}`;
      const u = new URL(normalized);
      const host = u.hostname.toLowerCase();
      const pathParts = u.pathname.split('/').filter(Boolean);

      // Shorts detection (always extract ID; block unless allowShorts is true)
      if (pathParts[0] && pathParts[0].toLowerCase() === 'shorts') {
        const shortsId = (pathParts[1] || '').split('?')[0];
        const validId = YOUTUBE_ID_RE.test(shortsId) ? shortsId : '';
        if (!allowShorts) {
          return { type: 'shorts_blocked', id: validId, label: 'Shorts Blocked' };
        }
        if (validId) {
          return { type: 'video', id: validId, label: 'Study Tube Short' };
        }
      }

      // Extract playlist ID if present
      const rawList = (u.searchParams.get('list') || '').trim();
      const listId = PLAYLIST_ID_RE.test(rawList) ? rawList : '';

      // Extract video ID from youtu.be/<id>, /live/<id>, /embed/<id>, /v/<id>, or ?v=<id>
      let videoId = '';
      if (host === 'youtu.be' || host.endsWith('.youtu.be')) {
        const candidate = (pathParts[0] || '').trim();
        if (YOUTUBE_ID_RE.test(candidate)) videoId = candidate;
      } else if (
        pathParts[0] &&
        ['live', 'embed', 'v'].includes(pathParts[0].toLowerCase()) &&
        pathParts[1]
      ) {
        const candidate = pathParts[1].trim();
        if (YOUTUBE_ID_RE.test(candidate)) videoId = candidate;
      } else {
        const vParam = (u.searchParams.get('v') || '').trim();
        if (YOUTUBE_ID_RE.test(vParam)) videoId = vParam;
      }

      if (videoId) {
        return {
          type: 'video',
          id: videoId,
          listId: listId || undefined,
          label: 'Study Tube Lecture'
        };
      }

      if (listId) {
        return {
          type: 'playlist',
          id: listId,
          label: 'Study Tube Playlist'
        };
      }

      return { type: 'invalid_url', label: 'Invalid YouTube Link' };
    } catch (e) {
      return { type: 'invalid_url', label: 'Invalid YouTube Link' };
    }
  }

  return { type: 'search', query: clean, label: clean };
}

/**
 * Build a privacy-enhanced youtube-nocookie.com embed URL with JS API + origin.
 */
export function buildYouTubeEmbedUrl(parsed, origin = '') {
  if (!parsed || (parsed.type !== 'video' && parsed.type !== 'playlist')) return '';

  const params = new URLSearchParams({
    rel: '0',
    modestbranding: '1',
    enablejsapi: '1',
    playsinline: '1'
  });

  if (origin && /^https?:\/\//i.test(origin)) {
    params.set('origin', origin);
  }

  if (parsed.type === 'playlist') {
    params.set('list', parsed.id);
    return `https://www.youtube-nocookie.com/embed/videoseries?${params.toString()}`;
  }

  if (parsed.listId) {
    params.set('list', parsed.listId);
  }

  return `https://www.youtube-nocookie.com/embed/${encodeURIComponent(parsed.id)}?${params.toString()}`;
}

/**
 * Map YouTube IFrame API error codes to user-friendly fallback messages.
 */
export function getYouTubeErrorMessage(errorCode) {
  const code = Number(errorCode);
  if (code === 101 || code === 150) {
    return 'This video has embedding disabled by its creator (Error 101/150). Try a preset below or open it directly on YouTube.';
  }
  if (code === 100) {
    return 'This video was removed or marked private (Error 100).';
  }
  if (code === 2 || code === 5) {
    return 'Invalid YouTube video ID or player error. Please check the link or pick a curated preset.';
  }
  return 'Could not load this YouTube embed. Try a curated Lo-Fi preset or open it on YouTube.';
}
