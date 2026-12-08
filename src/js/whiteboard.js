/**
 * LOCKED-IN: Dual-Mode Resizable & Fullscreen Study Whiteboard
 * - Personal Scratchpad: local-only canvas persisted to localStorage (never broadcast).
 * - Shared Room Board: real-time Firestore-synced room board with stroke batching/throttling.
 */

export const PERSONAL_BOARD_STORAGE_KEY = 'lockedin_personal_whiteboard_v1';
export const DEFAULT_BOARD_HEIGHT = 240;
export const MIN_BOARD_HEIGHT = 150;
export const MAX_BOARD_HEIGHT = 520;
export const BOARD_COLORS = ['#f8fafc', '#fbbf24', '#38bdf8', '#fb7185', '#34d399'];
export const THICKNESS_PRESETS = [3, 6, 10];
export const HIGHLIGHTER_ALPHA = 0.42;
export const PAPER_THEMES = Object.freeze({
  obsidian: {
    id: 'obsidian',
    label: 'Obsidian Tactical',
    background: '#0f172a',
    inkFallback: '#f8fafc',
    gridDot: 'rgba(148, 163, 184, 0.14)',
    eraserColor: '#0f172a'
  },
  eink: {
    id: 'eink',
    label: 'E-Ink Daylight',
    background: '#f7f4ea',
    inkFallback: '#111827',
    gridDot: 'rgba(71, 85, 105, 0.18)',
    eraserColor: '#f7f4ea'
  }
});

/** Small page-deck state helper; each page owns its strokes and undo history. */
export function createWhiteboardDeck(pages = [[]], pageIndex = 0, history = {}) {
  const safePages = Array.isArray(pages) && pages.length
    ? pages.map((page) => Array.isArray(page) ? [...page] : [])
    : [[]];
  return {
    pages: safePages,
    pageIndex: Math.max(0, Math.min(safePages.length - 1, Number(pageIndex) || 0)),
    undo: Array.isArray(history?.undo) ? history.undo.map((page) => [...page]) : [],
    redo: Array.isArray(history?.redo) ? history.redo.map((page) => [...page]) : []
  };
}

export function applyWhiteboardAction(deck, action) {
  const current = createWhiteboardDeck(deck?.pages, deck?.pageIndex, deck);
  const page = current.pages[current.pageIndex];
  if (action?.type === 'undo') {
    if (!current.undo.length) return current;
    const previous = current.undo.at(-1);
    return { ...current, pages: current.pages.map((p, i) => i === current.pageIndex ? previous : p), undo: current.undo.slice(0, -1), redo: [...current.redo, page] };
  }
  if (action?.type === 'redo') {
    if (!current.redo.length) return current;
    const next = current.redo.at(-1);
    return { ...current, pages: current.pages.map((p, i) => i === current.pageIndex ? next : p), redo: current.redo.slice(0, -1), undo: [...current.undo, page] };
  }
  if (action?.type === 'page') {
    const index = Math.max(0, Math.min(current.pages.length - 1, Number(action.index) || 0));
    return { ...current, pageIndex: index, undo: [], redo: [] };
  }
  if (action?.type === 'addPage') return { ...current, pages: [...current.pages, []], pageIndex: current.pages.length, undo: [], redo: [] };
  const next = action?.type === 'clear' ? [] : [...page, action?.stroke].filter(Boolean);
  return { ...current, pages: current.pages.map((p, i) => i === current.pageIndex ? next : p), undo: [...current.undo, page].slice(-100), redo: [] };
}

export const WHITEBOARD_TOOLS = Object.freeze(['pen', 'highlighter', 'rectangle', 'ellipse', 'dashed-line', 'text', 'laser']);

export function clamp01(value) {
  const n = Number(value);
  if (!Number.isFinite(n)) return 0;
  return Math.max(0, Math.min(1, n));
}

