/**
 * LOCKED-IN: Web Notebook Storage (parity with Android NotesStorage)
 * Schema: lockedin_notebook_v1
 * Supports multi-folder, multi-deck, multi-page notebooks with round-trip JSON import/export.
 */

export const NOTEBOOK_SCHEMA = 'lockedin_notebook_v1';
export const DEFAULT_FOLDERS = ['Physics', 'Chemistry', 'Maths', 'Informatics Practices'];
export const NOTEBOOK_STORAGE_KEY = 'lockedin_notebooks_v1';

function uid(prefix = 'id') {
  return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 10)}`;
}

function clamp(n, min, max) {
  return Math.max(min, Math.min(max, n));
}

function asNumber(v, fallback = 0) {
  const n = Number(v);
  return Number.isFinite(n) ? n : fallback;
}

function normalizePoints(points) {
  if (!Array.isArray(points)) {
    // Android stores points as encoded string "x,y;x,y"
    if (typeof points === 'string' && points.trim()) {
      return points.split(';').map((pair) => {
        const [sx, sy] = pair.split(',');
        const x = asNumber(sx, NaN);
        const y = asNumber(sy, NaN);
        if (!Number.isFinite(x) || !Number.isFinite(y)) return null;
        return { x, y };
      }).filter(Boolean);
    }
    return [];
  }
  return points.map((p) => {
    if (!p || typeof p !== 'object') return null;
    const x = asNumber(p.x, NaN);
    const y = asNumber(p.y, NaN);
    if (!Number.isFinite(x) || !Number.isFinite(y)) return null;
    return { x, y };
  }).filter(Boolean);
}

function encodePoints(points) {
  return normalizePoints(points).map((p) => `${p.x},${p.y}`).join(';');
}

function normalizePointWidths(raw) {
  if (!Array.isArray(raw)) return [];
  return raw.map((v) => asNumber(v, NaN)).filter((v) => Number.isFinite(v));
}

function normalizeRawPoints(raw, points) {
  if (!Array.isArray(raw)) {
    return normalizePoints(points).map((p, i) => ({ x: p.x, y: p.y, pressure: 1, tilt: 0, timeMs: i }));
  }
  return raw.map((p, i) => {
    if (!p || typeof p !== 'object') return null;
    const x = asNumber(p.x, NaN);
    const y = asNumber(p.y, NaN);
    if (!Number.isFinite(x) || !Number.isFinite(y)) return null;
    return {
      x,
      y,
      pressure: asNumber(p.pressure, 1),
      tilt: asNumber(p.tilt, 0),
      timeMs: Math.max(0, Math.trunc(asNumber(p.timeMs, i)))
    };
  }).filter(Boolean);
}

export function createNoteStroke(input = {}) {
  const points = normalizePoints(input.points);
  const thickness = Math.max(0.5, asNumber(input.thickness, 4));
  const pointWidths = normalizePointWidths(input.pointWidths);
  const rawPoints = normalizeRawPoints(input.rawPoints, points);
  return {
    id: String(input.id || uid('s')).trim() || uid('s'),
    colorArgb: Math.trunc(asNumber(input.colorArgb, 0xFFFFFFFF)),
    thickness,
    points,
    isEraser: !!input.isEraser,
    authorUid: String(input.authorUid || ''),
    epoch: Math.trunc(asNumber(input.epoch, 0)),
    createdAtMs: Math.trunc(asNumber(input.createdAtMs, 0)),
    shape: String(input.shape || 'freehand'),
    isDashed: !!input.isDashed,
    alpha: clamp(asNumber(input.alpha, 1), 0.1, 1),
    text: String(input.text || ''),
    imageUri: String(input.imageUri || ''),
    pointWidths,
    penStyle: String(input.penStyle || 'fountain'),
    rawPoints
  };
}

export function createNotePage(input = {}) {
  const strokesRaw = Array.isArray(input.strokes) ? input.strokes : [];
  const redoRaw = Array.isArray(input.redoStack) ? input.redoStack : [];
  return {
    pageId: String(input.pageId || uid('page')).trim() || uid('page'),
    strokes: strokesRaw.map(createNoteStroke).filter((s) => s.points.length > 0),
    redoStack: redoRaw.map(createNoteStroke).filter((s) => s.points.length > 0)
  };
}

export function createNoteDeck(input = {}) {
  const pagesRaw = Array.isArray(input.pages) && input.pages.length ? input.pages : [createNotePage()];
  const pages = pagesRaw.map(createNotePage);
  const currentPageIndex = clamp(Math.trunc(asNumber(input.currentPageIndex, 0)), 0, Math.max(0, pages.length - 1));
  return {
    id: String(input.id || uid('deck')).trim() || uid('deck'),
    folderName: String(input.folderName || 'Physics').trim() || 'Physics',
    title: String(input.title || `${String(input.folderName || 'Physics').trim() || 'Physics'} Notes`).trim(),
    pages,
    currentPageIndex,
    updatedAtMs: Math.trunc(asNumber(input.updatedAtMs, Date.now())),
    coverAccentArgb: Math.trunc(asNumber(input.coverAccentArgb, 0xFF6366F1)),
    canvasFormat: String(input.canvasFormat || 'a4_portrait'),
    defaultGridMode: String(input.defaultGridMode || 'DOTS'),
    paperBackgroundArgb: Math.trunc(asNumber(input.paperBackgroundArgb, 0)),
    smartInkRefinement: input.smartInkRefinement !== false
  };
}

export function normalizeFolderNames(folders) {
  const base = Array.isArray(folders) ? folders : [];
  const cleaned = base.map((f) => String(f || '').trim()).filter(Boolean);
  return [...new Set([...DEFAULT_FOLDERS, ...cleaned])];
}

export function createNotebookState(input = {}) {
  const folders = normalizeFolderNames(input.folders);
  const decksRaw = Array.isArray(input.decks) ? input.decks : [];
  return {
    schema: NOTEBOOK_SCHEMA,
    folders,
    decks: decksRaw.map(createNoteDeck)
  };
}

function serializeStroke(s) {
  return {
    id: s.id,
    colorArgb: s.colorArgb,
    thickness: s.thickness,
    isEraser: !!s.isEraser,
    authorUid: s.authorUid || '',
    epoch: Math.trunc(asNumber(s.epoch, 0)),
    createdAtMs: Math.trunc(asNumber(s.createdAtMs, 0)),
    shape: s.shape || 'freehand',
    isDashed: !!s.isDashed,
    alpha: clamp(asNumber(s.alpha, 1), 0.1, 1),
    text: s.text || '',
    imageUri: s.imageUri || '',
    penStyle: s.penStyle || 'fountain',
    points: encodePoints(s.points),
    pointWidths: Array.isArray(s.pointWidths) ? s.pointWidths.map((v) => asNumber(v, 0)) : [],
    rawPoints: Array.isArray(s.rawPoints) ? s.rawPoints.map((p, i) => ({
      x: asNumber(p.x, 0),
      y: asNumber(p.y, 0),
      pressure: asNumber(p.pressure, 1),
      tilt: asNumber(p.tilt, 0),
      timeMs: Math.max(0, Math.trunc(asNumber(p.timeMs, i)))
    })) : []
  };
}

function deserializeStroke(obj) {
  if (!obj || typeof obj !== 'object') return null;
  const id = String(obj.id || '').trim();
  const points = normalizePoints(obj.points);
  if (!id || points.length === 0) return null;
  return createNoteStroke({
    ...obj,
    id,
    points,
    pointWidths: obj.pointWidths,
    rawPoints: obj.rawPoints
  });
}

export function serializeDeck(deckInput) {
  const deck = createNoteDeck(deckInput);
  return {
    schema: NOTEBOOK_SCHEMA,
    id: deck.id,
    folderName: deck.folderName,
    title: deck.title,
    currentPageIndex: deck.currentPageIndex,
    updatedAtMs: deck.updatedAtMs,
    coverAccentArgb: deck.coverAccentArgb,
    canvasFormat: deck.canvasFormat,
    defaultGridMode: deck.defaultGridMode,
    paperBackgroundArgb: deck.paperBackgroundArgb,
    smartInkRefinement: deck.smartInkRefinement !== false,
    pages: deck.pages.map((page) => ({
      pageId: page.pageId,
      strokes: page.strokes.map(serializeStroke),
      // redoStack is persisted for web round-trip fidelity (Android ignores unknown fields safely)
      redoStack: page.redoStack.map(serializeStroke)
    }))
  };
}

export function deserializeDeck(raw) {
  const obj = typeof raw === 'string' ? JSON.parse(raw) : raw;
  if (!obj || typeof obj !== 'object') return null;
  const folderName = String(obj.folderName || 'Physics').trim() || 'Physics';
  const title = String(obj.title || `${folderName} Notes`).trim() || `${folderName} Notes`;
  const id = String(obj.id || uid('deck')).trim() || uid('deck');
  const pagesArr = Array.isArray(obj.pages) ? obj.pages : [];
  const pages = (pagesArr.length ? pagesArr : [{ pageId: uid('page'), strokes: [] }]).map((p) => {
    const pageId = String(p?.pageId || uid('page')).trim() || uid('page');
    const strokes = Array.isArray(p?.strokes) ? p.strokes.map(deserializeStroke).filter(Boolean) : [];
    const redoStack = Array.isArray(p?.redoStack) ? p.redoStack.map(deserializeStroke).filter(Boolean) : [];
    return createNotePage({ pageId, strokes, redoStack });
  });
  return createNoteDeck({
    id,
    folderName,
    title,
    pages,
    currentPageIndex: obj.currentPageIndex,
    updatedAtMs: obj.updatedAtMs,
    coverAccentArgb: obj.coverAccentArgb,
    canvasFormat: obj.canvasFormat || 'a4_portrait',
    defaultGridMode: obj.defaultGridMode || 'DOTS',
    paperBackgroundArgb: obj.paperBackgroundArgb,
    smartInkRefinement: obj.smartInkRefinement
  });
}

export function exportAllDecksJson(stateInput) {
  const state = createNotebookState(stateInput);
  return {
    schema: NOTEBOOK_SCHEMA,
    folders: normalizeFolderNames(state.folders),
    decks: state.decks.map(serializeDeck)
  };
}

export function importAllDecksJson(input) {
  const obj = typeof input === 'string' ? JSON.parse(input) : input;
  const folders = normalizeFolderNames(obj?.folders);
  const decksRaw = Array.isArray(obj?.decks) ? obj.decks : [];
  const decks = decksRaw.map((d) => deserializeDeck(d)).filter(Boolean);
  return createNotebookState({ folders, decks });
}

export function upsertDeck(stateInput, deckInput) {
  const state = createNotebookState(stateInput);
  const deck = createNoteDeck(deckInput);
  const idx = state.decks.findIndex((d) => d.id === deck.id);
  const nextDecks = [...state.decks];
  if (idx >= 0) nextDecks[idx] = deck;
  else nextDecks.push(deck);
  const folders = normalizeFolderNames([...state.folders, deck.folderName]);
  return { ...state, folders, decks: nextDecks };
}

export function deleteDeck(stateInput, deckId) {
  const state = createNotebookState(stateInput);
  return { ...state, decks: state.decks.filter((d) => d.id !== deckId) };
}

export function listDecksForFolder(stateInput, folderName) {
  const state = createNotebookState(stateInput);
  const folder = String(folderName || '').trim();
  return state.decks
    .filter((d) => d.folderName === folder)
    .sort((a, b) => (b.updatedAtMs || 0) - (a.updatedAtMs || 0));
}

export function loadNotebookState(storage = globalThis.localStorage) {
  try {
    if (!storage?.getItem) return createNotebookState();
    const raw = storage.getItem(NOTEBOOK_STORAGE_KEY);
    if (!raw) return createNotebookState();
    return importAllDecksJson(JSON.parse(raw));
  } catch {
    return createNotebookState();
  }
}

export function saveNotebookState(stateInput, storage = globalThis.localStorage) {
  const state = createNotebookState(stateInput);
  try {
    if (storage?.setItem) storage.setItem(NOTEBOOK_STORAGE_KEY, JSON.stringify(exportAllDecksJson(state)));
  } catch {}
  return state;
}
