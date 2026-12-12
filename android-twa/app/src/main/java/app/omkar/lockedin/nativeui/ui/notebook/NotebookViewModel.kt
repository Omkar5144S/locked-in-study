package app.omkar.lockedin.nativeui.ui.notebook

import android.app.Application
import android.content.Context
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.RememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.ui.rooms.InkCrossFadeTransition
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotesShelfLevel
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.rooms.NotebookUserPreferences
import app.omkar.lockedin.nativeui.ui.rooms.RoomsUiState
import app.omkar.lockedin.nativeui.ui.rooms.SubjectFolderSummary
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardMode
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardTool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Owner of notebook state.
 *
 * Step 1: the notebook no longer reads [RoomsUiState]: room directory/roster/timer changes
 * can no longer trigger notebook recomposition because this state only changes when a notebook
 * field changes ([from] is compared with `distinctUntilChanged` by the publisher).
 *
 * R2 Step 0: ink state ownership transferred from RoomsViewModel to NotebookViewModel.
 * The shared room whiteboard stays in RoomsViewModel; personal strokes move to NotebookViewModel.
 */
class NotebookViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(NotebookUiState())
    val state: StateFlow<NotebookUiState> = _state.asStateFlow()

    /** Called by the room-state projection; ignores identical snapshots so rooms never recompose notes. */
    fun publish(next: NotebookUiState) {
        if (_state.value != next) _state.value = next
    }

    // ---- Whiteboard (personal strokes) ----

    /** Whiteboard personal strokes state - owned by NotebookViewModel now */
    private val _personalWhiteboardState = mutableStateOf(
        app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState()
    )
    val personalWhiteboardState: app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState
        = _personalWhiteboardState.value

    /** Called when the whiteboard personal strokes change; persists and updates UI state. */
    fun onPersonalStrokesChanged(strokes: List<app.omkar.lockedin.nativeui.ui.rooms.SharedStroke>) {
        _personalWhiteboardState.value = app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState(
            personalStrokes = strokes
        )
        // Persist strokes immediately
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = applicationContext
            val strokesJson = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.serializePersonalStrokes(strokes)
            ctx.getSharedPreferences("lockedin_personal_whiteboard_v1", Context.MODE_PRIVATE)
                .edit()
                .putString("personal_strokes_json", strokesJson)
                .apply()
        }
    }

    /** Push personal undo snapshot */
    private fun pushPersonalUndoSnapshot(strokes: List<app.omkar.lockedin.nativeui.ui.rooms.SharedStroke>) {
        // TODO: implement undo stack in NotebookViewModel
    }

    // ---- Notebook state ----

    /** Notebook UI state - owned exclusively by NotebookViewModel */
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
        val ocrExtractedText: String? = null
    )

    /** Called by readers that previously used RoomsUiState projection. */
    fun from(roomState: RoomsUiState): NotebookUiState = NotebookUiState(
        folders = roomState.folders,
        selectedFolder = roomState.selectedFolder,
        decks = roomState.decks,
        activeDeck = roomState.activeDeck,
        notesShelfLevel = roomState.notesShelfLevel,
        folderSummaries = roomState.folderSummaries,
        notebookPreferences = roomState.notebookPreferences,
        pinnedFormulaText = roomState.pinnedFormulaText,
        isNotebookOpen = roomState.isNotebookOpen,
        isNotebookSettingsOpen = roomState.isNotebookSettingsOpen,
        inkStatusMessage = roomState.inkStatusMessage,
        inkCrossFade = roomState.inkCrossFade,
        ocrExtractedText = roomState.ocrExtractedText
    )

    // ---- Notebook actions ----

    fun setNotebookSettingsOpen(open: Boolean) {
        _state.update { it.copy(isNotebookSettingsOpen = open) }
    }

    fun openNotebookSettings() = setNotebookSettingsOpen(true)

    fun closeNotebookSettings() = setNotebookSettingsOpen(false)

    fun toggleNotebookSettings() {
        _state.update { it.copy(isNotebookSettingsOpen = !it.isNotebookSettingsOpen) }
    }

    fun clearOcrExtractedText() {
        _state.update { it.copy(ocrExtractedText = null) }
    }

    fun ensureNotebookLoaded() {
        if (_state.value.activeDeck == null || _state.value.folderSummaries.isEmpty()) {
            loadNotebooksState()
        }
        val deck = _state.value.activeDeck ?: return
        _personalWhiteboardState.value = app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState(
            mode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardMode.PERSONAL,
            personalStrokes = deck.activePage.strokes,
            personalRedoStack = deck.activePage.redoStack
        )
    }

    fun openFolderInShelf(folder: String) {
        val ctx = applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            val decks = app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadDecksForFolder(ctx, folder)
            val summaries = app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.loadFolderSummaries(ctx)
            val deck = decks.firstOrNull()?.let { NotesStorage.hydrateDeckPage(it, it.safePageIndex) }
            _state.update {
                it.copy(
                    selectedFolder = folder,
                    decks = decks,
                    activeDeck = deck,
                    folderSummaries = summaries,
                    notesShelfLevel = NotesShelfLevel.NOTEBOOKS
                )
            }
        }
    }

    fun openNotebookDeck(deck: NoteDeck) {
        personalUndoSnapshots.clear()
        personalRedoSnapshots.clear()
        val applyOpenedDeck: (NoteDeck) -> Unit = { hydrated ->
            _state.update {
                it.copy(
                    selectedFolder = hydrated.folderName,
                    activeDeck = hydrated,
                    notesShelfLevel = NotesShelfLevel.CANVAS,
                    inkStatusMessage = null
                )
            }
            _personalWhiteboardState.value = app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState(
                mode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardMode.PERSONAL,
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
            syncActiveDeckFromPersonalBoard()
            val ctx = applicationContext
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
            val ctx = applicationContext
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
        canvasFormat: app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat,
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
        canvasFormat: app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat,
        gridMode: WhiteboardGridMode,
        paperBackgroundArgb: Long,
        smartInkRefinement: Boolean
    ) {
        val ctx = applicationContext
        val created = NotesStorage.createDeck(
            context = ctx,
            folderName = folderName,
            title = title,
            coverAccentArgb = coverAccentArgb,
            canvasFormat = canvasFormat,
            defaultGridMode = gridMode,
            paperBackgroundArgb = paperBackgroundArgb,
            smartInkRefinement = smartInkRefinement
        )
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
        val ctx = applicationContext
        NotesStorage.saveNotebookPreferences(ctx, prefs)
        _state.update { it.copy(notebookPreferences = prefs) }
        _personalWhiteboardState.update {
            it.copy(
                gridMode = prefs.defaultGridMode,
                paperBackgroundArgb = if (it.paperBackgroundArgb == 0L) prefs.defaultPaperBackgroundArgb else it.paperBackgroundArgb,
                strokeThickness = prefs.defaultStrokeThickness.coerceIn(1f, 24f),
                palmGuardEnabled = prefs.defaultPalmGuard,
                customColorSwatches = prefs.customColorSwatches
            )
        }
    }

    fun setPinnedFormula(formulaText: String?) {
        _state.update { it.copy(pinnedFormulaText = formulaText?.trim()?.takeIf(String::isNotBlank)) }
    }

    fun openNotebookMode() {
        loadNotebooksState()
        val deck = _state.value.activeDeck
        if (deck != null) {
            _personalWhiteboardState.update {
                it.copy(
                    mode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardMode.PERSONAL,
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
        _personalWhiteboardState.update { it.copy(isFullscreen = false) }
        _state.update { it.copy(isNotebookOpen = false, inkStatusMessage = null) }
    }

    fun selectNoteFolder(folder: String) {
        val ctx = applicationContext
        val decks = NotesStorage.loadDecksForFolder(ctx, folder)
        val deck = decks.firstOrNull()
        _state.update { it.copy(selectedFolder = folder, decks = decks, activeDeck = deck) }
        if (deck != null) {
            _personalWhiteboardState.update {
                it.copy(
                    mode = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardMode.PERSONAL,
                    personalStrokes = deck.activePage.strokes,
                    personalRedoStack = deck.activePage.redoStack
                )
            }
        }
    }

    fun createNoteFolder(folderName: String) {
        val clean = folderName.trim()
        if (clean.isBlank()) return
        val ctx = applicationContext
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
        personalUndoSnapshots.clear()
        personalRedoSnapshots.clear()
        _personalWhiteboardState.update { it.copy(personalStrokes = emptyList(), personalRedoStack = emptyList(), hasPersonalRedo = false) }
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
                pageId = UUID.randomUUID().toString(),
                strokes = source.strokes.map { it.copy(id = UUID.randomUUID().toString()) },
                redoStack = emptyList(),
                isHydrated = true,
                rawJson = null
            )
            val mutable = hydratedDeck.pages.toMutableList()
            mutable.add(index + 1, cloned)
            val updatedDeck = hydratedDeck.copy(pages = mutable, currentPageIndex = index + 1)
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _state.update { it.copy(activeDeck = updatedDeck, inkStatusMessage = "Duplicated Page ${index + 1}") }
            personalUndoSnapshots.clear()
            personalRedoSnapshots.clear()
            _personalWhiteboardState.update { it.copy(personalStrokes = cloned.strokes, personalRedoStack = emptyList(), hasPersonalRedo = false) }
        }
    }

    fun insertNotePageAfter(index: Int) {
        val deck = _state.value.activeDeck ?: return
        val insertAt = (index + 1).coerceIn(0, deck.pages.size)
        val newPage = NotePage()
        val mutable = deck.pages.toMutableList()
        mutable.add(insertAt, newPage)
        val updatedDeck = deck.copy(pages = mutable, currentPageIndex = insertAt)
        _state.update { it.copy(activeDeck = updatedDeck, inkStatusMessage = "Inserted Page ${insertAt + 1}") }
        personalUndoSnapshots.clear()
        personalRedoSnapshots.clear()
        _personalWhiteboardState.update { it.copy(personalStrokes = emptyList(), personalRedoStack = emptyList(), hasPersonalRedo = false) }
        scheduleDeckWrite(updatedDeck)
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
            _state.update { it.copy(activeDeck = updatedDeck, inkStatusMessage = "Deleted Page ${index + 1}") }
            personalUndoSnapshots.clear()
            personalRedoSnapshots.clear()
            _personalWhiteboardState.update {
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
        selectedStrokes: List<app.omkar.lockedin.nativeui.ui.rooms.SharedStroke>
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
        val ctx = applicationContext
        StudyHistoryStore.logNotebookMistake(ctx, folder, errorClass, note)
        val deck = RevisionDeckStore.syncMistakeRevisionDeck(ctx)
        _state.update {
            it.copy(inkStatusMessage = "Flagged ${errorClass.label} mistake → ${deck.cards.size} revision cards")
        }
    }

    private fun switchToDeckPage(deck: NoteDeck, targetIdx: Int) {
        val safeTarget = targetIdx.coerceIn(0, deck.pages.lastIndex)
        val applySwitch: (NoteDeck) -> Unit = { hydrated ->
            _state.update { it.copy(activeDeck = hydrated) }
            personalUndoSnapshots.clear()
            personalRedoSnapshots.clear()
            _personalWhiteboardState.update {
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

    // ---- Whiteboard geometry ----

    fun snapLastStrokeGeometry() {
        val wb = _personalWhiteboardState.value
        val list = wb.activeStrokes
        val last = list.lastOrNull() ?: return
        val snapped = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.snapRoughShape(last)
        if (snapped == null) {
            _state.update { it.copy(inkStatusMessage = "Draw a circle, triangle, rectangle, or straight arrow to snap.") }
            return
        }
        if (wb.mode == WhiteboardMode.PERSONAL) {
            pushPersonalUndoSnapshot(wb.personalStrokes)
        }
        val nextList = list.dropLast(1) + snapped
        _personalWhiteboardState.update { state ->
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
        val wb = _personalWhiteboardState.value
        val allStrokes = wb.activeStrokes
        val candidateStrokes = if (targetStrokeIds.isNotEmpty()) {
            allStrokes.filter { it.id in targetStrokeIds }
        } else {
            allStrokes
        }
        app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.recognizeInkWithMetadata(
            strokes = candidateStrokes,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            onStatus = { msg -> _state.update { it.copy(inkStatusMessage = msg) } },
            onRecognized = { recognized, convertedIds, bounds ->
                val latestWb = _personalWhiteboardState.value
                val idSet = convertedIds.toSet()
                val sourceInk = candidateStrokes.filter { it.id in idSet }
                val textStyle = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.deriveInkTextStyle(sourceInk, bounds, canvasHeightPx)
                val uid = app.omkar.lockedin.nativeui.ui.rooms.PresenceAuth.getUid(getApplication()).ifBlank { app.omkar.lockedin.nativeui.ui.rooms.PresenceAuth.getOrCreateGuestUid(getApplication()) }
                val textStroke = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.newStroke(
                    colorArgb = textStyle?.colorArgb ?: latestWb.selectedColorArgb,
                    thickness = textStyle?.fontSizePx ?: latestWb.strokeThickness.coerceIn(16f, 72f),
                    points = listOf(
                        app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint(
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
                    pushPersonalUndoSnapshot(latestWb.personalStrokes)
                    val replaced = (latestWb.personalStrokes.filterNot { it.id in idSet } + textStroke).takeLast(300)
                    _personalWhiteboardState.update {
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
        val ctx = applicationContext
        app.omkar.lockedin.nativeui.ui.rooms.DigitalInkAndShapeHelper.recognizeTextFromImageFile(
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

    // ---- Whiteboard controls ----

    fun setWhiteboardMode(mode: WhiteboardMode) {
        _personalWhiteboardState.update { it.copy(mode = mode) }
    }

    fun setWhiteboardTool(tool: WhiteboardTool) {
        _personalWhiteboardState.update { it.copy(tool = tool) }
    }

    fun setWhiteboardColor(colorArgb: Long) {
        _personalWhiteboardState.update { state ->
            val nextTool = if (state.tool == WhiteboardTool.ERASER) WhiteboardTool.PEN else state.tool
            state.copy(selectedColorArgb = colorArgb, tool = nextTool)
        }
    }

    fun setPenStyle(penStyle: PenStyle) {
        _personalWhiteboardState.update { it.copy(penStyle = penStyle, tool = WhiteboardTool.PEN) }
    }

    fun setEraserMode(eraserMode: EraserMode) {
        _personalWhiteboardState.update { it.copy(eraserMode = eraserMode, tool = WhiteboardTool.ERASER) }
    }

    fun setStrokeThickness(thickness: Float) {
        val clamped = thickness.coerceIn(1f, 24f)
        _personalWhiteboardState.update { it.copy(strokeThickness = clamped) }
    }

    fun addCustomColorSwatch(colorArgb: Long) {
        val ctx = applicationContext
        val currentPrefs = _state.value.notebookPreferences
        val updatedSwatches = (listOf(colorArgb) + currentPrefs.customColorSwatches).distinct().take(12)
        val nextPrefs = currentPrefs.copy(customColorSwatches = updatedSwatches)
        NotesStorage.saveNotebookPreferences(ctx, nextPrefs)
        _state.update { it.copy(notebookPreferences = nextPrefs) }
        _personalWhiteboardState.update { state ->
            val nextTool = if (state.tool == WhiteboardTool.ERASER) WhiteboardTool.PEN else state.tool
            state.copy(
                selectedColorArgb = colorArgb,
                customColorSwatches = updatedSwatches,
                tool = nextTool
            )
        }
    }

    fun setPaperBackgroundColor(colorArgb: Long) {
        _personalWhiteboardState.update { it.copy(paperBackgroundArgb = colorArgb) }
        val deck = _state.value.activeDeck
        if (deck != null) {
            val updatedDeck = deck.copy(paperBackgroundArgb = colorArgb, updatedAtMs = System.currentTimeMillis())
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _state.update { it.copy(activeDeck = updatedDeck) }
        }
    }

    fun cycleWhiteboardGrid() {
        val entries = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardGridMode.entries
        val cur = _personalWhiteboardState.value.gridMode
        val next = entries[(entries.indexOf(cur) + 1) % entries.size]
        setWhiteboardGridMode(next)
    }

    fun setWhiteboardGridMode(gridMode: WhiteboardGridMode) {
        _personalWhiteboardState.update { it.copy(gridMode = gridMode) }
        val deck = _state.value.activeDeck
        if (deck != null) {
            val updatedDeck = deck.copy(defaultGridMode = gridMode, updatedAtMs = System.currentTimeMillis())
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _state.update { it.copy(activeDeck = updatedDeck) }
        }
    }

    fun toggleZoomWindow() {
        _personalWhiteboardState.update { it.copy(zoomWindowEnabled = !it.zoomWindowEnabled, zoomWindowMinimized = false) }
    }

    fun toggleZoomWindowMinimized() {
        _personalWhiteboardState.update { it.copy(zoomWindowMinimized = !it.zoomWindowMinimized) }
    }

    fun setZoomDockScale(scale: Float) {
        _personalWhiteboardState.update { it.copy(zoomDockScale = scale.coerceIn(1.5f, 4.0f)) }
    }

    fun toggleZoomAutoAdvance() {
        _personalWhiteboardState.update { it.copy(zoomAutoAdvance = !it.zoomAutoAdvance) }
    }

    fun updateZoomViewfinder(vf: app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.ZoomViewfinder) {
        val isInfinite = _state.value.activeDeck?.isInfiniteCanvas == true
        _personalWhiteboardState.update {
            it.copy(zoomViewfinder = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.clampZoomViewfinder(vf, unrestricted = isInfinite))
        }
    }

    fun toggleRecallView() {
        _personalWhiteboardState.update { it.copy(recallViewEnabled = !it.recallViewEnabled) }
    }

    fun togglePalmGuard() {
        _personalWhiteboardState.update { it.copy(palmGuardEnabled = !it.palmGuardEnabled) }
    }

    fun cycleWhiteboardThickness() {
        _personalWhiteboardState.update { state ->
            val next = when {
                state.strokeThickness < 3.5f -> 6f
                state.strokeThickness < 7.5f -> 10f
                else -> 3f
            }
            state.copy(strokeThickness = next)
        }
    }

    // ---- Whiteboard undo/redo ----

    private val personalUndoSnapshots = ArrayDeque<List<app.omkar.lockedin.nativeui.ui.rooms.SharedStroke>>()
    private val personalRedoSnapshots = ArrayDeque<List<app.omkar.lockedin.nativeui.ui.rooms.SharedStroke>>()

    // ---- Export ----

    fun flushPendingNotebookWrites() {
        // Persist current personal strokes and active deck
        val deckToWrite = snapshotActiveDeckFromPersonalBoard()
        val strokesJson = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.serializePersonalStrokes(_personalWhiteboardState.value.personalStrokes)
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = applicationContext
            ctx.getSharedPreferences("lockedin_personal_whiteboard_v1", Context.MODE_PRIVATE)
                .edit()
                .putString("personal_strokes_json", strokesJson)
                .apply()
            if (deckToWrite != null) {
                NotesStorage.saveDeck(ctx, deckToWrite)
            }
        }
    }

    private fun snapshotActiveDeckFromPersonalBoard(): NoteDeck? {
        val deck = _state.value.activeDeck ?: return null
        val idx = deck.safePageIndex
        val nextPages = deck.pages.mapIndexed { i, page ->
            if (i == idx) page.copy(strokes = _personalWhiteboardState.value.personalStrokes, redoStack = _personalWhiteboardState.value.personalRedoStack) else page
        }
        val updatedDeck = deck.copy(pages = nextPages, updatedAtMs = System.currentTimeMillis())
        _state.update { it.copy(activeDeck = updatedDeck) }
        return updatedDeck
    }

    private fun syncActiveDeckFromPersonalBoard() {
        val updatedDeck = snapshotActiveDeckFromPersonalBoard() ?: return
        flushPendingNotebookWrites()
    }

    private fun persistPersonalWhiteboard() {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = applicationContext
            val latest = app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel.serializePersonalStrokes(_personalWhiteboardState.value.personalStrokes)
            ctx.getSharedPreferences("lockedin_personal_whiteboard_v1", Context.MODE_PRIVATE)
                .edit()
                .putString("personal_strokes_json", latest)
                .apply()
        }
    }

    private val applicationContext: Context
        get() = application.getApplicationContext()
}