export function decimatePoints(points, minDist = 0.004) {
  if (!Array.isArray(points) || points.length === 0) return [];
  const out = [{ x: clamp01(points[0].x), y: clamp01(points[0].y) }];
  for (let i = 1; i < points.length; i++) {
    const px = clamp01(points[i].x);
    const py = clamp01(points[i].y);
    const prev = out[out.length - 1];
    if (Math.hypot(px - prev.x, py - prev.y) >= minDist || i === points.length - 1) {
      out.push({ x: px, y: py });
    }
  }
  return out;
}

export function encodeNormalizedPoints(points) {
  return decimatePoints(points)
    .map((p) => `${p.x.toFixed(4)},${p.y.toFixed(4)}`)
    .join(';');
}

export function decodeNormalizedPoints(encoded) {
  if (typeof encoded !== 'string' || !encoded.trim()) return [];
  return encoded
    .split(';')
    .map((pair) => {
      const [sx, sy] = pair.split(',');
      const x = Number(sx);
      const y = Number(sy);
      if (!Number.isFinite(x) || !Number.isFinite(y)) return null;
      return { x: clamp01(x), y: clamp01(y) };
    })
    .filter(Boolean);
}

export function resolvePaperTheme(theme) {
  if (theme && typeof theme === 'object') {
    const key = String(theme.id || '').toLowerCase();
    if (key === 'eink' || key === 'e-ink' || key === 'daylight') return PAPER_THEMES.eink;
    if (key === 'obsidian' || key === 'tactical') return PAPER_THEMES.obsidian;
  }
  const t = String(theme || '').toLowerCase();
  return t === 'eink' || t === 'e-ink' || t === 'daylight' ? PAPER_THEMES.eink : PAPER_THEMES.obsidian;
}

export function normalizeStrokeForRender(stroke, paperTheme = PAPER_THEMES.obsidian) {
  if (!stroke || typeof stroke !== 'object') return stroke;
  const theme = resolvePaperTheme(paperTheme);
  const isHighlighter = stroke.tool === 'highlighter' || (stroke.shape === 'highlighter');
  const alpha = Number.isFinite(Number(stroke.alpha))
    ? Math.max(0.05, Math.min(1, Number(stroke.alpha)))
    : (isHighlighter ? HIGHLIGHTER_ALPHA : 1);
  const color = stroke.isEraser ? theme.eraserColor : (stroke.color || theme.inkFallback);
  return { ...stroke, alpha, isHighlighter, color };
}

export function createDualBoardState(initial = {}) {
  const paperTheme = resolvePaperTheme(initial.paperTheme || initial.paperBackground || 'obsidian');
  const thickness = THICKNESS_PRESETS.includes(Number(initial.thickness))
    ? Number(initial.thickness)
    : (Number(initial.thickness) > 0 ? Number(initial.thickness) : THICKNESS_PRESETS[0]);
  return {
    mode: initial.mode === 'shared' ? 'shared' : 'personal',
    tool: ['eraser', ...WHITEBOARD_TOOLS].includes(initial.tool) ? initial.tool : 'pen',
    color: BOARD_COLORS.includes(initial.color) ? initial.color : '#f8fafc',
    thickness,
    paperTheme: paperTheme.id,
    clearEpoch: Math.max(0, Number(initial.clearEpoch) || 0),
    personalStrokes: Array.isArray(initial.personalStrokes) ? [...initial.personalStrokes] : [],
    sharedStrokes: Array.isArray(initial.sharedStrokes) ? [...initial.sharedStrokes] : [],
    isFullscreen: !!initial.isFullscreen,
    isCollapsed: !!initial.isCollapsed,
    panelHeight: Math.max(MIN_BOARD_HEIGHT, Math.min(MAX_BOARD_HEIGHT, Number(initial.panelHeight) || DEFAULT_BOARD_HEIGHT))
  };
}

export function getActiveStrokes(state) {
  return state.mode === 'shared' ? state.sharedStrokes : state.personalStrokes;
}

export function addStrokeToState(state, stroke, targetMode = state.mode) {
  if (!stroke || !stroke.id || !Array.isArray(stroke.points) || stroke.points.length === 0) {
    return state;
  }
  if (targetMode === 'shared') {
    if (state.sharedStrokes.some((s) => s.id === stroke.id)) return state;
    return {
      ...state,
      sharedStrokes: [...state.sharedStrokes, stroke].slice(-300)
    };
  }
  if (state.personalStrokes.some((s) => s.id === stroke.id)) return state;
  return {
    ...state,
    personalStrokes: [...state.personalStrokes, stroke].slice(-300)
  };
}

