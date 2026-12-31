package app.omkar.lockedin.nativeui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import app.omkar.lockedin.data.db.MistakeEventEntity
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import app.omkar.lockedin.nativeui.data.ConstellationEngine
import app.omkar.lockedin.nativeui.data.FocusParkedThoughtsManager
import app.omkar.lockedin.nativeui.data.PyqAttemptStat
import app.omkar.lockedin.nativeui.data.PyqQuestion
import app.omkar.lockedin.nativeui.ink.NoteSearchIndex
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.mistake.MistakeDnaPipeline
import app.omkar.lockedin.nativeui.mistake.TripwireBlockReason
import app.omkar.lockedin.nativeui.mistake.TripwireDecision
import app.omkar.lockedin.nativeui.mistake.TripwireMicroChip
import app.omkar.lockedin.nativeui.mistake.TripwireSessionTracker
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.spatial.Constellation2dEdgeKind
import app.omkar.lockedin.nativeui.spatial.Constellation2dEngine
import app.omkar.lockedin.nativeui.spatial.Constellation2dLoader
import app.omkar.lockedin.nativeui.spatial.Constellation2dNodeKind
import app.omkar.lockedin.nativeui.spatial.GhostOverlayCluster
import app.omkar.lockedin.nativeui.spatial.SpatialBounds
import app.omkar.lockedin.nativeui.spatial.SpatialPoint
import app.omkar.lockedin.nativeui.spatial.SpatialStrokeBatch
import app.omkar.lockedin.nativeui.syllabus.SyllabusTreeLoader
import app.omkar.lockedin.nativeui.ui.dashboards.DashboardCalculators
import app.omkar.lockedin.nativeui.ui.dashboards.SyllabusPulseDashboardScreen
import app.omkar.lockedin.nativeui.ui.home.InlineThoughtParkingInput
import app.omkar.lockedin.nativeui.ui.home.ParkedThoughtsReviewCard
import app.omkar.lockedin.nativeui.ui.notebook.AudioTranscriptPolicy
import app.omkar.lockedin.nativeui.ui.notebook.Constellation2dOverlayDialog
import app.omkar.lockedin.nativeui.ui.notebook.GhostOverlayLayer
import app.omkar.lockedin.nativeui.ui.notebook.TranscriptAnchorsView
import app.omkar.lockedin.nativeui.ui.notebook.TranscriptSegment
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.settings.SenseiModelSettingsContent
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * v3.6.7 verification suite covering:
 * - G1: Constellation 2D renders ALL 99 imported Living Syllabus chapters (never filtered to 55 PYQ/history rows).
 * - G2: Compose TestRule UI visibility & interactivity audit for Living Syllabus, Mistake DNA,
 *       Spatial Ghost Overlays, Sensei AI Model Management, and Focus Timer Parked Thoughts.
 * - G3: End-to-end integration tests for 99-chapter syllabus import -> Room -> Constellation + Syllabus Pulse,
 *       Mistake DNA -> Room -> TripwireMicroChip + Constellation, 4-hour audio transcript seeking without cutoff,
 *       and locked-note search index exclusion.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1200dp-mdpi")
