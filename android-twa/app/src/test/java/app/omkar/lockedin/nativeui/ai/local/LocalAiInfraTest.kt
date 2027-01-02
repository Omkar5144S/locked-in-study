package app.omkar.lockedin.nativeui.ai.local

import android.os.PowerManager
import app.omkar.lockedin.data.db.StrokeGroupDao
import app.omkar.lockedin.data.db.StrokeGroupEntity
import app.omkar.lockedin.data.db.StrokeGroupSyllabusXrefEntity
import app.omkar.lockedin.nativeui.syllabus.LivingSyllabusIndexer
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * v3.5.40 G1–G5 pure-JVM test suite:
 * - G1: LivingSyllabusIndexer single global writer lock stays O(1) across 120 indexed pages.
 * - G2: DeviceAiCapabilityDetector RAM tiering (3GB / 5GB / 9GB) + GPU vendor detection.
 * - G3: ThermalGuardrail headroom & thermal status mapping to SenseiAction budgets.
 * - G4: LiteRtInferenceSession CPU default, GPU checksum self-test fallback, streaming prefix
 *       abort, temperature/token/retry caps, and onTrimMemory immediate unload.
 * - G5: LocalAiModelCatalog RAM-gated & opt-in model selection.
 */
class LocalAiInfraTest {

    private class FakeStrokeGroupDao : StrokeGroupDao {
        val persistedPages = AtomicInteger(0)
        override suspend fun upsertGroup(group: StrokeGroupEntity) {}
        override suspend fun upsertGroups(groups: List<StrokeGroupEntity>) {
            persistedPages.incrementAndGet()
        }
        override suspend fun getGroupsForPage(pageId: String): List<StrokeGroupEntity> = emptyList()
        override suspend fun getGroupsForPageByState(pageId: String, indexState: Int): List<StrokeGroupEntity> = emptyList()
        override suspend fun getDirtyGroups(limit: Int): List<StrokeGroupEntity> = emptyList()
        override suspend fun updateShapeTag(groupId: String, shapeTag: String?, indexState: Int, updatedAtMs: Long) {}
        override suspend fun updateRecognizedTextAndState(groupId: String, recognizedText: String?, indexState: Int, updatedAtMs: Long) {}
        override suspend fun updateIndexState(groupId: String, indexState: Int, updatedAtMs: Long) {}
        override suspend fun deleteGroupsForPage(pageId: String) {}
        override suspend fun upsertXref(xref: StrokeGroupSyllabusXrefEntity) {}
        override suspend fun upsertXrefs(xrefs: List<StrokeGroupSyllabusXrefEntity>) {}
        override suspend fun getXrefsForNode(nodeId: String): List<StrokeGroupSyllabusXrefEntity> = emptyList()
        override suspend fun getXrefsForGroup(groupId: String): List<StrokeGroupSyllabusXrefEntity> = emptyList()
        override suspend fun deleteXrefsForGroup(groupId: String) {}
        override suspend fun getXrefsForGroups(groupIds: List<String>): List<StrokeGroupSyllabusXrefEntity> = emptyList()
        override suspend fun deleteXrefsForGroups(groupIds: List<String>) {}
    }

    private class FakeEngine(
        override val backend: LiteRtBackend,
        private val responses: MutableList<List<String>>
    ) : LiteRtBackendEngine {
        override var isLoaded: Boolean = false
            private set
        var unloadCount: Int = 0
            private set
        var loadCount: Int = 0
            private set
        var lastTemperature: Float = -1f
            private set
        var lastMaxTokens: Int = -1
            private set
        var lastSystemPrompt: String = ""
            private set
        var callCount: Int = 0
            private set

        override suspend fun loadModel(spec: LocalModelSpec, budget: ThermalBudget): Boolean {
            loadCount++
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
            callCount++
            lastTemperature = temperature
            lastMaxTokens = maxOutputTokens
            lastSystemPrompt = systemPrompt
            val chunks = if (responses.size > 1) responses.removeAt(0) else responses.firstOrNull().orEmpty()
            val out = StringBuilder()
            for (chunk in chunks) {
                if (!onToken(chunk)) {
                    return out.toString()
                }
                out.append(chunk)
            }
            return out.toString()
        }

        override fun unload() {
            unloadCount++
            isLoaded = false
        }
    }