export function undoLastStrokeInState(state, authorUid = null, targetMode = state.mode) {
  const list = targetMode === 'shared' ? state.sharedStrokes : state.personalStrokes;
  let removeIdx = -1;
  for (let i = list.length - 1; i >= 0; i--) {
    if (!authorUid || !list[i].authorUid || list[i].authorUid === authorUid) {
      removeIdx = i;
      break;
    }
  }
  if (removeIdx < 0) return { nextState: state, removedStroke: null };
  const removedStroke = list[removeIdx];
  const nextList = [...list.slice(0, removeIdx), ...list.slice(removeIdx + 1)];
  return {
    nextState: targetMode === 'shared'
      ? { ...state, sharedStrokes: nextList }
      : { ...state, personalStrokes: nextList },
    removedStroke
  };
}

export function clearBoardInState(state, targetMode = state.mode) {
  if (targetMode === 'shared') {
    return {
      ...state,
      clearEpoch: state.clearEpoch + 1,
      sharedStrokes: []
    };
  }
  return {
    ...state,
    personalStrokes: []
  };
}

export function mergeRemoteWhiteboardDocs(state, docs = [], metaClearEpoch = null) {
  const effectiveEpoch = Number.isFinite(Number(metaClearEpoch))
    ? Math.max(state.clearEpoch, Number(metaClearEpoch))
    : state.clearEpoch;

  const byId = new Map();
  for (const s of state.sharedStrokes) {
    if ((s.epoch || 0) >= effectiveEpoch && s.pendingLocal) {
      byId.set(s.id, s);
    }
  }
  for (const doc of docs) {
    if (!doc || doc.type !== 'stroke' || doc.deleted) continue;
    const epoch = Number(doc.epoch) || 0;
    if (epoch < effectiveEpoch) continue;
    const pts = Array.isArray(doc.points)
      ? doc.points
      : decodeNormalizedPoints(doc.pointsEncoded || '');
    if (!pts.length) continue;
    byId.set(doc.id, {
      id: doc.id,
      authorUid: doc.authorUid || '',
      peerId: doc.peerId || '',
      color: doc.color || argbToCssColor(doc.colorArgb) || '#f8fafc',
      thickness: Number(doc.thickness) || 3,
      isEraser: !!doc.isEraser,
      epoch,
      createdAt: Number(doc.createdAtMs || doc.createdAt || 0),
      points: pts,
      pendingLocal: false
    });
  }

  const merged = Array.from(byId.values())
    .sort((a, b) => (a.createdAt || 0) - (b.createdAt || 0))
    .slice(-300);

  return {
    ...state,
    clearEpoch: effectiveEpoch,
    sharedStrokes: merged
  };
}

export function cssColorToArgb(hex) {
  const clean = String(hex || '#f8fafc').replace('#', '').trim();
  if (clean.length !== 6) return 0xFFF8FAFC;
  const rgb = parseInt(clean, 16);
  if (!Number.isFinite(rgb)) return 0xFFF8FAFC;
  return (0xFF000000 | rgb) >>> 0;
}

export function argbToCssColor(argb) {
  const n = Number(argb);
  if (!Number.isFinite(n)) return null;
  const hex = (n & 0xFFFFFF).toString(16).padStart(6, '0');
  return `#${hex}`;
}

/**
 * Queues completed shared strokes and flushes them in a single throttled pass
 * so drawing never stalls UI threads or hammers Firestore.
 */
export class StrokeBatchQueue {
  constructor(flushFn, delayMs = 1800) {
    this.flushFn = flushFn;
    this.delayMs = delayMs;
    this.pending = [];
    this._timer = null;
  }