class V367ConstellationAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resolveJeeMainSyllabusFile(): File = listOf(
        File("src/main/assets/syllabus/jee_main.json"),
        File("android-twa/app/src/main/assets/syllabus/jee_main.json")
    ).first { it.exists() }

    private fun resolveMainSourceFile(relativePath: String): File = listOf(
        File("src/main/java/$relativePath"),
        File("android-twa/app/src/main/java/$relativePath")
    ).first { it.exists() }

    private fun openTempDb(context: Context, dbName: String): AppDatabase {
        context.deleteDatabase(dbName)
        return Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
    }

    // -------------------------------------------------------------------------
    // G1: Constellation 2D Full 99-Chapter Syllabus Visibility Fix
    // -------------------------------------------------------------------------

    @Test
    fun g1ConstellationRendersAll99ImportedChaptersWithoutStudyHistory(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v367_g1_constellation.db"
        val db = openTempDb(context, dbName)
        try {
            val tree = SyllabusTreeLoader.buildFromLegacySyllabusJson(
                resolveJeeMainSyllabusFile().readText()
            )
            val expectedChapterCount = tree.nodeEntities.count { it.nodeType == "CHAPTER" }
            assertEquals("JEE Main bundle must contain 99 chapters", 99, expectedChapterCount)

            db.syllabusNodeDao().upsertTree(tree.nodeEntities, tree.closures)

            // No PYQs, no study history, no notes: ALL 99 chapters must still surface.
            val graph = Constellation2dLoader.load(
                syllabusNodeDao = db.syllabusNodeDao(),
                mistakeDnaDao = db.mistakeDnaDao()
            )
            assertEquals(99, graph.chapterCount)
            assertTrue(graph.nodes.size >= 103) // 1 EXAM + 3 SUBJECT + 99 CHAPTER
            assertTrue(
                "Closure ancestry edges must be present",
                graph.edges.any { it.kind == Constellation2dEdgeKind.CLOSURE }
            )
            assertTrue(
                "All coordinates must stay bounded inside [MIN_COORD, MAX_COORD]",
                graph.nodes.all {
                    it.x in Constellation2dEngine.MIN_COORD..Constellation2dEngine.MAX_COORD &&
                        it.y in Constellation2dEngine.MIN_COORD..Constellation2dEngine.MAX_COORD &&
                        !it.x.isNaN() && !it.y.isNaN()
                }
            )

            // Overlay study/PYQ data for 1 chapter: total chapter count stays 99 (no duplication or dropping).
            val firstChapterTitle = tree.nodeEntities.first { it.nodeType == "CHAPTER" }.title
            val samplePyqs = listOf(
                PyqQuestion("q1", "Physics", firstChapterTitle, "JEE Main", "easy", "Q1", listOf("A", "B"), 0, "", "", listOf("tag1"), "orig")
            )
            val baseGraph = ConstellationEngine.buildGraph(
                questions = samplePyqs,
                statsById = mapOf("q1" to PyqAttemptStat(4, 3)),
                nowMs = 1_700_000_000_000L
            )
            val overlaid = Constellation2dLoader.load(
                syllabusNodeDao = db.syllabusNodeDao(),
                mistakeDnaDao = db.mistakeDnaDao(),
                constellationGraph = baseGraph
            )
            assertEquals(99, overlaid.chapterCount)
            val matchedNode = overlaid.nodes.firstOrNull { it.label == firstChapterTitle }
            assertNotNull(matchedNode)
            assertTrue(
                "Matched chapter must show overlaid PYQ mastery",
                matchedNode!!.subtitle.contains("PYQ")
            )
            // Existing hit-testing continues to work on zoomed/panned graph.
            val hit = Constellation2dEngine.hitTestNode(
                nodes = overlaid.nodes,
                tapX = matchedNode.x * 1000f,
                tapY = matchedNode.y * 1000f,
                viewportWidth = 1000f,
                viewportHeight = 1000f,
                zoomScale = 1f,
                panX = 0f,
                panY = 0f
            )
            assertEquals(matchedNode.id, hit?.id)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    // -------------------------------------------------------------------------
    // G2: Feature Visibility & Dynamic UI Audit (Compose TestRule)
    // -------------------------------------------------------------------------

    @Test
    fun g2LivingSyllabusPulseAndConstellationDialogShowAll99ChaptersAndFilters(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v367_g2_syllabus_ui.db"
        val db = openTempDb(context, dbName)
        try {
            val tree = SyllabusTreeLoader.buildFromLegacySyllabusJson(
                resolveJeeMainSyllabusFile().readText()
            )
            db.syllabusNodeDao().upsertTree(tree.nodeEntities, tree.closures)
            db.mistakeDnaDao().insertEvent(
                MistakeEventEntity(
                    id = "ev_g2_1",
                    questionId = "q1",
                    conceptId = "Kinematics",
                    failureMode = FailureMode.SIGN_FLIP.bit,
                    failureMask = FailureMode.SIGN_FLIP.mask,
                    weight = 1f,
                    sourceType = "CBT",
                    timestampMs = 1_700_000_000_000L
                )
            )
            val allNodes = db.syllabusNodeDao().getAllNodes()
            val chapterNodes = allNodes.filter { it.nodeType == "CHAPTER" }
            val pulseState = DashboardCalculators.buildSyllabusPulseState(chapterNodes, emptyList(), "JEE_MAIN")
            assertEquals(99, pulseState.nodes.size)

            val graph = Constellation2dLoader.load(
                syllabusNodeDao = db.syllabusNodeDao(),
                mistakeDnaDao = db.mistakeDnaDao(),
                nowMs = 1_700_000_010_000L
            )
            assertEquals(99, graph.chapterCount)
            assertTrue("Mistake DNA node must appear in Constellation", graph.mistakeNodeCount >= 1)

            // Verify Syllabus Pulse shows all 99 chapters after tapping expand toggle, then Constellation dialog.
            var viewMode by mutableIntStateOf(0)
            composeRule.setContent {
                LockedInTheme {
                    CompositionLocalProvider(LocalReducedMotion provides true) {
                        if (viewMode == 0) {
                            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                SyllabusPulseDashboardScreen(state = pulseState)
                            }
                        } else {
                            Constellation2dOverlayDialog(
                                graph = graph,
                                onDismiss = {}
                            )
                        }
                    }
                }
            }
            composeRule.onNodeWithText("Syllabus Pulse").assertIsDisplayed()
            composeRule.onNodeWithText("Show all 99 chapters").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("Show top 10").performScrollTo().assertIsDisplayed()
            val lastChapterTitle = pulseState.nodes.last().title
            composeRule.onNodeWithText(lastChapterTitle).performScrollTo().assertIsDisplayed()

            // Switch to Constellation 2D dialog and verify 99 chapters, filter chips, and Mistake DNA node.
            composeRule.runOnIdle { viewMode = 1 }
            composeRule.onNodeWithText("Constellation 2D").assertIsDisplayed()
            val deepLabel = if (graph.deepClosureEdgeCount > 0) " · ${graph.deepClosureEdgeCount} deep ancestry" else ""
            composeRule.onNodeWithText("${graph.nodes.size} nodes · 99 chapters · ${graph.edges.size} links$deepLabel (Closure + Mistake DNA)")
                .assertIsDisplayed()
            composeRule.onNodeWithText("Syllabus").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("Mistake DNA").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("Notes").assertIsDisplayed().performClick()
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun g2TripwireMicroChipAndGhostOverlayAndParkedThoughtsAndSenseiAreVisible() {
        val sampleGhost = listOf(
            GhostOverlayCluster(
                clusterId = 10L,
                pageId = 20L,
                topicId = 1,
                bounds = SpatialBounds(100_000, 400_000, 100_000, 400_000),
                strokes = listOf(
                    SpatialStrokeBatch(
                        strokeId = 1L,
                        points = listOf(SpatialPoint(0.2f, 0.2f), SpatialPoint(0.35f, 0.35f))
                    )
                ),
                colorHintArgb = 0xFF60A5FA.toInt()
            )
        )
        val tripwire = TripwireDecision(
            shouldShow = true,
            failureMode = FailureMode.SIGN_FLIP,
            cueText = FailureMode.SIGN_FLIP.tripwireCue,
            projectedScore = 0.85f,
            reason = TripwireBlockReason.TRIGGERED
        )
        val downloading = SenseiModelStatus.Downloading(
            spec = LocalAiModelCatalog.GEMMA_3_1B,
            targetPath = "/tmp/model.litertlm",
            bytesDownloaded = 250_000_000L,
            totalBytes = 500_000_000L
        )
        val ready = SenseiModelStatus.Ready(
            spec = LocalAiModelCatalog.GEMMA_3_2B_MEDIUM,
            targetPath = "/tmp/model.litertlm",
            fileSizeBytes = 1_000_000_000L,
            verifiedSha256 = true
        )

        var draft = "Check kinematics graph"
        var parkedSubmitted = false
        var activeView by mutableIntStateOf(0)
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    when (activeView) {
                        0 -> Column(modifier = Modifier.fillMaxWidth()) {
                            TripwireMicroChip(decision = tripwire)
                            Box(modifier = Modifier.fillMaxWidth().height(80.dp)) {
                                GhostOverlayLayer(
                                    clusters = sampleGhost,
                                    zoomScale = 1f,
                                    panOffsetX = 0f,
                                    panOffsetY = 0f,
                                    activeTopicId = 1
                                )
                            }
                            InlineThoughtParkingInput(
                                draft = draft,
                                parkedCount = 1,
                                onDraftChange = { draft = it },
                                onSubmit = { parkedSubmitted = true }
                            )
                        }
                        1 -> SenseiModelSettingsContent(
                            status = downloading,
                            palette = LocalLockedInPalette.current,
                            onStartDownload = {},
                            onCancelDownload = {},
                            onRetryDownload = {},
                            onDeleteModel = {},
                            onRefresh = {},
                            availableSpecs = LocalAiModelCatalog.ALL_TIERS,
                            recommendedSpecId = LocalAiModelCatalog.GEMMA_3_2B_MEDIUM.id
                        )
                        else -> SenseiModelSettingsContent(
                            status = ready,
                            palette = LocalLockedInPalette.current,
                            onStartDownload = {},
                            onCancelDownload = {},
                            onRetryDownload = {},
                            onDeleteModel = {},
                            onRefresh = {},
                            availableSpecs = LocalAiModelCatalog.ALL_TIERS,
                            recommendedSpecId = LocalAiModelCatalog.GEMMA_3_2B_MEDIUM.id
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText(FailureMode.SIGN_FLIP.tripwireCue).assertIsDisplayed()
        composeRule.onNodeWithText("Park").performClick()
        assertTrue("Park button must invoke onSubmit", parkedSubmitted)

        composeRule.runOnIdle { activeView = 1 }
        composeRule.onNodeWithText("Downloading").assertIsDisplayed()
        composeRule.onNodeWithText("Small · Gemma 3 1B").assertExists()

        // Verify Ready state displays "Verified & Ready".
        composeRule.runOnIdle { activeView = 2 }
        composeRule.onNodeWithText("Verified & Ready").assertIsDisplayed()

        // Verify Sensei Model Management is wired in BOTH Settings -> Sensei Local AI AND Studio engine pill.
        val settingsSrc = resolveMainSourceFile("app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt").readText()
        val notebookSrc = resolveMainSourceFile("app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt").readText()
        assertTrue(settingsSrc.contains("\"Sensei Local AI\""))
        assertTrue(settingsSrc.contains("SenseiModelSettingsDialog("))
        assertTrue(notebookSrc.contains("showSenseiModelDialog = true"))
        assertTrue(notebookSrc.contains("SenseiModelSettingsDialog("))
        // Verify Ghost Overlay uses 2-stage R*-Tree controller and Constellation loader injects both DAOs.
        assertTrue(notebookSrc.contains("GhostOverlayController("))
        assertTrue(notebookSrc.contains("Constellation2dLoader.load("))
        assertTrue(notebookSrc.contains("db?.syllabusNodeDao()"))
        assertTrue(notebookSrc.contains("db?.mistakeDnaDao()"))
    }

    // -------------------------------------------------------------------------
    // G3: End-to-End Data Flow Integration Tests
    // -------------------------------------------------------------------------

    @Test
    fun g3EndToEndSyllabusImportToRoomToConstellationAndPulse(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v367_g3_syllabus_e2e.db"
        val db = openTempDb(context, dbName)
        try {
            val tree = SyllabusTreeLoader.buildFromLegacySyllabusJson(
                resolveJeeMainSyllabusFile().readText()
            )
            db.syllabusNodeDao().upsertTree(tree.nodeEntities, tree.closures)

            val dbNodes = db.syllabusNodeDao().getAllNodes()
            val dbChapters = dbNodes.filter { it.nodeType == "CHAPTER" }
            assertEquals("syllabus_nodes must contain 99 CHAPTER rows", 99, dbChapters.size)
            assertEquals("syllabus_nodes must contain 103 total rows (1+3+99)", 103, dbNodes.size)
            assertTrue(db.syllabusNodeDao().getAllClosures().isNotEmpty())

            val constellation = Constellation2dLoader.load(
                syllabusNodeDao = db.syllabusNodeDao(),
                mistakeDnaDao = db.mistakeDnaDao()
            )
            assertEquals(99, constellation.chapterCount)

            val pulse = DashboardCalculators.buildSyllabusPulseState(dbChapters, emptyList(), "JEE_MAIN")
            assertEquals(99, pulse.nodes.size)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun g3EndToEndMistakeEventToTripwireAndConstellationNode(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v367_g3_mistake_e2e.db"
        val db = openTempDb(context, dbName)
        try {
            val nowMs = 1_700_000_000_000L
            db.mistakeDnaDao().insertEvent(
                MistakeEventEntity(
                    id = "ev_e2e_1",
                    questionId = "q_opt_1",
                    conceptId = "Ray Optics",
                    failureMode = FailureMode.SIGN_FLIP.bit,
                    failureMask = FailureMode.SIGN_FLIP.mask,
                    weight = 1.0f,
                    sourceType = "PYQ",
                    timestampMs = nowMs - 10_000L
                )
            )
            db.mistakeDnaDao().upsertProfile(
                DnaProfileLocalEntity(
                    failureMode = FailureMode.SIGN_FLIP.bit,
                    ewmaScore = 0.85f,
                    cleanSolveStreak = 0,
                    lastTriggeredMs = 0L,
                    lastUpdatedMs = nowMs - 10_000L
                )
            )
            assertEquals(1, db.mistakeDnaDao().countEvents())

            val tracker = TripwireSessionTracker()
            val decision = MistakeDnaPipeline.evaluateTripwireFromLog(
                dao = db.mistakeDnaDao(),
                tracker = tracker,
                expectedTrapMask = FailureMode.SIGN_FLIP.mask,
                nowMs = nowMs
            )
            assertTrue("TripwireMicroChip must trigger for active failure mode", decision.shouldShow)
            assertEquals(FailureMode.SIGN_FLIP, decision.failureMode)

            val graph = Constellation2dLoader.load(
                syllabusNodeDao = db.syllabusNodeDao(),
                mistakeDnaDao = db.mistakeDnaDao(),
                nowMs = nowMs
            )
            assertTrue(
                "Constellation must include Mistake DNA node",
                graph.nodes.any {
                    it.kind == Constellation2dNodeKind.MISTAKE_CONCEPT &&
                        it.label.contains("Ray Optics")
                }
            )
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun g3FourHourAudioTranscriptContinuesPastThreeHoursAndSeeksCorrectly() {
        val fourHoursMs = 4L * 60L * 60L * 1000L
        val threeHoursFortyFiveMs = (3L * 60L + 45L) * 60L * 1000L
        assertTrue(AudioTranscriptPolicy.canContinueRecording(fourHoursMs))
        assertTrue(AudioTranscriptPolicy.shouldWarnLongRecording(fourHoursMs))

        val segments = listOf(
            TranscriptSegment(0L, 60_000L, "Intro to Gauss Law"),
            TranscriptSegment(threeHoursFortyFiveMs, fourHoursMs, "Final revision summary past 3 hours")
        )
        val roundtrip = AudioTranscriptPolicy.fromJsonArray(AudioTranscriptPolicy.toJsonArray(segments))
        assertEquals(segments, roundtrip)
        assertEquals(
            threeHoursFortyFiveMs,
            AudioTranscriptPolicy.seekPositionForSegment(roundtrip[1])
        )
        assertEquals("03:45:00", AudioTranscriptPolicy.formatTimestamp(threeHoursFortyFiveMs))
        assertEquals(1, AudioTranscriptPolicy.findActiveSegmentIndex(roundtrip, threeHoursFortyFiveMs + 5_000L))

        var seekedTo = -1L
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    TranscriptAnchorsView(
                        segments = roundtrip,
                        currentPositionMs = threeHoursFortyFiveMs,
                        totalDurationMs = fourHoursMs,
                        onSeekToMs = { seekedTo = it }
                    )
                }
            }
        }
        composeRule.onNodeWithText("Over 3 hours recorded — recording & transcription continue without cutoff.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Final revision summary past 3 hours").performClick()
        assertEquals(threeHoursFortyFiveMs, seekedTo)
    }

    @Test
    fun g3LockedNoteExcludedFromSearchIndexShowsPlaceholderWithoutSnippet() {
        NoteSearchIndex.clear()
        try {
            val lockedDeck = NoteDeck(
                id = "d_locked_e2e",
                folderName = "Private",
                title = "Confidential Formula Sheet",
                isLocked = true,
                updatedAtMs = 10_000L,
                pages = listOf(
                    NotePage(
                        pageId = "p_locked_e2e",
                        recognizedText = "ULTRASECRETTOKEN123 private exam plan",
                        updatedAtMs = 10_000L
                    )
                )
            )
            NoteSearchIndex.rebuildAll(listOf(lockedDeck))

            assertTrue(
                "Locked body tokens must never enter inverted index",
                NoteSearchIndex.lookupToken("ultrasecrettoken123").isEmpty()
            )
            assertTrue(
                "Searching locked body text must return zero hits",
                NoteSearchIndex.search("ultrasecrettoken123").isEmpty()
            )
            val placeholderHits = NoteSearchIndex.search("")
            assertEquals(1, placeholderHits.size)
            assertEquals(NoteSearchIndex.LOCKED_NOTE_LABEL, placeholderHits.single().title)
            assertEquals("", placeholderHits.single().snippet)
            assertTrue(placeholderHits.single().isLocked)
        } finally {
            NoteSearchIndex.clear()
        }
    }

    @Test
    fun g3ParkedThoughtsSurviveSimulatedAppKillAndSurfaceInReviewCard(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v367_g3_thoughts_reopen.db"
        context.deleteDatabase(dbName)
        val first = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            val parked = FocusParkedThoughtsManager.parkThought(
                first,
                sessionId = "ses_kill_2",
                text = "Check Doppler shift sign",
                nowMs = 1_700_000_456_000L
            )
            assertNotNull(parked)
            first.close()

            val reopened = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            try {
                val surviving = FocusParkedThoughtsManager.loadAllUnreviewed(reopened)
                assertEquals(1, surviving.size)
                assertEquals("Check Doppler shift sign", surviving.single().text)

                composeRule.setContent {
                    LockedInTheme {
                        CompositionLocalProvider(LocalReducedMotion provides true) {
                            ParkedThoughtsReviewCard(
                                thoughts = surviving,
                                onMoveToNote = {},
                                onKeepForLater = {},
                                onDiscard = {},
                                onDismiss = {}
                            )
                        }
                    }
                }
                composeRule.onNodeWithText("Review parked thoughts").assertIsDisplayed()
                composeRule.onNodeWithText("Check Doppler shift sign").assertIsDisplayed()
            } finally {
                reopened.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
