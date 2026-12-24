package app.omkar.lockedin.nativeui.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ModelTierRoutingTest {

    @Before
    fun setUp() {
        AiDiagnostics.clear()
    }

    @Test
    fun selectTierMapsTaskHintsCorrectly() {
        assertEquals(ModelTier.CHEAP, SenseiRouter.selectTier(TaskHint.CLASSIFY))
        assertEquals(ModelTier.FAST, SenseiRouter.selectTier(TaskHint.SHORT_REPLY))
        assertEquals(ModelTier.EFFICIENT, SenseiRouter.selectTier(TaskHint.DEFAULT_CHAT))
        assertEquals(ModelTier.CAPABLE, SenseiRouter.selectTier(TaskHint.COMPLEX_REASONING))
    }

    @Test
    fun fallbackChainDescendsToCheap() {
        assertEquals(
            listOf(ModelTier.CAPABLE, ModelTier.EFFICIENT, ModelTier.FAST, ModelTier.CHEAP),
            ModelTierConfig.fallbackChain(ModelTier.CAPABLE)
        )
        assertEquals(
            listOf(ModelTier.FAST, ModelTier.CHEAP),
            ModelTierConfig.fallbackChain(ModelTier.FAST)
        )
        assertEquals(
            listOf(ModelTier.CHEAP),
            ModelTierConfig.fallbackChain(ModelTier.CHEAP)
        )
    }

    @Test
    fun geminiAndProviderSpecsMatchV3308Swap() {
        assertEquals("gemini-3.5-flash-lite", ModelTierConfig.specFor(AiProvider.GEMINI, ModelTier.CHEAP).model)
        assertEquals("gemini-3.5-flash-lite", ModelTierConfig.specFor(AiProvider.GEMINI, ModelTier.FAST).model)
        assertEquals("gemini-3.5-flash-lite", ModelTierConfig.specFor(AiProvider.GEMINI, ModelTier.EFFICIENT).model)
        assertEquals("gemini-helium", ModelTierConfig.specFor(AiProvider.GEMINI, ModelTier.CAPABLE).model)

        assertEquals("google/gemini-3.5-flash-lite", ModelTierConfig.specFor(AiProvider.OPENROUTER, ModelTier.CHEAP).model)
        assertEquals("google/gemini-3.5-flash-lite", ModelTierConfig.specFor(AiProvider.OPENROUTER, ModelTier.FAST).model)
        assertEquals("google/gemini-3.5-flash-lite", ModelTierConfig.specFor(AiProvider.OPENROUTER, ModelTier.EFFICIENT).model)
        assertEquals("google/gemini-helium", ModelTierConfig.specFor(AiProvider.OPENROUTER, ModelTier.CAPABLE).model)

        assertEquals("deepseek-chat", ModelTierConfig.specFor(AiProvider.DEEPSEEK, ModelTier.EFFICIENT).model)
        assertEquals("deepseek-reasoner", ModelTierConfig.specFor(AiProvider.DEEPSEEK, ModelTier.CAPABLE).model)

        assertEquals("gpt-5.4-mini", ModelTierConfig.specFor(AiProvider.OPENAI, ModelTier.CHEAP).model)
        assertEquals("gpt-5.4-mini", ModelTierConfig.specFor(AiProvider.OPENAI, ModelTier.FAST).model)
        assertEquals("gpt-5.4-mini", ModelTierConfig.specFor(AiProvider.OPENAI, ModelTier.EFFICIENT).model)
        assertEquals("gpt-5.4", ModelTierConfig.specFor(AiProvider.OPENAI, ModelTier.CAPABLE).model)
    }

    @Test
    fun diagnosticsRecordsTierErrorAndOk() {
        AiDiagnostics.recordTierError(AiProvider.GEMINI, ModelTier.CAPABLE, "gemini-helium", 404, "Not found")
        assertEquals(404, AiDiagnostics.lastTierError?.httpCode)
        assertEquals(ModelTier.CAPABLE, AiDiagnostics.lastTierError?.tier)
        assertEquals("gemini-helium", AiDiagnostics.lastTierError?.model)

        AiDiagnostics.recordTierOk(AiProvider.GEMINI, ModelTier.EFFICIENT, "gemini-3.5-flash-lite", 200)
        val statuses = AiDiagnostics.statusesFor(AiProvider.GEMINI)
        assertEquals(2, statuses.size)
        assertTrue(statuses.any { it.tier == ModelTier.EFFICIENT && it.ok && it.model == "gemini-3.5-flash-lite" })
    }
}
