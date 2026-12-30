package app.omkar.lockedin.nativeui.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.omkar.lockedin.nativeui.data.ConceptGraphLogic
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import app.omkar.lockedin.nativeui.ui.tools.ConceptThreadBuilder
import app.omkar.lockedin.nativeui.ui.tools.ConceptThreadScreen
import app.omkar.lockedin.nativeui.ui.tools.MathSandboxEngine
import app.omkar.lockedin.nativeui.ui.tools.MathSandboxScreen
import app.omkar.lockedin.nativeui.ui.tools.MirrorAxis
import app.omkar.lockedin.nativeui.ui.tools.MirrorModeEngine
import app.omkar.lockedin.nativeui.ui.tools.MirrorModeScreen
import app.omkar.lockedin.nativeui.ui.tools.VoiceOverInkProcessor
import app.omkar.lockedin.nativeui.ui.tools.VoiceOverInkScreen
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

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1800dp-mdpi")
class AdvancedToolsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleStrokes(): List<SharedStroke> = listOf(
        SharedStroke(
            id = "s1",
            colorArgb = 0xFF6366F1L,
            thickness = 3f,
            points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.4f, 0.5f)),
            authorUid = "u1",
            createdAtMs = 1_000L
        ),
        SharedStroke(
            id = "s2",
            colorArgb = 0xFF10B981L,
            thickness = 3f,
            points = listOf(NormalizedPoint(0.2f, 0.3f), NormalizedPoint(0.3f, 0.7f)),
            authorUid = "u1",
            createdAtMs = 2_000L
        )
    )

    @Test
    fun mathSandboxEvaluatesValidAndInvalidOffMainThread() = runBlocking {
        val ok = MathSandboxEngine.evaluateAsync("sqrt(144) + 5^2", 1)
        assertFalse(ok.isError)
        assertEquals("37", ok.result)

        val bad = MathSandboxEngine.evaluateAsync("(((", 2)
        assertTrue(bad.isError)

        val curve = MathSandboxEngine.samplePreviewCurveAsync(37.0, sampleCount = 32)
        assertEquals(32, curve.size)
        assertTrue(curve.all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test
    fun voiceOverInkBuildsSegmentsFromStrokesAndPcm() = runBlocking {
        val pcm = ShortArray(2400) { idx -> if (idx % 2 == 0) 12_000 else -12_000 }
        val segs = VoiceOverInkProcessor.buildSegmentsAsync(sampleStrokes(), pcmSamples = pcm, bucketCount = 12)
        assertEquals(12, segs.size)
        assertTrue(segs.any { it.strokeCount > 0 })
        assertTrue(segs.all { it.amplitude in 0f..1f })
        assertEquals(6, VoiceOverInkProcessor.activeSegmentIndex(segs, 0.55f))
    }

    @Test
    fun mirrorModeReflectsHorizontalVerticalAndQuad() = runBlocking {
        val src = sampleStrokes()
        val h = MirrorModeEngine.reflectStrokesAsync(src, MirrorAxis.HORIZONTAL)
        assertEquals(2, h.reflected.size)
        assertEquals(0.9f, h.reflected.first().points.first().x, 0.001f)

        val v = MirrorModeEngine.reflectStrokesAsync(src, MirrorAxis.VERTICAL)
        assertEquals(2, v.reflected.size)
        assertEquals(0.8f, v.reflected.first().points.first().y, 0.001f)

        val q = MirrorModeEngine.reflectStrokesAsync(src, MirrorAxis.QUAD)
        assertEquals(6, q.reflected.size)
    }

    @Test
    fun conceptThreadOrdersPrereqsAnchorAndDependents() {
        val edges = listOf(
            ConceptGraphLogic.Edge("vectors", "kinematics"),
            ConceptGraphLogic.Edge("kinematics", "projectile_motion")
        )
        val state = ConceptThreadBuilder.build(
            anchorChapterId = "kinematics",
            edges = edges,
            masteryByChapter = mapOf("vectors" to 0.85f, "kinematics" to 0.5f, "projectile_motion" to 0.1f)
        )
        assertEquals(3, state.nodes.size)
        assertEquals(1, state.completedCount)
        assertEquals("Vectors", state.nodes.first().title)
        assertEquals("Kinematics", state.nodes[1].title)
        assertEquals("Projectile Motion", state.nodes.last().title)
    }

    @Test
    fun allFourP3ScreensRenderWithComposeTestRule() {
        val edges = listOf(
            ConceptGraphLogic.Edge("vectors", "kinematics"),
            ConceptGraphLogic.Edge("kinematics", "dynamics")
        )
        val thread = ConceptThreadBuilder.build("kinematics", edges)
        val strokes = sampleStrokes()

        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    Column {
                        MathSandboxScreen()
                        VoiceOverInkScreen(strokes = strokes)
                        MirrorModeScreen(strokes = strokes)
                        ConceptThreadScreen(state = thread)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Math Sandbox").assertIsDisplayed()
        composeRule.onNodeWithText("Voice-Over-Ink").assertIsDisplayed()
        composeRule.onNodeWithText("Mirror Mode").assertIsDisplayed()
        composeRule.onNodeWithText("Concept Thread").assertIsDisplayed()
        composeRule.onNodeWithText("Kinematics").assertIsDisplayed()
    }

    @Test
    fun p3ScreensEnforceZeroRecompositionInvariants() {
        val dir = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/tools"),
            File("app/src/main/java/app/omkar/lockedin/nativeui/ui/tools")
        ).firstOrNull { it.isDirectory }
        assertNotNull("tools source dir not found", dir)
        val files = listOf(
            "MathSandboxScreen.kt",
            "VoiceOverInkScreen.kt",
            "MirrorModeScreen.kt",
            "ConceptThreadScreen.kt"
        )
        for (name in files) {
            val file = File(dir!!, name)
            assertTrue("Missing $name", file.exists())
            val codeOnly = file.readText()
                .replace(Regex("/\\*[\\s\\S]*?\\*/"), "")
                .replace(Regex("//.*"), "")
            assertFalse("$name must not use createBlurEffect", codeOnly.contains("createBlurEffect"))
            assertTrue("$name must use drawWithCache", codeOnly.contains("drawWithCache"))
            assertTrue("$name must use graphicsLayer", codeOnly.contains("graphicsLayer"))
            assertTrue("$name must use offset {", codeOnly.contains("offset {"))
        }
    }
}