  enqueue(stroke) {
    if (!stroke || !stroke.id) return;
    this.pending.push(stroke);
    if (this._timer) {
      clearTimeout(this._timer);
    }
    this._timer = setTimeout(() => this.flush(), this.delayMs);
  }

  async flush() {
    if (this._timer) {
      clearTimeout(this._timer);
      this._timer = null;
    }
    if (!this.pending.length) return;
    const batch = this.pending.splice(0, this.pending.length);
    await this.flushFn(batch);
  }

  clear() {
    if (this._timer) {
      clearTimeout(this._timer);
      this._timer = null;
    }
    this.pending = [];
  }
}

class DualWhiteboardController {
  constructor() {
    this.state = createDualBoardState({
      personalStrokes: this._loadPersonalStrokes()
    });
    this.roomId = null;
    this.peerId = null;
    this.localOnlyRoom = true;
    this._unsubRemote = null;
    this._activeStroke = null;
    this._isDrawing = false;
    this._canvas = null;
    this._ctx = null;
    this._rafScheduled = false;
    this._batchQueue = new StrokeBatchQueue((strokes) => this._flushSharedBatch(strokes), 1800);
    this._unsubscribeP2PSync = null;
  }

  _loadPersonalStrokes() {
    try {
      if (typeof localStorage === 'undefined') return [];
      const raw = JSON.parse(localStorage.getItem(PERSONAL_BOARD_STORAGE_KEY) || '[]');
      return Array.isArray(raw) ? raw.slice(-300) : [];
    } catch {
      return [];
    }
  }

  _savePersonalStrokes() {
    try {
      if (typeof localStorage === 'undefined') return;
      localStorage.setItem(PERSONAL_BOARD_STORAGE_KEY, JSON.stringify(this.state.personalStrokes));
    } catch {}
  }

  initDom() {
    if (typeof document === 'undefined') return;
    this._panel = document.getElementById('room-whiteboard-panel');
    this._canvas = document.getElementById('room-whiteboard-canvas');
    this._canvasWrap = document.getElementById('room-whiteboard-canvas-wrap');
    this._syncBadge = document.getElementById('wb-sync-status');
    if (!this._panel || !this._canvas) return;

    this._bindControls();
    this._bindCanvasInput();
    this._applyPanelLayout();
    this._renderModeUI();
    this.scheduleDraw();
  }

  _bindControls() {
    document.querySelectorAll('.wb-mode-btn').forEach((btn) => {
      btn.addEventListener('click', () => {
        const nextMode = btn.dataset.wbmode === 'shared' ? 'shared' : 'personal';
        this.state = { ...this.state, mode: nextMode };
        this._renderModeUI();
        this.scheduleDraw();
      });
    });

    document.querySelectorAll('.wb-color-btn').forEach((btn) => {
      btn.addEventListener('click', () => {
        const color = btn.dataset.color || '#f8fafc';
        this.state = { ...this.state, tool: 'pen', color };
        this._renderToolUI();
      });
    });

    document.getElementById('btn-wb-pen')?.addEventListener('click', () => {
      this.state = { ...this.state, tool: 'pen' };
      this._renderToolUI();
    });
    document.getElementById('btn-wb-eraser')?.addEventListener('click', () => {
      this.state = { ...this.state, tool: 'eraser' };
      this._renderToolUI();
    });
    document.getElementById('btn-wb-size')?.addEventListener('click', () => {
      const sizes = THICKNESS_PRESETS;
      const nextIdx = (sizes.findIndex((s) => Math.abs(s - this.state.thickness) < 0.6) + 1) % sizes.length;
      this.state = { ...this.state, thickness: sizes[nextIdx] };
      this._renderToolUI();
    });
    document.getElementById('btn-wb-undo')?.addEventListener('click', () => this.undo());
    document.getElementById('btn-wb-clear')?.addEventListener('click', () => this.clear());

    document.getElementById('btn-wb-collapse')?.addEventListener('click', () => {
      this.state = { ...this.state, isCollapsed: !this.state.isCollapsed };
      this._applyPanelLayout();
    });
    document.getElementById('btn-wb-fullscreen')?.addEventListener('click', () => {
      this.state = { ...this.state, isFullscreen: !this.state.isFullscreen, isCollapsed: false };
      this._applyPanelLayout();
      this.scheduleDraw();
    });

    document.getElementById('dock-board-btn')?.addEventListener('click', () => {
      if (!this._panel) return;
      const shouldShow = this._panel.classList.contains('hidden');
      this._panel.classList.toggle('hidden', !shouldShow);
      if (shouldShow) {
        this.state = { ...this.state, isCollapsed: false };
        this._applyPanelLayout();
        this.scheduleDraw();
      }
    });

    const resizeHandle = document.getElementById('wb-resize-handle');
    if (resizeHandle) {
      let startY = 0;
      let startH = DEFAULT_BOARD_HEIGHT;
      let resizing = false;
      resizeHandle.addEventListener('pointerdown', (e) => {
        if (this.state.isFullscreen) return;
        resizing = true;
        startY = e.clientY;
        startH = this.state.panelHeight;
        resizeHandle.setPointerCapture?.(e.pointerId);
      });
      resizeHandle.addEventListener('pointermove', (e) => {
        if (!resizing) return;
        const nextH = Math.max(MIN_BOARD_HEIGHT, Math.min(MAX_BOARD_HEIGHT, startH + (e.clientY - startY)));
        this.state = { ...this.state, panelHeight: nextH };
        this._applyPanelLayout();
      });
      const endResize = () => {
        if (!resizing) return;
        resizing = false;
        this.scheduleDraw();
      };
      resizeHandle.addEventListener('pointerup', endResize);
      resizeHandle.addEventListener('pointercancel', endResize);
    }

    if (typeof window !== 'undefined') {
      window.addEventListener('resize', () => this.scheduleDraw(), { passive: true });
    }
  }

