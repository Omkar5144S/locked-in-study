package app.omkar.lockedin.nativeui.ui.notebook

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.InkEraserMode
import app.omkar.lockedin.nativeui.ink.InkGeometry
import app.omkar.lockedin.nativeui.ink.InkPointSample
import app.omkar.lockedin.nativeui.ink.InkStrokeData
import app.omkar.lockedin.nativeui.ui.rooms.DigitalInkAndShapeHelper
import app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState
import app.omkar.lockedin.nativeui.ui.rooms.EraserMode
import app.omkar.lockedin.nativeui.ui.rooms.InkCrossFadeTransition
import app.omkar.lockedin.nativeui.ui.rooms.InkPoint
import app.omkar.lockedin.nativeui.ui.rooms.LibrarySortMode
import app.omkar.lockedin.nativeui.ui.rooms.LaserPointerPulse
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat
import app.omkar.lockedin.nativeui.ui.rooms.NotebookUserPreferences
import app.omkar.lockedin.nativeui.ui.rooms.NotesPowerStore
import app.omkar.lockedin.nativeui.ui.rooms.NoteVersion
import app.omkar.lockedin.nativeui.ui.rooms.NotesShelfLevel
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.rooms.PenStyle
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.SubjectFolderSummary
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardEvent
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardMode
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.core.content.edit

/**
 * Notebook-owned UI state (R2 Step 0). Physical owner is [NotebookViewModel];
 * room state changes can no longer touch it (no projection from RoomsUiState).
 */
@Immutable
data class NotebookUiState(
    val folders: List<String> = NotesStorage.DEFAULT_FOLDERS,
    val selectedFolder: String = "Physics",
    val decks: List<NoteDeck> = emptyList(),
    val activeDeck: NoteDeck? = null,
    val notesShelfLevel: NotesShelfLevel = NotesShelfLevel.FOLDERS,
    val folderSummaries: List<SubjectFolderSummary> = emptyList(),
    val notebookPreferences: NotebookUserPreferences = NotebookUserPreferences(),
    val pinnedFormulaText: String? = null,
    val isNotebookOpen: Boolean = false,
    val isNotebookSettingsOpen: Boolean = false,
    val inkStatusMessage: String? = null,
    val inkCrossFade: InkCrossFadeTransition? = null,
    val ocrExtractedText: String? = null,
    /** R2 Step 2: soft-deleted decks for the current folder + library sort mode. */
    val trashedDecks: List<NoteDeck> = emptyList(),
    val librarySortMode: LibrarySortMode = LibrarySortMode.RECENT,
    /** R3 Step 7: visible Drive sync state in the notebook header. */
    val syncStatus: NotesSyncStatus = NotesSyncStatus(),
    /** v3.5.6 G4: monotonically increasing pulse counter bumped after each saved write. */
    val savePulseCount: Int = 0,
    /** v3.6.16 G2.1: true while an async cross-deck search jump loads & hydrates target deck. */
    val isDeckSwitching: Boolean = false,
    val switchingDeckTitle: String? = null,
    /** v3.6.19 G2: true only when background FTS5 cold-start indexing exceeds 500ms. */
    val isSearchIndexing: Boolean = false
)

/**
 * Owner of notebook state and of the ink canvas ([DualWhiteboardState]) (R2 Step 0).
 *
 * The shared room board lives in the same [DualWhiteboardState] (personal + shared
 * strokes), but room sync stays in RoomsViewModel: it binds [sharedHooks] once and
 * NotebookViewModel calls them for shared-mode commits/undo/redo/clear/laser, and
 * RoomsViewModel calls [applyRemoteStrokeEvent] / [mergeRemoteSharedStrokes] /
 * [resetSharedStrokes] for remote changes. Notebook-only changes therefore never
 * recompose room UI, and room-only changes never touch notebook state.
 */
class NotebookViewModel(application: Application) : AndroidViewModel(application) {

    /** Callbacks into RoomsViewModel for SHARED-mode side effects (P2P/Firestore). */
    data class SharedHooks(
        val onStrokeCommitted: (SharedStroke, Int) -> Unit = { _, _ -> },
        val onStrokeUndone: (SharedStroke) -> Unit = {},
        val onStrokeRestored: (SharedStroke, Int) -> Unit = { _, _ -> },
        val onWhiteboardCleared: (Int, Int) -> Unit = { _, _ -> },
        val onLaserPulse: (LaserPointerPulse) -> Unit = {},
        val onSharedLaser: (LaserPointerPulse) -> Unit = {}
    )

    var sharedHooks: SharedHooks = SharedHooks()

    companion object {
        private const val WB_PREFS = "lockedin_personal_whiteboard_v1"
        private const val KEY_PERSONAL_STROKES = "personal_strokes_json"
    }

    private val wbPrefs = application.getSharedPreferences(WB_PREFS, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(NotebookUiState())
    val state: StateFlow<NotebookUiState> = _state.asStateFlow()

    internal val commandStack = app.omkar.lockedin.nativeui.ink.NoteCommandStack()
    private var eraseGestureSnapshot: List<SharedStroke>? = null
    private var eraseGestureChanged: Boolean = false
    private var eraseGestureCommandPushed: Boolean = false
    private var deckWriteJob: Job? = null
    private var personalWriteJob: Job? = null
    private var snapshotJob: Job? = null
    /** R3 Step 7: debounced Drive sync, cancelled when a newer save supersedes it. */
    private var syncJob: Job? = null
    /** v3.5.38 G1/G2 + v3.5.43 G3/G4: Silent background Living Syllabus Tier 0–3 indexer (zero UI/ink blocking). */
    internal val livingSyllabusIndexer = app.omkar.lockedin.nativeui.syllabus.LivingSyllabusIndexer(
        scope = viewModelScope,
        strokeGroupDaoProvider = {
            (getApplication<Application>() as? app.omkar.lockedin.Application)
                ?.getContainer()
                ?.database
                ?.strokeGroupDao()
        },
        syllabusNodeDaoProvider = {
            (getApplication<Application>() as? app.omkar.lockedin.Application)
                ?.getContainer()
                ?.database
                ?.syllabusNodeDao()
        },
        ocrEngine = app.omkar.lockedin.nativeui.syllabus.MlKitHandwritingOcrEngine(
            context = getApplication()
        ),
        conceptMatcherProvider = {
            app.omkar.lockedin.nativeui.syllabus.SyllabusTreeLoader.getOrLoadMatcher(getApplication())
        }
    )

    private val _whiteboardState = MutableStateFlow(
        DualWhiteboardState(
            personalStrokes = WhiteboardModel.deserializePersonalStrokes(
                wbPrefs.getString(KEY_PERSONAL_STROKES, null)
            )
        )
    )
    val whiteboardState: StateFlow<DualWhiteboardState> = _whiteboardState.asStateFlow()

    private var fts5DbInitialized = false
    private val searchFts5Database: app.omkar.lockedin.data.search.NoteSearchFts5Database by lazy {
        fts5DbInitialized = true
        app.omkar.lockedin.data.search.NoteSearchFts5Database.build(getApplication())
    }
    internal var searchFts5StoreOverride: app.omkar.lockedin.data.search.NoteSearchFts5Store? = null
    val searchFts5Store: app.omkar.lockedin.data.search.NoteSearchFts5Store
        get() = searchFts5StoreOverride ?: lazyFts5Store
    private val lazyFts5Store: app.omkar.lockedin.data.search.NoteSearchFts5Store by lazy {
        app.omkar.lockedin.data.search.NoteSearchFts5Store(searchFts5Database)
    }

    /** v3.6.9 G1: Production FTS5 search query strictly on Dispatchers.IO with SN-09 locked exclusion. */
    suspend fun searchNotes(
        query: String,
        deckId: String? = null,
        limit: Int = 20,
        filters: app.omkar.lockedin.nativeui.ink.NoteSearchFilters = app.omkar.lockedin.nativeui.ink.NoteSearchFilters()
    ): List<app.omkar.lockedin.nativeui.ink.NoteSearchResult> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        if (deckId != null) {
            searchFts5Store.searchInDeck(deckId, query, limit, filters)
        } else {
            searchFts5Store.search(query, limit, filters)
        }
    }

    /** v3.6.9 G1: Reads durable monotonic `index_version` from `search_index_meta`. */
    suspend fun searchIndexVersion(): Long = kotlinx.coroutines.withContext(Dispatchers.IO) {
        runCatching { searchFts5Store.currentIndexVersion() }.getOrDefault(0L)
    }

    override fun onCleared() {
        super.onCleared()
        if (fts5DbInitialized) {
            runCatching { searchFts5Database.close() }
        }
    }

