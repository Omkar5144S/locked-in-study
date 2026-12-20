package app.omkar.lockedin.nativeui.ai

import app.omkar.lockedin.nativeui.ui.ai.MdBlock
import app.omkar.lockedin.nativeui.ui.ai.SenseiMarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SenseiQualityTest {

    @Test
    fun tuningSelectsProThinkingForDeepTasksAndFlashForQuickHints() {
        val cfg = ByokConfig(provider = AiProvider.GEMINI, apiKey = "k", model = "gemini-2.5-flash")
        val step = SenseiPrompts.resolveTuning(cfg, SenseiTask.STEP_BY_STEP)
        assertEquals("gemini-2.5-pro", step.effectiveModel)
        assertEquals(2000, step.thinkingBudget)
        assertEquals(900, step.maxOutputTokens)

        val hint = SenseiPrompts.resolveTuning(cfg, SenseiTask.QUICK_HINT)
        assertEquals("gemini-2.5-flash", hint.effectiveModel)
        assertEquals(0, hint.thinkingBudget)
        assertTrue(hint.maxOutputTokens <= 200)

        val grade = SenseiPrompts.resolveTuning(cfg, SenseiTask.GRADE_ANSWER)
        assertEquals(200, grade.maxOutputTokens)
        assertEquals(2000, grade.thinkingBudget)
    }

    @Test
    fun promptsIncludePersonaAndTaskFormattingRules() {
        val p = SenseiPrompts.buildSystemPrompt("JEE", "Physics", SenseiTask.STEP_BY_STEP)
        assertTrue(p.contains("Sensei"))
        assertTrue(p.contains("out of syllabus"))
        assertTrue(p.contains("numbered steps"))
        val r = SenseiPrompts.buildSystemPrompt("JEE", "Maths", SenseiTask.ROADMAP)
        assertTrue(r.contains("JSON array"))
    }

    @Test
    fun openAiSseParserExtractsDeltaContentAndSkipsDone() {
        val line = """data: {"choices":[{"delta":{"content":"Force = "}}]}"""
        assertEquals("Force = ", OpenAiSseParser.parseSseLine(line))
        assertNull(OpenAiSseParser.parseSseLine("data: [DONE]"))
    }

    @Test
    fun errorFormatterCoversAllRequiredCases() {
        assertEquals("Ask a question first", AiErrorFormatter.validatePrompt("   "))
        assertNull(AiErrorFormatter.validatePrompt("What is torque?"))
        assertEquals("Connection failed. Retry?", AiErrorFormatter.formatHttpError(0))
        assertEquals("Slow down — try again in 30s", AiErrorFormatter.formatHttpError(429, "retry in 30s"))
        assertTrue(AiErrorFormatter.applyTruncationNotice("partial", "MAX_TOKENS").endsWith("[truncated]"))
        assertEquals("{\"a\":1}", AiErrorFormatter.fallbackPlainTextOnJsonError("```json\n{\"a\":1}\n```"))
    }

    @Test
    fun markdownParserHandlesHeadingsBulletsCodeAndDisplayMath() {
        val blocks = SenseiMarkdownParser.parse(
            """
            ### Core Principle
            - **Energy** is conserved.
            1. Solve for velocity.
            ```kotlin
            val x = 1
            ```
            $$
            v = \sqrt{2gh}
            $$
            """.trimIndent()
        )
        assertTrue(blocks[0] is MdBlock.Heading)
        assertTrue(blocks[1] is MdBlock.BulletItem)
        assertTrue(blocks[2] is MdBlock.BulletItem)
        assertTrue(blocks[3] is MdBlock.CodeBlock)
        assertTrue(blocks[4] is MdBlock.MathBlock)
    }
}
