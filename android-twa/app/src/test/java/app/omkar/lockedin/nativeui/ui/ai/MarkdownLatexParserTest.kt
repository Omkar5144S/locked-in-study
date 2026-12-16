package app.omkar.lockedin.nativeui.ui.ai

import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.ui.math.TextOrFormulaSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownLatexParserTest {

    @Test
    fun splitLineSegmentsKeepsInlineMathInSentenceOrder() {
        val line = "Angular momentum \$L_i\$ equals \$I\$ times \$\\omega\$ about the axis."
        val segments = MarkdownLatexParser.splitLineSegments(line)

        assertEquals(7, segments.size)
        assertEquals(TextOrFormulaSegment.Plain("Angular momentum "), segments[0])
        assertEquals(TextOrFormulaSegment.Formula("L_i", isDisplay = false), segments[1])
        assertEquals(TextOrFormulaSegment.Plain(" equals "), segments[2])
        assertEquals(TextOrFormulaSegment.Formula("I", isDisplay = false), segments[3])
        assertEquals(TextOrFormulaSegment.Plain(" times "), segments[4])
        assertEquals(TextOrFormulaSegment.Formula("\\omega", isDisplay = false), segments[5])
        assertEquals(TextOrFormulaSegment.Plain(" about the axis."), segments[6])
    }

    @Test
    fun parseInlineRunsStripsBoldAndCodeMarkers() {
        val runs = MarkdownLatexParser.parseInlineRuns("Use **conservation** of `v = wR` here.")
        assertEquals(5, runs.size)
        assertEquals(InlineRun("Use ", InlineRunStyle.PLAIN), runs[0])
        assertEquals(InlineRun("conservation", InlineRunStyle.BOLD), runs[1])
        assertEquals(InlineRun(" of ", InlineRunStyle.PLAIN), runs[2])
        assertEquals(InlineRun("v = wR", InlineRunStyle.CODE), runs[3])
        assertEquals(InlineRun(" here.", InlineRunStyle.PLAIN), runs[4])
    }

    @Test
    fun stripMarkdownForPreviewRemovesBoldMarkersAndMathDelimiters() {
        val raw = """
            ### Key Idea
            1. **No-slip condition:** Angular momentum ${'$'}L_i${'$'} stays conserved when ${'$'}\omega${'$'} increases.
            **Exam Takeaway:** Never drop **bold** or `inline` text.
        """.trimIndent()
        val preview = MarkdownLatexParser.stripMarkdownForPreview(raw)

        assertFalse(preview.contains("**"))
        assertFalse(preview.contains("`"))
        assertFalse(preview.contains("###"))
        assertFalse(preview.contains("$"))
        assertTrue(preview.contains("No-slip condition:"))
        assertTrue(preview.contains("L_i"))
        assertTrue(preview.contains("Exam Takeaway:"))
    }

    @Test
    fun formatTutorModeLabelUsesHumanReadableLabelNotEnumName() {
        assertEquals("Step-by-Step Tutor", MarkdownLatexParser.formatTutorModeLabel(TutorMode.STEP_BY_STEP))
        assertEquals("Quick Formula/Hint", MarkdownLatexParser.formatTutorModeLabel(TutorMode.QUICK_FORMULA))
        assertEquals("Exam Trap Check", MarkdownLatexParser.formatTutorModeLabel(TutorMode.EXAM_TRAP))
    }
}
