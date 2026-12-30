package app.omkar.lockedin.nativeui.learning

import android.os.PowerManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import app.omkar.lockedin.nativeui.ai.local.LiteRtBackend
import app.omkar.lockedin.nativeui.ai.local.LiteRtBackendEngine
import app.omkar.lockedin.nativeui.ai.local.LiteRtInferenceSession
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.LocalModelSpec
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import app.omkar.lockedin.nativeui.ai.local.ThermalBudget
import app.omkar.lockedin.nativeui.ai.local.ThermalGuardrail
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.learning.FormulaGenealogyBuilder
import app.omkar.lockedin.nativeui.ui.learning.FormulaGenealogyView
import app.omkar.lockedin.nativeui.ui.learning.InkDnaAnalyzer
import app.omkar.lockedin.nativeui.ui.learning.InkDnaView
import app.omkar.lockedin.nativeui.ui.learning.LectureReplayTimeline
import app.omkar.lockedin.nativeui.ui.learning.LectureReplayView
import app.omkar.lockedin.nativeui.ui.learning.SocraticHintController
import app.omkar.lockedin.nativeui.ui.learning.SocraticHintOverlay
import app.omkar.lockedin.nativeui.ui.learning.SocraticHintState
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1600dp-mdpi")
class LearningAidsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class NoOpEngine : LiteRtBackendEngine {
        override val backend: LiteRtBackend = LiteRtBackend.CPU_XNNPACK
        override var isLoaded: Boolean = false
        var calls: Int = 0
        override suspend fun loadModel(spec: LocalModelSpec, budget: ThermalBudget): Boolean {
            isLoaded = true
            return true
        }
        override suspend fun generateJsonStream(
            systemPrompt: String,
            userPrompt: String,
            temperature: Float,
            maxOutputTokens: Int,
            onToken: (String) -> Boolean
        ): String {
            calls++
            val payload = """{"hint":"Apply Gauss law symmetrically.","question":"What encloses the charge?"}"""
            onToken(payload)
            return payload
        }
        override fun unload() { isLoaded = false }
    }

    private fun sampleStrokes(): List<SharedStroke> = listOf(
        SharedStroke("s1", 0xFF38BDF8L, 3f, listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.4f, 0.2f)), createdAtMs = 1_000L),
        SharedStroke("s2", 0xFF38BDF8L, 3f, listOf(NormalizedPoint(0.2f, 0.5f), NormalizedPoint(0.7f, 0.5f)), createdAtMs = 2_000L),
        SharedStroke("s3", 0xFF38BDF8L, 3f, listOf(NormalizedPoint(0.1f, 0.8f), NormalizedPoint(0.5f, 0.7f)), isEraser = true, createdAtMs = 3_000L)
    )

    @Test
    fun lectureReplayTimelineSlicesMonotonically() = runBlocking {
        val timeline = LectureReplayTimeline.fromStrokes(sampleStrokes())
        assertEquals(0, timeline.sliceAtProgressAsync(0f).size)
        assertEquals(2, timeline.sliceAtProgressAsync(0.5f).size)
        assertEquals(3, timeline.sliceAtProgressAsync(1f).size)
    }

    @Test
    fun inkDnaAnalyzerComputesCoherenceAndEraserRatio() {
        val metrics = InkDnaAnalyzer.analyze(sampleStrokes())
        assertEquals(3, metrics.strokeCount)
        assertEquals(6, metrics.totalPoints)
        assertEquals(1f / 3f, metrics.eraserRatio, 0.01f)
        assertTrue(metrics.directionCoherence > 0.8f)
    }

    @Test
    fun formulaGenealogyBuilderConnectsPrereqsAndDependents() {
        val edges = listOf(
            ConceptGraphLogic.Edge("vectors", "electrostatics"),
            ConceptGraphLogic.Edge("electrostatics", "capacitance")
        )
        val formulas = listOf(
            FormulaBankEntryEntity("f1", "Physics", "electrostatics", "E = kq/r^2", "src1", 100L),
            FormulaBankEntryEntity("f2", "Physics", "capacitance", "C = Q/V", "src2", 200L)
        )
        val tree = FormulaGenealogyBuilder.buildTree("electrostatics", edges, formulas)
        assertEquals(1, tree.prerequisites.size)
        assertEquals("vectors", tree.prerequisites.first().id)
        assertEquals(1, tree.dependents.size)
        assertEquals("C = Q/V", tree.dependents.first().formulaPreview)
    }

    @Test
    fun socraticHintControllerBlocksMissingModelAndThermalPause() = runBlocking {
        val engine = NoOpEngine()
        val session = LiteRtInferenceSession(cpuEngine = engine, registerForTrimMemory = false)
        val guardrail = ThermalGuardrail(context = null)

        // Gate 1: missing model blocks inference
        val missingController = SocraticHintController(
            thermalGuardrail = guardrail,
            inferenceSession = session,
            statusProvider = { SenseiModelStatus.ModelMissing(LocalAiModelCatalog.GEMMA_3_1B, "/models/missing.litertlm") }
        )
        val missingResult = missingController.requestHint("Find flux through cube")
        assertTrue(missingResult is SocraticHintState.ModelUnavailable)
        assertEquals(0, engine.calls)

        // Gate 2: thermal pause blocks inference even when model is verified
        val hotGuardrail = ThermalGuardrail(context = null).apply {
            sampleNow(headroom = null, thermalStatus = PowerManager.THERMAL_STATUS_CRITICAL)
        }
        val readyStatus = SenseiModelStatus.Ready(LocalAiModelCatalog.GEMMA_3_1B, "/models/gemma.litertlm", 770_000_000L, verifiedSha256 = true)
        val pausedController = SocraticHintController(
            thermalGuardrail = hotGuardrail,
            inferenceSession = session,
            statusProvider = { readyStatus }
        )
        val pausedResult = pausedController.requestHint("Find flux through cube")
        assertTrue(pausedResult is SocraticHintState.ThermalPaused)
        assertEquals(0, engine.calls)
    }

    @Test
    fun learningAidComposablesRenderCorrectly() {
        val timeline = LectureReplayTimeline.fromStrokes(sampleStrokes())
        val metrics = InkDnaAnalyzer.analyze(sampleStrokes())
        val tree = FormulaGenealogyBuilder.buildTree(
            "electrostatics",
            listOf(ConceptGraphLogic.Edge("vectors", "electrostatics")),
            emptyList()
        )
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    androidx.compose.foundation.layout.Column {
                        LectureReplayView(timeline = timeline)
                        SocraticHintOverlay(state = SocraticHintState.Ready("Check symmetry first.", "What charge is inside?"))
                        InkDnaView(metrics = metrics)
                        FormulaGenealogyView(tree = tree)
                    }
                }
            }
        }
        composeRule.onNodeWithText("Lecture Replay").assertIsDisplayed()
        composeRule.onNodeWithText("Sensei · Socratic Hint").assertIsDisplayed()
        composeRule.onNodeWithText("Check symmetry first.").assertIsDisplayed()
        composeRule.onNodeWithText("Ink DNA").assertIsDisplayed()
        composeRule.onNodeWithText("Formula Genealogy").assertIsDisplayed()
    }
}
