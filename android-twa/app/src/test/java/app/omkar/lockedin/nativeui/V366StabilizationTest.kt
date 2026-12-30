package app.omkar.lockedin.nativeui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.EconomyLedgerEntryEntity
import app.omkar.lockedin.data.db.FocusParkedThoughtEntity
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelStorage
import app.omkar.lockedin.nativeui.ai.local.SenseiModelManager
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.FocusParkedThoughtsManager
import app.omkar.lockedin.nativeui.data.SyncConflictResolver
import app.omkar.lockedin.nativeui.data.SyncEntityRecord
import app.omkar.lockedin.nativeui.data.SyncPayload
import app.omkar.lockedin.nativeui.data.SyncSerializer
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.spatial.GhostOverlayController
import app.omkar.lockedin.nativeui.spatial.GhostViewportQuery
import app.omkar.lockedin.nativeui.spatial.SpatialMemorySearcher
import app.omkar.lockedin.nativeui.sync.FieldLevelLwwResolver
import app.omkar.lockedin.nativeui.sync.HlcFieldMapStore
import app.omkar.lockedin.nativeui.sync.HlcSyncWatermarkStore
import app.omkar.lockedin.nativeui.sync.HlcTimestamp
import app.omkar.lockedin.nativeui.sync.TombstoneGarbageCollector
import app.omkar.lockedin.nativeui.ui.dashboards.CoreDashboardCachePolicy
import app.omkar.lockedin.nativeui.ui.home.ParkedThoughtsReviewCard
import app.omkar.lockedin.nativeui.ui.settings.SenseiModelSettingsContent
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import app.omkar.lockedin.nativeui.ui.theme.PerformanceMode
import app.omkar.lockedin.nativeui.ui.tools.VoiceOverInkAudioEngine
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.io.path.createTempDirectory

