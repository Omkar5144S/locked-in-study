import en from './en.json';

export const SUPPORTED_LANGUAGES = [
  { code: 'en', label: 'English (Default)' },
  { code: 'hi', label: 'हिन्दी (Hindi)' },
  { code: 'es', label: 'Español (Spanish)' },
  { code: 'fr', label: 'Français (French)' },
  { code: 'pt', label: 'Português (Portuguese)' },
  { code: 'zh', label: '中文 (Chinese)' },
  { code: 'ja', label: '日本語 (Japanese)' },
  { code: 'ko', label: '한국어 (Korean)' },
  { code: 'ar', label: 'العربية (Arabic)' },
  { code: 'de', label: 'Deutsch (German)' }
];

const RTL_LANGS = new Set(['ar', 'he']);
const LANG_STORAGE_KEY = 'lockedin_lang';

const loadedBundles = { en };
let currentLang = (() => {
  try {
    const saved = localStorage.getItem(LANG_STORAGE_KEY) || localStorage.getItem('lockedin_language') || 'en';
    return SUPPORTED_LANGUAGES.some((l) => l.code === saved) ? saved : 'en';
  } catch (e) {
    return 'en';
  }
})();

export function getLanguage() {
  return currentLang;
}

export function t(key, vars = null) {
  const activeBundle = loadedBundles[currentLang] || en;
  let text = activeBundle[key] ?? en[key] ?? key;
  if (vars && typeof vars === 'object') {
    Object.entries(vars).forEach(([k, v]) => {
      text = text.replace(new RegExp(`\\{${k}\\}`, 'g'), String(v));
    });
  }
  return text;
}

export function applyTranslations() {
  if (typeof document === 'undefined') return;
  document.documentElement.lang = currentLang;
  document.documentElement.dir = RTL_LANGS.has(currentLang) ? 'rtl' : 'ltr';

  document.querySelectorAll('[data-i18n]').forEach((el) => {
    const key = el.getAttribute('data-i18n');
    if (key) el.textContent = t(key);
  });
  document.querySelectorAll('[data-i18n-placeholder]').forEach((el) => {
    const key = el.getAttribute('data-i18n-placeholder');
    if (key) el.setAttribute('placeholder', t(key));
  });
  document.querySelectorAll('[data-i18n-title]').forEach((el) => {
    const key = el.getAttribute('data-i18n-title');
    if (key) el.setAttribute('title', t(key));
  });
}

export async function setLanguage(lang) {
  const clean = SUPPORTED_LANGUAGES.some((l) => l.code === lang) ? lang : 'en';
  currentLang = clean;
  try { localStorage.setItem(LANG_STORAGE_KEY, clean); } catch (e) {}

  // Optional community locale bundle support (src/i18n/<lang>.json if added later)
  if (clean !== 'en' && !loadedBundles[clean]) {
    try {
      const modules = import.meta.glob('./*.json');
      const loader = modules[`./${clean}.json`];
      if (loader) {
        const mod = await loader();
        loadedBundles[clean] = mod.default || mod;
      }
    } catch (e) {}
  }

  applyTranslations();
  return clean;
}

export function initI18n() {
  setLanguage(currentLang);
}

if (typeof window !== 'undefined') {
  window.t = t;
  window.I18N = {
    t,
    setLanguage,
    getLanguage,
    applyTranslations,
    initI18n,
    SUPPORTED_LANGUAGES
  };
}