    private val fts5SkipNextSaveIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    init {
        NotesStorage.onDeckSavedForSearch = { deck ->
            if (!fts5SkipNextSaveIds.remove(deck.id)) {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { searchFts5Store.upsertDeck(deck) }
                }
            }
        }
        NotesStorage.onDeckDeletedForSearch = { deckId ->
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { searchFts5Store.removeDeck(deckId) }
            }
        }
        NotesStorage.onNotebooksClearedForSearch = {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { searchFts5Store.rebuildAll(emptyList()) }
            }
        }
        loadNotebooksState()
    }

    // ---- Remote shared-board entry points (called by RoomsViewModel) ----

    fun applyRemoteStrokeEvent(event: WhiteboardEvent) {
        _whiteboardState.update { wb ->
            val nextShared = WhiteboardModel.apply(wb.sharedStrokes, event).takeLast(300)
            wb.copy(sharedStrokes = nextShared)
        }
    }

    fun mergeRemoteSharedStrokes(
        remoteStrokes: List<SharedStroke>,
        remoteClearEpoch: Int,
        pendingLocalStrokes: List<SharedStroke>,
        deletedStrokeIds: Set<String> = emptySet()
    ) {
        _whiteboardState.update { wb ->
            WhiteboardModel.mergeRemoteShared(
                state = wb,
                remoteStrokes = remoteStrokes,
                remoteClearEpoch = remoteClearEpoch,
                pendingLocalStrokes = pendingLocalStrokes,
                deletedStrokeIds = deletedStrokeIds
            )
        }
    }

    fun resetSharedStrokes() {
        _whiteboardState.update { it.copy(sharedStrokes = emptyList(), clearEpoch = 0) }
    }

    // ---- Dual-Mode Whiteboard Controls ----
    fun setWhiteboardMode(mode: WhiteboardMode) {
        _whiteboardState.update { it.copy(mode = mode) }
    }

    fun setWhiteboardTool(tool: WhiteboardTool) {
        _whiteboardState.update { it.copy(tool = tool) }
    }

    fun setWhiteboardColor(colorArgb: Long) {
        _whiteboardState.update { state ->
            val nextTool = if (state.tool == WhiteboardTool.ERASER) WhiteboardTool.PEN else state.tool
            state.copy(selectedColorArgb = colorArgb, tool = nextTool)
        }
    }

    fun setPenStyle(penStyle: PenStyle) {
        _whiteboardState.update { it.copy(penStyle = penStyle, tool = WhiteboardTool.PEN) }
    }

    fun setEraserMode(eraserMode: EraserMode) {
        _whiteboardState.update { it.copy(eraserMode = eraserMode, tool = WhiteboardTool.ERASER) }
    }

    fun setStrokeThickness(thickness: Float) {
        val clamped = thickness.coerceIn(1f, 24f)
        _whiteboardState.update { it.copy(strokeThickness = clamped) }
    }

    fun addCustomColorSwatch(colorArgb: Long) {
        val ctx = getApplication<Application>()
        val currentPrefs = _state.value.notebookPreferences
        val updatedSwatches = (listOf(colorArgb) + currentPrefs.customColorSwatches).distinct().take(12)
        val nextPrefs = currentPrefs.copy(customColorSwatches = updatedSwatches)
        NotesStorage.saveNotebookPreferences(ctx, nextPrefs)
        _state.update { it.copy(notebookPreferences = nextPrefs) }
        _whiteboardState.update { state ->
            val nextTool = if (state.tool == WhiteboardTool.ERASER) WhiteboardTool.PEN else state.tool
            state.copy(
                selectedColorArgb = colorArgb,
                customColorSwatches = updatedSwatches,
                tool = nextTool
            )
        }
    }

    fun setPaperBackgroundColor(colorArgb: Long) {
        _whiteboardState.update { it.copy(paperBackgroundArgb = colorArgb) }
        val deck = _state.value.activeDeck
        if (deck != null) {
            val updatedDeck = deck.copy(paperBackgroundArgb = colorArgb, updatedAtMs = System.currentTimeMillis())
            _state.update { it.copy(activeDeck = updatedDeck) }
            viewModelScope.launch(Dispatchers.IO) {
                NotesStorage.saveDeck(getApplication(), updatedDeck)
            }
        }
    }

    fun cycleWhiteboardGrid() {
        val entries = WhiteboardGridMode.entries
        val cur = _whiteboardState.value.gridMode
        val next = entries[(entries.indexOf(cur) + 1) % entries.size]
        setWhiteboardGridMode(next)
    }

    fun setWhiteboardGridMode(gridMode: WhiteboardGridMode) {
        _whiteboardState.update { it.copy(gridMode = gridMode) }
        val deck = _state.value.activeDeck
        if (deck != null) {
            val updatedDeck = deck.copy(defaultGridMode = gridMode, updatedAtMs = System.currentTimeMillis())
            _state.update { it.copy(activeDeck = updatedDeck) }
            viewModelScope.launch(Dispatchers.IO) {
                NotesStorage.saveDeck(getApplication(), updatedDeck)
            }
        }
    }

    /** v3.4.1.1 G2: persist PageTemplate on the active NotePage. */
    fun setCurrentPageTemplate(templateName: String) {
        val deck = _state.value.activeDeck ?: return
        setPageTemplateAt(deck.safePageIndex, templateName)
    }

    /** v3.5.6 G3: persist PageTemplate override on any page [index] in the active deck. */
    fun setPageTemplateAt(index: Int, templateName: String) {
        val deck = _state.value.activeDeck ?: return
        if (index !in deck.pages.indices) return
        val updatedPages = deck.pages.toMutableList()
        val page = updatedPages[index]
        if (page.template == templateName) return
        updatedPages[index] = page.copy(template = templateName, updatedAtMs = System.currentTimeMillis())
        val updatedDeck = deck.copy(pages = updatedPages, updatedAtMs = System.currentTimeMillis())
        _state.update { it.copy(activeDeck = updatedDeck, savePulseCount = it.savePulseCount + 1) }
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(getApplication(), updatedDeck)
        }
    }

    /** v3.5.6 G3 + v3.5.42 G1 + v3.5.43 G1: persist per-notebook format and clamp viewport to target bounds. */
    fun setCanvasFormat(format: NotebookCanvasFormat) {
        val deck = _state.value.activeDeck ?: return
        if (deck.canvasFormat == format) return
        val updatedDeck = deck.copy(canvasFormat = format, updatedAtMs = System.currentTimeMillis())
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(getApplication(), updatedDeck)
        }
        val isInfinite = updatedDeck.isInfiniteCanvas
        _whiteboardState.update { wb ->
            val clamped = clampViewportForFormat(
                zoomScale = wb.zoomScale,
                panOffsetX = wb.panOffsetX,
                panOffsetY = wb.panOffsetY,
                fromFormat = deck.canvasFormat,
                toFormat = format
            )
            wb.copy(
                zoomScale = clamped.zoomScale,
                panOffsetX = clamped.panOffsetX,
                panOffsetY = clamped.panOffsetY,
                zoomViewfinder = WhiteboardModel.clampZoomViewfinder(
                    wb.zoomViewfinder,
                    unrestricted = isInfinite
                )
            )
        }
        _state.update {
            it.copy(
                activeDeck = updatedDeck,
                decks = it.decks.map { existing -> if (existing.id == updatedDeck.id) updatedDeck else existing },
                inkStatusMessage = "Paper: ${format.label}",
                savePulseCount = it.savePulseCount + 1
            )
        }
    }

    // ---- v3.4.1.2 G2 + v3.4.1.4 G2: Mixed-Mode Extra Blocks unified onto NoteCommandStack ----
    private fun currentCommandState(): app.omkar.lockedin.nativeui.ink.NoteCommandState {
        val strokes = _whiteboardState.value.personalStrokes
        val blocks = _state.value.activeDeck?.activePage?.extraBlocks ?: emptyList()
        return app.omkar.lockedin.nativeui.ink.NoteCommandState(strokes, blocks)
    }

    private fun applyCommandState(
        next: app.omkar.lockedin.nativeui.ink.NoteCommandState,
        previousBlocks: List<ExtraBlock> = _state.value.activeDeck?.activePage?.extraBlocks ?: emptyList()
    ) {
        val deck = _state.value.activeDeck
        val activePage = deck?.activePage
        val filesDir = getApplication<Application>().filesDir
        if (activePage != null && next.blocks != previousBlocks) {
            val prevIds = previousBlocks.mapTo(HashSet()) { it.id }
            val nextIds = next.blocks.mapTo(HashSet()) { it.id }
            next.blocks.forEach { block ->
                if (block is ExtraBlock.ImageBlock && block.id !in prevIds) {
                    app.omkar.lockedin.nativeui.ink.ImageOrphanCleanup.cancelPendingDelete(filesDir, block.id)
                }
            }
            previousBlocks.forEach { block ->
                if (block is ExtraBlock.ImageBlock && block.id !in nextIds) {
                    app.omkar.lockedin.nativeui.ink.ImageOrphanCleanup.markPendingDelete(filesDir, block.id)
                }
            }
        }

        _whiteboardState.update {
            it.copy(
                personalStrokes = next.strokes,
                hasPersonalRedo = commandStack.canRedo()
            )
        }

        if (deck != null) {
            val idx = deck.safePageIndex
            if (idx in deck.pages.indices) {
                val prevFormulas = previousBlocks.filterIsInstance<ExtraBlock.FormulaBlock>()
                val nextFormulas = next.blocks.filterIsInstance<ExtraBlock.FormulaBlock>()
                val updatedPages = deck.pages.toMutableList()
                updatedPages[idx] = deck.pages[idx].copy(
                    strokes = next.strokes,
                    extraBlocks = next.blocks,
                    updatedAtMs = System.currentTimeMillis()
                )
                val updatedDeck = deck.copy(pages = updatedPages, updatedAtMs = System.currentTimeMillis())
                _state.update { it.copy(activeDeck = updatedDeck) }
                scheduleDeckWrite(updatedDeck)
                if (prevFormulas != nextFormulas) {
                    val changedFormula = (nextFormulas.filterNot { it in prevFormulas } +
                        prevFormulas.filterNot { it in nextFormulas }).firstOrNull()
                    app.omkar.lockedin.nativeui.ink.FormulaBlockChangeBus.notifyChanged(
                        blockId = changedFormula?.id,
                        strokeIds = changedFormula?.strokeIds.orEmpty()
                    )
                }
            }
        }
        persistPersonalWhiteboard()
    }

    private fun pushCommand(cmd: app.omkar.lockedin.nativeui.ink.NoteCommand) {
        commandStack.push(cmd)
        _whiteboardState.update { it.copy(hasPersonalRedo = commandStack.canRedo()) }
    }

    fun undoToLastSave(): Int {
        val undone = commandStack.undoToLastSave()
        if (undone.isEmpty()) return 0
        var state = currentCommandState()
        val prevBlocks = state.blocks
        undone.forEach { state = it.reverse(state) }
        applyCommandState(state, previousBlocks = prevBlocks)
        return undone.size
    }

    private fun mutatePageBlocks(
        pageId: String,
        recordUndo: Boolean = true,
        transform: (List<ExtraBlock>) -> List<ExtraBlock>
    ): NotePage? {
        val deck = _state.value.activeDeck ?: return null
        val idx = deck.pages.indexOfFirst { it.pageId == pageId }.takeIf { it >= 0 } ?: deck.safePageIndex
        if (idx !in deck.pages.indices) return null
        val page = deck.pages[idx]
        val nextBlocks = transform(page.extraBlocks)
        if (nextBlocks == page.extraBlocks) return page
        if (recordUndo) {
            val prevById = page.extraBlocks.associateBy { it.id }
            val nextById = nextBlocks.associateBy { it.id }
            val added = nextBlocks.filter { it.id !in prevById }
            val removed = page.extraBlocks.filter { it.id !in nextById }
            val updated = nextBlocks.firstOrNull { prevById[it.id]?.let { p -> p != it } == true }
            when {
                added.size == 1 && removed.isEmpty() && updated == null ->
                    pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.AddBlock(added.first()))
                removed.size == 1 && added.isEmpty() && updated == null ->
                    pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.DeleteBlock(removed.first()))
                updated != null && added.isEmpty() && removed.isEmpty() ->
                    pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.UpdateBlock(prevById.getValue(updated.id), updated))
                else ->
                    pushCommand(
                        app.omkar.lockedin.nativeui.ink.NoteCommand.RestoreSnapshotCommand(
                            oldState = app.omkar.lockedin.nativeui.ink.NoteCommandState(_whiteboardState.value.personalStrokes, page.extraBlocks),
                            newState = app.omkar.lockedin.nativeui.ink.NoteCommandState(_whiteboardState.value.personalStrokes, nextBlocks)
                        )
                    )
            }
        }
        val updatedPage = page.copy(extraBlocks = nextBlocks, updatedAtMs = System.currentTimeMillis())
        val updatedPages = deck.pages.toMutableList().also { it[idx] = updatedPage }
        val updatedDeck = deck.copy(pages = updatedPages, updatedAtMs = System.currentTimeMillis())
        commandStack.markSaved()
        _state.update { it.copy(activeDeck = updatedDeck) }
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(getApplication(), updatedDeck)
        }
        return updatedPage
    }

    fun addTextBlock(
        pageId: String,
        x: Float = 0.22f,
        y: Float = 0.30f,
        content: String = "",
        fontSizeSp: Float = 16f,
        colorHex: Long = 0xFFE5E7EBL,
        strokeIds: List<java.util.UUID> = emptyList()
    ): ExtraBlock.TextBlock {
        val block = ExtraBlock.TextBlock(
            x = x.coerceIn(0f, 0.85f),
            y = y.coerceIn(0f, 0.88f),
            width = 0.56f,
            height = 0.14f,
            content = content,
            fontSizeSp = fontSizeSp.coerceIn(12f, 32f),
            colorHex = colorHex,
            strokeIds = strokeIds
        )
        mutatePageBlocks(pageId) { it + block }
        return block
    }

    fun addImageBlock(
        pageId: String,
        x: Float = 0.22f,
        y: Float = 0.25f,
        uri: String,
        aspectRatio: Float = 1.5f,
        strokeIds: List<java.util.UUID> = emptyList()
    ): ExtraBlock.ImageBlock {
        val width = 0.50f
        val safeAspect = aspectRatio.coerceIn(0.25f, 4f)
        val height = (width / safeAspect).coerceIn(0.10f, 0.60f)
        val block = ExtraBlock.ImageBlock(
            x = x.coerceIn(0f, 0.85f),
            y = y.coerceIn(0f, 0.85f),
            width = width,
            height = height,
            uri = uri,
            aspectRatio = safeAspect,
            strokeIds = strokeIds
        )
        mutatePageBlocks(pageId) { it + block }
        return block
    }

    fun addFormulaBlock(
        pageId: String,
        x: Float = 0.22f,
        y: Float = 0.30f,
        latex: String,
        subject: String? = _state.value.activeDeck?.folderName,
        chapter: String? = _state.value.activeDeck?.title,
        isOnRevisionSheet: Boolean = false,
        strokeIds: List<java.util.UUID> = emptyList()
    ): ExtraBlock.FormulaBlock {
        val clean = latex.trim()
        val block = ExtraBlock.FormulaBlock(
            x = x.coerceIn(0f, 0.85f),
            y = y.coerceIn(0f, 0.88f),
            width = 0.56f,
            height = 0.12f,
            latex = clean,
            displayLatex = ExtraBlock.formatDisplayLatex(clean),
            createdAtMs = System.currentTimeMillis(),
            subject = subject?.takeIf { it.isNotBlank() },
            chapter = chapter?.takeIf { it.isNotBlank() },
            isOnRevisionSheet = isOnRevisionSheet,
            strokeIds = strokeIds
        )
        mutatePageBlocks(pageId) { it + block }
        app.omkar.lockedin.nativeui.ink.FormulaBlockChangeBus.notifyChanged(
            blockId = block.id,
            strokeIds = block.strokeIds
        )
        return block
    }

    fun addCrossLinkBlock(pageId: String, block: ExtraBlock): ExtraBlock {
        mutatePageBlocks(pageId) { it + block }
        return block
    }

    fun updateBlock(pageId: String, block: ExtraBlock, recordUndo: Boolean = true) {
        val prev = _state.value.activeDeck?.pages
            ?.firstOrNull { it.pageId == pageId }
            ?.extraBlocks
            ?.firstOrNull { it.id == block.id }
        val updated = mutatePageBlocks(pageId, recordUndo = recordUndo) { list ->
            list.map { existing -> if (existing.id == block.id) block else existing }
        }
        if (updated != null && (block is ExtraBlock.FormulaBlock || prev is ExtraBlock.FormulaBlock)) {
            val contentChanged = prev !is ExtraBlock.FormulaBlock ||
                block !is ExtraBlock.FormulaBlock ||
                prev.latex != block.latex ||
                prev.displayLatex != block.displayLatex ||
                prev.subject != block.subject ||
                prev.chapter != block.chapter
            if (contentChanged) {
                val formulaBlock = (block as? ExtraBlock.FormulaBlock) ?: (prev as? ExtraBlock.FormulaBlock)
                app.omkar.lockedin.nativeui.ink.FormulaBlockChangeBus.notifyChanged(
                    blockId = formulaBlock?.id,
                    strokeIds = formulaBlock?.strokeIds.orEmpty()
                )
            }
        }
    }

    fun deleteBlock(pageId: String, blockId: String) {
        val removed = _state.value.activeDeck?.pages
            ?.firstOrNull { it.pageId == pageId }
            ?.extraBlocks
            ?.firstOrNull { it.id == blockId }
        if (removed is ExtraBlock.ImageBlock) {
            app.omkar.lockedin.nativeui.ink.ImageOrphanCleanup.markPendingDelete(
                getApplication<Application>().filesDir,
                blockId
            )
        }
        mutatePageBlocks(pageId, recordUndo = true) { list ->
            list.filterNot { it.id == blockId }
        }
        if (removed is ExtraBlock.FormulaBlock) {
            app.omkar.lockedin.nativeui.ink.FormulaBlockChangeBus.notifyChanged(
                blockId = removed.id,
                strokeIds = removed.strokeIds
            )
        }
    }

    fun undoLastBlockChange(): Boolean {
        val cmd = commandStack.undo() ?: return false
        val prev = currentCommandState()
        applyCommandState(cmd.reverse(prev), previousBlocks = prev.blocks)
        return true
    }

    fun toggleZoomWindow() {
        _whiteboardState.update { it.copy(zoomWindowEnabled = !it.zoomWindowEnabled, zoomWindowMinimized = false) }
    }

    fun toggleZoomWindowMinimized() {
        _whiteboardState.update { it.copy(zoomWindowMinimized = !it.zoomWindowMinimized) }
    }

    fun setZoomDockScale(scale: Float) {
        _whiteboardState.update { it.copy(zoomDockScale = scale.coerceIn(1.5f, 4.0f)) }
    }

    fun toggleZoomAutoAdvance() {
        _whiteboardState.update { it.copy(zoomAutoAdvance = !it.zoomAutoAdvance) }
    }

    fun updateZoomViewfinder(vf: WhiteboardModel.ZoomViewfinder) {
        val isInfinite = _state.value.activeDeck?.isInfiniteCanvas == true
        _whiteboardState.update {
            it.copy(zoomViewfinder = WhiteboardModel.clampZoomViewfinder(vf, unrestricted = isInfinite))
        }
    }

    fun toggleRecallView() {
        _whiteboardState.update { it.copy(recallViewEnabled = !it.recallViewEnabled) }
    }

    fun togglePalmGuard() {
        _whiteboardState.update { it.copy(palmGuardEnabled = !it.palmGuardEnabled) }
    }

    fun cycleWhiteboardThickness() {
        _whiteboardState.update { state ->
            val next = when {
                state.strokeThickness < 3.5f -> 6f
                state.strokeThickness < 7.5f -> 10f
                else -> 3f
            }
            state.copy(strokeThickness = next)
        }
    }

    fun setWhiteboardZoomPan(zoomScale: Float, panOffsetX: Float, panOffsetY: Float) {
        val isInfinite = _state.value.activeDeck?.isInfiniteCanvas == true
        val minZ = if (isInfinite) 0.25f else 0.5f
        val maxZ = if (isInfinite) 5.0f else 4.0f
        _whiteboardState.update { state ->
            state.copy(
                zoomScale = zoomScale.coerceIn(minZ, maxZ),
                panOffsetX = panOffsetX,
                panOffsetY = panOffsetY
            )
        }
    }

    fun resetWhiteboardZoomPan() {
        _whiteboardState.update { it.copy(zoomScale = 1f, panOffsetX = 0f, panOffsetY = 0f) }
    }

    fun toggleWhiteboardFullscreen() {
        _whiteboardState.update { it.copy(isFullscreen = !it.isFullscreen, isCollapsed = false) }
    }

    fun toggleWhiteboardCollapsed() {
        _whiteboardState.update { it.copy(isCollapsed = !it.isCollapsed) }
    }

    fun setWhiteboardHeightDp(heightDp: Int) {
        _whiteboardState.update { it.copy(panelHeightDp = heightDp.coerceIn(150, 480)) }
    }

    fun commitWhiteboardStroke(points: List<NormalizedPoint>) {
        commitWhiteboardStrokeWithWidths(points, emptyList())
    }

    fun commitWhiteboardStrokeWithWidths(
        points: List<NormalizedPoint>,
        pointWidths: List<Float> = emptyList(),
        rawInkPoints: List<InkPoint> = emptyList()
    ) {
        commitWhiteboardStrokeReturning(points, pointWidths, rawInkPoints)
    }

    /**
     * Commits a stroke and returns the created [SharedStroke] (or null if ignored/empty)
     * so dwell shape conversion and $1 symbol replacement can target its exact ID.
     */
    fun commitWhiteboardStrokeReturning(
        points: List<NormalizedPoint>,
        pointWidths: List<Float> = emptyList(),
        rawInkPoints: List<InkPoint> = emptyList()
    ): SharedStroke? {
        val stroke = buildWhiteboardStroke(points, pointWidths, rawInkPoints) ?: return null
        applyCommittedStroke(stroke)
        return stroke
    }

    /**
     * v3.5.2 G2: Commits a $1 unistroke match atomically using the same 2-entry undo
     * contract as [commitSnappedStroke]: single state update, sync, and persist, where
     * Undo #1 restores the exact raw ink stroke (same ID) and Undo #2 removes it.
     */
    fun commitUnistrokeMatch(
        points: List<NormalizedPoint>,
        pointWidths: List<Float> = emptyList(),
        rawInkPoints: List<InkPoint> = emptyList(),
        match: app.omkar.lockedin.nativeui.ink.UnistrokeMatch,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        statusMessage: String
    ): Boolean {
        val rawStroke = buildWhiteboardStroke(points, pointWidths, rawInkPoints) ?: return false
        val symbolStroke = app.omkar.lockedin.nativeui.ink.UnistrokeRecognizer.toSharedStroke(
            original = rawStroke,
            match = match,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx
        ).copy(id = rawStroke.id)
        val wb = _whiteboardState.value
        if (wb.mode == WhiteboardMode.PERSONAL) {
            val (addRawCmd, convertCmd) = buildUnistrokeUndoCommands(
                existingStrokes = wb.personalStrokes,
                rawStroke = rawStroke,
                symbolStroke = symbolStroke
            )
            pushCommand(addRawCmd)
            pushCommand(convertCmd)
            _whiteboardState.update {
                it.copy(
                    personalStrokes = convertCmd.newStrokes,
                    personalRedoStack = emptyList(),
                    hasPersonalRedo = false
                )
            }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
            _state.update { it.copy(inkStatusMessage = statusMessage) }
        } else {
            applyCommittedStroke(symbolStroke)
            _state.update { it.copy(inkStatusMessage = statusMessage) }
        }
        return true
    }

    private fun buildWhiteboardStroke(
        points: List<NormalizedPoint>,
        pointWidths: List<Float>,
        rawInkPoints: List<InkPoint>
    ): SharedStroke? {
        if (points.isEmpty()) return null
        val wb = _whiteboardState.value
        if (wb.tool == WhiteboardTool.LASER || wb.tool == WhiteboardTool.LASSO) {
            if (wb.tool == WhiteboardTool.LASER) {
                val pt = points.last()
                emitLaserPointer(pt.x, pt.y)
            }
            return null
        }
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val isEraser = wb.tool == WhiteboardTool.ERASER
        val isHighlighter = wb.tool == WhiteboardTool.HIGHLIGHTER
        val smartRefine = _state.value.activeDeck?.smartInkRefinement
            ?: _state.value.notebookPreferences.smartInkRefinement
        val isInfiniteCanvas = _state.value.activeDeck?.isInfiniteCanvas == true
        val thickness = when {
            isEraser -> (wb.strokeThickness * 3.0f).coerceIn(10f, 56f)
            isHighlighter -> (wb.strokeThickness * 2.2f).coerceIn(6f, 48f)
            else -> wb.strokeThickness.coerceIn(1f, 24f)
        }
        val shape = when (wb.tool) {
            WhiteboardTool.LINE -> "line"
            WhiteboardTool.DASHED_LINE -> "dashed_line"
            WhiteboardTool.ARROW -> "arrow"
            WhiteboardTool.RECTANGLE -> "rectangle"
            WhiteboardTool.CIRCLE -> "circle"
            WhiteboardTool.TRIANGLE -> "triangle"
            WhiteboardTool.ELLIPSE -> "ellipse"
            WhiteboardTool.TEXT -> "text"
            WhiteboardTool.PHOTO -> "photo"
            WhiteboardTool.CLOZE -> "cloze"
            WhiteboardTool.TAPE -> "tape"
            else -> "freehand"
        }
        val effectiveWidths = if (shape == "freehand" && !isEraser && !isHighlighter && wb.penStyle != PenStyle.BALLPOINT) {
            pointWidths
        } else emptyList()
        return WhiteboardModel.newStroke(
            colorArgb = if (isEraser) 0xFF101722L else wb.selectedColorArgb,
            thickness = thickness,
            points = points,
            isEraser = isEraser,
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = shape,
            isDashed = wb.tool == WhiteboardTool.DASHED_LINE,
            alpha = if (isHighlighter) 0.35f else 1f,
            pointWidths = effectiveWidths,
            penStyle = wb.penStyle.id,
            smartInkRefinement = smartRefine,
            rawInkPoints = rawInkPoints.takeIf { it.isNotEmpty() },
            unrestricted = isInfiniteCanvas
        )
    }

    /**
     * v3.5.1 G1/G2: Atomically replaces a freehand stroke with a converted shape or symbol
     * in ONE undo step ([NoteCommand.BulkStrokeCommand]), preserving [originalStrokeId].
     */
    fun convertStrokeAtomically(
        originalStrokeId: String,
        converted: SharedStroke,
        statusMessage: String
    ): Boolean {
        val wb = _whiteboardState.value
        val currentList = wb.activeStrokes
        val existing = currentList.firstOrNull { it.id == originalStrokeId && it.shape == "freehand" }
            ?: return false
        val safeConverted = converted.copy(id = existing.id)
        val nextList = app.omkar.lockedin.nativeui.ink.DwellShapeConverter.replaceStrokeAtomically(
            strokes = currentList,
            originalId = originalStrokeId,
            replacement = safeConverted
        )
        if (nextList == currentList) return false
        if (wb.mode == WhiteboardMode.PERSONAL) {
            pushCommand(
                app.omkar.lockedin.nativeui.ink.NoteCommand.SnapShapeCommand(
                    oldStroke = existing,
                    newStroke = safeConverted,
                    originalPoints = existing.points,
                    originalRawPoints = existing.rawPoints
                )
            )
            _whiteboardState.update {
                it.copy(personalStrokes = nextList, personalRedoStack = emptyList(), hasPersonalRedo = false)
            }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
        } else {
            _whiteboardState.update { it.copy(sharedStrokes = nextList) }
        }
        _state.update { it.copy(inkStatusMessage = statusMessage) }
        return true
    }

    /**
     * v3.5.1 G3: Applies a pure-geometry ink gesture (`scratch`, `underline`, `strike-through`)
     * as ONE atomic undo step preserving all untouched stroke IDs and block bindings.
     */
    fun applyInkGesture(
        gesture: app.omkar.lockedin.nativeui.ink.InkGesture,
        colorArgb: Long,
        thickness: Float,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): Boolean {
        val wb = _whiteboardState.value
        if (wb.mode != WhiteboardMode.PERSONAL) return false
        val prevStrokes = wb.personalStrokes
        val prevBlocks = _state.value.activeDeck?.activePage?.extraBlocks ?: emptyList()
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val nextState = applyInkGestureToState(
            state = app.omkar.lockedin.nativeui.ink.NoteCommandState(prevStrokes, prevBlocks),
            gesture = gesture,
            colorArgb = colorArgb,
            thickness = thickness,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            authorUid = uid,
            epoch = wb.clearEpoch
        ) ?: return false

        val strokesChanged = nextState.strokes != prevStrokes
        val blocksChanged = nextState.blocks != prevBlocks
        if (!strokesChanged && !blocksChanged) return false

        val command = when {
            strokesChanged && blocksChanged ->
                app.omkar.lockedin.nativeui.ink.NoteCommand.RestoreSnapshotCommand(
                    oldState = app.omkar.lockedin.nativeui.ink.NoteCommandState(prevStrokes, prevBlocks),
                    newState = nextState
                )
            strokesChanged ->
                app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(prevStrokes, nextState.strokes)
            else ->
                app.omkar.lockedin.nativeui.ink.NoteCommand.RestoreSnapshotCommand(
                    oldState = app.omkar.lockedin.nativeui.ink.NoteCommandState(prevStrokes, prevBlocks),
                    newState = nextState
                )
        }
        pushCommand(command)
        applyCommandState(nextState, previousBlocks = prevBlocks)
        return true
    }

    /** v3.6.2 G1: Object-type & area eraser configuration (default erases all types). */
    private val _eraseMode = MutableStateFlow(app.omkar.lockedin.nativeui.ink.EraseMode.STROKE)
    val eraseMode: StateFlow<app.omkar.lockedin.nativeui.ink.EraseMode> = _eraseMode.asStateFlow()

    private val _eraseFilter = MutableStateFlow(app.omkar.lockedin.nativeui.ink.EraseObjectFilter.ALL)
    val eraseFilter: StateFlow<Set<app.omkar.lockedin.nativeui.ink.EraseObjectFilter>> = _eraseFilter.asStateFlow()

    fun setEraseMode(mode: app.omkar.lockedin.nativeui.ink.EraseMode) {
        _eraseMode.value = mode
        setEraserMode(
            if (mode == app.omkar.lockedin.nativeui.ink.EraseMode.AREA) EraserMode.PARTIAL_PIXEL
            else EraserMode.WHOLE_STROKE
        )
    }

    fun setEraseFilter(filter: Set<app.omkar.lockedin.nativeui.ink.EraseObjectFilter>) {
        _eraseFilter.value = filter
    }

    fun toggleEraseObjectFilter(target: app.omkar.lockedin.nativeui.ink.EraseObjectFilter) {
        _eraseFilter.update { current ->
            if (target in current) current - target else current + target
        }
    }

    fun beginEraseGesture() {
        val wb = _whiteboardState.value
        eraseGestureSnapshot = if (wb.mode == WhiteboardMode.PERSONAL) wb.personalStrokes else null
        eraseGestureChanged = false
    }

    fun eraseAtPoint(pt: NormalizedPoint, inkEraserMode: InkEraserMode? = null) {
        val wb = _whiteboardState.value
        val baseRadius = (0.014f + wb.strokeThickness * 0.0022f).coerceIn(0.016f, 0.068f)
        // The model divides hitRadius by zoomScale (radius / zoomScale) so the
        // physical eraser footprint stays constant at 0.25x and 5x zoom.
        val current = wb.activeStrokes
        val activeFilter = _eraseFilter.value
        val effectiveMode = when (inkEraserMode) {
            InkEraserMode.PIXEL -> EraserMode.PARTIAL_PIXEL
            InkEraserMode.STROKE -> EraserMode.WHOLE_STROKE
            null -> if (_eraseMode.value == app.omkar.lockedin.nativeui.ink.EraseMode.AREA) {
                EraserMode.PARTIAL_PIXEL
            } else {
                wb.eraserMode
            }
        }
        val updated = when (effectiveMode) {
            EraserMode.WHOLE_STROKE -> app.omkar.lockedin.nativeui.ink.StrokeEraserEngine.eraseWholeStrokesFiltered(
                strokes = current,
                point = pt,
                hitRadius = baseRadius,
                zoomScale = wb.zoomScale,
                filter = activeFilter
            )
            EraserMode.PARTIAL_PIXEL -> app.omkar.lockedin.nativeui.ink.StrokeEraserEngine.eraseAreaCircle(
                strokes = current,
                center = pt,
                radius = baseRadius,
                zoomScale = wb.zoomScale,
                filter = activeFilter
            )
        }
        if (updated === current || updated == current) return
        if (!eraseGestureChanged && wb.mode == WhiteboardMode.PERSONAL) {
            eraseGestureChanged = true
        }
        _whiteboardState.update { state ->
            if (state.mode == WhiteboardMode.SHARED) {
                state.copy(sharedStrokes = updated)
            } else {
                state.copy(personalStrokes = updated, personalRedoStack = emptyList())
            }
        }
    }

    /**
     * v3.6.2 G1: Area lasso erase recording EXACTLY ONE undo snapshot per complete gesture.
     */
    fun eraseAreaWithLasso(lassoPolygon: List<NormalizedPoint>): Boolean {
        val wb = _whiteboardState.value
        val before = wb.activeStrokes
        val after = app.omkar.lockedin.nativeui.ink.StrokeEraserEngine.eraseAreaLasso(
            strokes = before,
            lassoPolygon = lassoPolygon,
            filter = _eraseFilter.value
        )
        if (after === before || after == before) return false
        if (wb.mode == WhiteboardMode.PERSONAL) {
            pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(before, after))
            _whiteboardState.update { it.copy(personalStrokes = after, personalRedoStack = emptyList()) }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
        } else {
            _whiteboardState.update { it.copy(sharedStrokes = after) }
        }
        return true
    }

    /**
     * v3.6.2 G3: Drag-to-Insert-Room shifting strokes and ExtraBlocks below [anchorYNorm]
     * downward by [deltaYNorm], recording one undoable snapshot and preserving order.
     */
    fun insertRoomBelow(
        anchorYNorm: Float,
        deltaYNorm: Float
    ): Boolean {
        val wb = _whiteboardState.value
        if (wb.mode != WhiteboardMode.PERSONAL) return false
        val prevStrokes = wb.personalStrokes
        val prevBlocks = _state.value.activeDeck?.activePage?.extraBlocks ?: emptyList()
        val result = app.omkar.lockedin.nativeui.ink.InsertRoomEngine.shiftContentBelow(
            strokes = prevStrokes,
            blocks = prevBlocks,
            anchorYNorm = anchorYNorm,
            deltaYNorm = deltaYNorm
        )
        if (!result.changed) return false
        val nextState = app.omkar.lockedin.nativeui.ink.NoteCommandState(result.strokes, result.blocks)
        val cmd = if (result.shiftedBlockCount > 0) {
            app.omkar.lockedin.nativeui.ink.NoteCommand.RestoreSnapshotCommand(
                oldState = app.omkar.lockedin.nativeui.ink.NoteCommandState(prevStrokes, prevBlocks),
                newState = nextState
            )
        } else {
            app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(prevStrokes, result.strokes)
        }
        pushCommand(cmd)
        applyCommandState(nextState, previousBlocks = prevBlocks)
        return true
    }

    fun endEraseGesture() {
        if (eraseGestureChanged) {
            val before = eraseGestureSnapshot
            val after = _whiteboardState.value.personalStrokes
            if (before != null && before != after && _whiteboardState.value.mode == WhiteboardMode.PERSONAL) {
                pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(before, after))
            }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            if (_whiteboardState.value.mode == WhiteboardMode.PERSONAL) {
                persistPersonalWhiteboard()
            }
        }
        eraseGestureSnapshot = null
        eraseGestureChanged = false
        eraseGestureCommandPushed = false
    }

    fun commitTextNote(x: Float, y: Float, text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val stroke = WhiteboardModel.newStroke(
            colorArgb = wb.selectedColorArgb,
            thickness = wb.strokeThickness,
            points = listOf(NormalizedPoint(x.coerceIn(0.05f, 0.9f), y.coerceIn(0.08f, 0.92f))),
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = "text",
            text = clean
        )
        applyCommittedStroke(stroke)
    }

    fun commitPhotoAttachment(x: Float, y: Float, uriString: String) {
        if (uriString.isBlank()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val stroke = WhiteboardModel.newStroke(
            colorArgb = wb.selectedColorArgb,
            thickness = wb.strokeThickness,
            points = listOf(NormalizedPoint(x.coerceIn(0.1f, 0.85f), y.coerceIn(0.1f, 0.85f))),
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = "photo",
            imageUri = uriString
        )
        applyCommittedStroke(stroke)
    }

    fun commitCustomItem(
        shape: String,
        points: List<NormalizedPoint>,
        text: String = "",
        colorArgb: Long? = null,
        isDashed: Boolean = false
    ) {
        if (points.isEmpty()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val stroke = WhiteboardModel.newStroke(
            colorArgb = colorArgb ?: wb.selectedColorArgb,
            thickness = wb.strokeThickness,
            points = points,
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = shape,
            isDashed = isDashed,
            text = text
        )
        applyCommittedStroke(stroke)
    }

    fun commitMindMap(hubTitle: String, branches: List<String>) {
        val cleanHub = hubTitle.trim()
        val cleanBranches = branches.map { it.trim() }.filter { it.isNotBlank() }.take(8)
        if (cleanHub.isBlank()) return
        val centerX = 0.45f
        val centerY = 0.50f
        val radiusX = 0.28f
        val radiusY = 0.28f
        val count = cleanBranches.size.coerceAtLeast(1)
        cleanBranches.forEachIndexed { idx, branch ->
            val angle = (2.0 * Math.PI * idx / count) - Math.PI / 2.0
            val bx = (centerX + radiusX * kotlin.math.cos(angle).toFloat()).coerceIn(0.08f, 0.85f)
            val by = (centerY + radiusY * kotlin.math.sin(angle).toFloat()).coerceIn(0.12f, 0.88f)
            commitCustomItem(
                shape = "line",
                points = listOf(NormalizedPoint(centerX, centerY), NormalizedPoint(bx, by)),
                colorArgb = 0xFF6366F1L
            )
            commitCustomItem(
                shape = "mindmap_branch",
                points = listOf(NormalizedPoint(bx, by)),
                text = branch,
                colorArgb = 0xFF00F5D4L
            )
        }
        commitCustomItem(
            shape = "mindmap_hub",
            points = listOf(NormalizedPoint(centerX, centerY)),
            text = cleanHub,
            colorArgb = 0xFFFACC15L
        )
    }

    fun emitLaserPointer(x: Float, y: Float) {
        val color = _whiteboardState.value.selectedColorArgb
        val pulse = LaserPointerPulse(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f), colorArgb = color)
        sharedHooks.onLaserPulse(pulse)
        if (_whiteboardState.value.mode == WhiteboardMode.SHARED) {
            sharedHooks.onSharedLaser(pulse)
        }
    }

    private fun pushPersonalUndoSnapshot(strokes: List<SharedStroke>) {
        // Legacy bridge retained only for callers not yet migrated to typed commands.
        val current = _whiteboardState.value.personalStrokes
        if (strokes != current) {
            pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(strokes, current))
        }
    }

    /**
     * Commits a Hold-to-Snap stroke with two undo steps:
     * 1st Undo reverts the snapped shape back to the raw hand-drawn ink;
     * 2nd Undo removes the stroke completely.
     */
    fun commitSnappedStroke(
        rawPoints: List<NormalizedPoint>,
        rawWidths: List<Float>,
        snappedShape: String,
        snappedPoints: List<NormalizedPoint>
    ) {
        if (rawPoints.isEmpty() || snappedPoints.isEmpty()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication())
        val rawStroke = WhiteboardModel.newStroke(
            colorArgb = wb.selectedColorArgb,
            thickness = wb.strokeThickness,
            points = rawPoints,
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = "freehand",
            pointWidths = rawWidths
        )
        val snappedStroke = rawStroke.copy(
            shape = snappedShape,
            points = snappedPoints,
            pointWidths = emptyList()
        )
        if (wb.mode == WhiteboardMode.PERSONAL) {
            val withRaw = wb.personalStrokes + rawStroke
            val withSnapped = wb.personalStrokes + snappedStroke
            pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.AddStroke(rawStroke))
            pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(withRaw, withSnapped))
            _whiteboardState.update { it.copy(personalStrokes = withSnapped, personalRedoStack = emptyList(), hasPersonalRedo = false) }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
            _state.update { it.copy(inkStatusMessage = "Hold-snapped to $snappedShape") }
        } else {
            applyCommittedStroke(snappedStroke)
        }
    }

    private fun applyCommittedStroke(stroke: SharedStroke) {
        val wb = _whiteboardState.value
        val modeAtCommit = wb.mode
        if (modeAtCommit == WhiteboardMode.PERSONAL) {
            pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.AddStroke(stroke))
        }
        _whiteboardState.update { WhiteboardModel.addStroke(it, stroke, modeAtCommit) }
        if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
            syncActiveDeckFromPersonalBoard()
        }
        if (modeAtCommit == WhiteboardMode.PERSONAL) {
            val activeDeck = _state.value.activeDeck
            if (activeDeck != null) {
                livingSyllabusIndexer.onStrokeCommitted(
                    pageId = activeDeck.activePage.pageId,
                    notebookId = activeDeck.id,
                    pageStrokes = _whiteboardState.value.personalStrokes
                )
            }
            persistPersonalWhiteboard()
        } else {
            sharedHooks.onStrokeCommitted(stroke, wb.clearEpoch)
        }
    }

    fun updateWhiteboardStroke(updated: SharedStroke) {
        val wb = _whiteboardState.value
        val modeAtUpdate = wb.mode
        val next = WhiteboardModel.updateStrokeInState(wb, updated, modeAtUpdate)
        if (modeAtUpdate == WhiteboardMode.PERSONAL) {
            pushCommand(
                app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(
                    oldStrokes = wb.personalStrokes,
                    newStrokes = next.personalStrokes
                )
            )
        }
        _whiteboardState.update {
            if (modeAtUpdate == WhiteboardMode.PERSONAL) {
                next.copy(personalRedoStack = emptyList(), hasPersonalRedo = false)
            } else {
                next
            }
        }
        if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
            syncActiveDeckFromPersonalBoard()
        }
        if (modeAtUpdate == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        }
    }

    /**
     * Commits a lasso/rectangle group move, scale, or recolor as a single atomic undo/redo transaction.
     */
    fun updateWhiteboardStrokeGroup(updatedGroup: List<SharedStroke>) {
        if (updatedGroup.isEmpty()) return
        val wb = _whiteboardState.value
        val modeAtUpdate = wb.mode
        if (modeAtUpdate == WhiteboardMode.PERSONAL) {
            val nextStrokes = WhiteboardModel.replaceStrokesById(wb.personalStrokes, updatedGroup)
            pushCommand(
                app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(
                    oldStrokes = wb.personalStrokes,
                    newStrokes = nextStrokes
                )
            )
            _whiteboardState.update { it.copy(personalStrokes = nextStrokes, personalRedoStack = emptyList(), hasPersonalRedo = false) }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
        } else {
            val nextStrokes = WhiteboardModel.replaceStrokesById(wb.sharedStrokes, updatedGroup)
            _whiteboardState.update { it.copy(sharedStrokes = nextStrokes) }
        }
    }

    /**
     * v3.4.1.4 G4: Deletes a group of selected strokes as a single undoable command.
     */
    fun deleteWhiteboardStrokeGroup(strokeIds: Set<String>) {
        if (strokeIds.isEmpty()) return
        val wb = _whiteboardState.value
        if (wb.mode == WhiteboardMode.PERSONAL) {
            val nextStrokes = wb.personalStrokes.filterNot { it.id in strokeIds }
            if (nextStrokes.size == wb.personalStrokes.size) return
            pushCommand(
                app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(
                    oldStrokes = wb.personalStrokes,
                    newStrokes = nextStrokes
                )
            )
            _whiteboardState.update { it.copy(personalStrokes = nextStrokes, personalRedoStack = emptyList(), hasPersonalRedo = false) }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
        } else {
            val nextStrokes = wb.sharedStrokes.filterNot { it.id in strokeIds }
            _whiteboardState.update { it.copy(sharedStrokes = nextStrokes) }
        }
    }

    fun undoWhiteboardStroke() {
        val wb = _whiteboardState.value
        if (wb.mode == WhiteboardMode.PERSONAL && commandStack.canUndo()) {
            val cmd = commandStack.undo() ?: return
            val prev = currentCommandState()
            applyCommandState(cmd.reverse(prev), previousBlocks = prev.blocks)
            return
        }
        val uid = if (wb.mode == WhiteboardMode.SHARED) {
            PresenceAuth.getUid(getApplication()).ifBlank { null }
        } else null
        val (nextState, removed) = WhiteboardModel.undoLast(wb, uid, wb.mode)
        if (removed == null) return
        _whiteboardState.value = nextState
        if (_state.value.isNotebookOpen) {
            syncActiveDeckFromPersonalBoard()
        }
        if (wb.mode == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            sharedHooks.onStrokeUndone(removed)
        }
    }

    fun redoWhiteboardStroke() {
        val wb = _whiteboardState.value
        if (wb.mode == WhiteboardMode.PERSONAL && commandStack.canRedo()) {
            val cmd = commandStack.redo() ?: return
            val prev = currentCommandState()
            applyCommandState(cmd.apply(prev), previousBlocks = prev.blocks)
            return
        }
        val (nextState, restored) = WhiteboardModel.redoLast(wb, wb.mode)
        if (restored == null) return
        _whiteboardState.value = nextState
        if (_state.value.isNotebookOpen) {
            syncActiveDeckFromPersonalBoard()
        }
        if (wb.mode == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            sharedHooks.onStrokeRestored(restored, wb.clearEpoch)
        }
    }

    fun clearActiveWhiteboard() {
        val wb = _whiteboardState.value
        val mode = wb.mode
        if (mode == WhiteboardMode.PERSONAL) {
            if (wb.personalStrokes.isNotEmpty()) {
                pushCommand(
                    app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(
                        oldStrokes = wb.personalStrokes,
                        newStrokes = emptyList()
                    )
                )
            }
            _whiteboardState.update { it.copy(hasPersonalRedo = false) }
        }
        val nextState = WhiteboardModel.clearActive(wb, mode).let { cleared ->
            if (mode == WhiteboardMode.PERSONAL) {
                cleared.copy(personalRedoStack = emptyList(), hasPersonalRedo = false)
            } else {
                cleared
            }
        }
        _whiteboardState.value = nextState
        if (_state.value.isNotebookOpen) {
            syncActiveDeckFromPersonalBoard()
        }
        if (mode == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            sharedHooks.onWhiteboardCleared(wb.clearEpoch, nextState.clearEpoch)
        }
    }

    // ---- Native Notes & Pro Whiteboard Studio (Subject Folders, Multi-Page Decks, ML Kit) ----
    /**
     * v3.4.1.4 G1: Closes the crash-window gap if the process died after deleting an ImageBlock
     * and before onDispose ran. Only removes orphaned files whose blockId is absent from loaded decks.
     */
    internal fun sweepPendingDeletes(liveBlockIds: Set<String>): Int =
        app.omkar.lockedin.nativeui.ink.ImageOrphanCleanup.sweepPendingDeletes(
            getApplication<Application>().filesDir,
            liveBlockIds
        )

    private fun loadNotebooksState() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            // v3.6.16 G4.1: seed one starter sample note on fresh install before loading folders.
            NotesStorage.seedStarterNoteIfFirstLaunch(ctx)
            val folders = NotesStorage.loadFolders(ctx)
            val prefs = NotesStorage.loadNotebookPreferences(ctx)
            val folder = _state.value.selectedFolder.takeIf { it in folders } ?: folders.firstOrNull() ?: "Physics"
            val decks = NotesStorage.loadDecksForFolder(ctx, folder)
            val trashed = NotesStorage.loadTrashedDecksForFolder(ctx, folder)
            val deck = decks.firstOrNull()?.let { NotesStorage.hydrateDeckPage(it, it.safePageIndex) }
            val liveImageIds = buildSet {
                decks.forEach { d -> d.pages.forEach { p -> p.extraBlocks.forEach { if (it is ExtraBlock.ImageBlock) add(it.id) } } }
                deck?.pages?.forEach { p -> p.extraBlocks.forEach { if (it is ExtraBlock.ImageBlock) add(it.id) } }
            }
            sweepPendingDeletes(liveImageIds)
            _state.update {
                it.copy(
                    folders = folders,
                    notebookPreferences = prefs,
                    selectedFolder = folder,
                    decks = decks,
                    trashedDecks = trashed,
                    activeDeck = deck
                )
            }
            _whiteboardState.update {
                it.copy(
                    gridMode = deck?.defaultGridMode ?: prefs.defaultGridMode,
                    paperBackgroundArgb = deck?.paperBackgroundArgb ?: prefs.defaultPaperBackgroundArgb,
                    strokeThickness = prefs.defaultStrokeThickness.coerceIn(1f, 24f),
                    palmGuardEnabled = prefs.defaultPalmGuard,
                    customColorSwatches = prefs.customColorSwatches
                )
            }
            // v3.6.6 G1 / v3.6.19 G2: Defer non-critical folder roll-ups & background FTS5 index
            // behind a 250 ms cold-start idle gate so initial deck render never blocks on SQLite writes.
            viewModelScope.launch(Dispatchers.IO) {
                kotlinx.coroutines.delay(app.omkar.lockedin.nativeui.ui.theme.PerformanceMode.COLD_START_IDLE_GATE_MS)
                val summaries = NotesStorage.loadFolderSummaries(ctx)
                _state.update { it.copy(folderSummaries = summaries) }
                launchLazyFts5Index(ctx)
            }
        }
    }

    fun setNotebookSettingsOpen(open: Boolean) {
        _state.update { it.copy(isNotebookSettingsOpen = open) }
    }

    fun openNotebookSettings() = setNotebookSettingsOpen(true)

    fun closeNotebookSettings() = setNotebookSettingsOpen(false)

    fun toggleNotebookSettings() {
        _state.update { it.copy(isNotebookSettingsOpen = !it.isNotebookSettingsOpen) }
    }

    fun setOcrExtractedText(text: String) {
        _state.update { it.copy(ocrExtractedText = text.ifBlank { null }) }
    }

    fun clearOcrExtractedText() {
        _state.update { it.copy(ocrExtractedText = null) }
    }

    fun clearInkStatusMessage() {
        _state.update { it.copy(inkStatusMessage = null) }
    }

    fun ensureNotebookLoaded() {
        if (_state.value.activeDeck == null || _state.value.folderSummaries.isEmpty()) {
            loadNotebooksState()
        }
        val deck = _state.value.activeDeck ?: return
        _whiteboardState.update {
            it.copy(
                mode = WhiteboardMode.PERSONAL,
                personalStrokes = deck.activePage.strokes,
                personalRedoStack = deck.activePage.redoStack
            )
        }
    }

    fun openFolderInShelf(folder: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val decks = NotesStorage.loadDecksForFolder(ctx, folder)
            val trashed = NotesStorage.loadTrashedDecksForFolder(ctx, folder)
            val summaries = NotesStorage.loadFolderSummaries(ctx)
            val deck = decks.firstOrNull()?.let { NotesStorage.hydrateDeckPage(it, it.safePageIndex) }
            _state.update {
                it.copy(
                    selectedFolder = folder,
                    decks = decks,
                    trashedDecks = trashed,
                    activeDeck = deck,
                    folderSummaries = summaries,
                    notesShelfLevel = NotesShelfLevel.NOTEBOOKS
                )
            }
            // v3.4.1.6 G1 / v3.6.19 G2: lazily index metadata/extraBlocks/OCR off-main without blocking shelf switch.
            launchLazyFts5Index(ctx)
        }
    }

    /**
     * v3.6.19 G2: Runs initial/lazy FTS5 indexing strictly on Dispatchers.IO and surfaces
     * `isSearchIndexing = true` only if the background build takes longer than 500ms.
     */
    private fun launchLazyFts5Index(ctx: Application) {
        viewModelScope.launch(Dispatchers.IO) {
            val indicatorJob = viewModelScope.launch(Dispatchers.Default) {
                delay(500L)
                _state.update { it.copy(isSearchIndexing = true) }
            }
            try {
                searchFts5Store.ensureAllFoldersIndexedLazy(
                    deckLoader = { NotesStorage.loadAllExistingDecks(ctx, hydrateAllPages = false) }
                )
            } finally {
                indicatorJob.cancel()
                _state.update { it.copy(isSearchIndexing = false) }
            }
        }
    }

    private val _pendingSelectedBlockId = MutableStateFlow<String?>(null)
    val pendingSelectedBlockId: StateFlow<String?> = _pendingSelectedBlockId.asStateFlow()
    private var deckJumpJob: Job? = null
    private val deckJumpToken = java.util.concurrent.atomic.AtomicLong(0L)

    fun consumePendingSelectedBlockId(): String? {
        val id = _pendingSelectedBlockId.value
        _pendingSelectedBlockId.value = null
        return id
    }

    /** v3.4.1.5 G6 / v3.6.16 G2.1: Opens the source note deck at [pageIndex] and selects [blockId]. */
    fun openDeckAtBlock(deckId: String, pageIndex: Int, blockId: String) {
        openNotebookDeckAtPage(deckId = deckId, pageIndex = pageIndex, blockId = blockId)
    }

    /**
     * v3.6.16 G2.1: Atomically loads the target deck (even across folders), hydrates the exact
     * target page, guards against rapid superseded jumps via monotonic token, and settles
     * `_state` + `_whiteboardState` together so `jumpToNotePage` never targets the old deck.
     */
    fun openNotebookDeckAtPage(deckId: String, pageIndex: Int, blockId: String? = null) {
        val ctx = getApplication<Application>()
        val token = deckJumpToken.incrementAndGet()
        deckJumpJob?.cancel()
        val currentState = _state.value
        val activeDeck = currentState.activeDeck
        val knownDeck = activeDeck?.takeIf { it.id == deckId }
            ?: currentState.decks.firstOrNull { it.id == deckId }
        val targetPageHint = knownDeck?.pages?.getOrNull(
            DeckJumpCoordinator.resolveSafePageIndex(pageIndex, knownDeck.pages.size)
        )
        val resolution = DeckJumpCoordinator.resolveJump(
            activeDeckId = activeDeck?.id,
            activePageIndex = activeDeck?.safePageIndex ?: -1,
            targetDeckId = deckId,
            targetPageIndex = pageIndex,
            targetPageCount = knownDeck?.pages?.size ?: 0,
            isTargetPageHydrated = targetPageHint?.isHydrated == true
        )

        if (activeDeck != null && activeDeck.id != deckId) {
            flushPendingNotebookWrites()
        }

        if (!resolution.requiresAsyncLoad && knownDeck != null && activeDeck?.id == deckId) {
            if (!blockId.isNullOrBlank()) _pendingSelectedBlockId.value = blockId
            switchToDeckPage(knownDeck, resolution.safePageIndex)
            _state.update { it.copy(notesShelfLevel = NotesShelfLevel.CANVAS, isDeckSwitching = false, switchingDeckTitle = null) }
            return
        }

        _state.update {
            it.copy(
                isDeckSwitching = true,
                switchingDeckTitle = knownDeck?.let { d -> if (d.isLocked) "Locked note" else d.title }
            )
        }
        deckJumpJob = viewModelScope.launch(Dispatchers.IO) {
            val located = knownDeck
                ?: NotesStorage.loadAllExistingDecks(ctx, hydrateAllPages = false).firstOrNull { it.id == deckId }
            if (!DeckJumpCoordinator.isLatestToken(token, deckJumpToken.get())) return@launch
            if (located == null) {
                _state.update {
                    it.copy(
                        isDeckSwitching = false,
                        switchingDeckTitle = null,
                        inkStatusMessage = "Could not open that note — it may have been moved or deleted."
                    )
                }
                return@launch
            }
            val safeIdx = DeckJumpCoordinator.resolveSafePageIndex(pageIndex, located.pages.size)
            val hydrated = NotesStorage.hydrateDeckPage(located.copy(currentPageIndex = safeIdx), safeIdx)
            val folderDecks = if (hydrated.folderName != _state.value.selectedFolder) {
                NotesStorage.loadDecksForFolder(ctx, hydrated.folderName)
            } else {
                _state.value.decks
            }
            val folderTrashed = if (hydrated.folderName != _state.value.selectedFolder) {
                NotesStorage.loadTrashedDecksForFolder(ctx, hydrated.folderName)
            } else {
                _state.value.trashedDecks
            }
            if (!DeckJumpCoordinator.isLatestToken(token, deckJumpToken.get())) return@launch
            if (!blockId.isNullOrBlank()) _pendingSelectedBlockId.value = blockId
            commandStack.clear()
            _state.update {
                it.copy(
                    selectedFolder = hydrated.folderName,
                    decks = folderDecks,
                    trashedDecks = folderTrashed,
                    activeDeck = hydrated,
                    notesShelfLevel = NotesShelfLevel.CANVAS,
                    isDeckSwitching = false,
                    switchingDeckTitle = null,
                    inkStatusMessage = null
                )
            }
            _whiteboardState.update {
                it.copy(
                    mode = WhiteboardMode.PERSONAL,
                    personalStrokes = hydrated.activePage.strokes,
                    personalRedoStack = hydrated.activePage.redoStack,
                    hasPersonalRedo = false,
                    gridMode = hydrated.defaultGridMode,
                    paperBackgroundArgb = hydrated.paperBackgroundArgb,
                    zoomScale = 1f,
                    panOffsetX = 0f,
                    panOffsetY = 0f
                )
            }
        }
    }

    fun openNotebookDeck(deck: NoteDeck) {
        deckJumpToken.incrementAndGet()
        deckJumpJob?.cancel()
        deckJumpJob = null
        commandStack.clear()
        val applyOpenedDeck: (NoteDeck) -> Unit = { hydrated ->
            val ctx = getApplication<Application>()
            val active = hydrated.activePage
            val isNewUntouched = hydrated.pages.size == 1 &&
                active.strokes.isEmpty() &&
                active.extraBlocks.isEmpty() &&
                active.updatedAtMs == 0L
            val finalDeck = if (app.omkar.lockedin.nativeui.ink.PredictivePaperLogic.shouldApplyDefaultTemplate(active.template, isNewUntouched)) {
                val stage = app.omkar.lockedin.nativeui.ink.PredictivePaperLogic.resolveChapterStage(ctx, hydrated.folderName, hydrated.title)
                val predicted = app.omkar.lockedin.nativeui.ink.PredictivePaperLogic.resolveDefaultTemplate(hydrated.folderName, stage)
                if (predicted != app.omkar.lockedin.nativeui.ink.PageTemplate.BLANK) {
                    val updatedPage = active.copy(template = predicted.name, updatedAtMs = System.currentTimeMillis())
                    val updatedDeck = hydrated.copy(pages = listOf(updatedPage), updatedAtMs = System.currentTimeMillis())
                    viewModelScope.launch(Dispatchers.IO) {
                        NotesStorage.saveDeck(ctx, updatedDeck)
                    }
                    updatedDeck
                } else hydrated
            } else hydrated
            _state.update {
                it.copy(
                    selectedFolder = finalDeck.folderName,
                    activeDeck = finalDeck,
                    notesShelfLevel = NotesShelfLevel.CANVAS,
                    isDeckSwitching = false,
                    switchingDeckTitle = null,
                    inkStatusMessage = null
                )
            }
            _whiteboardState.update {
                it.copy(
                    mode = WhiteboardMode.PERSONAL,
                    personalStrokes = finalDeck.activePage.strokes,
                    personalRedoStack = finalDeck.activePage.redoStack,
                    hasPersonalRedo = false,
                    gridMode = finalDeck.defaultGridMode,
                    paperBackgroundArgb = finalDeck.paperBackgroundArgb,
                    zoomScale = 1f,
                    panOffsetX = 0f,
                    panOffsetY = 0f
                )
            }
        }
        if (deck.activePage.isHydrated) {
            applyOpenedDeck(deck)
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                val hydrated = NotesStorage.hydrateDeckPage(deck, deck.safePageIndex)
                applyOpenedDeck(hydrated)
            }
        }
    }

    fun navigateBackInShelf() {
        val current = _state.value.notesShelfLevel
        if (current == NotesShelfLevel.CANVAS) {
            _state.value.activeDeck?.let { activeDeck ->
                livingSyllabusIndexer.onNotebookClose(
                    pageId = activeDeck.activePage.pageId,
                    notebookId = activeDeck.id,
                    pageStrokes = _whiteboardState.value.personalStrokes
                )
            }
            syncActiveDeckFromPersonalBoard()
            val ctx = getApplication<Application>()
            val folder = _state.value.selectedFolder
            viewModelScope.launch(Dispatchers.IO) {
                val decks = NotesStorage.loadDecksForFolder(ctx, folder)
                val summaries = NotesStorage.loadFolderSummaries(ctx)
                _state.update {
                    it.copy(
                        decks = decks,
                        folderSummaries = summaries,
                        notesShelfLevel = NotesShelfLevel.NOTEBOOKS,
                        inkStatusMessage = null
                    )
                }
            }
        } else if (current == NotesShelfLevel.NOTEBOOKS) {
            val ctx = getApplication<Application>()
            viewModelScope.launch(Dispatchers.IO) {
                val summaries = NotesStorage.loadFolderSummaries(ctx)
                _state.update {
                    it.copy(
                        folderSummaries = summaries,
                        notesShelfLevel = NotesShelfLevel.FOLDERS,
                        inkStatusMessage = null
                    )
                }
            }
        }
    }

    fun createCustomNotebook(
        folderName: String,
        title: String,
        coverAccentArgb: Long,
        canvasFormat: NotebookCanvasFormat,
        gridMode: WhiteboardGridMode,
        smartInkRefinement: Boolean
    ) {
        createCustomNotebook(
            folderName = folderName,
            title = title,
            coverAccentArgb = coverAccentArgb,
            canvasFormat = canvasFormat,
            gridMode = gridMode,
            paperBackgroundArgb = _state.value.notebookPreferences.defaultPaperBackgroundArgb,
            smartInkRefinement = smartInkRefinement
        )
    }

    fun createCustomNotebook(
        folderName: String,
        title: String,
        coverAccentArgb: Long,
        canvasFormat: NotebookCanvasFormat,
        gridMode: WhiteboardGridMode,
        paperBackgroundArgb: Long,
        smartInkRefinement: Boolean
    ) {
        val ctx = getApplication<Application>()
        val createdRaw = NotesStorage.createDeck(
            context = ctx,
            folderName = folderName,
            title = title,
            coverAccentArgb = coverAccentArgb,
            canvasFormat = canvasFormat,
            defaultGridMode = gridMode,
            paperBackgroundArgb = paperBackgroundArgb,
            smartInkRefinement = smartInkRefinement
        )
        // v3.4.1.5 G4: Auto-Cornell (if Lectures Done) > subject-predicted template on new notes.
        val chapterStage = app.omkar.lockedin.nativeui.ink.PredictivePaperLogic.resolveChapterStage(ctx, folderName, title)
        val predictedTemplate = app.omkar.lockedin.nativeui.ink.PredictivePaperLogic.resolveDefaultTemplate(folderName, chapterStage)
        val created = if (app.omkar.lockedin.nativeui.ink.PredictivePaperLogic.shouldApplyDefaultTemplate(createdRaw.activePage.template, true) &&
            predictedTemplate != app.omkar.lockedin.nativeui.ink.PageTemplate.BLANK
        ) {
            val firstPage = createdRaw.activePage.copy(template = predictedTemplate.name, updatedAtMs = System.currentTimeMillis())
            createdRaw.copy(pages = listOf(firstPage) + createdRaw.pages.drop(1)).also {
                NotesStorage.saveDeck(ctx, it)
            }
        } else {
            createdRaw
        }
        val decks = NotesStorage.loadDecksForFolder(ctx, folderName)
        val summaries = NotesStorage.loadFolderSummaries(ctx)
        _state.update {
            it.copy(
                selectedFolder = folderName,
                decks = decks,
                folderSummaries = summaries
            )
        }
        openNotebookDeck(created)
    }

    fun updateNotebookPreferences(prefs: NotebookUserPreferences) {
        val ctx = getApplication<Application>()
        NotesStorage.saveNotebookPreferences(ctx, prefs)
        _state.update { it.copy(notebookPreferences = prefs) }
        _whiteboardState.update {
            it.copy(
                gridMode = prefs.defaultGridMode,
                paperBackgroundArgb = if (it.paperBackgroundArgb == 0L) prefs.defaultPaperBackgroundArgb else it.paperBackgroundArgb,
                strokeThickness = prefs.defaultStrokeThickness.coerceIn(1f, 24f),
                palmGuardEnabled = prefs.defaultPalmGuard,
                customColorSwatches = prefs.customColorSwatches
            )
        }
    }

    // ---- R2 Step 2: library actions (multi-select targets, trash, favourites, reorder) ----

    fun setLibrarySortMode(mode: LibrarySortMode) {
        _state.update { it.copy(librarySortMode = mode) }
    }

    private fun refreshFolderLibrary(folder: String = _state.value.selectedFolder) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val decks = NotesStorage.loadDecksForFolder(ctx, folder)
            val trashed = NotesStorage.loadTrashedDecksForFolder(ctx, folder)
            _state.update { st ->
                val active = st.activeDeck?.takeIf { a -> decks.any { it.id == a.id } }
                    ?: decks.firstOrNull()?.let { NotesStorage.hydrateDeckPage(it, it.safePageIndex) }
                st.copy(decks = decks, trashedDecks = trashed, activeDeck = active)
            }
        }
    }

    fun trashDecks(ids: Set<String>) {
        if (ids.isEmpty()) return
        val ctx = getApplication<Application>()
        val now = System.currentTimeMillis()
        val targets = _state.value.decks.filter { it.id in ids }
        val wasActiveOpen = _state.value.activeDeck?.id in ids
        viewModelScope.launch(Dispatchers.IO) {
            targets.forEach { deck ->
                val trashedDeck = deck.copy(isTrashed = true, trashedAtMs = now)
                NotesStorage.saveDeck(ctx, trashedDeck)
                searchFts5Store.removeDeck(deck.id)
            }
            val folder = _state.value.selectedFolder
            val decks = NotesStorage.loadDecksForFolder(ctx, folder)
            val trashed = NotesStorage.loadTrashedDecksForFolder(ctx, folder)
            _state.update { st ->
                val active = st.activeDeck?.takeIf { a -> decks.any { it.id == a.id } }
                    ?: decks.firstOrNull()?.let { NotesStorage.hydrateDeckPage(it, it.safePageIndex) }
                st.copy(
                    decks = decks, trashedDecks = trashed, activeDeck = active,
                    inkStatusMessage = "Moved ${targets.size} to Trash (30-day restore)"
                )
            }
            if (wasActiveOpen) {
                val active = _state.value.activeDeck
                _whiteboardState.update { wb ->
                    if (active != null) {
                        wb.copy(
                            mode = WhiteboardMode.PERSONAL,
                            personalStrokes = active.activePage.strokes,
                            personalRedoStack = active.activePage.redoStack
                        )
                    } else {
                        wb.copy(personalStrokes = emptyList(), personalRedoStack = emptyList())
                    }
                }
            }
        }
    }

    fun restoreDecks(ids: Set<String>) {
        if (ids.isEmpty()) return
        val ctx = getApplication<Application>()
        val targets = _state.value.trashedDecks.filter { it.id in ids }
        viewModelScope.launch(Dispatchers.IO) {
            targets.forEach { deck ->
                val restoredDeck = deck.copy(isTrashed = false, trashedAtMs = 0L)
                NotesStorage.saveDeck(ctx, restoredDeck)
                searchFts5Store.upsertDeck(restoredDeck)
            }
            refreshFolderLibrary()
            _state.update { it.copy(inkStatusMessage = "Restored ${targets.size} notebook(s)") }
        }
    }

    fun deleteDecksForever(ids: Set<String>) {
        if (ids.isEmpty()) return
        val ctx = getApplication<Application>()
        val targets = (_state.value.trashedDecks + _state.value.decks).filter { it.id in ids }
        viewModelScope.launch(Dispatchers.IO) {
            targets.forEach { deck ->
                NotesStorage.deleteDeck(ctx, deck)
                searchFts5Store.removeDeck(deck.id)
            }
            refreshFolderLibrary()
            _state.update { it.copy(inkStatusMessage = "Deleted ${targets.size} notebook(s) forever") }
        }
    }

    /** v3.6.5 G4: Moves a deck into a closure-table folder node and reindexes search. */
    fun moveDeckToFolderNode(deckId: String, folderNodeId: String) {
        val ctx = getApplication<Application>()
        val target = (_state.value.decks + _state.value.trashedDecks).firstOrNull { it.id == deckId } ?: return
        val updated = target.copy(folderNodeId = folderNodeId.trim(), updatedAtMs = System.currentTimeMillis())
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(ctx, updated)
            searchFts5Store.upsertDeck(updated)
            refreshFolderLibrary()
        }
    }

    /** v3.6.5 G1: Persists auto-lock timeout preference for locked notes. */
    fun setNoteAutoLockTimeout(timeout: app.omkar.lockedin.nativeui.security.AutoLockTimeout) {
        wbPrefs.edit { putString("note_auto_lock_timeout", timeout.id) }
    }

    fun getNoteAutoLockTimeout(): app.omkar.lockedin.nativeui.security.AutoLockTimeout =
        app.omkar.lockedin.nativeui.security.AutoLockTimeout.fromId(wbPrefs.getString("note_auto_lock_timeout", null))

    /** v3.6.3 G1: Explicit Empty Trash action requiring two-step confirmation flag. */
    fun emptyTrash(confirmed: Boolean): Boolean {
        if (!confirmed) return false
        val trashedIds = _state.value.trashedDecks.map { it.id }.toSet()
        if (trashedIds.isEmpty()) return false
        deleteDecksForever(trashedIds)
        return true
    }

    /** v3.6.3 G1: Updates unlimited multi-tag list on a deck and reindexes search. */
    fun updateDeckTags(deckId: String, tags: List<String>) {
        val ctx = getApplication<Application>()
        val target = (_state.value.decks + _state.value.trashedDecks).firstOrNull { it.id == deckId } ?: return
        val normalized = TagFilterLogic.normalizeTags(tags)
        val updated = target.copy(tags = normalized, updatedAtMs = System.currentTimeMillis())
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(ctx, updated)
            searchFts5Store.upsertDeck(updated)
            refreshFolderLibrary()
        }
    }

    /** v3.6.3 G3 + v3.6.12 G3 + v3.6.19 G2: Locks/unlocks a deck, evicts cached thumbnails, and immediately strips/reindexes FTS5 pre-match. */
    fun setDeckLocked(deckId: String, locked: Boolean) {
        val ctx = getApplication<Application>()
        val target = (_state.value.decks + _state.value.trashedDecks).firstOrNull { it.id == deckId } ?: return
        val updated = target.copy(isLocked = locked, updatedAtMs = System.currentTimeMillis())
        if (locked) {
            DeckCoverCache.evictDeck(deckId)
        }
        _state.update { st ->
            st.copy(
                activeDeck = if (st.activeDeck?.id == deckId) updated else st.activeDeck,
                decks = st.decks.map { if (it.id == deckId) updated else it }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (locked) {
                // Strip plaintext from FTS5 immediately on lock before disk persistence.
                searchFts5Store.upsertDeck(updated)
            }
            // Deduplicate: NotesStorage.saveDeck invokes onDeckSavedForSearch; skip that redundant write.
            fts5SkipNextSaveIds.add(deckId)
            try {
                NotesStorage.saveDeck(ctx, updated)
            } finally {
                fts5SkipNextSaveIds.remove(deckId)
            }
            if (!locked) {
                searchFts5Store.upsertDeck(updated)
            }
            refreshFolderLibrary()
        }
    }

    /** v3.6.3 G2: Sets offline cover template / image URI per notebook. */
    fun setDeckCover(deckId: String, template: CoverTemplate, imageUri: String = "") {
        val ctx = getApplication<Application>()
        val target = (_state.value.decks + _state.value.trashedDecks).firstOrNull { it.id == deckId } ?: return
        val updated = target.copy(
            coverTemplate = template.id,
            coverImageUri = imageUri.trim(),
            updatedAtMs = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(ctx, updated)
            refreshFolderLibrary()
        }
    }

    fun toggleFavourite(deckId: String) {
        val ctx = getApplication<Application>()
        val target = (_state.value.decks + _state.value.trashedDecks).firstOrNull { it.id == deckId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(ctx, target.copy(isFavourite = !target.isFavourite))
            refreshFolderLibrary()
        }
    }

    fun reorderDecks(orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        syncActiveDeckFromPersonalBoard()
        val ctx = getApplication<Application>()
        val byId = _state.value.decks.associateBy { it.id }
        viewModelScope.launch(Dispatchers.IO) {
            orderedIds.forEachIndexed { index, id ->
                val deck = byId[id] ?: return@forEachIndexed
                if (deck.librarySortOrder != index + 1) {
                    NotesStorage.saveDeck(ctx, deck.copy(librarySortOrder = index + 1))
                }
            }
            _state.update { it.copy(librarySortMode = LibrarySortMode.CUSTOM) }
            refreshFolderLibrary()
        }
    }


    fun setPinnedFormula(formulaText: String?) {
        _state.update { it.copy(pinnedFormulaText = formulaText?.trim()?.takeIf(String::isNotBlank)) }
    }

    /** v3.5.4 G1 + v3.6.19 G2: Rename the currently active notebook deck in place and reindex FTS5 off-main. */
    fun renameActiveDeck(newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        val deck = _state.value.activeDeck ?: return
        val ctx = getApplication<Application>()
        val updated = deck.copy(title = clean, updatedAtMs = System.currentTimeMillis())
        _state.update { st ->
            st.copy(
                activeDeck = updated,
                decks = st.decks.map { if (it.id == updated.id) updated else it }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(ctx, updated)
            searchFts5Store.upsertDeck(updated)
        }
    }

    /** v3.5.4 G2: Duplicate selected strokes slightly offset as one undoable command. */
    fun duplicateWhiteboardStrokeGroup(strokeIds: Set<String>): Set<String> {
        if (strokeIds.isEmpty()) return emptySet()
        val wb = _whiteboardState.value
        val targets = wb.personalStrokes.filter { it.id in strokeIds }
        if (targets.isEmpty()) return emptySet()
        val clones = targets.map { src ->
            src.copy(
                id = java.util.UUID.randomUUID().toString(),
                points = src.points.map { pt -> pt.copy(x = (pt.x + 0.025f).coerceIn(0f, 1f), y = (pt.y + 0.025f).coerceIn(0f, 1f)) },
                rawPoints = src.rawPoints.map { pt -> pt.copy(x = (pt.x + 0.025f).coerceIn(0f, 1f), y = (pt.y + 0.025f).coerceIn(0f, 1f)) }
            )
        }
        val nextList = wb.personalStrokes + clones
        if (wb.mode == WhiteboardMode.PERSONAL) {
            pushCommand(
                app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(
                    oldStrokes = wb.personalStrokes,
                    newStrokes = nextList
                )
            )
            _whiteboardState.update {
                it.copy(personalStrokes = nextList, personalRedoStack = emptyList(), hasPersonalRedo = false)
            }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
        }
        return clones.map { it.id }.toSet()
    }

    /** v3.5.4 G2: Override a stroke's shape key (or revert to "freehand") atomically. */
    fun overrideStrokeShape(strokeId: String, targetShapeKey: String): Boolean {
        val wb = _whiteboardState.value
        val existing = wb.personalStrokes.firstOrNull { it.id == strokeId } ?: return false
        val normalized = targetShapeKey.trim().lowercase()
        val nextStroke = if (normalized == "freehand") {
            val restoredPts = existing.rawPoints.takeIf { it.isNotEmpty() }
                ?.map { NormalizedPoint(it.x, it.y) }
                ?: existing.points
            existing.copy(shape = "freehand", points = restoredPts, isDashed = false)
        } else {
            existing.copy(
                shape = if (normalized == "dashed_line") "dashed_line" else normalized,
                isDashed = normalized == "dashed_line"
            )
        }
        val nextList = wb.personalStrokes.map { if (it.id == strokeId) nextStroke else it }
        if (wb.mode == WhiteboardMode.PERSONAL) {
            pushCommand(
                app.omkar.lockedin.nativeui.ink.NoteCommand.SnapShapeCommand(
                    oldStroke = existing,
                    newStroke = nextStroke,
                    originalPoints = existing.points,
                    originalRawPoints = existing.rawPoints
                )
            )
            _whiteboardState.update {
                it.copy(personalStrokes = nextList, personalRedoStack = emptyList(), hasPersonalRedo = false)
            }
            if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
        }
        return true
    }

    fun openNotebookMode() {
        loadNotebooksState()
        val deck = _state.value.activeDeck
        if (deck != null) {
            _whiteboardState.update {
                it.copy(
                    mode = WhiteboardMode.PERSONAL,
                    personalStrokes = deck.activePage.strokes,
                    personalRedoStack = deck.activePage.redoStack,
                    isFullscreen = true,
                    isCollapsed = false
                )
            }
        }
        _state.update { it.copy(isNotebookOpen = true) }
    }

    fun closeNotebookMode() {
        syncActiveDeckFromPersonalBoard()
        _whiteboardState.update { it.copy(isFullscreen = false) }
        _state.update { it.copy(isNotebookOpen = false, inkStatusMessage = null) }
    }

    fun selectNoteFolder(folder: String) {
        val ctx = getApplication<Application>()
        val decks = NotesStorage.loadDecksForFolder(ctx, folder)
        val trashed = NotesStorage.loadTrashedDecksForFolder(ctx, folder)
        val deck = decks.firstOrNull()
        _state.update { it.copy(selectedFolder = folder, decks = decks, trashedDecks = trashed, activeDeck = deck) }
        if (deck != null) {
            _whiteboardState.update {
                it.copy(
                    mode = WhiteboardMode.PERSONAL,
                    personalStrokes = deck.activePage.strokes,
                    personalRedoStack = deck.activePage.redoStack
                )
            }
        }
    }

    fun createNoteFolder(folderName: String) {
        val clean = folderName.trim()
        if (clean.isBlank()) return
        val ctx = getApplication<Application>()
        val folders = NotesStorage.addFolder(ctx, clean)
        val summaries = NotesStorage.loadFolderSummaries(ctx)
        _state.update { it.copy(folders = folders, folderSummaries = summaries) }
        selectNoteFolder(clean)
    }

    fun prevNotePage() {
        val deck = _state.value.activeDeck ?: return
        if (deck.safePageIndex <= 0) return
        switchToDeckPage(deck, deck.safePageIndex - 1)
    }

    fun nextNotePage() {
        val deck = _state.value.activeDeck ?: return
        if (deck.safePageIndex >= deck.pages.lastIndex) return
        switchToDeckPage(deck, deck.safePageIndex + 1)
    }

    fun addNotePage() {
        val deck = _state.value.activeDeck ?: return
        val updatedPages = deck.pages + NotePage()
        val updatedDeck = deck.copy(pages = updatedPages, currentPageIndex = updatedPages.lastIndex)
        _state.update { it.copy(activeDeck = updatedDeck) }
        scheduleDeckWrite(updatedDeck)
        commandStack.clear()
        _whiteboardState.update { it.copy(personalStrokes = emptyList(), personalRedoStack = emptyList(), hasPersonalRedo = false) }
    }

    fun jumpToNotePage(targetIdx: Int) {
        val deck = _state.value.activeDeck ?: return
        if (targetIdx !in deck.pages.indices) return
        switchToDeckPage(deck, targetIdx)
    }

    fun duplicateNotePage(index: Int) {
        val deck = _state.value.activeDeck ?: return
        if (index !in deck.pages.indices) return
        viewModelScope.launch(Dispatchers.IO) {
            val hydratedDeck = NotesStorage.hydrateDeckPage(deck, index)
            val source = hydratedDeck.pages[index]
            val cloned = source.copy(
                pageId = java.util.UUID.randomUUID().toString(),
                strokes = source.strokes.map { it.copy(id = java.util.UUID.randomUUID().toString()) },
                redoStack = emptyList(),
                isHydrated = true,
                rawJson = null
            )
            val mutable = hydratedDeck.pages.toMutableList()
            mutable.add(index + 1, cloned)
            val updatedDeck = hydratedDeck.copy(pages = mutable, currentPageIndex = index + 1)
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _state.update {
                it.copy(
                    activeDeck = updatedDeck,
                    inkStatusMessage = "Duplicated Page ${index + 1}",
                    savePulseCount = it.savePulseCount + 1
                )
            }
            commandStack.clear()
            _whiteboardState.update { it.copy(personalStrokes = cloned.strokes, personalRedoStack = emptyList(), hasPersonalRedo = false) }
        }
    }

    fun insertNotePageAfter(index: Int) {
        val deck = _state.value.activeDeck ?: return
        val insertAt = (index + 1).coerceIn(0, deck.pages.size)
        val newPage = NotePage()
        val mutable = deck.pages.toMutableList()
        mutable.add(insertAt, newPage)
        val updatedDeck = deck.copy(pages = mutable, currentPageIndex = insertAt)
        _state.update {
            it.copy(
                activeDeck = updatedDeck,
                inkStatusMessage = "Inserted Page ${insertAt + 1}",
                savePulseCount = it.savePulseCount + 1
            )
        }
        commandStack.clear()
        _whiteboardState.update { it.copy(personalStrokes = emptyList(), personalRedoStack = emptyList(), hasPersonalRedo = false) }
        scheduleDeckWrite(updatedDeck)
    }

    /** v3.5.6 G3: reorder a page within the active deck. */
    fun moveNotePage(fromIndex: Int, toIndex: Int) {
        val deck = _state.value.activeDeck ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in deck.pages.indices || toIndex !in deck.pages.indices) return
        val currentIdx = deck.safePageIndex
        val mutable = deck.pages.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val newCurrent = when (currentIdx) {
            fromIndex -> toIndex
            in (fromIndex + 1)..toIndex -> currentIdx - 1
            in toIndex until fromIndex -> currentIdx + 1
            else -> currentIdx
        }
        val updatedDeck = deck.copy(
            pages = mutable,
            currentPageIndex = newCurrent.coerceIn(0, mutable.lastIndex),
            updatedAtMs = System.currentTimeMillis()
        )
        _state.update {
            it.copy(
                activeDeck = updatedDeck,
                inkStatusMessage = "Moved Page ${fromIndex + 1} → ${toIndex + 1}",
                savePulseCount = it.savePulseCount + 1
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(getApplication(), updatedDeck)
        }
    }

    fun deleteNotePage(index: Int) {
        val deck = _state.value.activeDeck ?: return
        if (deck.pages.size <= 1 || index !in deck.pages.indices) return
        viewModelScope.launch(Dispatchers.IO) {
            val mutable = deck.pages.toMutableList()
            mutable.removeAt(index)
            val nextIdx = index.coerceAtMost(mutable.lastIndex)
            val updatedDeck = NotesStorage.hydrateDeckPage(
                deck.copy(pages = mutable, currentPageIndex = nextIdx),
                nextIdx
            )
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _state.update {
                it.copy(
                    activeDeck = updatedDeck,
                    inkStatusMessage = "Deleted Page ${index + 1}",
                    savePulseCount = it.savePulseCount + 1
                )
            }
            commandStack.clear()
            _whiteboardState.update {
                it.copy(
                    personalStrokes = updatedDeck.activePage.strokes,
                    personalRedoStack = updatedDeck.activePage.redoStack,
                    hasPersonalRedo = false
                )
            }
        }
    }

    fun flagLassoSelectionAsMistake(
        errorClass: MistakeErrorClass,
        selectedStrokes: List<SharedStroke>
    ) {
        if (selectedStrokes.isEmpty()) return
        val folder = _state.value.selectedFolder.ifBlank { "General" }
        val pageNum = (_state.value.activeDeck?.safePageIndex ?: 0) + 1
        val textSnippet = selectedStrokes
            .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
            .joinToString(" | ")
            .take(80)
        val note = if (textSnippet.isNotBlank()) {
            "$textSnippet ($folder P$pageNum)"
        } else {
            "Lasso derivation (${selectedStrokes.size} strokes) • $folder P$pageNum"
        }
        val ctx = getApplication<Application>()
        StudyHistoryStore.logNotebookMistake(ctx, folder, errorClass, note)
        val deck = RevisionDeckStore.syncMistakeRevisionDeck(ctx)
        _state.update {
            it.copy(inkStatusMessage = "Flagged ${errorClass.label} mistake → ${deck.cards.size} revision cards")
        }
    }

    private fun switchToDeckPage(deck: NoteDeck, targetIdx: Int) {
        val safeTarget = targetIdx.coerceIn(0, deck.pages.lastIndex)
        if (safeTarget != deck.safePageIndex) {
            livingSyllabusIndexer.onPageFlip(
                pageId = deck.activePage.pageId,
                notebookId = deck.id,
                pageStrokes = _whiteboardState.value.personalStrokes
            )
        }
        val applySwitch: (NoteDeck) -> Unit = { hydrated ->
            _state.update { it.copy(activeDeck = hydrated) }
            commandStack.clear()
            _whiteboardState.update {
                it.copy(
                    personalStrokes = hydrated.activePage.strokes,
                    personalRedoStack = hydrated.activePage.redoStack,
                    hasPersonalRedo = false
                )
            }
            scheduleDeckWrite(hydrated)
        }
        val targetPage = deck.pages[safeTarget]
        if (targetPage.isHydrated) {
            applySwitch(deck.copy(currentPageIndex = safeTarget))
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                val hydrated = NotesStorage.hydrateDeckPage(deck.copy(currentPageIndex = safeTarget), safeTarget)
                applySwitch(hydrated)
            }
        }
    }

    private fun snapshotActiveDeckFromPersonalBoard(): NoteDeck? {
        val deck = _state.value.activeDeck ?: return null
        val wb = _whiteboardState.value
        val idx = deck.safePageIndex
        val now = System.currentTimeMillis()
        val nextPages = deck.pages.mapIndexed { i, page ->
            // R3 Step 7: per-page stamp drives last-write-wins cloud merge.
            if (i == idx) page.copy(
                strokes = wb.personalStrokes,
                redoStack = wb.personalRedoStack,
                updatedAtMs = now
            ) else page
        }
        val updatedDeck = deck.copy(pages = nextPages, updatedAtMs = System.currentTimeMillis())
        _state.update { it.copy(activeDeck = updatedDeck) }
        return updatedDeck
    }

    private fun syncActiveDeckFromPersonalBoard() {
        val updatedDeck = snapshotActiveDeckFromPersonalBoard() ?: return
        scheduleDeckWrite(updatedDeck)
    }

    /**
     * Cancels pending debounced notebooks writes and persists the personal board and
     * active deck immediately. Called when the host activity pauses so backgrounding
     * or process death cannot drop the last strokes of a session.
     */
    fun flushPendingNotebookWrites() {
        deckWriteJob?.cancel()
        deckWriteJob = null
        personalWriteJob?.cancel()
        personalWriteJob = null
        val deckToWrite = snapshotActiveDeckFromPersonalBoard()
        val strokesJson = WhiteboardModel.serializePersonalStrokes(_whiteboardState.value.personalStrokes)
        viewModelScope.launch(Dispatchers.IO) {
            wbPrefs.edit().putString(KEY_PERSONAL_STROKES, strokesJson).apply()
            if (deckToWrite != null) {
                NotesStorage.saveDeck(getApplication(), deckToWrite)
            }
        }
    }

    /**
     * Flushes the current notebook, then opens [target] without waiting for the
     * debounce window. Prevents rapid deck switches from losing the previous page.
     */
    fun flushAndOpenNotebookDeck(target: NoteDeck) {
        deckWriteJob?.cancel()
        deckWriteJob = null
        personalWriteJob?.cancel()
        personalWriteJob = null
        val deckToWrite = snapshotActiveDeckFromPersonalBoard()
        val strokesJson = WhiteboardModel.serializePersonalStrokes(_whiteboardState.value.personalStrokes)
        viewModelScope.launch(Dispatchers.IO) {
            wbPrefs.edit().putString(KEY_PERSONAL_STROKES, strokesJson).apply()
            if (deckToWrite != null) {
                NotesStorage.saveDeck(getApplication(), deckToWrite)
            }
        }
        openNotebookDeck(target)
    }

    /**
     * v3.4.1.4 G3: Debounced 400ms snapshot trigger after edits stop.
     * Skips duplicate content hashes via [NoteVersionSnapshotStore].
     */
    private fun schedulePageSnapshot() {
        snapshotJob?.cancel()
        snapshotJob = viewModelScope.launch(Dispatchers.IO) {
            delay(400L)
            val page = _state.value.activeDeck?.activePage ?: return@launch
            NotesStorage.snapshotPage(getApplication(), page)
        }
    }

    fun getActivePageSnapshots(): List<app.omkar.lockedin.nativeui.ink.PageSnapshot> {
        val pageId = _state.value.activeDeck?.activePage?.pageId ?: return emptyList()
        return NotesStorage.getPageSnapshots(getApplication(), pageId)
    }

    fun restoreActivePageSnapshot(timestampMs: Long): Boolean {
        val deck = _state.value.activeDeck ?: return false
        val activePage = deck.activePage
        val restoredPage = NotesStorage.restorePageSnapshot(getApplication(), activePage.pageId, timestampMs)
            ?: return false
        // Push current state as a snapshot first so nothing is lost.
        NotesStorage.snapshotPage(getApplication(), activePage, force = true)
        val oldState = currentCommandState()
        val newState = app.omkar.lockedin.nativeui.ink.NoteCommandState(
            strokes = restoredPage.strokes,
            blocks = restoredPage.extraBlocks
        )
        pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.RestoreSnapshotCommand(oldState, newState))
        applyCommandState(newState, previousBlocks = oldState.blocks)
        return true
    }

    private fun scheduleDeckWrite(fallback: NoteDeck) {
        schedulePageSnapshot()
        deckWriteJob?.cancel()
        deckWriteJob = viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            val ctx = getApplication<Application>()
            val deck = _state.value.activeDeck ?: fallback
            NotesStorage.saveDeck(ctx, deck)
            _state.update { it.copy(savePulseCount = it.savePulseCount + 1) }
            commandStack.markSaved()
            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playNoteSaved(ctx)

            // R3 Step 2 — index the handwriting on the saved page. Recognition
            // is asynchronous and model-download aware; results write back to
            // the page (never to ink) and refresh the search index.
            val pageIdx = deck.safePageIndex
            val page = deck.pages.getOrNull(pageIdx)
            if (page != null && page.strokes.isNotEmpty()) {
                DigitalInkAndShapeHelper.recognizeInkWithMetadata(
                    strokes = page.strokes,
                    canvasWidthPx = 1000f,
                    canvasHeightPx = 1000f,
                    onStatus = { },
                    onRecognized = { text, _, _ ->
                        if (text.isBlank()) return@recognizeInkWithMetadata
                        viewModelScope.launch(Dispatchers.IO) {
                            val current = _state.value.activeDeck ?: return@launch
                            if (current.id != deck.id || current.safePageIndex != pageIdx) return@launch
                            if (current.pages.getOrNull(pageIdx)?.recognizedText == text) return@launch
                            val pages = current.pages.mapIndexed { i, p ->
                                if (i == pageIdx) p.copy(recognizedText = text) else p
                            }
                            val updated = current.copy(pages = pages)
                            NotesStorage.saveDeck(ctx, updated)
                            _state.update { it.copy(activeDeck = updated, savePulseCount = it.savePulseCount + 1) }
                        }
                    }
                )
            }

            // R3 Step 7 — debounced, offline-first Drive appDataFolder sync.
            scheduleCloudSync(deck)
        }
    }

    private fun scheduleCloudSync(deck: NoteDeck) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch(Dispatchers.IO) {
            delay(1600L)
            val ctx = getApplication<Application>()
            if (!NotesPowerSync.isSyncAvailable(ctx)) {
                val reason = NotesPowerSync.diagnoseUnavailableReason(ctx)
                _state.update { it.copy(syncStatus = NotesSyncStatus(NotesSyncState.OFFLINE, message = reason)) }
                return@launch
            }
            _state.update { it.copy(syncStatus = NotesSyncStatus(NotesSyncState.SYNCING, message = "Syncing…")) }
            val result = NotesPowerSync.uploadDeck(ctx, _state.value.activeDeck ?: deck)
            val status = result.getOrElse { err ->
                NotesSyncStatus(NotesSyncState.OFFLINE, message = NotesPowerSync.classifySyncError(err))
            }
            _state.update { it.copy(syncStatus = status) }
        }
    }

    /** v3.5.34 G4: Manual retry entry point wired from sync status tap. */
    fun retrySyncNow() {
        mergeNotebookFromCloud()
    }

    /** R3 Step 7: manual "merge from cloud" entry point (last-write-wins per page). */
    fun mergeNotebookFromCloud() {
        val deck = _state.value.activeDeck ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            if (!NotesPowerSync.isSyncAvailable(ctx)) {
                val reason = NotesPowerSync.diagnoseUnavailableReason(ctx)
                _state.update { it.copy(syncStatus = NotesSyncStatus(NotesSyncState.OFFLINE, message = reason)) }
                return@launch
            }
            _state.update { it.copy(syncStatus = NotesSyncStatus(NotesSyncState.SYNCING, message = "Merging…")) }
            val result = NotesPowerSync.mergeFromCloud(ctx, deck)
            result.fold(
                onSuccess = { merged ->
                    _state.update {
                        it.copy(
                            activeDeck = merged.pages.let { pages -> (it.activeDeck ?: deck).copy(pages = pages) },
                            syncStatus = NotesSyncStatus(
                                if (merged.conflicts > 0) NotesSyncState.CONFLICT else NotesSyncState.SYNCED,
                                System.currentTimeMillis(),
                                NotesPowerSync.conflictSummary(merged)
                            )
                        )
                    }
                    _state.value.activeDeck?.let { NotesStorage.saveDeck(ctx, it) }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            syncStatus = NotesSyncStatus(
                                NotesSyncState.OFFLINE,
                                message = NotesPowerSync.classifySyncError(err)
                            )
                        )
                    }
                }
            )
        }
    }

    /** R3 Step 3: attach a recorded page audio file (stored in notes mediaDir). */
    fun attachAudioToActivePage(path: String, durationMs: Long) {
        val deck = _state.value.activeDeck ?: return
        val idx = deck.safePageIndex
        val now = System.currentTimeMillis()
        val pages = deck.pages.mapIndexed { i, p ->
            if (i == idx) p.copy(
                audioPath = path,
                audioRecordedAtMs = now,
                audioDurationMs = durationMs,
                updatedAtMs = now
            ) else p
        }
        val updated = deck.copy(pages = pages)
        _state.update { it.copy(activeDeck = updated) }
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(getApplication(), updated)
        }
    }

    fun clearActivePageAudio() {
        val deck = _state.value.activeDeck ?: return
        val idx = deck.safePageIndex
        val pages = deck.pages.mapIndexed { i, p ->
            if (i == idx) p.copy(audioPath = "", audioRecordedAtMs = 0L, audioDurationMs = 0L) else p
        }
        val updated = deck.copy(pages = pages)
        _state.update { it.copy(activeDeck = updated) }
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(getApplication(), updated)
        }
    }

    /** R3 Step 6: version snapshots are written on every save; newest first. */
    fun listNoteVersions(): List<NoteVersion> {
        val deck = _state.value.activeDeck ?: return emptyList()
        return runCatching { NotesPowerStore.listVersions(getApplication(), deck.id) }.getOrDefault(emptyList())
    }

    fun restoreNoteVersion(versionId: String): Boolean {
        val deck = _state.value.activeDeck ?: return false
        val ctx = getApplication<Application>()
        val raw = NotesPowerStore.readVersion(ctx, deck.id, versionId) ?: return false
        val restored = NotesPowerStore.restoreVersion(raw) ?: return false
        _state.update { it.copy(activeDeck = restored) }
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(ctx, restored)
        }
        return true
    }

    fun snapLastStrokeGeometry() {
        val wb = _whiteboardState.value
        val list = wb.activeStrokes
        val last = list.lastOrNull() ?: return
        val snapped = DigitalInkAndShapeHelper.snapRoughShape(last)
        if (snapped == null) {
            _state.update { it.copy(inkStatusMessage = "Draw a circle, triangle, rectangle, or straight arrow to snap.") }
            return
        }
            val nextList = list.dropLast(1) + snapped
        if (wb.mode == WhiteboardMode.PERSONAL) {
            pushCommand(
                app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(
                    oldStrokes = wb.personalStrokes,
                    newStrokes = nextList
                )
            )
        }
        _whiteboardState.update { state ->
            if (state.mode == WhiteboardMode.SHARED) state.copy(sharedStrokes = nextList)
            else state.copy(personalStrokes = nextList, personalRedoStack = emptyList())
        }
        if (_state.value.isNotebookOpen || _state.value.activeDeck != null) syncActiveDeckFromPersonalBoard()
        if (wb.mode == WhiteboardMode.PERSONAL) persistPersonalWhiteboard()
        _state.update { it.copy(inkStatusMessage = "Snapped to ${snapped.shape}!") }
    }

    fun recognizeInkToText(canvasWidthPx: Float, canvasHeightPx: Float) {
        recognizeInkToText(canvasWidthPx, canvasHeightPx, emptySet())
    }

    fun recognizeInkToText(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        targetStrokeIds: Set<String>
    ) {
        val wb = _whiteboardState.value
        val allStrokes = wb.activeStrokes
        val candidateStrokes = if (targetStrokeIds.isNotEmpty()) {
            allStrokes.filter { it.id in targetStrokeIds }
        } else {
            allStrokes
        }
        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
            strokes = candidateStrokes,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            onStatus = { msg -> _state.update { it.copy(inkStatusMessage = msg) } },
            onRecognized = { recognized, convertedIds, bounds ->
                val latestWb = _whiteboardState.value
                val idSet = convertedIds.toSet()
                val sourceInk = candidateStrokes.filter { it.id in idSet }
                val textStyle = WhiteboardModel.deriveInkTextStyle(sourceInk, bounds, canvasHeightPx)
                val activePage = _state.value.activeDeck?.activePage
                if (latestWb.mode == WhiteboardMode.PERSONAL && activePage != null) {
                    // v3.5.1 G0: Keep raw strokes as source of truth and emit an OIIX-bound TextBlock.
                    val textBlock = buildRecognizedTextBlock(
                        recognized = recognized,
                        sourceInk = sourceInk,
                        bounds = bounds,
                        canvasHeightPx = canvasHeightPx,
                        fallbackColorArgb = latestWb.selectedColorArgb,
                        fallbackThickness = latestWb.strokeThickness
                    )
                    mutatePageBlocks(activePage.pageId) { it + textBlock }
                    _state.update {
                        it.copy(
                            inkStatusMessage = "Converted ink → \"$recognized\"",
                            inkCrossFade = null
                        )
                    }
                    return@recognizeInkWithMetadata
                }
                val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
                val textStroke = WhiteboardModel.newStroke(
                    colorArgb = textStyle?.colorArgb ?: latestWb.selectedColorArgb,
                    thickness = textStyle?.fontSizePx ?: latestWb.strokeThickness.coerceIn(16f, 72f),
                    points = listOf(
                        NormalizedPoint(
                            (textStyle?.leftX ?: bounds.left).coerceIn(0.04f, 0.92f),
                            (textStyle?.baselineY ?: bounds.bottom).coerceIn(0.08f, 0.96f)
                        )
                    ),
                    authorUid = uid,
                    epoch = latestWb.clearEpoch,
                    shape = "text",
                    text = recognized
                )
                if (latestWb.mode == WhiteboardMode.PERSONAL) {
                    val removedStrokes = latestWb.personalStrokes.filter { it.id in idSet }
                    val replaced = (latestWb.personalStrokes.filterNot { it.id in idSet } + textStroke).takeLast(300)
                    pushCommand(
                        app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(
                            oldStrokes = latestWb.personalStrokes,
                            newStrokes = replaced
                        )
                    )
                    _whiteboardState.update {
                        it.copy(personalStrokes = replaced, personalRedoStack = emptyList())
                    }
                    if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
                        syncActiveDeckFromPersonalBoard()
                    }
                    persistPersonalWhiteboard()
                    val transition = InkCrossFadeTransition(
                        fadedOutStrokes = removedStrokes,
                        createdTextId = textStroke.id
                    )
                    _state.update {
                        it.copy(
                            inkStatusMessage = "Converted ink → \"$recognized\"",
                            inkCrossFade = transition
                        )
                    }
                    viewModelScope.launch {
                        delay(480L)
                        _state.update { cur ->
                            if (cur.inkCrossFade?.createdTextId == textStroke.id) {
                                cur.copy(inkCrossFade = null)
                            } else cur
                        }
                    }
                } else {
                    applyCommittedStroke(textStroke)
                    _state.update { it.copy(inkStatusMessage = "Converted ink → \"$recognized\"") }
                }
            }
        )
    }

    fun recognizeDppImageOcr(imagePathOrUri: String) {
        val ctx = getApplication<Application>()
        DigitalInkAndShapeHelper.recognizeTextFromImageFile(
            context = ctx,
            imagePathOrUri = imagePathOrUri,
            onStatus = { msg -> _state.update { it.copy(inkStatusMessage = msg) } },
            onRecognized = { extracted ->
                _state.update {
                    it.copy(
                        ocrExtractedText = extracted,
                        inkStatusMessage = "OCR extracted ${extracted.lines().size} lines"
                    )
                }
            }
        )
    }

    /** v3.6.4 G3: Saves Studio preset output separately on active page without touching original notes. */
    fun saveStudioPresetOutput(output: app.omkar.lockedin.nativeui.study.StudioPresetOutput) {
        val deck = _state.value.activeDeck ?: return
        val idx = deck.safePageIndex
        if (idx !in deck.pages.indices) return
        val page = deck.pages[idx]
        val updatedOutputs = page.studioOutputs + (output.key to output)
        val updatedPages = deck.pages.toMutableList()
        updatedPages[idx] = page.copy(studioOutputs = updatedOutputs, updatedAtMs = System.currentTimeMillis())
        val updatedDeck = deck.copy(pages = updatedPages, updatedAtMs = System.currentTimeMillis())
        viewModelScope.launch(Dispatchers.IO) {
            NotesStorage.saveDeck(getApplication(), updatedDeck)
        }
        _state.update { it.copy(activeDeck = updatedDeck, savePulseCount = it.savePulseCount + 1) }
    }

    /** v3.6.4 G2: Moves a tape block rigidly as a single object, preserving underlying ink. */
    fun moveTapeStroke(strokeId: String, dx: Float, dy: Float) {
        val current = _whiteboardState.value.personalStrokes
        val target = current.firstOrNull { it.id == strokeId && (it.isTape || it.shape == "tape") } ?: return
        val moved = app.omkar.lockedin.nativeui.ink.TapeEngine.moveTapeStroke(target, dx, dy)
        if (moved == target) return
        val next = current.map { if (it.id == strokeId) moved else it }
        pushCommand(app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(current, next))
        _whiteboardState.update { it.copy(personalStrokes = next, personalRedoStack = emptyList()) }
        if (_state.value.isNotebookOpen || _state.value.activeDeck != null) {
            syncActiveDeckFromPersonalBoard()
        }
        persistPersonalWhiteboard()
    }

    private fun persistPersonalWhiteboard() {
        personalWriteJob?.cancel()
        personalWriteJob = viewModelScope.launch(Dispatchers.IO) {
            delay(350L)
            val latest = WhiteboardModel.serializePersonalStrokes(_whiteboardState.value.personalStrokes)
            wbPrefs.edit { putString(KEY_PERSONAL_STROKES, latest) }
            commandStack.markSaved()
        }
    }
}

