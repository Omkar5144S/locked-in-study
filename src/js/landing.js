import '../styles/landing.css';

const RELEASES_API = 'https://api.github.com/repos/Omkar5144S/locked-in-study/releases/latest';
const RELEASES_WEB_LATEST_URL = 'https://github.com/Omkar5144S/locked-in-study/releases/latest';

const STUDY_SLOTS = new Set([
  18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29,
  42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53,
  66, 67, 68, 69, 70, 71,
  90, 91, 92, 93, 94, 95,
  112, 113, 114, 115, 116, 117
]);
const BREAK_SLOTS = new Set([30, 54, 72, 96, 118]);

function renderTimeline(container) {
  container.replaceChildren(
    ...Array.from({ length: 144 }, (_, index) => {
      const slot = document.createElement('span');
      if (BREAK_SLOTS.has(index)) slot.className = 'break-slot';
      else if (STUDY_SLOTS.has(index)) slot.className = 'study-slot';
      slot.setAttribute('aria-hidden', 'true');
      return slot;
    })
  );
}

document.querySelectorAll('#landing-timeline, #preview-timeline').forEach(renderTimeline);

function setupMobileMenu() {
  const menuBtn = document.getElementById('menuBtn');
  const navLinks = document.getElementById('navLinks');
  if (!menuBtn || !navLinks) return;

  function setOpen(open) {
    navLinks.classList.toggle('open', open);
    menuBtn.setAttribute('aria-expanded', String(open));
    menuBtn.setAttribute('aria-label', open ? 'Close menu' : 'Open menu');
  }

  menuBtn.addEventListener('click', () => setOpen(!navLinks.classList.contains('open')));
  navLinks.querySelectorAll('a').forEach((link) => {
    link.addEventListener('click', () => setOpen(false));
  });
  document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && navLinks.classList.contains('open')) {
      setOpen(false);
      menuBtn.focus({ preventScroll: true });
    }
  });
}

setupMobileMenu();

const PREVIEW_AUTOPLAY_MS = 9000;

function setupPreviewSwitcher() {
  const shell = document.querySelector('.preview-shell');
  if (!shell) return;

  const tabs = Array.from(shell.querySelectorAll('[data-preview-tab]'));
  const panels = Array.from(shell.querySelectorAll('[data-preview-panel]'));
  if (!tabs.length || !panels.length) return;

  const reducedMotion = typeof window.matchMedia === 'function'
    && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  let activeIndex = Math.max(0, tabs.findIndex((tab) => tab.classList.contains('is-active')));
  let autoplayTimer = 0;
  let userLocked = false;

  function stopAutoplay() {
    if (autoplayTimer) {
      window.clearInterval(autoplayTimer);
      autoplayTimer = 0;
    }
  }

  function startAutoplay() {
    if (reducedMotion || userLocked || autoplayTimer || document.hidden) return;
    autoplayTimer = window.setInterval(() => {
      activate(activeIndex + 1);
    }, PREVIEW_AUTOPLAY_MS);
  }

  function activate(index, options = {}) {
    activeIndex = (index + tabs.length) % tabs.length;

    tabs.forEach((tab, tabIndex) => {
      const isActive = tabIndex === activeIndex;
      tab.classList.toggle('is-active', isActive);
      tab.setAttribute('aria-selected', String(isActive));
      tab.tabIndex = isActive ? 0 : -1;
    });

    panels.forEach((panel, panelIndex) => {
      const isActive = panelIndex === activeIndex;
      panel.classList.toggle('is-active', isActive);
      panel.setAttribute('aria-hidden', String(!isActive));
      panel.tabIndex = isActive ? 0 : -1;
      if (isActive) {
        panel.removeAttribute('inert');
      } else {
        panel.setAttribute('inert', '');
      }
    });

    if (options.focus) {
      tabs[activeIndex].focus({ preventScroll: true });
    }
  }

  function takeOver(index, options) {
    userLocked = true;
    stopAutoplay();
    activate(index, options);
  }

  tabs.forEach((tab, index) => {
    tab.addEventListener('click', () => takeOver(index));
    tab.addEventListener('keydown', (event) => {
      const forward = event.key === 'ArrowRight' || event.key === 'ArrowDown';
      const backward = event.key === 'ArrowLeft' || event.key === 'ArrowUp';
      if (!forward && !backward && event.key !== 'Home' && event.key !== 'End') return;

      event.preventDefault();
      if (event.key === 'Home') takeOver(0, { focus: true });
      else if (event.key === 'End') takeOver(tabs.length - 1, { focus: true });
      else takeOver(activeIndex + (forward ? 1 : -1), { focus: true });
    });
  });

  shell.addEventListener('pointerenter', stopAutoplay);
  shell.addEventListener('pointerleave', startAutoplay);
  shell.addEventListener('focusin', stopAutoplay);
  shell.addEventListener('focusout', (event) => {
    if (!shell.contains(event.relatedTarget)) startAutoplay();
  });
  document.addEventListener('visibilitychange', () => {
    if (document.hidden) stopAutoplay();
    else startAutoplay();
  });

  activate(activeIndex);
  startAutoplay();
}

setupPreviewSwitcher();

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
