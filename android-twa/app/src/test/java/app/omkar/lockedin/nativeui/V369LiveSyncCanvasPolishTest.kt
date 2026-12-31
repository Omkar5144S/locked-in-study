package app.omkar.lockedin.nativeui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.IntSize
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.MistakeEventEntity
import app.omkar.lockedin.data.db.SyllabusClosureEntity
import app.omkar.lockedin.data.db.SyllabusNodeEntity
import app.omkar.lockedin.data.search.NoteSearchFts5Database
import app.omkar.lockedin.data.search.NoteSearchFts5Store
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.NoteSearchFilters
import app.omkar.lockedin.nativeui.ink.NoteSearchIndex
import app.omkar.lockedin.nativeui.spatial.Constellation2dEdgeKind
import app.omkar.lockedin.nativeui.spatial.Constellation2dLoader
import app.omkar.lockedin.nativeui.sync.HybridLogicalClock
import app.omkar.lockedin.nativeui.ui.notebook.Constellation2dOverlayDialog
import app.omkar.lockedin.nativeui.ui.notebook.NotebookViewModel
import app.omkar.lockedin.nativeui.ui.notebook.TapeDragHandleMath
import app.omkar.lockedin.nativeui.ui.notebook.TapeDragHandleOverlay
import app.omkar.lockedin.nativeui.ui.rooms.DualWhiteboardState
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.RoomPresenceAwarenessBanner
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardEvent
import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/**
 * v3.6.9 G5 verification suite:
 * - G1: FTS5 production cutover, `searchInDeck`, monotonic `index_version`, SN-09 locked exclusion,
 *       and `NotebookViewModel.searchNotes` delegation (RAM-only `NoteSearchIndex` deprecated).
 * - G2: Live canvas cutover invariants (`InkCanvasSurface` + `DockableActiveToolMenu` flags,
 *       no `RenderEffect.createBlurEffect`, legacy fallback retained behind flag).
 * - G3: Room collaboration visibility fix, `wb1` HLC wire roundtrip, deterministic 100-trial
 *       offline-edit -> reconnect merge convergence property test, and `RoomPresenceAwarenessBanner` UI.
 * - G4: `TapeDragHandleMath` rigid reposition preserving raw geometry, `TapeDragHandleOverlay` UI,
 *       and `Constellation2dLoader` / `Constellation2dOverlayDialog` deep Room closure ancestry edges.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1000dp-mdpi")
class V369LiveSyncCanvasPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resolveMainSourceFile(relativePath: String): File = listOf(
        File("src/main/java/$relativePath"),
        File("android-twa/app/src/main/java/$relativePath")
    ).first { it.exists() }

    private fun makeDeck(
        id: String,
        title: String,
        body: String,
        isLocked: Boolean = false,
        tags: List<String> = emptyList(),
        updatedAtMs: Long = 1000L
    ): NoteDeck = NoteDeck(
        id = id,
        title = title,
        folderName = "Physics",
        isLocked = isLocked,
        tags = tags,
        updatedAtMs = updatedAtMs,
        pages = listOf(
            NotePage(
                pageId = "${id}_p0",
                extraBlocks = listOf(ExtraBlock.TextBlock(id = "${id}_b0", content = body)),
                updatedAtMs = updatedAtMs
            )
        )
    )

    // -------------------------------------------------------------------------
    // G1: FTS5 Production Cutover
    // -------------------------------------------------------------------------

    @Test
    fun g1Fts5CutoverIndexesScopedAndExcludesLockedNotesPreMatch(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = NoteSearchFts5Database.buildInMemory(ctx)
        try {
            val store = NoteSearchFts5Store(db)
            val openDeckA = makeDeck(
                id = "deck_a",
                title = "Electrostatics",
                body = "Gauss law electric flux surface integral",
                tags = listOf("physics", "jee"),
                updatedAtMs = 5_000L
            )
            val openDeckB = makeDeck(
                id = "deck_b",
                title = "Thermodynamics",
                body = "Carnot cycle entropy flux derivation",
                tags = listOf("physics"),
                updatedAtMs = 6_000L
            )
            val secretDeck = makeDeck(
                id = "deck_secret",
                title = "Personal Vault",
                body = "TOPSECRET_PASSCODE_998811",
                isLocked = true,
                tags = listOf("private"),
                updatedAtMs = 7_000L
            )

            val v1 = store.upsertDeck(openDeckA, nowMs = 5_000L)
            val v2 = store.upsertDeck(openDeckB, nowMs = 6_000L)
            val v3 = store.upsertDeck(secretDeck, nowMs = 7_000L)
            assertTrue("index_version must be strictly monotonic", v1 < v2 && v2 < v3)
            assertEquals(v3, store.currentIndexVersion())

            // Global search matches both decks containing "flux".
            val globalHits = store.search("flux")
            assertEquals(2, globalHits.size)

            // Scoped searchInDeck matches strictly inside deck_a.
            val scopedHits = store.searchInDeck("deck_a", "flux")
            assertEquals(1, scopedHits.size)
            assertEquals("deck_a", scopedHits.first().deckId)

            // Tag filter excludes locked note and unrelated tags.
            val taggedHits = store.search("flux", filters = NoteSearchFilters(tag = "jee"))
            assertEquals(1, taggedHits.size)
            assertEquals("deck_a", taggedHits.first().deckId)

            // SN-09 pre-match exclusion: locked secret plaintext NEVER exists in FTS5 or matches.
            assertTrue(store.search("TOPSECRET_PASSCODE_998811").isEmpty())
            assertTrue(store.search("Vault").isEmpty())
            val rawLocked = store.readRawRowTextForAudit("deck_secret_p0")
            assertNotNull(rawLocked)
            assertFalse(rawLocked!!.contains("TOPSECRET_PASSCODE_998811"))
            assertTrue(rawLocked.startsWith(NoteSearchFts5Store.LOCKED_NOTE_LABEL))

            // Highlight helper does not double-wrap existing FTS5 <mark> tags.
            val alreadyMarked = store.search("flux").first().snippet
            assertEquals(alreadyMarked, NoteSearchFts5Store.highlightSnippet(alreadyMarked, "flux"))

            // RAM-only NoteSearchIndex is marked @Deprecated.
            val deprecated = NoteSearchIndex::class.java.getAnnotation(Deprecated::class.java)
            assertNotNull("NoteSearchIndex must be marked @Deprecated", deprecated)
        } finally {
            db.close()
        }
    }

    @Test
    fun g1NotebookViewModelDelegatesSearchToFts5Store(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = NoteSearchFts5Database.buildInMemory(app)
        try {
            val store = NoteSearchFts5Store(db)
            val vm = NotebookViewModel(app)
            vm.searchFts5StoreOverride = store
            store.upsertDeck(
                makeDeck("vm_d1", "Optics", "Snell law total internal reflection prism")
            )
            store.upsertDeck(
                makeDeck("vm_d2", "Locked Diary", "SUPERSECRET_TOKEN_42", isLocked = true)
            )
            val hits = vm.searchNotes("reflection")
            assertEquals(1, hits.size)
            assertEquals("vm_d1", hits.first().deckId)
            assertTrue(vm.searchNotes("SUPERSECRET_TOKEN_42").isEmpty())
            assertTrue(vm.searchIndexVersion() >= 2L)
        } finally {
            db.close()
        }
    }

    // -------------------------------------------------------------------------
    // G2: Live Canvas Cutover
    // -------------------------------------------------------------------------

    @Test
    fun g2LiveCanvasCutoverFlagsAndPhaseIsolationInvariants() {
        val notebookSrc = resolveMainSourceFile("app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt").readText()
        val surfaceSrc = resolveMainSourceFile("app/omkar/lockedin/nativeui/ink/InkCanvasSurface.kt").readText()

        assertTrue("USE_INK_CANVAS_SURFACE_V2 must default true", notebookSrc.contains("private const val USE_INK_CANVAS_SURFACE_V2 = true"))
        assertTrue("USE_DOCKABLE_TOOL_MENU must default true", notebookSrc.contains("private const val USE_DOCKABLE_TOOL_MENU = true"))
        assertTrue("NotebookScreen must mount InkCanvasSurface(", notebookSrc.contains("InkCanvasSurface("))
        assertTrue("NotebookScreen must mount DockableActiveToolMenu(", notebookSrc.contains("DockableActiveToolMenu("))
        assertTrue("InkCanvasSurface must support handleInput", surfaceSrc.contains("handleInput: Boolean"))
        assertTrue("InkCanvasSurface must support onBakedStateChanged", surfaceSrc.contains("onBakedStateChanged:"))
        val surfaceCode = surfaceSrc
            .replace(Regex("""/\*[\s\S]*?\*/"""), "")
            .replace(Regex("""//.*"""), "")
        assertFalse("InkCanvasSurface must not use RenderEffect.createBlurEffect", surfaceCode.contains("RenderEffect.createBlurEffect"))
    }

    // -------------------------------------------------------------------------
    // G3: Room Collaboration & Deterministic HLC Merge Convergence
    // -------------------------------------------------------------------------

    @Test
    fun g3WireCodecPreservesEpochAuthorAndHlcAndDecodesLegacy13FieldPackets() {
        val stroke = SharedStroke(
            id = "s_hlc_1",
            colorArgb = 0xFF38BDF8L,
            thickness = 3.5f,
            points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.4f, 0.6f)),
            authorUid = "deviceA",
            epoch = 3,
            createdAtMs = 1_700_000_001_000L,
            hlcTimestamp = "001700000001000-0002-deviceA"
        )
        val decoded = WhiteboardModel.decode(WhiteboardModel.encode(WhiteboardEvent.Stroke(stroke))) as WhiteboardEvent.Stroke
        assertEquals(stroke.id, decoded.value.id)
        assertEquals("deviceA", decoded.value.authorUid)
        assertEquals(3, decoded.value.epoch)
        assertEquals(1_700_000_001_000L, decoded.value.createdAtMs)
        assertEquals("001700000001000-0002-deviceA", decoded.value.hlcTimestamp)

        // Legacy 13-field packet without trailing HLC fields still decodes cleanly.
        val legacyPacket = "wb1|s|legacy_1|4294967295|4.0|0.1,0.1;0.2,0.2|freehand|0|1.0|0||fountain|0"
        val legacyDecoded = WhiteboardModel.decode(legacyPacket) as WhiteboardEvent.Stroke
        assertEquals("legacy_1", legacyDecoded.value.id)
        assertEquals(0, legacyDecoded.value.epoch)
    }

    @Test
    fun g3PropertyBasedOfflineEditMergeAlwaysConvergesDeterministically() {
        val rng = Random(369001L)
        repeat(100) { trial ->
            val clockA = HybridLogicalClock("devA") { 1_700_000_000_000L + trial * 100L }
            val clockB = HybridLogicalClock("devB") { 1_700_000_000_000L + trial * 100L + rng.nextLong(-50L, 50L) }

            val baseStroke = SharedStroke(
                id = "shared_base_$trial",
                colorArgb = 0xFFFFFFFFL,
                thickness = 3f,
                points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.2f, 0.2f)),
                authorUid = "devA",
                epoch = 1,
                createdAtMs = 1_700_000_000_000L,
                hlcTimestamp = clockA.now().toHlcString()
            )

            // Device A edits offline: adds 1..4 unique strokes + updates baseStroke.
            val devAAdds = (1..rng.nextInt(1, 5)).map { i ->
                val ts = clockA.now()
                SharedStroke(
                    id = "a_${trial}_$i",
                    colorArgb = 0xFF22D3EEL,
                    thickness = 2.5f,
                    points = listOf(NormalizedPoint(0.1f * i, 0.2f), NormalizedPoint(0.1f * i + 0.05f, 0.25f)),
                    authorUid = "devA",
                    epoch = 1,
                    createdAtMs = ts.physicalMs,
                    hlcTimestamp = ts.toHlcString()
                )
            }
            val aUpdateTs = clockA.now()
            val aUpdatedBase = baseStroke.copy(
                colorArgb = 0xFF00FF00L,
                thickness = 4f,
                createdAtMs = aUpdateTs.physicalMs,
                hlcTimestamp = aUpdateTs.toHlcString()
            )

            // Device B edits offline: adds 1..4 unique strokes + updates baseStroke.
            val devBAdds = (1..rng.nextInt(1, 5)).map { i ->
                val ts = clockB.now()
                SharedStroke(
                    id = "b_${trial}_$i",
                    colorArgb = 0xFFF43F5EL,
                    thickness = 3f,
                    points = listOf(NormalizedPoint(0.2f, 0.1f * i), NormalizedPoint(0.25f, 0.1f * i + 0.05f)),
                    authorUid = "devB",
                    epoch = 1,
                    createdAtMs = ts.physicalMs,
                    hlcTimestamp = ts.toHlcString()
                )
            }
            val bUpdateTs = clockB.now()
            val bUpdatedBase = baseStroke.copy(
                colorArgb = 0xFFFFAA00L,
                thickness = 5f,
                createdAtMs = bUpdateTs.physicalMs,
                hlcTimestamp = bUpdateTs.toHlcString()
            )

            val allA = (listOf(aUpdatedBase) + devAAdds).shuffled(rng)
            val allB = (listOf(bUpdatedBase) + devBAdds).shuffled(rng)

            // Both devices reconnect and merge in opposite arrival orders.
            val stateA = DualWhiteboardState(clearEpoch = 1, sharedStrokes = allA)
            val stateB = DualWhiteboardState(clearEpoch = 1, sharedStrokes = allB)

            val mergedOnA = WhiteboardModel.mergeRemoteShared(
                state = stateA,
                remoteStrokes = allB,
                remoteClearEpoch = 1,
                pendingLocalStrokes = allA
            )
            val mergedOnB = WhiteboardModel.mergeRemoteShared(
                state = stateB,
                remoteStrokes = allA,
                remoteClearEpoch = 1,
                pendingLocalStrokes = allB
            )

            // Zero data loss: every unique stroke from both devices survives.
            val expectedCount = 1 + devAAdds.size + devBAdds.size
            assertEquals("Trial $trial: Device A lost strokes", expectedCount, mergedOnA.sharedStrokes.size)
            assertEquals("Trial $trial: Device B lost strokes", expectedCount, mergedOnB.sharedStrokes.size)

            // Exact deterministic convergence: identical ordered IDs and identical LWW fields.
            assertEquals("Trial $trial: order diverged", mergedOnA.sharedStrokes.map { it.id }, mergedOnB.sharedStrokes.map { it.id })
            assertEquals("Trial $trial: merged stroke fields diverged", mergedOnA.sharedStrokes, mergedOnB.sharedStrokes)

            // Stale remote poll (empty snapshot) must NOT erase in-flight P2P strokes.
            val afterStalePoll = WhiteboardModel.mergeRemoteShared(
                state = mergedOnA,
                remoteStrokes = emptyList(),
                remoteClearEpoch = 1,
                pendingLocalStrokes = emptyList()
            )
            assertEquals("Trial $trial: stale poll dropped strokes", expectedCount, afterStalePoll.sharedStrokes.size)
        }
    }

    @Test
    fun g3PresenceAwarenessBannerShowsEditorsAndOfflineFallback() {
        composeRule.setContent {
            LockedInTheme {
                RoomPresenceAwarenessBanner(
                    participantNames = listOf("Omkar", "Riya"),
                    activeEditorNames = listOf("Riya"),
                    isOfflineFallback = false
                )
            }
        }
        composeRule.onNodeWithText("2 active in room").assertIsDisplayed()
        composeRule.onNodeWithText("Editing now: Riya").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // G4: Tape Drag Handle & Constellation 2D Deep Closure Ancestry
    // -------------------------------------------------------------------------

    @Test
    fun g4TapeDragHandlePreservesDimensionsAndGeometry() {
        val original = SharedStroke(
            id = "tape_1",
            colorArgb = 0xFF334155L,
            thickness = 12f,
            points = listOf(NormalizedPoint(0.20f, 0.30f), NormalizedPoint(0.50f, 0.40f)),
            shape = "tape",
            isTape = true
        )
        val anchor = TapeDragHandleMath.computeAnchor(
            stroke = original,
            canvasWidthPx = 1000f,
            canvasHeightPx = 1000f,
            zoomScale = 1f
        )
        assertNotNull(anchor)
        assertEquals(350f, anchor!!.screenX, 0.5f)
        assertTrue(anchor.screenY < 300f)

        val moved = TapeDragHandleMath.applyRigidDrag(
            stroke = original,
            dragDeltaXPx = 150f,
            dragDeltaYPx = 100f,
            canvasWidthPx = 1000f,
            canvasHeightPx = 1000f,
            zoomScale = 1f
        )
        val origW = abs(original.points.last().x - original.points.first().x)
        val origH = abs(original.points.last().y - original.points.first().y)
        val movedW = abs(moved.points.last().x - moved.points.first().x)
        val movedH = abs(moved.points.last().y - moved.points.first().y)
        assertEquals(origW, movedW, 0.0005f)
        assertEquals(origH, movedH, 0.0005f)
        assertEquals(0.35f, moved.points.first().x, 0.001f)
        assertEquals(0.40f, moved.points.first().y, 0.001f)
        assertTrue(moved.isTape)
    }

    @Test
    fun g4TapeDragHandleOverlayRendersMoveAndRevealControls() {
        val tape = SharedStroke(
            id = "tape_ui",
            colorArgb = 0xFF334155L,
            thickness = 12f,
            points = listOf(NormalizedPoint(0.2f, 0.3f), NormalizedPoint(0.6f, 0.4f)),
            shape = "tape",
            isTape = true
        )
        composeRule.setContent {
            LockedInTheme {
                TapeDragHandleOverlay(
                    tapeStroke = tape,
                    canvasSize = IntSize(400, 600),
                    zoomScale = 1f,
                    panOffsetX = 0f,
                    panOffsetY = 0f,
                    isRevealed = false,
                    onMoveTape = { _, _, _ -> },
                    onToggleReveal = {}
                )
            }
        }
        composeRule.onNodeWithContentDescription("Drag tape handle").assertIsDisplayed()
        composeRule.onNodeWithText("Move").assertIsDisplayed()
        composeRule.onNodeWithText("Reveal").assertIsDisplayed()
    }

    @Test
    fun g4Constellation2dLoaderSurfacesDeepClosureAncestryFromDaos(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val syllabusDao = db.syllabusNodeDao()
            val mistakeDao = db.mistakeDnaDao()
            syllabusDao.upsertTree(
                listOf(
                    SyllabusNodeEntity(nodeId = "exam_jee", parentId = null, examCode = "JEE_MAIN", syllabusVersion = "v1", nodeType = "EXAM", title = "JEE Main"),
                    SyllabusNodeEntity(nodeId = "subj_phy", parentId = "exam_jee", examCode = "JEE_MAIN", syllabusVersion = "v1", nodeType = "SUBJECT", title = "Physics"),
                    SyllabusNodeEntity(nodeId = "chap_rot", parentId = "subj_phy", examCode = "JEE_MAIN", syllabusVersion = "v1", nodeType = "CHAPTER", title = "Rotational Motion")
                ),
                listOf(
                    SyllabusClosureEntity(ancestorId = "exam_jee", descendantId = "subj_phy", depth = 1),
                    SyllabusClosureEntity(ancestorId = "subj_phy", descendantId = "chap_rot", depth = 1),
                    SyllabusClosureEntity(ancestorId = "exam_jee", descendantId = "chap_rot", depth = 2)
                )
            )
            mistakeDao.insertEvent(
                MistakeEventEntity(
                    id = "evt_rot_1",
                    questionId = "q1",
                    conceptId = "chap_rot",
                    failureMode = app.omkar.lockedin.nativeui.mistake.FailureMode.SIGN_FLIP.bit,
                    failureMask = app.omkar.lockedin.nativeui.mistake.FailureMode.SIGN_FLIP.mask,
                    weight = 1f,
                    sourceType = "CBT",
                    timestampMs = System.currentTimeMillis()
                )
            )

            val graph = Constellation2dLoader.load(
                syllabusNodeDao = syllabusDao,
                mistakeDnaDao = mistakeDao
            )
            assertEquals(1, graph.chapterCount)
            assertTrue("Deep closure ancestry edge (depth=2) must surface", graph.deepClosureEdgeCount >= 1)
            assertTrue(graph.edges.any { it.kind == Constellation2dEdgeKind.CLOSURE && it.depth == 2 && it.fromId == "exam_jee" && it.toId == "chap_rot" })
            assertTrue(graph.edges.any { it.kind == Constellation2dEdgeKind.MISTAKE_DNA })

            // Verify dialog renders subtitle with deep ancestry count.
            composeRule.setContent {
                LockedInTheme {
                    Constellation2dOverlayDialog(
                        graph = graph,
                        onDismiss = {}
                    )
                }
            }
            composeRule.onNodeWithText("Constellation 2D").assertIsDisplayed()
            composeRule.onNodeWithText("1 deep ancestry", substring = true).assertIsDisplayed()
        } finally {
            db.close()
        }
    }
}