/**
 * v3.5.1 G0: Builds an OIIX-bound [ExtraBlock.TextBlock] for recognized handwriting
 * while keeping the original raw strokes intact as the source of truth.
 */
internal fun buildRecognizedTextBlock(
    recognized: String,
    sourceInk: List<SharedStroke>,
    bounds: WhiteboardModel.NormalizedBounds,
    canvasHeightPx: Float,
    fallbackColorArgb: Long,
    fallbackThickness: Float
): ExtraBlock.TextBlock {
    val textStyle = WhiteboardModel.deriveInkTextStyle(sourceInk, bounds, canvasHeightPx)
    val x = bounds.left.coerceIn(0f, 0.90f)
    val y = bounds.top.coerceIn(0f, 0.90f)
    val maxW = (1f - x).coerceAtLeast(0.05f)
    val maxH = (1f - y).coerceAtLeast(0.04f)
    val width = (bounds.right - bounds.left).coerceAtLeast(0.24f).coerceAtMost(maxW)
    val height = (bounds.bottom - bounds.top).coerceAtLeast(0.10f).coerceAtMost(maxH)
    val strokeIds = sourceInk.map { app.omkar.lockedin.nativeui.ink.OiiXBinding.toUUID(it.id) }.distinct()
    return ExtraBlock.TextBlock(
        x = x,
        y = y,
        width = width,
        height = height,
        content = recognized,
        fontSizeSp = (textStyle?.fontSizePx ?: fallbackThickness).coerceIn(12f, 32f),
        colorHex = textStyle?.colorArgb ?: fallbackColorArgb,
        strokeIds = strokeIds
    )
}

