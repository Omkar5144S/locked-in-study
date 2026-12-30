package app.omkar.lockedin.nativeui.mistake

import android.os.PowerManager
import app.omkar.lockedin.data.db.DnaProfileLocalEntity
import app.omkar.lockedin.data.db.MistakeDnaDao
import app.omkar.lockedin.data.db.MistakeEventEntity
import app.omkar.lockedin.nativeui.ai.local.LiteRtBackend
import app.omkar.lockedin.nativeui.ai.local.LiteRtBackendEngine
import app.omkar.lockedin.nativeui.ai.local.LiteRtInferenceSession
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.LocalModelSpec
import app.omkar.lockedin.nativeui.ai.local.ThermalBudget
import app.omkar.lockedin.nativeui.ai.local.ThermalGuardrail
import app.omkar.lockedin.nativeui.data.CbtQuestionState
import app.omkar.lockedin.nativeui.data.CbtSessionState
import app.omkar.lockedin.nativeui.data.CbtSessionStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.5.45 G1–G4 pure-JVM unit tests:
 * - G1: EWMA 72h half-life derived strictly from immutable UUIDv7 `mistake_events` log,
 *       UUIDv7 monotonicity, 1-in-5 tripwire cooldown + 2-clean-solve auto-silence, CBT mask round-trip.
 * - G2: Sensei Local AI CPU-XNNPACK default + ThermalGuardrail PAUSE/THROTTLE/ALLOW gating.
 * - G3: TripwireMicroChip Flow State UI phase-isolation source guard.
 */
class MistakeDnaV3545Test {

    private class FakeMistakeDnaDao : MistakeDnaDao {
        val events = mutableListOf<MistakeEventEntity>()
        val profiles = linkedMapOf<Int, DnaProfileLocalEntity>()

        override suspend fun insertEvent(event: MistakeEventEntity) { events.add(event) }
        override suspend fun insertEvents(events: List<MistakeEventEntity>) { this.events.addAll(events) }
        override suspend fun getEventById(id: String): MistakeEventEntity? = events.firstOrNull { it.id == id }
        override suspend fun getEventsByModeSince(failureMode: Int, sinceMs: Long): List<MistakeEventEntity> =
            events.filter { it.failureMode == failureMode && it.timestampMs >= sinceMs }
                .sortedWith(compareByDescending<MistakeEventEntity> { it.timestampMs }.thenByDescending { it.id })
        override suspend fun getEventsByConceptSince(conceptId: String, sinceMs: Long): List<MistakeEventEntity> =
            events.filter { it.conceptId == conceptId && it.timestampMs >= sinceMs }
        override suspend fun getEventsBySyncState(syncState: Int, limit: Int): List<MistakeEventEntity> =
            events.filter { it.syncState == syncState }.sortedBy { it.id }.take(limit)
        override suspend fun updateSyncState(ids: List<String>, newSyncState: Int) {}
        override suspend fun countEvents(): Int = events.size
        override suspend fun clearEvents() { events.clear() }
        override suspend fun getProfile(failureMode: Int): DnaProfileLocalEntity? = profiles[failureMode]
        override suspend fun getAllProfiles(): List<DnaProfileLocalEntity> = profiles.values.toList()
        override suspend fun upsertProfile(profile: DnaProfileLocalEntity) { profiles[profile.failureMode] = profile }
        override suspend fun upsertProfiles(profiles: List<DnaProfileLocalEntity>) {
            profiles.forEach { this.profiles[it.failureMode] = it }
        }
        override suspend fun clearProfiles() { profiles.clear() }
        override suspend fun getAllEventsChronological(): List<MistakeEventEntity> =
            events.sortedWith(compareBy<MistakeEventEntity> { it.timestampMs }.thenBy { it.id })
    }

    private class FakeEngine(
        override val backend: LiteRtBackend = LiteRtBackend.CPU_XNNPACK,
        private val reply: String = """{"ok":true}"""
    ) : LiteRtBackendEngine {
        override var isLoaded: Boolean = false
            private set
        var calls: Int = 0
            private set
        var lastMaxTokens: Int = -1
            private set
        var unloads: Int = 0
            private set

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
            lastMaxTokens = maxOutputTokens
            onToken(reply)
            return reply
        }