/**
 * v3.6.6 G5 verification suite:
 * - G1: Realme 15X DPR cap, spatial throttle (10 Hz), 250 ms cold-start gate, device matrix.
 * - G2: Focus Thought Parking Lot Room persistence + survive DB reopen + review flow + Compose UI.
 * - G3: Deterministic 100-trial 2-record offline HLC convergence, HlcFieldMapStore, Tombstone GC
 *       minReplicaAckCount guard, Economy Ledger cold-start hydration after mid-transaction kill.
 * - G4: Sensei 3-tier recommendation (RAM + thermal), ETag `If-Range` resume, self-test,
 *       CoreDashboardCachePolicy, VoiceOverInk PCM peak normalization.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1000dp-mdpi")
class V366StabilizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    // ---------- G1: Realme 15X Performance Floor ----------

    @Test
    fun g1DeviceMatrixIncludesRealme15xAndDprCapAppliesBelow6Gb() {
        val names = PerformanceMode.DEVICE_TEST_MATRIX.map { it.name }
        assertTrue(names.contains("iQOO 15"))
        assertTrue(names.contains("Vivo Y33s"))
        assertTrue(names.contains("Realme 15X"))

        val fourGb = 4L * 1024L * 1024L * 1024L
        val sixGb = 6L * 1024L * 1024L * 1024L
        val twelveGb = 12L * 1024L * 1024L * 1024L

        assertEquals(2.0f, PerformanceMode.effectiveCanvasDpr(3.0f, fourGb), 0.001f)
        assertEquals(1.75f, PerformanceMode.effectiveCanvasDpr(1.75f, fourGb), 0.001f)
        assertEquals(3.0f, PerformanceMode.effectiveCanvasDpr(3.0f, sixGb), 0.001f)
        assertEquals(3.0f, PerformanceMode.effectiveCanvasDpr(3.0f, twelveGb), 0.001f)
        assertEquals(2.0f, PerformanceMode.effectiveCanvasDpr(3.0f, twelveGb, isLowRamDevice = true), 0.001f)

        assertEquals(720, PerformanceMode.scaledBackingDimension(1080, 3.0f, 2.0f))
        assertEquals(1080, PerformanceMode.scaledBackingDimension(1080, 3.0f, 3.0f))

        assertEquals(100L, PerformanceMode.effectiveSpatialThrottleMs(fourGb, defaultDebounceMs = 16L))
        assertEquals(16L, PerformanceMode.effectiveSpatialThrottleMs(twelveGb, defaultDebounceMs = 16L))
        assertEquals(250L, PerformanceMode.COLD_START_IDLE_GATE_MS)
        assertTrue(PerformanceMode.isMidRangeDimensity("MT6835", "Realme 15X"))
        assertFalse(PerformanceMode.isMidRangeDimensity("Snapdragon 8 Elite", "iQOO 15"))
    }

    // ---------- G2: Focus Thought Parking Lot Persistence & Review Flow ----------

    @Test
    fun g2FocusParkedThoughtsSurviveDbReopenAndSupportReviewActions() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v366_thoughts_test.db"
        context.deleteDatabase(dbName)
        try {
            val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val t1 = FocusParkedThoughtsManager.parkThought(db1, "ses_100", "Buy graph notebook", nowMs = 1_700_000_000_000L)
            val t2 = FocusParkedThoughtsManager.parkThought(db1, "ses_100", "Check Gauss law example 4", nowMs = 1_700_000_060_000L)
            val t3 = FocusParkedThoughtsManager.parkThought(db1, "ses_99", "Old session thought", nowMs = 1_699_999_000_000L)
            assertNotNull(t1)
            assertNotNull(t2)
            assertNotNull(t3)
            // Simulate app kill by closing DB completely.
            db1.close()

            val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            try {
                assertEquals(3, FocusParkedThoughtsManager.countUnreviewed(db2))
                val ses100 = FocusParkedThoughtsManager.loadUnreviewedForSession(db2, "ses_100")
                assertEquals(2, ses100.size)
                assertEquals("- Buy graph notebook", FocusParkedThoughtsManager.formatAsMarkdownBullet(ses100[0].text))

                // Review actions: keep for later (inbox) + discard + move to note
                FocusParkedThoughtsManager.keepForLater(db2, t1!!.id)
                FocusParkedThoughtsManager.discard(db2, t2!!.id)

                assertEquals(1, FocusParkedThoughtsManager.countUnreviewed(db2))
                assertEquals(1, FocusParkedThoughtsManager.loadInbox(db2).size)
                assertEquals("Buy graph notebook", FocusParkedThoughtsManager.loadInbox(db2)[0].text)
                assertEquals(0, FocusParkedThoughtsManager.loadUnreviewedForSession(db2, "ses_100").size)

                // Move remaining thought to a note as a Markdown bullet
                val noteId = FocusParkedThoughtsManager.moveToCurrentNote(context, db2, t3!!)
                assertTrue(noteId.isNotBlank())
                assertEquals(0, FocusParkedThoughtsManager.countUnreviewed(db2))
                val moved = db2.focusParkedThoughtDao().getAllForSession("ses_99").single()
                assertEquals(FocusParkedThoughtEntity.STATUS_MOVED_TO_NOTE, moved.status)
                assertEquals(noteId, moved.noteId)
            } finally {
                db2.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun g2ParkedThoughtsReviewCardDisplaysAllActions() {
        val sample = listOf(
            FocusParkedThoughtEntity(
                id = "th1",
                sessionId = "ses_1",
                text = "Revise rotational inertia formula",
                createdAt = 1_700_000_000_000L
            )
        )
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    ParkedThoughtsReviewCard(
                        thoughts = sample,
                        onMoveToNote = {},
                        onKeepForLater = {},
                        onDiscard = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.onNodeWithText("Review parked thoughts").assertIsDisplayed()
        composeRule.onNodeWithText("Revise rotational inertia formula").assertIsDisplayed()
        composeRule.onNodeWithText("Move to current note").assertIsDisplayed()
        composeRule.onNodeWithText("Keep for later").assertIsDisplayed()
        composeRule.onNodeWithText("Discard").assertIsDisplayed()
    }

    // ---------- G3: Offline 2-Record HLC Convergence, Tombstone GC & Economy Hydration ----------

    @Test
    fun g3DeterministicPropertyTestTwoRecordOfflineHlcConvergence() {
        val rng = Random(366_001L)
        repeat(100) { trial ->
            val baseMs = 1_700_000_000_000L + trial * 10_000L
            val h0 = HlcTimestamp(baseMs, 0, "base0000").toHlcString()

            val aTitleMs = baseMs + 100L + rng.nextInt(500)
            val aBodyMs = baseMs + 100L + rng.nextInt(500)
            val bBodyMs = baseMs + 100L + rng.nextInt(500)
            val bTagsMs = baseMs + 100L + rng.nextInt(500)

            val hATitle = HlcTimestamp(aTitleMs, 0, "devA0001").toHlcString()
            val hABody = HlcTimestamp(aBodyMs, 0, "devA0001").toHlcString()
            val hBBody = HlcTimestamp(bBodyMs, 0, "devB0002").toHlcString()
            val hBTags = HlcTimestamp(bTagsMs, 0, "devB0002").toHlcString()

            val bodyAWins = HlcTimestamp.compareStrings(hABody, hBBody) > 0
            val expectedBody = if (bodyAWins) "Body from A ($trial)" else "Body from B ($trial)"

            val recAJson = JSONObject()
                .put("id", "note_1")
                .put("title", "Title from A ($trial)")
                .put("body", "Body from A ($trial)")
                .put("tags", JSONArray().put("orig"))
                .put("updatedAtMs", maxOf(aTitleMs, aBodyMs))
                .put(
                    FieldLevelLwwResolver.KEY_FIELD_HLCS,
                    FieldLevelLwwResolver.encodeFieldHlcs(
                        mapOf("id" to h0, "title" to hATitle, "body" to hABody, "tags" to h0)
                    )
                )

            val recBJson = JSONObject()
                .put("id", "note_1")
                .put("title", "Orig Title")
                .put("body", "Body from B ($trial)")
                .put("tags", JSONArray().put("jee").put("physics"))
                .put("updatedAtMs", maxOf(bBodyMs, bTagsMs))
                .put(
                    FieldLevelLwwResolver.KEY_FIELD_HLCS,
                    FieldLevelLwwResolver.encodeFieldHlcs(
                        mapOf("id" to h0, "title" to h0, "body" to hBBody, "tags" to hBTags)
                    )
                )

            val payloadA = SyncPayload(
                version = SyncSerializer.SCHEMA_VERSION,
                exportedAtMs = maxOf(aTitleMs, aBodyMs),
                updatedAtMs = maxOf(aTitleMs, aBodyMs),
                data = mapOf("notebook_pages" to listOf(SyncEntityRecord("note_1", maxOf(aTitleMs, aBodyMs), recAJson.toString())))
            )
            val payloadB = SyncPayload(
                version = SyncSerializer.SCHEMA_VERSION,
                exportedAtMs = maxOf(bBodyMs, bTagsMs),
                updatedAtMs = maxOf(bBodyMs, bTagsMs),
                data = mapOf("notebook_pages" to listOf(SyncEntityRecord("note_1", maxOf(bBodyMs, bTagsMs), recBJson.toString())))
            )

            // Sync order A <- B and B <- A MUST converge to the exact same state.
            val mergedAB = JSONObject(SyncConflictResolver.merge(payloadA, payloadB).data["notebook_pages"]!!.single().payloadJson)
            val mergedBA = JSONObject(SyncConflictResolver.merge(payloadB, payloadA).data["notebook_pages"]!!.single().payloadJson)

            assertEquals("Trial $trial title A lost (AB)", "Title from A ($trial)", mergedAB.getString("title"))
            assertEquals("Trial $trial title A lost (BA)", "Title from A ($trial)", mergedBA.getString("title"))
            assertEquals("Trial $trial body wrong (AB)", expectedBody, mergedAB.getString("body"))
            assertEquals("Trial $trial body wrong (BA)", expectedBody, mergedBA.getString("body"))
            assertEquals("Trial $trial tags B lost (AB)", "[\"jee\",\"physics\"]", mergedAB.getJSONArray("tags").toString())
            assertEquals("Trial $trial tags B lost (BA)", "[\"jee\",\"physics\"]", mergedBA.getJSONArray("tags").toString())
        }
    }

    @Test
    fun g3HlcFieldMapStorePersistsPerFieldMaps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val h1 = HlcTimestamp(1_700_000_000_001L, 0, "devA0001").toHlcString()
        val key = HlcFieldMapStore.recordKey("notebook_pages", "n42")
        HlcFieldMapStore.putAll(context, mapOf(key to mapOf("title" to h1, "body" to h1)))
        val loaded = HlcFieldMapStore.get(context, "notebook_pages", "n42")
        assertEquals(h1, loaded["title"])
        assertEquals(h1, loaded["body"])
        HlcSyncWatermarkStore.recordConfirmedWatermark(context, "devA0001", h1)
        assertEquals(h1, HlcSyncWatermarkStore.getReplicaWatermarks(context)["devA0001"])
    }

    @Test
    fun g3TombstoneGcEnforcesMinReplicaAckCount() {
        val nowMs = 1_700_000_000_000L + 10L * 24L * 60L * 60L * 1000L
        val deletedAt = HlcTimestamp(1_700_000_000_000L, 0, "devA").toHlcString()
        val ackA = HlcTimestamp(1_700_000_000_000L + 1_000L, 0, "devA").toHlcString()
        val ackB = HlcTimestamp(1_700_000_000_000L + 2_000L, 0, "devB").toHlcString()
        val oldAckB = HlcTimestamp(1_700_000_000_000L - 1_000L, 0, "devB").toHlcString()

        // Single ack passes when minReplicaAckCount=1, fails when minReplicaAckCount=2.
        assertTrue(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA), minReplicaAckCount = 1))
        assertFalse(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA), minReplicaAckCount = 2))
        assertNull(TombstoneGarbageCollector.computeSafeBounds(nowMs, listOf(ackA), minReplicaAckCount = 2))

        // Unacknowledged second replica blocks GC even when first replica is caught up.
        assertFalse(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA, oldAckB), minReplicaAckCount = 2))
        assertFalse(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA, null), minReplicaAckCount = 2))

        // Both replicas caught up past deletion & past retention window -> safe to purge.
        assertTrue(TombstoneGarbageCollector.isEligibleForPurge(deletedAt, nowMs, listOf(ackA, ackB), minReplicaAckCount = 2))
    }

    @Test
    fun g3EconomyLedgerColdStartHydrationIgnoresStalePrefs() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v366_economy_hydrate.db"
        context.deleteDatabase(dbName)
        EconomyAndPetStore.resetForTest()
        // Write stale/corrupted balance in SharedPreferences simulating mid-transaction crash.
        context.getSharedPreferences("lockedin_economy_store", Context.MODE_PRIVATE)
            .edit()
            .putInt("coins", 9999)
            .putInt("total_xp", 8888)
            .commit()

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            db.economyLedgerDao().append(
                EconomyLedgerEntryEntity(
                    id = "l1",
                    deltaCoins = 120,
                    deltaTotalXp = 300,
                    deltaPetXp = 50,
                    deltaStreakFreezes = 1,
                    reason = "FOCUS_REWARD",
                    hlc = HlcTimestamp(1_700_000_000_000L, 0, "devA").toHlcString(),
                    nodeId = "devA",
                    createdAtMs = 1_700_000_000_000L
                )
            )
            db.economyLedgerDao().append(
                EconomyLedgerEntryEntity(
                    id = "l2",
                    deltaCoins = -45,
                    deltaTotalXp = 0,
                    deltaPetXp = 10,
                    deltaStreakFreezes = 0,
                    reason = "BUY_TREAT",
                    hlc = HlcTimestamp(1_700_000_000_100L, 0, "devA").toHlcString(),
                    nodeId = "devA",
                    createdAtMs = 1_700_000_000_100L
                )
            )
            // Restart simulation: init loads stale prefs, hydrateFromLedger recomputes SUM(delta*).
            EconomyAndPetStore.init(context)
            assertEquals(9999, EconomyAndPetStore.state.value.coins)
            val hydrated = EconomyAndPetStore.hydrateFromLedger(db)
            assertTrue(hydrated)
            assertEquals(75, EconomyAndPetStore.state.value.coins)
            assertEquals(300, EconomyAndPetStore.state.value.totalXp)
            assertEquals(60, EconomyAndPetStore.state.value.petXp)
            assertEquals(1, EconomyAndPetStore.state.value.streakFreezes)
        } finally {
            EconomyAndPetStore.resetForTest()
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    // ---------- G4: Sensei 3-Tier + ETag If-Range + Dashboard Cache + VoiceOverInk ----------

    @Test
    fun g4SenseiModelTierSelectionAndThermalStepDown() {
        val gb = 1_000_000_000L
        assertEquals(3, LocalAiModelCatalog.ALL_TIERS.size)
        assertEquals(LocalAiModelCatalog.GEMMA_3_1B, LocalAiModelCatalog.recommendSpecForDevice(4L * gb, 0.2f))
        assertEquals(LocalAiModelCatalog.GEMMA_3_2B_MEDIUM, LocalAiModelCatalog.recommendSpecForDevice(6L * gb, 0.2f))
        assertEquals(LocalAiModelCatalog.GEMMA_4_E2B, LocalAiModelCatalog.recommendSpecForDevice(12L * gb, 0.2f))
        // High thermal headroom steps down one tier.
        assertEquals(LocalAiModelCatalog.GEMMA_3_2B_MEDIUM, LocalAiModelCatalog.recommendSpecForDevice(12L * gb, 0.92f))
        assertEquals(LocalAiModelCatalog.GEMMA_3_1B, LocalAiModelCatalog.recommendSpecForDevice(6L * gb, 0.95f))
    }

    @Test
    fun g4SenseiResumeSendsIfRangeAndRejectsChangedEtag() = runBlocking {
        val payload = ByteArray(2048) { (it * 13 % 241).toByte() }
        val sha = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        val capturedIfRange = AtomicReference<String?>(null)
        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val running = AtomicBoolean(true)
        val worker = thread(isDaemon = true) {
            while (running.get()) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                runCatching {
                    sock.use { client ->
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("If-Range:", ignoreCase = true)) {
                                capturedIfRange.set(line.substringAfter(":").trim())
                            }
                        }
                        val body = payload.copyOfRange(512, payload.size)
                        val headers = "HTTP/1.1 206 Partial Content\r\n" +
                            "ETag: \"v2-changed\"\r\n" +
                            "Content-Range: bytes 512-${payload.size - 1}/${payload.size}\r\n" +
                            "Content-Length: ${body.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        client.getOutputStream().write(headers.toByteArray(Charsets.US_ASCII))
                        client.getOutputStream().write(body)
                        client.getOutputStream().flush()
                    }
                }
            }
        }
        val dir = createTempDirectory("sensei_etag_").toFile()
        try {
            val url = "http://127.0.0.1:${server.localPort}/model.litertlm"
            val spec = LocalAiModelCatalog.GEMMA_3_1B
            val target = LocalAiModelStorage.modelFileInDir(dir, spec)
            val part = LocalAiModelStorage.partialFile(target)
            part.writeBytes(payload.copyOfRange(0, 512))
            LocalAiModelStorage.writePartialMeta(target, url, 512L, sha, etag = "\"v1-original\"")

            val manager = SenseiModelManager(dir, spec, minValidBytes = 1024L)
            val result = manager.downloadFromUrl(url, sha)
            assertEquals("\"v1-original\"", capturedIfRange.get())
            assertTrue(result is SenseiModelStatus.DownloadFailed)
            assertFalse("Stale .part must be deleted on ETag mismatch", part.exists())
        } finally {
            running.set(false)
            runCatching { server.close() }
            runCatching { worker.join(500L) }
            dir.deleteRecursively()
        }
    }

    @Test
    fun g4SenseiSelfTestAndTierPickerComposeUi() {
        val dir = createTempDirectory("sensei_selftest_").toFile()
        try {
            val file = LocalAiModelStorage.modelFileInDir(dir, LocalAiModelCatalog.GEMMA_3_1B)
            val bytes = ByteArray(2048) { (it % 127).toByte() }
            file.writeBytes(bytes)
            val sha = LocalAiModelStorage.writeVerifiedMarker(file)
            assertTrue(LocalAiModelStorage.runSelfTest(file, minValidBytes = 1024L, expectedSha256 = sha).passed)
            assertFalse(LocalAiModelStorage.runSelfTest(file, minValidBytes = 1024L, expectedSha256 = "0".repeat(64)).passed)

            val ready = SenseiModelStatus.Ready(
                spec = LocalAiModelCatalog.GEMMA_3_2B_MEDIUM,
                targetPath = file.absolutePath,
                fileSizeBytes = file.length(),
                verifiedSha256 = true
            )
            composeRule.setContent {
                LockedInTheme {
                    CompositionLocalProvider(LocalReducedMotion provides true) {
                        SenseiModelSettingsContent(
                            status = ready,
                            palette = LocalLockedInPalette.current,
                            onStartDownload = {},
                            onCancelDownload = {},
                            onRetryDownload = {},
                            onDeleteModel = {},
                            onRefresh = {},
                            availableSpecs = LocalAiModelCatalog.ALL_TIERS,
                            recommendedSpecId = LocalAiModelCatalog.GEMMA_3_2B_MEDIUM.id,
                            onTestModel = {}
                        )
                    }
                }
            }
            composeRule.onNodeWithText("Recommended for your device").assertIsDisplayed()
            composeRule.onNodeWithText("Test model").assertIsDisplayed()
            composeRule.onNodeWithText("Small · Gemma 3 1B").assertIsDisplayed()
            composeRule.onNodeWithText("Medium · Gemma 3 2B Balanced").assertIsDisplayed()
            composeRule.onNodeWithText("Large · Gemma 4 E2B").assertIsDisplayed()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun g4DashboardCachePolicySkipsReloadOnOpenHideToggle() {
        assertFalse(CoreDashboardCachePolicy.shouldReload(false, false, -1, 0, -1, 0))
        assertTrue(CoreDashboardCachePolicy.shouldReload(true, false, -1, 0, -1, 0))
        // Toggling Open/Hide with unchanged invalidationSignal and refreshNonce skips reload.
        assertFalse(CoreDashboardCachePolicy.shouldReload(true, true, 0, 0, 0, 0))
        // Explicit Refresh or Room invalidation triggers reload.
        assertTrue(CoreDashboardCachePolicy.shouldReload(true, true, 0, 1, 0, 0))
        assertTrue(CoreDashboardCachePolicy.shouldReload(true, true, 0, 0, 0, 1))
    }

    @Test
    fun g4VoiceOverInkPeakNormalizesCorrectly() {
        assertEquals(0f, VoiceOverInkAudioEngine.computePeakNormalized(ShortArray(0)), 0.001f)
        val samples = shortArrayOf(0, 16383, -16384, 500)
        assertTrue(VoiceOverInkAudioEngine.computePeakNormalized(samples) in 0.49f..0.51f)
    }
}