/**
 * v3.5.1 G3: Pure transition helper mapping an [InkGesture] onto [NoteCommandState].
 * Keeps untouched stroke IDs and block `strokeIds` intact.
 */
internal fun applyInkGestureToState(
    state: app.omkar.lockedin.nativeui.ink.NoteCommandState,
    gesture: app.omkar.lockedin.nativeui.ink.InkGesture,
    colorArgb: Long,
    thickness: Float,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    authorUid: String = "",
    epoch: Int = 0
): app.omkar.lockedin.nativeui.ink.NoteCommandState? {
    val w = canvasWidthPx.coerceAtLeast(1f)
    val h = canvasHeightPx.coerceAtLeast(1f)
    return when (gesture) {
        is app.omkar.lockedin.nativeui.ink.InkGesture.Scratch -> {
            val strokeIds = gesture.targetStrokeIds.toSet()
            val blockIds = gesture.targetBlockIds.toSet()
            val nextStrokes = state.strokes.filterNot { it.id in strokeIds }
            val nextBlocks = state.blocks.filterNot { it.id in blockIds }
            if (nextStrokes == state.strokes && nextBlocks == state.blocks) null
            else app.omkar.lockedin.nativeui.ink.NoteCommandState(nextStrokes, nextBlocks)
        }
        is app.omkar.lockedin.nativeui.ink.InkGesture.StrikeThrough -> {
            val strokeIds = gesture.targetStrokeIds.toSet()
            val blockIds = gesture.targetBlockIds.toSet()
            val nextStrokes = state.strokes.filterNot { it.id in strokeIds }
            val nextBlocks = state.blocks.map { block ->
                if (block is ExtraBlock.TextBlock && block.id in blockIds) {
                    block.copy(isStruckThrough = true)
                } else block
            }
            if (nextStrokes == state.strokes && nextBlocks == state.blocks) null
            else app.omkar.lockedin.nativeui.ink.NoteCommandState(nextStrokes, nextBlocks)
        }
        is app.omkar.lockedin.nativeui.ink.InkGesture.Underline -> {
            val blockIds = gesture.targetBlockIds.toSet()
            var decoratedBlock = false
            val nextBlocks = state.blocks.map { block ->
                if (block is ExtraBlock.TextBlock && block.id in blockIds) {
                    decoratedBlock = true
                    block.copy(isUnderlined = true)
                } else block
            }
            if (decoratedBlock) {
                if (nextBlocks == state.blocks) null
                else app.omkar.lockedin.nativeui.ink.NoteCommandState(state.strokes, nextBlocks)
            } else if (gesture.targetStrokeIds.isNotEmpty()) {
                val yNorm = (gesture.yPx / h).coerceIn(0f, 1f)
                val x0Norm = (gesture.leftPx / w).coerceIn(0f, 1f)
                val x1Norm = (gesture.rightPx / w).coerceIn(0f, 1f)
                val underlineStroke = WhiteboardModel.newStroke(
                    colorArgb = colorArgb,
                    thickness = thickness.coerceIn(1.5f, 8f),
                    points = listOf(NormalizedPoint(x0Norm, yNorm), NormalizedPoint(x1Norm, yNorm)),
                    authorUid = authorUid,
                    epoch = epoch,
                    shape = "line"
                )
                app.omkar.lockedin.nativeui.ink.NoteCommandState(state.strokes + underlineStroke, state.blocks)
            } else null
        }
        is app.omkar.lockedin.nativeui.ink.InkGesture.Surround -> null
    }
}