  _bindCanvasInput() {
    const canvas = this._canvas;
    if (!canvas) return;

    const toNorm = (e) => {
      const rect = canvas.getBoundingClientRect();
      const w = Math.max(1, rect.width);
      const h = Math.max(1, rect.height);
      return {
        x: clamp01((e.clientX - rect.left) / w),
        y: clamp01((e.clientY - rect.top) / h)
      };
    };

    canvas.addEventListener('pointerdown', (e) => {
      e.preventDefault();
      canvas.setPointerCapture?.(e.pointerId);
      this._isDrawing = true;
      const pt = toNorm(e);
      const theme = resolvePaperTheme(this.state.paperTheme);
      const isEraser = this.state.tool === 'eraser';
      const isHighlighter = this.state.tool === 'highlighter';
      this._activeStroke = {
        id: `s_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 7)}`,
        authorUid: window.FirebaseSync?.auth?.currentUser?.uid || 'local',
        peerId: this.peerId || 'local',
        color: isEraser ? theme.eraserColor : this.state.color,
        thickness: isEraser ? Math.max(12, this.state.thickness * 3.5) : (isHighlighter ? Math.max(this.state.thickness * 2.2, 10) : this.state.thickness),
        isEraser,
        tool: this.state.tool,
        alpha: isHighlighter ? HIGHLIGHTER_ALPHA : 1,
        epoch: this.state.clearEpoch,
        createdAt: Date.now(),
        points: [pt],
        pendingLocal: this.state.mode === 'shared'
      };
      this.scheduleDraw();
    });

    canvas.addEventListener('pointermove', (e) => {
      if (!this._isDrawing || !this._activeStroke) return;
      e.preventDefault();
      const pt = toNorm(e);
      const pts = this._activeStroke.points;
      const last = pts[pts.length - 1];
      if (!last || Math.hypot(pt.x - last.x, pt.y - last.y) >= 0.003) {
        pts.push(pt);
        this.scheduleDraw();
      }
    });

    const finishStroke = () => {
      if (!this._isDrawing || !this._activeStroke) return;
      this._isDrawing = false;
      const finished = {
        ...this._activeStroke,
        points: decimatePoints(this._activeStroke.points)
      };
      this._activeStroke = null;
      const modeAtDraw = this.state.mode;
      this.state = addStrokeToState(this.state, finished, modeAtDraw);
      const sentPeerToPeer = modeAtDraw === 'shared' && (window.WebRTCRoom?.broadcastSync?.({ kind: 'stroke', stroke: finished }) || 0) > 0;
      if (modeAtDraw === 'personal') {
        this._savePersonalStrokes();
      } else if (this.roomId && !this.localOnlyRoom && !sentPeerToPeer) {
        this._batchQueue.enqueue(finished);
      }
      this.scheduleDraw();
    };

    canvas.addEventListener('pointerup', finishStroke);
    canvas.addEventListener('pointercancel', finishStroke);
  }

