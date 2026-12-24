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
    fun diagnosticsRecordsTierErrorAndOk() {
        AiDiagnostics.recordTierError(AiProvider.GEMINI, ModelTier.CAPABLE, "gemini-2.5-pro", 404, "Not found")
        assertEquals(404, AiDiagnostics.lastTierError?.httpCode)
        assertEquals(ModelTier.CAPABLE, AiDiagnostics.lastTierError?.tier)

        AiDiagnostics.recordTierOk(AiProvider.GEMINI, ModelTier.EFFICIENT, "gemini-2.5-flash", 200)
        val statuses = AiDiagnostics.statusesFor(AiProvider.GEMINI)
        assertEquals(2, statuses.size)
        assertTrue(statuses.any { it.tier == ModelTier.EFFICIENT && it.ok })
    }
}
