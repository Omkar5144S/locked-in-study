package app.omkar.lockedin.nativeui.examprep

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import app.omkar.lockedin.data.db.MistakeEventEntity
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.data.db.SyllabusNodeEntity
import app.omkar.lockedin.data.db.SyllabusNodeRollup
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.dashboards.CoreDashboardLoader
import app.omkar.lockedin.nativeui.ui.examprep.ExamEveEngine
import app.omkar.lockedin.nativeui.ui.examprep.ExamEveScreen
import app.omkar.lockedin.nativeui.ui.examprep.GhostExaminerEngine
import app.omkar.lockedin.nativeui.ui.examprep.GhostExaminerScreen
import app.omkar.lockedin.nativeui.ui.examprep.MistakeDnaScreen
import app.omkar.lockedin.nativeui.ui.examprep.MistakeDnaUiBuilder
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1800dp-mdpi")
class ExamPrepAndParallelLoadTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mistakeDnaUiBuilderTracksSilenceAndRisk() {
        val now = 1_700_000_000_000L
        val events = listOf(
            MistakeEventEntity("e1", "q1", "electrostatics", FailureMode.SIGN_FLIP.bit, FailureMode.SIGN_FLIP.mask, 0.9f, "CBT", now - 500L),
            MistakeEventEntity("e2", "q2", "optics", FailureMode.NEGATION_MISREAD.bit, FailureMode.NEGATION_MISREAD.mask, 0.8f, "PYQ", now - 1_000L)
        )
        val profiles = listOf(
            DnaProfileLocalEntity(FailureMode.SIGN_FLIP.bit, 0.9f, cleanSolveStreak = 2, lastUpdatedMs = now - 500L)
        )
        val state = MistakeDnaUiBuilder.build(events, profiles, now)
        assertEquals(2, state.totalEvents)
        assertEquals(1, state.silencedCount)
        assertEquals(1, state.activeRiskCount)
    }

    @Test
    fun examEveEngineTogglesReadinessAndEnforcesNoNewContent() {
        val initial = ExamEveEngine.buildDefaultState(daysToExam = 0, examLabel = "JEE Main", topFailureModes = listOf(FailureMode.SIGN_FLIP))
        assertTrue(initial.isExamDay)
        assertTrue(initial.noNewContentEnforced)
        assertEquals(0f, initial.readinessFraction, 0.001f)

        val updated = ExamEveEngine.toggleItem(initial, "formulas")
        assertTrue(updated.readinessFraction > 0f)
    }

    @Test
    fun ghostExaminerScoresCorrectWrongAndSkippedOffMainThread() = runBlocking {
        var state = GhostExaminerEngine.createInitialState()
        state = GhostExaminerEngine.selectAnswer(state, "ge_1", 2) // correct (+4)
        state = GhostExaminerEngine.selectAnswer(state, "ge_2", 0) // wrong (-1, negation trap)
        state = GhostExaminerEngine.toggleMarkForReview(state, "ge_3")
        assertTrue("ge_3" in state.markedForReview)

        val summary = GhostExaminerEngine.evaluateAsync(state)
        assertEquals(1, summary.correctCount)
        assertEquals(1, summary.wrongCount)
        assertEquals(1, summary.skippedCount)
        assertEquals(3, summary.scoreMarks)
        assertEquals(listOf(FailureMode.NEGATION_MISREAD), summary.trippedModes)
    }

    @Test
    fun coreDashboardLoaderRunsQueriesInParallelAndWiresLiveStrokes() = runBlocking {
        val inFlight = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)
        fun markStart() {
            val cur = inFlight.incrementAndGet()
            maxConcurrent.accumulateAndGet(cur) { prev, next -> maxOf(prev, next) }
        }
        fun markEnd() {
            inFlight.decrementAndGet()
        }

        val strokes = listOf(
            SharedStroke(
                id = "live1",
                colorArgb = 0xFF6366F1L,
                thickness = 3f,
                points = listOf(NormalizedPoint(0.1f, 0.1f), NormalizedPoint(0.8f, 0.8f)),
                authorUid = "u1",
                createdAtMs = 5_000L
            )
        )

        val snapshot = CoreDashboardLoader.loadAllParallel(
            loadMistakes = {
                markStart()
                delay(80L)
                markEnd()
                listOf(
                    MistakeEventEntity("e1", "q1", "c1", FailureMode.SIGN_FLIP.bit, FailureMode.SIGN_FLIP.mask, 0.8f, "CBT", 1_000L)
                ) to emptyList()
            },
            loadSyllabus = {
                markStart()
                delay(80L)
                markEnd()
                listOf(SyllabusNodeEntity("n1", null, "JEE_MAIN", "2026.1", "CHAPTER", "Waves", 5f, true)) to
                    listOf(SyllabusNodeRollup("n1", 2, 0.9f, 0.8f))
            },
            loadSessions = {
                markStart()
                delay(80L)
                markEnd()
                listOf(SessionEntity("s1", "2026-12-30", 45, "Physics", "DEEP", 1_000L, 5, emptyList()))
            },
            loadGenealogySources = {
                markStart()
                delay(80L)
                markEnd()
                listOf(ConceptGraphLogic.Edge("vectors", "kinematics")) to emptyList()
            },
            loadStrokes = {
                markStart()
                delay(40L)
                markEnd()
                strokes
            },
            nowMs = 2_000L
        )

        assertTrue("Expected >= 2 concurrent DB queries, got ${maxConcurrent.get()}", maxConcurrent.get() >= 2)
        assertEquals(1, snapshot.liveStrokes.size)
        assertEquals(1, snapshot.inkDnaMetrics.strokeCount)
        assertEquals(1, snapshot.replayTimeline.frames.size)
        assertEquals(1, snapshot.xRayState.totalEvents)
        assertEquals(1, snapshot.syllabusPulseState.nodes.size)
        assertEquals(45, snapshot.focusCadenceState.totalMinutes)
    }

    @Test
    fun coreDashboardLoaderCancelsCleanlyWithoutLeaks() = runBlocking {
        val cancelledCount = AtomicInteger(0)
        val job = async {
            CoreDashboardLoader.loadAllParallel(
                loadMistakes = {
                    try {
                        delay(5_000L)
                        emptyList<MistakeEventEntity>() to emptyList()
                    } catch (ce: CancellationException) {
                        cancelledCount.incrementAndGet()
                        throw ce
                    }
                },
                loadSyllabus = {
                    try {
                        delay(5_000L)
                        emptyList<SyllabusNodeEntity>() to emptyList()
                    } catch (ce: CancellationException) {
                        cancelledCount.incrementAndGet()
                        throw ce
                    }
                },
                loadSessions = {
                    try {
                        delay(5_000L)
                        emptyList()
                    } catch (ce: CancellationException) {
                        cancelledCount.incrementAndGet()
                        throw ce
                    }
                },
                loadGenealogySources = {
                    try {
                        delay(5_000L)
                        emptyList<ConceptGraphLogic.Edge>() to emptyList()
                    } catch (ce: CancellationException) {
                        cancelledCount.incrementAndGet()
                        throw ce
                    }
                }
            )
        }
        delay(60L)
        job.cancel()
        runCatching { job.await() }
        assertTrue("Expected async child tasks to be cancelled", cancelledCount.get() >= 1)
    }

    @Test
    fun allThreeP4ScreensRenderWithComposeTestRule() {
        val mistakeState = MistakeDnaUiBuilder.build(
            listOf(MistakeEventEntity("e1", "q1", "kinematics", FailureMode.SIGN_FLIP.bit, FailureMode.SIGN_FLIP.mask, 0.9f, "CBT", 1_000L)),
            emptyList(),
            2_000L
        )
        val eveState = ExamEveEngine.buildDefaultState(daysToExam = 1, examLabel = "JEE Main")

        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    Column {
                        MistakeDnaScreen(state = mistakeState)
                        ExamEveScreen(initialState = eveState)
                        GhostExaminerScreen()
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mistake DNA Profile").assertIsDisplayed()
        composeRule.onNodeWithText("Exam-Eve Cram Mode").assertIsDisplayed()
        composeRule.onNodeWithText("Ghost Examiner").assertIsDisplayed()
    }

    @Test
    fun p4ScreensAndFlowStateInvariantsArePreserved() {
        val examprepDir = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/examprep"),
            File("app/src/main/java/app/omkar/lockedin/nativeui/ui/examprep")
        ).firstOrNull { it.isDirectory }
        assertNotNull("examprep source dir not found", examprepDir)
        for (name in listOf("MistakeDnaScreen.kt", "ExamEveScreen.kt", "GhostExaminerScreen.kt")) {
            val codeOnly = File(examprepDir!!, name).readText()
                .replace(Regex("/\\*[\\s\\S]*?\\*/"), "")
                .replace(Regex("//.*"), "")
            assertFalse("$name must not use createBlurEffect", codeOnly.contains("createBlurEffect"))
            assertTrue("$name must use drawWithCache", codeOnly.contains("drawWithCache"))
            assertTrue("$name must use graphicsLayer", codeOnly.contains("graphicsLayer"))
            assertTrue("$name must use offset {", codeOnly.contains("offset {"))
        }

        // G3 Flow State UI preservation checks
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val radialSrc = File(root, "app/omkar/lockedin/nativeui/ui/notebook/PointerRadialMenu.kt").readText()
        assertTrue(radialSrc.contains("drawWithCache"))
        assertTrue(radialSrc.contains("graphicsLayer"))
        assertTrue(radialSrc.contains("offset {"))

        val inkSrc = File(root, "app/omkar/lockedin/nativeui/ink/InkRenderer.kt").readText()
        assertTrue(inkSrc.contains("PendingStrokeHandoff"))

        val insightsSrc = File(root, "app/omkar/lockedin/nativeui/ui/insights/InsightsScreen.kt").readText()
        assertFalse("InsightsScreen must not collect whiteboardState directly", insightsSrc.contains("whiteboardState.collectAsState"))
    }
}