/**
 * v3.5.2 G2: Builds the 2-entry undo command pair for a $1 unistroke match so
 * Undo #1 restores the raw ink stroke (same ID) and Undo #2 removes it completely —
 * matching [NotebookViewModel.commitSnappedStroke].
 */
internal fun buildUnistrokeUndoCommands(
    existingStrokes: List<SharedStroke>,
    rawStroke: SharedStroke,
    symbolStroke: SharedStroke
): Pair<app.omkar.lockedin.nativeui.ink.NoteCommand.AddStroke, app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand> {
    val safeSymbol = symbolStroke.copy(id = rawStroke.id)
    val withRaw = existingStrokes + rawStroke
    val withSymbol = existingStrokes + safeSymbol
    return app.omkar.lockedin.nativeui.ink.NoteCommand.AddStroke(rawStroke) to
        app.omkar.lockedin.nativeui.ink.NoteCommand.BulkStrokeCommand(withRaw, withSymbol)
}

/**
 * v3.4.1.2 G1: Pixel-level eraser helper delegating to [InkGeometry.erasePointsInRadius].
 * Operates in normalized [0..1] coordinates so hit radius stays scale-consistent across zoom levels.
 */
internal fun erasePartialStrokesWithInkGeometry(
    strokes: List<SharedStroke>,
    eraserPt: NormalizedPoint,
    hitRadius: Float = 0.028f,
    zoomScale: Float = 1f
): List<SharedStroke> {
    val effectiveRadius = (hitRadius / zoomScale.coerceAtLeast(0.25f)).coerceAtLeast(0.004f)
    return strokes.flatMap { stroke ->
        if (stroke.shape != "freehand" || stroke.points.isEmpty()) {
            listOf(stroke)
        } else {
            val inkData = InkStrokeData(
                id = stroke.id,
                points = stroke.points.mapIndexed { idx, p ->
                    val raw = stroke.rawPoints.getOrNull(idx)
                    InkPointSample(
                        x = p.x,
                        y = p.y,
                        pressure = raw?.pressure ?: 1f,
                        timeMs = raw?.timeMs ?: idx.toLong()
                    )
                },
                color = androidx.compose.ui.graphics.Color(stroke.colorArgb),
                baseWidthDp = stroke.thickness
            )
            val segments = InkGeometry.erasePointsInRadius(inkData, eraserPt.x, eraserPt.y, effectiveRadius)
            when {
                segments.isEmpty() -> emptyList()
                segments.size == 1 && segments[0].points.size == stroke.points.size -> listOf(stroke)
                else -> segments.mapIndexed { idx, seg ->
                    val nextPts = seg.points.map { NormalizedPoint(it.x, it.y) }
                    val nextRaw = seg.points.map { InkPoint(it.x, it.y, pressure = it.pressure, timeMs = it.timeMs) }
                    stroke.copy(
                        id = if (idx == 0) stroke.id else "${stroke.id}_split_$idx",
                        points = nextPts,
                        rawPoints = nextRaw,
                        pointWidths = emptyList()
                    )
                }
            }
        }
    }
}

