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

    @Test
    fun aiRestClientInfersAndRecordsActualModelTier() {
        assertEquals(ModelTier.CAPABLE, AiRestClient.inferTierForModel(AiProvider.GEMINI, "gemini-helium"))
        assertEquals(ModelTier.CAPABLE, AiRestClient.inferTierForModel(AiProvider.GEMINI, "gemini-2.5-pro"))
        assertEquals(ModelTier.CAPABLE, AiRestClient.inferTierForModel(AiProvider.DEEPSEEK, "deepseek-reasoner"))
        assertEquals(ModelTier.FAST, AiRestClient.inferTierForModel(AiProvider.GEMINI, "gemini-3.5-flash-lite", fallback = ModelTier.FAST))
        assertEquals(ModelTier.EFFICIENT, AiRestClient.inferTierForModel(AiProvider.GEMINI, "gemini-3.5-flash-lite"))

        AiRestClient.recordTierResult(AiProvider.GEMINI, ModelTier.CAPABLE, "gemini-2.5-pro", 200)
        AiRestClient.recordTierResult(AiProvider.OPENAI, ModelTier.FAST, "gpt-5.4-mini", 429, "Rate limit")
        val gemini = AiDiagnostics.statusesFor(AiProvider.GEMINI)
        assertEquals(1, gemini.size)
        assertEquals(ModelTier.CAPABLE, gemini.first().tier)
        assertTrue(gemini.first().ok)
        assertEquals(ModelTier.FAST, AiDiagnostics.lastTierError?.tier)
        assertEquals(AiProvider.OPENAI, AiDiagnostics.lastTierError?.provider)
        assertEquals(429, AiDiagnostics.lastTierError?.httpCode)
    }

    @Test
    fun attemptOutcomeFormatsShortErrorAndPreservesInvalidKeyDetection() {
        val raw429 = """{"error":{"message":"Quota exceeded"}}"""
        val resp429 = AiRestResponse(ok = false, httpCode = 429, errorMessage = AiErrorFormatter.formatHttpError(429, raw429))
        AiRestClient.recordAttemptOutcome(AiProvider.GEMINI, ModelTier.CAPABLE, "gemini-helium", resp429, raw429)
        assertEquals(ModelTier.CAPABLE, AiDiagnostics.lastTierError?.tier)
        assertEquals("Slow down — try again in 15s", AiDiagnostics.lastTierError?.shortError)
        assertEquals(1, AiDiagnostics.statusesFor(AiProvider.GEMINI).size)

        val longInvalidKeyBody = """{"error":{"code":400,"message":"${"x".repeat(140)}","details":[{"reason":"API_KEY_INVALID"}]}}"""
        val formatted400 = AiErrorFormatter.formatHttpError(400, longInvalidKeyBody)
        val resp400 = AiRestResponse(ok = false, httpCode = 400, errorMessage = formatted400)
        AiRestClient.recordAttemptOutcome(AiProvider.GEMINI, ModelTier.EFFICIENT, "gemini-3.5-flash-lite", resp400, longInvalidKeyBody)
        assertTrue(AiDiagnostics.invalidKeyBannerVisible.value)
        assertTrue(AiDiagnostics.lastTierError?.shortError?.startsWith("Invalid API key (400):") == true)

        val emptyResp = AiRestResponse(ok = false, httpCode = 200, errorMessage = "Empty response from Gemini.")
        AiRestClient.recordAttemptOutcome(AiProvider.GEMINI, ModelTier.FAST, "gemini-3.5-flash-lite", emptyResp)
        assertEquals(200, AiDiagnostics.lastTierError?.httpCode)
        assertEquals("Empty response from Gemini.", AiDiagnostics.lastTierError?.shortError)
        assertEquals(ModelTier.FAST, AiDiagnostics.lastTierError?.tier)
        assertEquals(false, AiDiagnostics.statusesFor(AiProvider.GEMINI).first { it.tier == ModelTier.FAST }.ok)
    }

    @Test
    fun solveDoubtDoesNotDoubleRecordAiDiagnostics() {
        val candidates = listOf(
            java.io.File("src/main/java/app/omkar/lockedin/nativeui/ai/AiRestClient.kt"),
            java.io.File("app/src/main/java/app/omkar/lockedin/nativeui/ai/AiRestClient.kt"),
            java.io.File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/AiRestClient.kt")
        )
        val text = candidates.firstOrNull { it.exists() }?.readText()
            ?: error("Could not locate AiRestClient.kt from ${java.io.File(".").absolutePath}")
        val start = text.indexOf("suspend fun solveDoubt(")
        val end = text.indexOf("suspend fun generateJarvisCheckIn(")
        assertTrue("Expected solveDoubt bounds", start in 0 until end)
        val body = text.substring(start, end)
        assertTrue("solveDoubt must not call AiDiagnostics.recordTier*", !body.contains("AiDiagnostics.recordTier"))
    }
}