    @Test
    fun g1IndexerMutexDoesNotGrowAfterIndexing120Pages(): Unit = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val fakeDao = FakeStrokeGroupDao()
        try {
            val indexer = LivingSyllabusIndexer(
                scope = scope,
                strokeGroupDaoProvider = { fakeDao },
                computeDispatcher = Dispatchers.Default,
                ioDispatcher = Dispatchers.Default,
                idleThresholdMs = 60_000L
            )
            val stroke = SharedStroke(
                id = "s1",
                points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.4f, 0.22f)),
                colorArgb = 0xFF111827L,
                thickness = 3f
            )
            repeat(120) { i ->
                indexer.onPageFlip("page-$i", "nb-1", listOf(stroke))
            }
            // Wait briefly for all 120 flips to complete persistence.
            var waited = 0
            while (fakeDao.persistedPages.get() < 120 && waited < 4_000) {
                delay(20)
                waited += 20
            }
            assertEquals("Expected all 120 pages persisted", 120, fakeDao.persistedPages.get())
            assertEquals("Global writer lock must remain O(1)", 1, indexer.trackedMutexCount())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun g2DeviceAiCapabilityDetectorClassifiesSyntheticRamAndGpuVendors() {
        val gb = 1_000_000_000L
        assertEquals(DeviceAiTier.DISABLED, DeviceAiCapabilityDetector.classifyTier(3L * gb))
        assertEquals(DeviceAiTier.TIER_1_GEMMA_3_1B, DeviceAiCapabilityDetector.classifyTier(5L * gb))
        assertEquals(DeviceAiTier.TIER_2_GEMMA_4_E2B, DeviceAiCapabilityDetector.classifyTier(9L * gb))

        // Binary GiB values produce identical tiers.
        val gib = 1024L * 1024L * 1024L
        assertEquals(DeviceAiTier.DISABLED, DeviceAiCapabilityDetector.classifyTier(3L * gib))
        assertEquals(DeviceAiTier.TIER_1_GEMMA_3_1B, DeviceAiCapabilityDetector.classifyTier(5L * gib))
        assertEquals(DeviceAiTier.TIER_2_GEMMA_4_E2B, DeviceAiCapabilityDetector.classifyTier(9L * gib))

        val mali = DeviceAiCapabilityDetector.detectFromValues(9L * gb, 0.85f, "MT6899 / Mali-G715")
        assertEquals(GpuVendor.MALI, mali.gpuVendor)
        assertEquals(DeviceAiTier.TIER_2_GEMMA_4_E2B, mali.tier)
        assertEquals(0.85f, mali.thermalHeadroom)

        assertEquals(GpuVendor.ADRENO, DeviceAiCapabilityDetector.detectGpuVendor("Qualcomm Adreno 830"))
        assertEquals(GpuVendor.UNKNOWN, DeviceAiCapabilityDetector.detectGpuVendor("generic-soc"))
    }

    @Test
    fun g3ThermalGuardrailMapsHeadroomAndStatusToBudgets() {
        val allow = ThermalGuardrail.mapHeadroomToBudget(0.90f)
        assertEquals(SenseiAction.ALLOW, allow.action)
        assertEquals(4, allow.threads)
        assertEquals(512, allow.batchSize)
        assertFalse(allow.deferToWorkManager)

        val throttleHigh = ThermalGuardrail.mapHeadroomToBudget(0.70f)
        assertEquals(SenseiAction.THROTTLE, throttleHigh.action)
        assertEquals(3, throttleHigh.threads)
        assertEquals(256, throttleHigh.batchSize)

        val throttleMid = ThermalGuardrail.mapHeadroomToBudget(0.50f)
        assertEquals(SenseiAction.THROTTLE, throttleMid.action)
        assertEquals(2, throttleMid.threads)
        assertEquals(128, throttleMid.batchSize)

        val pauseLow = ThermalGuardrail.mapHeadroomToBudget(0.30f)
        assertEquals(SenseiAction.PAUSE, pauseLow.action)
        assertEquals(0, pauseLow.threads)
        assertTrue(pauseLow.deferToWorkManager)

        val pauseOverNormalized = ThermalGuardrail.mapHeadroomToBudget(1.15f)
        assertEquals(SenseiAction.PAUSE, pauseOverNormalized.action)
        assertTrue(pauseOverNormalized.deferToWorkManager)

        val pauseCritical = ThermalGuardrail.mapToBudget(0.95f, PowerManager.THERMAL_STATUS_CRITICAL)
        assertEquals(SenseiAction.PAUSE, pauseCritical.action)
        assertTrue(pauseCritical.deferToWorkManager)
    }

    @Test
    fun g4LiteRtDefaultsToCpuFallsBackOnGpuCorruptionEnforcesJsonAndUnloadsOnTrim(): Unit = runBlocking {
        // 1. Default selects CPU_XNNPACK even when a GPU engine is supplied.
        val cpu = FakeEngine(
            LiteRtBackend.CPU_XNNPACK,
            mutableListOf(listOf("{\"mode\":\"", "SIGN_FLIP\"", ",\"score\":0.9}"))
        )
        val gpu = FakeEngine(
            LiteRtBackend.GPU_DELEGATE,
            mutableListOf(listOf("{\"ok\":true,\"id\":1}"))
        )
        val defaultSession = LiteRtInferenceSession(
            cpuEngine = cpu,
            gpuEngine = gpu,
            enableGpuDelegate = false,
            registerForTrimMemory = false
        )
        val chosen = defaultSession.prepare(
            LocalAiModelCatalog.GEMMA_3_1B,
            ThermalGuardrail.mapHeadroomToBudget(0.90f)
        )
        assertEquals(LiteRtBackend.CPU_XNNPACK, chosen)
        assertEquals(0, gpu.loadCount)

        val result = defaultSession.classifyStructuredJson(
            baseSystemPrompt = "Classify mistake mode.",
            jsonSchema = "{\"mode\":\"string\",\"score\":\"number\"}",
            userPrompt = "ans=5, expected=-5",
            temperature = 0.9f, // must clamp to 0.2f
            maxOutputTokens = 999 // must cap to 256
        )
        assertTrue(result.ok)
        assertEquals(LiteRtBackend.CPU_XNNPACK, result.backendUsed)
        assertEquals(0.2f, cpu.lastTemperature, 0.0001f)
        assertEquals(256, cpu.lastMaxTokens)
        assertTrue(cpu.lastSystemPrompt.contains("Schema:"))

        // 2. GPU startup self-test triggers permanent CPU fallback on 3 corrupted outputs.
        val corruptGpu = FakeEngine(
            LiteRtBackend.GPU_DELEGATE,
            mutableListOf(
                listOf("corrupt{{{", "garbage"),
                listOf("```json\n{\"ok\":true,\"id\":2}"),
                listOf("not-json-at-all")
            )
        )
        val fallbackCpu = FakeEngine(
            LiteRtBackend.CPU_XNNPACK,
            mutableListOf(listOf("{\"mode\":\"UNIT_MISMATCH_CGS_SI\"}"))
        )
        val gpuSession = LiteRtInferenceSession(
            cpuEngine = fallbackCpu,
            gpuEngine = corruptGpu,
            enableGpuDelegate = true,
            registerForTrimMemory = false
        )
        val afterSelfTest = gpuSession.prepare(
            LocalAiModelCatalog.GEMMA_4_E2B,
            ThermalGuardrail.mapHeadroomToBudget(0.90f)
        )
        assertEquals(LiteRtBackend.CPU_XNNPACK, afterSelfTest)
        assertTrue(gpuSession.gpuPermanentlyDisabledForSession)
        assertTrue(corruptGpu.unloadCount >= 1)

        // 3. Streaming invalid JSON prefix aborts early and caps retries at 3.
        val badPrefixCpu = FakeEngine(
            LiteRtBackend.CPU_XNNPACK,
            mutableListOf(listOf("Sure! ", "Here is the answer: {}"))
        )
        val abortSession = LiteRtInferenceSession(
            cpuEngine = badPrefixCpu,
            registerForTrimMemory = false
        )
        val aborted = abortSession.classifyStructuredJson(
            baseSystemPrompt = "Classify.",
            jsonSchema = "{\"mode\":\"string\"}",
            userPrompt = "test"
        )
        assertFalse(aborted.ok)
        assertTrue(aborted.abortedInvalidPrefix)
        assertEquals(3, aborted.attempts)
        assertEquals(3, badPrefixCpu.callCount)

        // 4. v3.5.41 G1: Strict JSONObject GPU self-test rejects extra keys, wrong types, accepts valid whitespace/newlines.
        assertTrue(abortSession.isValidSelfTestPayload("{\n  \"ok\" : true,\n\t\"id\" : 1\n}", 1))
        assertFalse(abortSession.isValidSelfTestPayload("{\"ok\":true,\"id\":1,\"extra\":0}", 1))
        assertFalse(abortSession.isValidSelfTestPayload("{\"ok\":\"true\",\"id\":1}", 1))
        assertFalse(abortSession.isValidSelfTestPayload("{\"ok\":true,\"id\":\"1\"}", 1))
        assertFalse(abortSession.isValidSelfTestPayload("{\"ok\":true}", 1))

        // 5. onTrimMemory unloads model immediately under system pressure.
        val registryCpu = FakeEngine(LiteRtBackend.CPU_XNNPACK, mutableListOf())
        val trimSession = LiteRtInferenceSession(
            cpuEngine = registryCpu,
            registerForTrimMemory = true
        )
        try {
            trimSession.prepare(LocalAiModelCatalog.GEMMA_3_1B, ThermalGuardrail.mapHeadroomToBudget(0.90f))
            assertTrue(registryCpu.isLoaded)
            LocalAiSessionRegistry.onTrimMemory(LiteRtInferenceSession.TRIM_MEMORY_LOW_THRESHOLD)
            assertFalse(registryCpu.isLoaded)
            assertNull(trimSession.currentLoadedSpec)
            assertEquals(LiteRtInferenceSession.TRIM_MEMORY_LOW_THRESHOLD, trimSession.lastTrimMemoryUnloadLevel)
        } finally {
            trimSession.close()
        }
    }

    @Test
    fun g5RamGatedModelSelectionRespectsTierAndOptIn() {
        assertNull(LocalAiModelCatalog.resolveModelToLoad(DeviceAiTier.DISABLED, true, LocalAiDeliverySource.BYOK_OPT_IN))
        assertNull(LocalAiModelCatalog.resolveModelToLoad(DeviceAiTier.TIER_2_GEMMA_4_E2B, false, LocalAiDeliverySource.PLAY_ASSET_DELIVERY))
        assertNull(LocalAiModelCatalog.resolveModelToLoad(DeviceAiTier.TIER_2_GEMMA_4_E2B, true, LocalAiDeliverySource.DISABLED))

        val t1 = LocalAiModelCatalog.resolveModelToLoad(
            DeviceAiTier.TIER_1_GEMMA_3_1B,
            optInEnabled = true,
            deliverySource = LocalAiDeliverySource.BYOK_OPT_IN
        )
        assertNotNull(t1)
        assertEquals("Gemma 3 1B", t1?.displayName)
        assertEquals("W4_AFP16", t1?.quantization)
        assertEquals(770_000_000L, t1?.diskSizeBytes)

        val t2 = LocalAiModelCatalog.resolveModelToLoad(
            DeviceAiTier.TIER_2_GEMMA_4_E2B,
            optInEnabled = true,
            deliverySource = LocalAiDeliverySource.PLAY_ASSET_DELIVERY
        )
        assertNotNull(t2)
        assertEquals("Gemma 4 E2B", t2?.displayName)
        assertEquals(2_481_831_936L, t2?.diskSizeBytes)
        assertEquals(2_860_000_000L, t2?.estimatedResidentRamBytes)
    }
}
