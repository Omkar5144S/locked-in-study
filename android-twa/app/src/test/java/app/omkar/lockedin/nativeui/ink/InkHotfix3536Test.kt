package app.omkar.lockedin.nativeui.ink

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.5.36 G1–G4 pure-JVM verification tests:
 * - Synchronous wet-to-dry handoff invariants (PendingStrokeHandoff).
 * - Source-level isolation invariants (no liveStrokeTick in LaunchedEffect, no >160 pt hitch,
 *   drawWithCache on static layers, isolated WetInkOverlayCanvas, rewind() instead of reset()).
 */
class InkHotfix3536Test {

    @Test
    fun pendingStrokeHandoffKeepsOnlyUnbakedStrokes() {
        val s1 = InkStrokeData(
            id = "s1",
            points = listOf(InkPointSample(0f, 0f), InkPointSample(10f, 10f)),
            color = Color.Black,
            baseWidthDp = 2f
        )
        val s2 = InkStrokeData(
            id = "s2",
            points = listOf(InkPointSample(5f, 5f), InkPointSample(20f, 20f)),
            color = Color.Blue,
            baseWidthDp = 2f
        )
        val pending = listOf(s1, s2)

        assertEquals(pending, PendingStrokeHandoff.remainingPending(pending, emptySet()))
        assertEquals(listOf(s2), PendingStrokeHandoff.remainingPending(pending, setOf("s1")))
        assertTrue(PendingStrokeHandoff.remainingPending(pending, setOf("s1", "s2")).isEmpty())

        val eById = PendingHandoffEntry(stroke = s1, expectedUpstreamCount = Int.MAX_VALUE)
        assertTrue(PendingStrokeHandoff.shouldKeep(eById, emptySet(), 1))
        assertFalse(PendingStrokeHandoff.shouldKeep(eById, setOf("s1"), 1))

        val eByCount = PendingHandoffEntry(stroke = s2, expectedUpstreamCount = 5)
        assertTrue(PendingStrokeHandoff.shouldKeep(eByCount, emptySet(), 4))
        assertFalse(PendingStrokeHandoff.shouldKeep(eByCount, emptySet(), 5))
    }

    @Test
    fun notebookScreenAndHelpersEnforceInkHotfixInvariants() {
        val screen = File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt").readText()
        val renderer = File("src/main/java/app/omkar/lockedin/nativeui/ink/InkRenderer.kt").readText()
        val helpers = File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookCanvasHelpers.kt").readText()

        assertFalse(
            "LaunchedEffect must never key on liveStrokeTick (causes full ProNotebookStudio recompose per ACTION_MOVE)",
            Regex("""LaunchedEffect\s*\([^)]*liveStrokeTick""").containsMatchIn(screen)
        )
        assertFalse(
            "drawFrontBufferStroke must not retain >160 pt threshold hitch branch",
            screen.contains("pts.size > 160")
        )
        assertTrue("NotebookScreen must extract WetInkOverlayCanvas", screen.contains("private fun WetInkOverlayCanvas("))
        assertTrue("NotebookScreen must extract LatencyDebugOverlay", screen.contains("private fun LatencyDebugOverlay("))
        assertTrue("NotebookScreen Layer 1a must use drawWithCache", screen.contains(".drawWithCache {"))
        assertTrue("NotebookScreen must wire pendingStrokesProvider to InkRenderer", screen.contains("pendingStrokesProvider ="))
        assertTrue("NotebookScreen must wire onBakedStateChanged to InkRenderer", screen.contains("onBakedStateChanged ="))

        assertTrue("InkRenderer must use drawWithCache for static layer", renderer.contains(".drawWithCache {"))
        assertTrue("InkRenderer must use SideEffect for pending handoff cleanup", renderer.contains("SideEffect {"))

        assertFalse("NotebookCanvasHelpers must use rewind() instead of reusablePath.reset()", helpers.contains("reusablePath.reset()"))
        assertFalse("NotebookCanvasHelpers must use rewind() instead of minimapReusablePath.reset()", helpers.contains("minimapReusablePath.reset()"))
        assertTrue("NotebookCanvasHelpers must call reusablePath.rewind()", helpers.contains("reusablePath.rewind()"))
        assertTrue("NotebookCanvasHelpers must call minimapReusablePath.rewind()", helpers.contains("minimapReusablePath.rewind()"))
    }
}
