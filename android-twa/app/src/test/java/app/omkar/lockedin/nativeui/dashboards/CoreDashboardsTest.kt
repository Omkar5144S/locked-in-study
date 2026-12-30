package app.omkar.lockedin.nativeui.dashboards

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
import app.omkar.lockedin.nativeui.mistake.FailureMode
import app.omkar.lockedin.nativeui.mistake.FailureModeMask
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.dashboards.DashboardCalculators
import app.omkar.lockedin.nativeui.ui.dashboards.FocusCadenceDashboardScreen
import app.omkar.lockedin.nativeui.ui.dashboards.SyllabusPulseDashboardScreen
import app.omkar.lockedin.nativeui.ui.dashboards.TrapRadarDashboardScreen
import app.omkar.lockedin.nativeui.ui.dashboards.XRayDashboardScreen
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1600dp-mdpi")
class CoreDashboardsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun xrayCalculatorRanksDominantModeAndRespectsSilenceStreak() {
        val now = 1_700_000_000_000L
        val events = listOf(
            MistakeEventEntity("e1", "q1", "c1", FailureMode.SIGN_FLIP.bit, FailureMode.SIGN_FLIP.mask, 0.9f, "MCQ", now - 1_000L),
            MistakeEventEntity("e2", "q2", "c1", FailureMode.SIGN_FLIP.bit, FailureMode.SIGN_FLIP.mask, 0.8f, "MCQ", now - 500L),
            MistakeEventEntity("e3", "q3", "c2", FailureMode.UNIT_MISMATCH_CGS_SI.bit, FailureMode.UNIT_MISMATCH_CGS_SI.mask, 0.5f, "MCQ", now - 2_000L)
        )
        val profiles = listOf(
            DnaProfileLocalEntity(FailureMode.SIGN_FLIP.bit, 0.8f, cleanSolveStreak = 2, lastUpdatedMs = now - 500L),
            DnaProfileLocalEntity(FailureMode.UNIT_MISMATCH_CGS_SI.bit, 0.5f, cleanSolveStreak = 0, lastUpdatedMs = now - 2_000L)
        )
        val state = DashboardCalculators.buildXRayState(events, profiles, now)
        assertEquals(3, state.totalEvents)
        assertEquals(FailureMode.UNIT_MISMATCH_CGS_SI, state.dominantMode)
        val signFlipSlice = state.modes.first { it.mode == FailureMode.SIGN_FLIP }
        assertTrue(signFlipSlice.isSilenced)
    }

    @Test
    fun trapRadarCalculatorExpandsBitmaskAndFindsHighestRisk() {
        val now = 1_700_000_000_000L
        val mask = FailureModeMask.of(FailureMode.NEGATION_MISREAD, FailureMode.INVERSE_RATIO_TRAP)
        val events = listOf(
            MistakeEventEntity("e1", "q1", "c1", FailureMode.NEGATION_MISREAD.bit, mask, 0.8f, "MCQ", now - 1000L),
            MistakeEventEntity("e2", "q2", "c2", FailureMode.NEGATION_MISREAD.bit, FailureMode.NEGATION_MISREAD.mask, 0.7f, "MCQ", now - 500L)
        )
        val state = DashboardCalculators.buildTrapRadarState(events, emptyList(), now)
        assertEquals(3, state.totalTrapsEncountered)
        assertEquals(FailureMode.NEGATION_MISREAD, state.highRiskMode)
    }

    @Test
    fun syllabusPulseCalculatorJoinsClosureRollups() {
        val nodes = listOf(
            SyllabusNodeEntity("n1", null, "JEE_MAIN", "2026.1", "CHAPTER", "Electrostatics", examWeightagePct = 8.0f, isActiveInExam = true),
            SyllabusNodeEntity("n2", null, "JEE_MAIN", "2026.1", "CHAPTER", "Optics", examWeightagePct = 6.0f, isActiveInExam = true),
            SyllabusNodeEntity("n3", null, "JEE_MAIN", "2026.1", "CHAPTER", "Removed Topic", examWeightagePct = 2.0f, isActiveInExam = false)
        )
        val rollups = listOf(
            SyllabusNodeRollup("n1", mappedGroupCount = 4, maxConfidence = 0.9f, avgConfidence = 0.8f)
        )
        val state = DashboardCalculators.buildSyllabusPulseState(nodes, rollups, "JEE_MAIN")
        assertEquals(2, state.nodes.size)
        assertEquals(4, state.totalMappedGroups)
        assertEquals("Electrostatics", state.nodes.first().title)
        assertTrue(state.nodes.first().pulseScore > 0.5f)
        assertEquals(0f, state.nodes.last().pulseScore, 0.001f)
    }

    @Test
    fun focusCadenceCalculatorComputesDeepBlocksAndPeakHour() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 19)
            set(Calendar.MINUTE, 0)
        }
        val sessions = listOf(
            SessionEntity("s1", "2026-12-30", 50, "Physics", "DEEP", cal.timeInMillis, 10, emptyList()),
            SessionEntity("s2", "2026-12-30", 40, "Maths", "DEEP", cal.timeInMillis + 60_000L, 8, emptyList()),
            SessionEntity("s3", "2026-12-30", 15, "Chem", "QUICK", cal.timeInMillis + 120_000L, 3, emptyList())
        )
        val state = DashboardCalculators.buildFocusCadenceState(sessions, streakDays = 7)
        assertEquals(2, state.deepBlockCount)
        assertEquals(105, state.totalMinutes)
        assertEquals(19, state.peakHour)
        assertTrue(state.flowScore > 40f)
    }

    @Test
    fun composeScreensRenderTitlesAndMetrics() {
        val now = 1_700_000_000_000L
        val xRay = DashboardCalculators.buildXRayState(
            listOf(MistakeEventEntity("e1", "q1", "c1", FailureMode.SIGN_FLIP.bit, FailureMode.SIGN_FLIP.mask, 0.9f, "MCQ", now)),
            emptyList(),
            now
        )
        val trap = DashboardCalculators.buildTrapRadarState(
            listOf(MistakeEventEntity("e1", "q1", "c1", FailureMode.NEGATION_MISREAD.bit, FailureMode.NEGATION_MISREAD.mask, 0.8f, "MCQ", now)),
            emptyList(),
            now
        )
        val pulse = DashboardCalculators.buildSyllabusPulseState(
            listOf(SyllabusNodeEntity("n1", null, "JEE_MAIN", "2026.1", "CHAPTER", "Kinematics", 5f, true)),
            listOf(SyllabusNodeRollup("n1", 3, 0.9f, 0.75f))
        )
        val cadence = DashboardCalculators.buildFocusCadenceState(
            listOf(SessionEntity("s1", "2026-12-30", 45, "Physics", "DEEP", now, 6, emptyList())),
            streakDays = 5
        )

        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    androidx.compose.foundation.layout.Column {
                        XRayDashboardScreen(state = xRay)
                        TrapRadarDashboardScreen(state = trap)
                        SyllabusPulseDashboardScreen(state = pulse)
                        FocusCadenceDashboardScreen(state = cadence)
                    }
                }
            }
        }
        composeRule.onNodeWithText("X-Ray · Mistake DNA").assertIsDisplayed()
        composeRule.onNodeWithText("Trap Radar").assertIsDisplayed()
        composeRule.onNodeWithText("Syllabus Pulse").assertIsDisplayed()
        composeRule.onNodeWithText("Kinematics").assertIsDisplayed()
        composeRule.onNodeWithText("Focus Cadence").assertIsDisplayed()
    }

    @Test
    fun dashboardSourcesEnforceZeroRecompositionInvariants() {
        val dir = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/dashboards"),
            File("app/src/main/java/app/omkar/lockedin/nativeui/ui/dashboards")
        ).firstOrNull { it.isDirectory }
        assertNotNull("dashboards source directory not found", dir)
        val screens = listOf(
            "XRayDashboardScreen.kt",
            "TrapRadarDashboardScreen.kt",
            "SyllabusPulseDashboardScreen.kt",
            "FocusCadenceDashboardScreen.kt"
        )
        for (name in screens) {
            val file = File(dir!!, name)
            assertTrue("Missing $name", file.exists())
            val src = file.readText()
            val codeOnly = src
                .replace(Regex("/\\*[\\s\\S]*?\\*/"), "")
                .replace(Regex("//.*"), "")
            assertFalse("$name must not use createBlurEffect", codeOnly.contains("createBlurEffect"))
            assertTrue("$name must use drawWithCache", codeOnly.contains("drawWithCache"))
            assertTrue("$name must use graphicsLayer", codeOnly.contains("graphicsLayer"))
            assertTrue("$name must use offset", codeOnly.contains("offset {"))
        }
    }
}