  _applyPanelLayout() {
    if (!this._panel || !this._canvasWrap) return;
    this._panel.classList.toggle('is-fullscreen', this.state.isFullscreen);
    this._panel.classList.toggle('is-collapsed', this.state.isCollapsed && !this.state.isFullscreen);
    if (!this.state.isFullscreen && !this.state.isCollapsed) {
      this._canvasWrap.style.height = `${this.state.panelHeight}px`;
    } else if (this.state.isFullscreen) {
      this._canvasWrap.style.height = '';
    }
    const fsBtn = document.getElementById('btn-wb-fullscreen');
    if (fsBtn) fsBtn.textContent = this.state.isFullscreen ? '⤡ Exit Full' : '⤢ Fullscreen';
    const colBtn = document.getElementById('btn-wb-collapse');
    if (colBtn) colBtn.textContent = this.state.isCollapsed ? '▾ Expand' : '▴ Collapse';
  }

  _renderModeUI() {
    document.querySelectorAll('.wb-mode-btn').forEach((btn) => {
      const active = btn.dataset.wbmode === this.state.mode;
      btn.classList.toggle('active', active);
      btn.setAttribute('aria-pressed', active ? 'true' : 'false');
    });
    if (this._syncBadge) {
      if (this.state.mode === 'personal') {
        this._syncBadge.textContent = '🔒 Local Only (Private)';
      } else if (this.localOnlyRoom || !this.roomId) {
        this._syncBadge.textContent = '📝 Shared Board (Local Mode)';
      } else {
        this._syncBadge.textContent = '🟢 Live Room Sync';
      }
    }
    this._renderToolUI();
  }

  _renderToolUI() {
    document.getElementById('btn-wb-pen')?.classList.toggle('active', this.state.tool === 'pen');
    document.getElementById('btn-wb-eraser')?.classList.toggle('active', this.state.tool === 'eraser');
    document.querySelectorAll('.wb-color-btn').forEach((btn) => {
      btn.classList.toggle('active', this.state.tool === 'pen' && btn.dataset.color === this.state.color);
    });
    const sizeBtn = document.getElementById('btn-wb-size');
    if (sizeBtn) {
      const label = this.state.thickness <= 3 ? 'Fine' : (this.state.thickness <= 6 ? 'Med' : 'Bold');
      sizeBtn.textContent = `● ${label} (${this.state.thickness})`;
    }
  }

  attachRoom(roomId, peerId, localOnlyRoom = false) {
    this.detachRoom();
    this.roomId = roomId;
    this.peerId = peerId;
    this._unsubscribeP2PSync = window.WebRTCRoom?.onSyncMessage?.((payload) => {
      if (payload?.kind === 'stroke' && payload.stroke) this.state = addStrokeToState(this.state, payload.stroke, 'shared');
      else if (payload?.kind === 'undo' && payload.strokeId) this.state = { ...this.state, sharedStrokes: this.state.sharedStrokes.filter((stroke) => stroke.id !== payload.strokeId) };
      else if (payload?.kind === 'clear') this.state = { ...this.state, sharedStrokes: [] };
      this.scheduleDraw();
    }) || null;
    this.localOnlyRoom = !!localOnlyRoom;
    this.state = { ...this.state, sharedStrokes: [], clearEpoch: 0 };
    this._renderModeUI();
    if (!localOnlyRoom && roomId && window.FirebaseSync?.subscribeRoomWhiteboard) {
      this._unsubRemote = window.FirebaseSync.subscribeRoomWhiteboard(
        roomId,
        ({ docs, clearEpoch }) => {
          this.state = mergeRemoteWhiteboardDocs(this.state, docs, clearEpoch);
          this.scheduleDraw();
        },
        () => {}
      );
    }
    this.scheduleDraw();
  }

