# Contributing to LOCKED-IN Study

Thank you for helping make LOCKED-IN better and universally accessible!

## Ways to Contribute

1. **Bug Reports & Feature Ideas**: Open an issue using our `.github/ISSUE_TEMPLATE/` forms.
2. **Code Improvements**: UI polish, accessibility, performance, or new study tools.
3. **Translations (`src/i18n/`)**: Translate UI keys into new languages.
4. **Community Study Content & Puzzles**: Submit flashcard decks or Brain Gym puzzles right inside Settings → Community.
5. **Plugins**: Extend LOCKED-IN using the client-side Plugin API.

## Development Setup

```bash
npm install
npm run dev       # Starts Vite dev server
npm run build     # Builds production bundle into dist/
npm run preview   # Previews built dist/ locally
```

### Code Style Guidelines

- Keep bundles lightweight (no heavy runtime frameworks or bloat).
- Escape any user-generated or Firestore strings inserted via `innerHTML` with `window.escapeHtml()`.
- Wrap interactive controls with accessible `aria-label` / `type="button"` attributes.
- Ensure features gracefully degrade offline or when Firebase is unavailable.

## Translations

1. Copy [`src/i18n/en.json`](src/i18n/en.json) to `src/i18n/<lang>.json` (e.g., `es.json`, `hi.json`, `ar.json`).
2. Translate all string values while preserving `{placeholder}` variables.
3. Ensure the language code is listed in `SUPPORTED_LANGUAGES` in [`src/i18n/index.js`](src/i18n/index.js).
4. RTL languages (`ar`, `he`) automatically set `document.documentElement.dir = 'rtl'`.

## Plugin API (`window.LOCKEDIN_PLUGINS`)

LOCKED-IN supports lightweight client-side plugins via `window.LOCKEDIN_PLUGINS`:

```js
window.LOCKEDIN_PLUGINS = window.LOCKEDIN_PLUGINS || [];
window.LOCKEDIN_PLUGINS.push({
  id: 'pomodoro-quotes',
  name: 'Focus Quotes',
  icon: '💬',

  // Optional: Add a custom tab inside the Room Drawer
  tab: {
    id: 'quotes',
    label: '💬 Quotes',
    render(containerEl) {
      containerEl.innerHTML = '<p>Stay focused and keep shipping!</p>';
    }
  },

  // Optional: Register a mini-game inside Brain Gym
  game: {
    slug: 'quick-math',
    label: '➗ Quick Math',
    mount(stageEl, ctx) {
      stageEl.innerHTML = '<div>Solve: 17 × 6 = ?</div>';
    },
    unmount() {}
  },

  // Optional: Register a custom modal (open with window.LOCKEDIN_PLUGIN_API.openModal('my-plugin'))
  modal: {
    id: 'quotes-modal',
    title: '💬 Focus Quotes',
    render(bodyEl) {
      bodyEl.textContent = 'Discipline beats motivation.';
    }
  },

  // Called once when the plugin system initializes
  init(api) {
    console.log('Loaded plugin:', this.id, api);
  }
});
```

If registering after page load, call `window.LOCKEDIN_PLUGIN_API.register(plugin)`.

## Pull Request Process

1. Fork the repository and create a branch from `main`.
2. Run `npm run build` and verify zero errors in browser dev/preview.
3. Keep PRs focused and fill out `.github/PULL_REQUEST_TEMPLATE.md`.

## Feature Freeze

v3.3.0.5 onwards: no new feature shipping until P0/P1 stabilization cleared. New features resume at v3.4.0 (Sensei agentic core).