/** v3.5.43 G1: Clamped viewport state produced when switching notebook canvas formats. */
internal data class ViewportClampResult(
    val zoomScale: Float,
    val panOffsetX: Float,
    val panOffsetY: Float
)

/**
 * v3.5.43 G1: Clamps `zoomScale` and resets `panOffset` when switching between
 * `INFINITE_BOARD` (`0.25f..5.0f`) and bounded paper formats (`0.5f..4.0f`).
 */
internal fun clampViewportForFormat(
    zoomScale: Float,
    panOffsetX: Float,
    panOffsetY: Float,
    fromFormat: NotebookCanvasFormat,
    toFormat: NotebookCanvasFormat
): ViewportClampResult {
    val fromInfinite = fromFormat == NotebookCanvasFormat.INFINITE_BOARD
    val toInfinite = toFormat == NotebookCanvasFormat.INFINITE_BOARD
    val minZ = if (toInfinite) 0.25f else 0.5f
    val maxZ = if (toInfinite) 5.0f else 4.0f
    val safeZoom = if (zoomScale.isFinite()) zoomScale else 1f
    val clampedZoom = safeZoom.coerceIn(minZ, maxZ)
    val invalidPan = !panOffsetX.isFinite() || !panOffsetY.isFinite()
    val shouldResetPan = invalidPan || clampedZoom != safeZoom || (fromInfinite && !toInfinite)
    return ViewportClampResult(
        zoomScale = clampedZoom,
        panOffsetX = if (shouldResetPan) 0f else panOffsetX,
        panOffsetY = if (shouldResetPan) 0f else panOffsetY
    )
}