  detachRoom() {
    this._unsubscribeP2PSync?.();
    this._unsubscribeP2PSync = null;
    if (this._unsubRemote) {
      try { this._unsubRemote(); } catch {}
      this._unsubRemote = null;
    }
    this._batchQueue.flush().catch(() => {});
    this.roomId = null;
    this.peerId = null;
    this.localOnlyRoom = true;
    this.state = { ...this.state, sharedStrokes: [], clearEpoch: 0 };
    this._renderModeUI();
    this.scheduleDraw();
  }

  async _flushSharedBatch(strokes) {
    const targetRoomId = this.roomId;
    if (!targetRoomId || this.localOnlyRoom || !window.FirebaseSync?.saveRoomWhiteboardStroke) return;
    for (const stroke of strokes) {
      try {
        await window.FirebaseSync.saveRoomWhiteboardStroke(targetRoomId, stroke);
      } catch (err) {
        console.warn('[Whiteboard] Stroke sync warning:', err);
      }
    }
  }

  undo() {
    const uid = this.state.mode === 'shared' ? (window.FirebaseSync?.auth?.currentUser?.uid || 'local') : null;
    const { nextState, removedStroke } = undoLastStrokeInState(this.state, uid, this.state.mode);
    if (!removedStroke) return;
    this.state = nextState;
    if (this.state.mode === 'shared' && window.WebRTCRoom?.broadcastSync?.({ kind: 'undo', strokeId: removedStroke.id }) > 0) {
      this.scheduleDraw();
      return;
    }
    if (this.state.mode === 'personal') {
      this._savePersonalStrokes();
    } else if (this.roomId && !this.localOnlyRoom && window.FirebaseSync?.deleteRoomWhiteboardStroke) {
      window.FirebaseSync.deleteRoomWhiteboardStroke(this.roomId, removedStroke.id).catch(() => {});
    }
    this.scheduleDraw();
  }

  clear() {
    const mode = this.state.mode;
    this.state = clearBoardInState(this.state, mode);
    if (mode === 'shared' && window.WebRTCRoom?.broadcastSync?.({ kind: 'clear' }) > 0) {
      this.scheduleDraw();
      return;
    }
    if (mode === 'personal') {
      this._savePersonalStrokes();
    } else if (this.roomId && !this.localOnlyRoom && window.FirebaseSync?.clearRoomWhiteboard) {
      const targetRoomId = this.roomId;
      const nextEpoch = this.state.clearEpoch;
      this._batchQueue.flush().catch(() => {});
      window.FirebaseSync.clearRoomWhiteboard(targetRoomId, nextEpoch).catch(() => {});
    }
    this.scheduleDraw();
  }

  scheduleDraw() {
    if (this._rafScheduled || typeof requestAnimationFrame === 'undefined') return;
    this._rafScheduled = true;
    requestAnimationFrame(() => {
      this._rafScheduled = false;
      this._draw();
    });
  }

  _draw() {
    const canvas = this._canvas;
    if (!canvas) return;
    const rect = canvas.getBoundingClientRect();
    const cssW = Math.max(1, Math.round(rect.width));
    const cssH = Math.max(1, Math.round(rect.height));
    const dpr = Math.min(2, window.devicePixelRatio || 1);
    const targetW = Math.round(cssW * dpr);
    const targetH = Math.round(cssH * dpr);
    if (canvas.width !== targetW || canvas.height !== targetH) {
      canvas.width = targetW;
      canvas.height = targetH;
    }
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    const theme = resolvePaperTheme(this.state.paperTheme);
    // Background + subtle dot grid (theme-aware)
    ctx.fillStyle = theme.background;
    ctx.fillRect(0, 0, cssW, cssH);
    ctx.fillStyle = theme.gridDot;
    for (let gx = 16; gx < cssW; gx += 24) {
      for (let gy = 16; gy < cssH; gy += 24) {
        ctx.fillRect(gx, gy, 1.2, 1.2);
      }
    }

    const strokes = getActiveStrokes(this.state);
    for (const stroke of strokes) {
      this._drawStroke(ctx, stroke, cssW, cssH, theme);
    }
    if (this._activeStroke) {
      this._drawStroke(ctx, this._activeStroke, cssW, cssH, theme);
    }
  }

