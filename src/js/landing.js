import '../styles/landing.css';

const RELEASES_API = 'https://api.github.com/repos/Omkar5144S/locked-in-study/releases/latest';
const RELEASES_WEB_LATEST_URL = 'https://github.com/Omkar5144S/locked-in-study/releases/latest';

const timeline = document.getElementById('landing-timeline');
if (timeline) {
  const studySlots = new Set([18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 66, 67, 68, 69, 70, 71, 90, 91, 92, 93, 94, 95, 112, 113, 114, 115, 116, 117]);
  const breakSlots = new Set([30, 54, 72, 96, 118]);
  timeline.append(...Array.from({ length: 144 }, (_, index) => {
    const slot = document.createElement('span');
    slot.className = breakSlots.has(index) ? 'break-slot' : studySlots.has(index) ? 'study-slot' : '';
    slot.setAttribute('aria-hidden', 'true');
    return slot;
  }));
}

function parseReleaseTagFromWebUrl(url) {
  try {
    const parsed = new URL(url);
    const match = parsed.pathname.match(/\/releases\/tag\/(v?[0-9]+(?:\.[0-9]+)+)/i);
    return match ? match[1] : '';
  } catch (error) {
    return '';
  }
}

async function resolveLatestTagViaWebRedirect() {
  try {
    const response = await fetch(RELEASES_WEB_LATEST_URL, {
      method: 'HEAD',
      redirect: 'follow',
      cache: 'no-store'
    });
    return parseReleaseTagFromWebUrl(response.url);
  } catch (error) {
    // Cross-origin redirect inspection can be blocked by browser CORS rules. In that
    // case the release alias still resolves when the user follows the visible CTA.
    return '';
  }
}

async function fetchLatestReleaseWithFallback() {
  const tagLabel = document.getElementById('release-tag');
  const status = document.getElementById('release-status');
  if (!tagLabel) return;
  try {
    const apiRes = await fetch(RELEASES_API, { headers: { Accept: 'application/vnd.github+json' }, cache: 'no-store' });
    if (apiRes.status === 403 || apiRes.status === 429) {
      const fallbackTag = await resolveLatestTagViaWebRedirect();
      tagLabel.textContent = fallbackTag || 'Latest release';
      if (status) status.textContent = fallbackTag
        ? `Direct from GitHub Releases · ${fallbackTag}`
        : 'GitHub latest-release link ready · no API quota needed';
      return;
    }
    if (!apiRes.ok) throw new Error('Release lookup unavailable');
    const release = await apiRes.json();
    const tag = release && typeof release.tag_name === 'string' ? release.tag_name : '';
    if (tag) {
      tagLabel.textContent = tag;
      if (status) status.textContent = `Direct from GitHub Releases · ${tag}`;
    }
  } catch (error) {
    // GitHub's web alias is the zero-rate-limit fallback; keep the href unchanged.
    const tag = await resolveLatestTagViaWebRedirect();
    tagLabel.textContent = tag || 'Latest release';
    if (status) status.textContent = 'Direct from GitHub Releases · latest link works without API access';
  }
}

fetchLatestReleaseWithFallback();