        override fun unload() {
            unloads++
            isLoaded = false
        }
    }

    @Test
    fun ewmaDecayDerivedFromImmutableLogFollows72HourHalfLife() = runBlocking {
        val dao = FakeMistakeDnaDao()
        val t0 = 1_700_000_000_000L
        val halfLife = MistakeDnaEwma.HALF_LIFE_MS
        assertEquals(72L * 3_600_000L, halfLife)

        dao.insertEvent(
            MistakeEventEntity(
                id = UuidV7.generate(t0),
                questionId = "q1",
                conceptId = "Electrostatics",
                failureMode = FailureMode.SIGN_FLIP.bit,
                failureMask = FailureMode.SIGN_FLIP.mask,
                weight = 1.0f,
                sourceType = "MCQ",
                timestampMs = t0
            )
        )

        val at0h = dao.computeDecayedScoreFromLog(FailureMode.SIGN_FLIP.bit, nowMs = t0)
        val at72h = dao.computeDecayedScoreFromLog(FailureMode.SIGN_FLIP.bit, nowMs = t0 + halfLife)
        val at144h = dao.computeDecayedScoreFromLog(FailureMode.SIGN_FLIP.bit, nowMs = t0 + 2L * halfLife)

        assertEquals(MistakeDnaEwma.DEFAULT_ALPHA, at0h, 0.001f)
        assertEquals(at0h * 0.5f, at72h, 0.001f)
        assertEquals(at0h * 0.25f, at144h, 0.001f)
        // Re-evaluating at t0 again produces identical result (derived, zero mutable decay state).
        assertEquals(at0h, dao.computeDecayedScoreFromLog(FailureMode.SIGN_FLIP.bit, nowMs = t0), 0.0001f)
    }

    @Test
    fun uuidV7IsStrictlyMonotonicAcrossSameMsBurstAndBackwardClock() {
        val baseMs = 1_750_000_000_000L
        val sameMsIds = (0 until 50).map { UuidV7.generate(baseMs) }
        for (i in 1 until sameMsIds.size) {
            assertTrue("UUIDv7 must strictly increase within same ms", sameMsIds[i - 1] < sameMsIds[i])
        }
        val afterBackwardClock = UuidV7.generate(baseMs - 60_000L)
        assertTrue("UUIDv7 must remain monotonic on backward clock jump", sameMsIds.last() < afterBackwardClock)
    }

    @Test
    fun tripwirePipelineEnforcesOneInFiveCooldownAndTwoCleanSolveSilence() = runBlocking {
        val dao = FakeMistakeDnaDao()
        val tracker = TripwireSessionTracker()
        val t0 = 1_700_000_000_000L
        val mask = FailureMode.SIGN_FLIP.mask

        // Record a SIGN_FLIP failure so score exceeds 0.25 threshold (DEFAULT_ALPHA = 0.35).
        MistakeDnaPipeline.recordMcqOutcome(
            dao = dao,
            questionId = "q_fail",
            conceptId = "Kinematics",
            stemText = "Find velocity",
            selectedOptionIndex = 1,
            correctOptionIndex = 0,
            distractorFailureMasks = listOf(0, mask, 0, 0),
            expectedTrapMask = mask,
            nowMs = t0
        )
        assertEquals(1, dao.countEvents())
        assertEquals(mask, dao.events.single().failureMask)

        // Question 0 -> triggers.
        val d0 = MistakeDnaPipeline.evaluateTripwireFromLog(dao, tracker, mask, t0 + 1000L)
        assertTrue(d0.shouldShow)
        assertEquals(FailureMode.SIGN_FLIP, d0.failureMode)

        // Questions 1..4 -> suppressed by 1-in-5 cooldown.
        for (step in 1..4) {
            val suppressed = MistakeDnaPipeline.evaluateTripwireFromLog(dao, tracker, mask, t0 + 1000L + step)
            assertFalse("Step $step must respect cooldown", suppressed.shouldShow)
            assertEquals(TripwireBlockReason.COOLDOWN_ACTIVE, suppressed.reason)
        }

        // Question 5 -> eligible again.
        val d5 = MistakeDnaPipeline.evaluateTripwireFromLog(dao, tracker, mask, t0 + 2000L)
        assertTrue(d5.shouldShow)

        // 2 consecutive clean solves -> auto-silenced.
        repeat(2) { i ->
            MistakeDnaPipeline.recordMcqOutcome(
                dao = dao,
                questionId = "q_clean_$i",
                conceptId = "Kinematics",
                stemText = "Find velocity",
                selectedOptionIndex = 0,
                correctOptionIndex = 0,
                distractorFailureMasks = listOf(0, mask, 0, 0),
                expectedTrapMask = mask,
                nowMs = t0 + 3000L + i
            )
        }
        tracker.reset()
        val silenced = MistakeDnaPipeline.evaluateTripwireFromLog(dao, tracker, mask, t0 + 4000L)
        assertFalse(silenced.shouldShow)
        assertEquals(TripwireBlockReason.SILENCED_BY_STREAK, silenced.reason)
    }

    @Test
    fun cbtSessionStoreRoundTrips16BitDistractorAndTrapMasks() {
        val q = CbtQuestionState(
            number = 1,
            visited = true,
            questionId = "pyq_1",
            subjectName = "Physics",
            chapter = "Optics",
            prompt = "Find focal length",
            options = listOf("10", "-10", "0.1", "100"),
            correctOption = "A",
            distractorMasks = listOf(0, FailureMode.SIGN_FLIP.mask, FailureMode.INVERSE_RATIO_TRAP.mask, FailureMode.UNIT_MISMATCH_CGS_SI.mask),
            expectedTrapMask = FailureModeMask.of(FailureMode.SIGN_FLIP, FailureMode.INVERSE_RATIO_TRAP)
        )
        val session = CbtSessionState(
            sessionId = "s_masks",
            title = "Mask Test",
            startedElapsedRealtimeMs = 1000L,
            deadlineElapsedRealtimeMs = 61_000L,
            currentQuestion = 1,
            questions = listOf(q)
        )
        val json = CbtSessionStore.serializeSession(session, nowElapsedMs = 1000L)
        val restored = CbtSessionStore.deserializeSession(json, nowElapsedMs = 1000L).questions.single()
        assertEquals(q.distractorMasks, restored.distractorMasks)
        assertEquals(q.expectedTrapMask, restored.expectedTrapMask)
    }

    @Test
    fun liteRtSessionGatesInferenceBehindThermalGuardrailOnCpuXnnpack() = runBlocking {
        val cpu = FakeEngine(LiteRtBackend.CPU_XNNPACK, """{"mode":"SIGN_FLIP"}""")
        val guardrail = ThermalGuardrail()
        val session = LiteRtInferenceSession(
            cpuEngine = cpu,
            registerForTrimMemory = false,
            thermalGuardrail = guardrail
        )

        // 1. Critical headroom -> PAUSE blocks inference & unloads model.
        guardrail.sampleNow(headroom = 0.20f, thermalStatus = PowerManager.THERMAL_STATUS_CRITICAL)
        session.prepare(LocalAiModelCatalog.GEMMA_3_1B, guardrail.budget.value)
        assertFalse(cpu.isLoaded)
        val paused = session.classifyStructuredJson("sys", "{}", "user")
        assertFalse(paused.ok)
        assertTrue(paused.thermalPaused)
        assertEquals(0, cpu.calls)

        // 2. Moderate headroom -> THROTTLE runs on CPU_XNNPACK with capped tokens.
        guardrail.sampleNow(headroom = 0.50f, thermalStatus = PowerManager.THERMAL_STATUS_NONE)
        assertEquals(LiteRtBackend.CPU_XNNPACK, session.prepare(LocalAiModelCatalog.GEMMA_3_1B, guardrail.budget.value))
        val throttled = session.classifyStructuredJson("sys", "{}", "user", maxOutputTokens = 256)
        assertTrue(throttled.ok)
        assertTrue(throttled.thermalThrottled)
        assertEquals(LiteRtBackend.CPU_XNNPACK, throttled.backendUsed)
        assertEquals(128, cpu.lastMaxTokens)

        // 3. Good headroom -> ALLOW runs full budget on CPU_XNNPACK.
        guardrail.sampleNow(headroom = 0.90f, thermalStatus = PowerManager.THERMAL_STATUS_NONE)
        val allowed = session.classifyStructuredJson("sys", "{}", "user", maxOutputTokens = 256)
        assertTrue(allowed.ok)
        assertFalse(allowed.thermalThrottled)
        assertFalse(allowed.thermalPaused)
        assertEquals(256, cpu.lastMaxTokens)
    }

    @Test
    fun tripwireMicroChipUsesPhaseIsolationWithoutBlurOrNoise() {
        val raw = File("src/main/java/app/omkar/lockedin/nativeui/mistake/TripwireMicroChip.kt").readText()
        val codeOnly = raw
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("""//.*"""), "")
        assertTrue(codeOnly.contains(".offset {"))
        assertTrue(codeOnly.contains(".graphicsLayer {"))
        assertTrue(codeOnly.contains(".drawWithCache {"))
        assertFalse(codeOnly.contains("createBlurEffect"))
        assertFalse(codeOnly.contains("RenderEffect"))
        assertFalse(codeOnly.contains("perlin", ignoreCase = true))
    }
}