  _drawStroke(ctx, stroke, w, h, paperTheme = resolvePaperTheme(this.state?.paperTheme)) {
    const s = normalizeStrokeForRender(stroke, paperTheme);
    const pts = s?.points;
    if (!pts || !pts.length) return;
    ctx.save();
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.globalAlpha = s.alpha ?? 1;
    ctx.strokeStyle = s.isEraser ? paperTheme.eraserColor : (s.color || paperTheme.inkFallback);
    ctx.fillStyle = ctx.strokeStyle;
    ctx.lineWidth = Math.max(1, s.thickness || 3);
    if (s.tool === 'dashed-line' || s.shape === 'dashed-line' || s.isDashed) {
      ctx.setLineDash([Math.max(6, ctx.lineWidth * 2.2), Math.max(4, ctx.lineWidth * 1.4)]);
    }

    if (pts.length === 1) {
      ctx.beginPath();
      ctx.arc(pts[0].x * w, pts[0].y * h, ctx.lineWidth * 0.55, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
      return;
    }

    // Simple shape rendering for rectangle/ellipse/text/laser tool parity.
    if (s.tool === 'rectangle' || s.shape === 'rectangle') {
      const a = pts[0], b = pts[pts.length - 1];
      const x = a.x * w, y = a.y * h, rw = (b.x - a.x) * w, rh = (b.y - a.y) * h;
      ctx.strokeRect(x, y, rw, rh);
      ctx.restore();
      return;
    }
    if (s.tool === 'ellipse' || s.shape === 'ellipse' || s.shape === 'circle') {
      const a = pts[0], b = pts[pts.length - 1];
      const cx = ((a.x + b.x) / 2) * w;
      const cy = ((a.y + b.y) / 2) * h;
      const rx = Math.abs((b.x - a.x) * w) / 2;
      const ry = Math.abs((b.y - a.y) * h) / 2;
      ctx.beginPath();
      ctx.ellipse(cx, cy, Math.max(0.5, rx), Math.max(0.5, ry), 0, 0, Math.PI * 2);
      ctx.stroke();
      ctx.restore();
      return;
    }
    if ((s.tool === 'text' || s.shape === 'text') && s.text) {
      ctx.font = `${Math.max(12, (s.thickness || 3) * 4)}px sans-serif`;
      ctx.fillText(String(s.text), pts[0].x * w, pts[0].y * h);
      ctx.restore();
      return;
    }
    if (s.tool === 'laser' || s.shape === 'laser') {
      const last = pts[pts.length - 1];
      ctx.globalAlpha = 0.9;
      ctx.beginPath();
      ctx.arc(last.x * w, last.y * h, Math.max(4, (s.thickness || 3) * 1.4), 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
      return;
    }

    ctx.beginPath();
    ctx.moveTo(pts[0].x * w, pts[0].y * h);
    for (let i = 1; i < pts.length - 1; i++) {
      const midX = ((pts[i].x + pts[i + 1].x) * 0.5) * w;
      const midY = ((pts[i].y + pts[i + 1].y) * 0.5) * h;
      ctx.quadraticCurveTo(pts[i].x * w, pts[i].y * h, midX, midY);
    }
    const last = pts[pts.length - 1];
    ctx.lineTo(last.x * w, last.y * h);
    ctx.stroke();
    ctx.restore();
  }
}

const whiteboard = new DualWhiteboardController();
if (typeof window !== 'undefined') {
  window.StudyWhiteboard = whiteboard;
  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', () => whiteboard.initDom(), { once: true });
    } else {
      whiteboard.initDom();
    }
  }
}

export default whiteboard;
