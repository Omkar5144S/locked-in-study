package app.omkar.lockedin.nativeui

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.data.search.NoteSearchFts5Database
import app.omkar.lockedin.data.search.NoteSearchFts5Store
import app.omkar.lockedin.nativeui.ai.local.DownloadRoutingPolicy
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelStorage
import app.omkar.lockedin.nativeui.ai.local.ModelDownloadPhase
import app.omkar.lockedin.nativeui.ai.local.ModelDownloadTransport
import app.omkar.lockedin.nativeui.ai.local.ResumableModelDownloader
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import app.omkar.lockedin.nativeui.ink.DotGridTileSpec
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.HistoricalSampleBuffer
import app.omkar.lockedin.nativeui.ink.InkCanvasLayerPolicy
import app.omkar.lockedin.nativeui.ink.NoteSearchFilters
import app.omkar.lockedin.nativeui.ink.NoteSearchIndex
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.notebook.CanvasFocusChrome
import app.omkar.lockedin.nativeui.ui.notebook.DockEdge
import app.omkar.lockedin.nativeui.ui.notebook.DockableActiveToolMenu
import app.omkar.lockedin.nativeui.ui.notebook.DockableToolMenuMath
import app.omkar.lockedin.nativeui.ui.notebook.TranscriptSegment
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.io.path.createTempDirectory

/**
 * v3.6.8 G5 verification suite:
 * - G1: ResumableModelDownloader StatFs 64 MiB pre-flight, HTTP Range + If-Range ETag resume,
 *       streaming SHA-256 verification, atomic Files.move promotion, UIDT vs fallback routing.
 * - G2: 4-layer InkCanvasSurface HistoricalSampleBuffer (180Hz/360Hz), DPR capping (<6 GB RAM),
 *       incremental raster policy, and source invariants (no RenderEffect blur, no pan/scale cache reads).
 * - G3: Persistent Room FTS5 (`BundledSQLiteDriver`) indexing across canonical docs, incremental
 *       reindex, durable `indexVersion`, and strict SN-09 locked-note pre-match exclusion.
 * - G4: DockableActiveToolMenu 4-edge snap math (default BOTTOM), Compose UI, and CanvasFocusChrome fade.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1000dp-mdpi")
class V368PerformanceReliabilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resolveMainSourceFile(relativePath: String): File = listOf(
        File("src/main/java/$relativePath"),
        File("android-twa/app/src/main/java/$relativePath")
    ).first { it.exists() }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    // -------------------------------------------------------------------------
    // G1: ResumableModelDownloader
    // -------------------------------------------------------------------------

    @Test
    fun g1RoutingAndStoragePreflightEnforceSafetyMargin() {
        assertEquals(ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER, DownloadRoutingPolicy.selectTransport(34))
        assertEquals(ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER, DownloadRoutingPolicy.selectTransport(35))
        assertEquals(ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK, DownloadRoutingPolicy.selectTransport(33))
        assertEquals(ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK, DownloadRoutingPolicy.selectTransport(26))

        val margin = DownloadRoutingPolicy.SAFETY_MARGIN_BYTES
        assertEquals(64L * 1024L * 1024L, margin)
        val modelSize = 100L * 1024L * 1024L
        assertFalse(DownloadRoutingPolicy.hasSufficientStorage(modelSize + margin - 1L, modelSize))
        assertTrue(DownloadRoutingPolicy.hasSufficientStorage(modelSize + margin, modelSize))
        assertTrue(DownloadRoutingPolicy.hasSufficientStorage(50L * 1024L * 1024L + margin, modelSize, alreadyDownloadedBytes = 50L * 1024L * 1024L))
    }

    @Test
    fun g1PreflightBlocksDownloadWhenStorageBelowMargin(): Unit = runBlocking {
        val dir = createTempDirectory("v368_preflight_").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B
            val downloader = ResumableModelDownloader(
                modelsDirectory = dir,
                spec = spec,
                minValidBytes = 1024L,
                availableBytesProvider = { 1024L }, // Far below model size + 64 MiB
                sdkIntProvider = { 34 }
            )
            val res = downloader.download("http://127.0.0.1:1/unreachable.litertlm")
            assertTrue(res is SenseiModelStatus.DownloadFailed)
            assertEquals(ModelDownloadPhase.FAILED, downloader.snapshot.value.phase)
            assertFalse(downloader.canStartInference())
            assertTrue((res as SenseiModelStatus.DownloadFailed).reason.contains("storage", ignoreCase = true))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun g1HttpRangeResumeWithIfRangeVerifiesSha256AndPromotesAtomically(): Unit = runBlocking {
        val payload = ByteArray(4096) { (it * 31 % 251).toByte() }
        val expectedSha = sha256Hex(payload)
        val etag = "\"v368-etag-1\""
        val capturedRange = AtomicReference<String?>(null)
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
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                capturedRange.set(line.substringAfter(":").trim())
                            }
                            if (line.startsWith("If-Range:", ignoreCase = true)) {
                                capturedIfRange.set(line.substringAfter(":").trim())
                            }
                        }
                        val tail = payload.copyOfRange(1024, payload.size)
                        val headers = "HTTP/1.1 206 Partial Content\r\n" +
                            "ETag: $etag\r\n" +
                            "Content-Range: bytes 1024-${payload.size - 1}/${payload.size}\r\n" +
                            "Content-Length: ${tail.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        client.getOutputStream().write(headers.toByteArray(Charsets.US_ASCII))
                        client.getOutputStream().write(tail)
                        client.getOutputStream().flush()
                    }
                }
            }
        }
        val dir = createTempDirectory("v368_resume_").toFile()
        try {
            val url = "http://127.0.0.1:${server.localPort}/gemma.litertlm"
            val spec = LocalAiModelCatalog.GEMMA_3_1B
            val downloader = ResumableModelDownloader(
                modelsDirectory = dir,
                spec = spec,
                minValidBytes = 1024L,
                safetyMarginBytes = 0L,
                availableBytesProvider = { Long.MAX_VALUE / 2 },
                sdkIntProvider = { 34 }
            )
            downloader.partFile.writeBytes(payload.copyOfRange(0, 1024))
            LocalAiModelStorage.writePartialMeta(downloader.targetFile, url, 1024L, expectedSha, etag)
            assertFalse("Inference blocked before SHA-256 verification", downloader.canStartInference())

            val result = downloader.download(url, expectedSha)
            assertEquals("bytes=1024-", capturedRange.get())
            assertEquals(etag, capturedIfRange.get())
            assertTrue("Expected Ready status, got $result", result is SenseiModelStatus.Ready)
            assertEquals(ModelDownloadPhase.READY, downloader.snapshot.value.phase)
            assertEquals(expectedSha, downloader.snapshot.value.sha256)
            assertTrue(downloader.canStartInference())
            assertTrue(downloader.targetFile.exists())
            assertFalse(".part must be atomically promoted away", downloader.partFile.exists())
            assertEquals(expectedSha, sha256Hex(downloader.targetFile.readBytes()))
        } finally {
            running.set(false)
            runCatching { server.close() }
            runCatching { worker.join(500L) }
            dir.deleteRecursively()
        }
    }

    @Test
    fun g1Sha256MismatchRejectsPromotionAndBlocksInference(): Unit = runBlocking {
        val payload = ByteArray(2048) { (it * 7 % 199).toByte() }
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
                        }
                        val headers = "HTTP/1.1 200 OK\r\n" +
                            "Content-Length: ${payload.size}\r\n" +
                            "Connection: close\r\n\r\n"
                        client.getOutputStream().write(headers.toByteArray(Charsets.US_ASCII))
                        client.getOutputStream().write(payload)
                        client.getOutputStream().flush()
                    }
                }
            }
        }
        val dir = createTempDirectory("v368_sha_fail_").toFile()
        try {
            val url = "http://127.0.0.1:${server.localPort}/corrupt.litertlm"
            val downloader = ResumableModelDownloader(
                modelsDirectory = dir,
                spec = LocalAiModelCatalog.GEMMA_3_1B,
                minValidBytes = 1024L,
                safetyMarginBytes = 0L,
                availableBytesProvider = { Long.MAX_VALUE / 2 }
            )
            val result = downloader.download(url, expectedSha256 = "0".repeat(64))
            assertTrue(result is SenseiModelStatus.DownloadFailed)
            assertEquals(ModelDownloadPhase.FAILED, downloader.snapshot.value.phase)
            assertFalse(downloader.targetFile.exists())
            assertFalse(downloader.partFile.exists())
            assertFalse(downloader.canStartInference())
        } finally {
            running.set(false)
            runCatching { server.close() }
            runCatching { worker.join(500L) }
            dir.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // G2: 4-Layer InkCanvasSurface & change.historical Sampling Isolation
    // -------------------------------------------------------------------------

    @Test
    fun g2HistoricalSampleBufferDprCapAndLayerPolicyEnforced() {
        val buffer = HistoricalSampleBuffer(initialCapacity = 16)
        // Simulate 360Hz stylus burst (exceeds initial capacity to verify primitive array growth).
        for (i in 0 until 40) {
            buffer.append(x = i * 2.5f, y = i * 1.25f, pressure = (i % 10) / 10f, timeMs = 1000L + i * 3L)
        }
        assertEquals(40, buffer.size)
        assertEquals(0f, buffer.xAt(0), 0.001f)
        assertEquals(39 * 2.5f, buffer.xAt(39), 0.001f)
        assertEquals(1000L + 39 * 3L, buffer.timeAt(39))
        val samples = buffer.toSamplesList()
        assertEquals(40, samples.size)
        buffer.clear()
        assertEquals(0, buffer.size)

        val fourGb = 4L * 1024L * 1024L * 1024L
        val eightGb = 8L * 1024L * 1024L * 1024L
        assertEquals(2.0f, InkCanvasLayerPolicy.cappedDpr(3.0f, fourGb), 0.001f)
        assertEquals(3.0f, InkCanvasLayerPolicy.cappedDpr(3.0f, eightGb), 0.001f)
        assertTrue(InkCanvasLayerPolicy.canRasterizeIncrementally(previousBakedCount = 10, newStrokeCount = 11, sameBufferSize = true))
        assertFalse(InkCanvasLayerPolicy.canRasterizeIncrementally(previousBakedCount = 10, newStrokeCount = 9, sameBufferSize = true))
        assertFalse(InkCanvasLayerPolicy.canRasterizeIncrementally(previousBakedCount = 10, newStrokeCount = 11, sameBufferSize = false))

        val spec = DotGridTileSpec(spacingPx = 24, dotRadiusPx = 1.5f, backgroundArgb = 0xFF0F172A.toInt(), dotArgb = 0xFF334155.toInt())
        assertEquals(24, spec.spacingPx)

        // Verify executable code in InkCanvasSurface forbids RenderEffect.createBlurEffect (ignore KDoc comments).
        val src = resolveMainSourceFile("app/omkar/lockedin/nativeui/ink/InkCanvasSurface.kt").readText()
        val codeOnly = src.lineSequence()
            .map { it.trim() }
            .filter { !it.startsWith("*") && !it.startsWith("//") && !it.startsWith("/*") }
            .joinToString("\n")
        assertFalse(codeOnly.contains("RenderEffect.createBlurEffect"))
        assertTrue(codeOnly.contains("change.historical"))
        assertTrue(codeOnly.contains("BitmapShader"))
        assertTrue(codeOnly.contains("graphicsLayer"))
    }

    // -------------------------------------------------------------------------
    // G3: Persistent Room FTS5 Search & Strict SN-09 Locked-Note Exclusion
    // -------------------------------------------------------------------------

    @Test
    fun g3PersistentFts5IndexesCanonicalDocsAndStrictlyExcludesLockedText(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "v368_fts5_e2e.db"
        context.deleteDatabase(dbName)
        val db1 = NoteSearchFts5Database.build(context, dbName)
        try {
            val store1 = NoteSearchFts5Store(db1)
            assertEquals(0L, store1.currentIndexVersion())

            val unlockedDeck = NoteDeck(
                id = "deck_pub",
                folderName = "Physics",
                title = "Electromagnetism Notes",
                tags = listOf("jee", "maxwell"),
                updatedAtMs = 5_000L,
                pages = listOf(
                    NotePage(
                        pageId = "p_pub",
                        recognizedText = "Faraday induction law confirmed handwriting",
                        pdfExtractedText = "Ampere circuital theorem textbook excerpt",
                        transcriptSegments = listOf(TranscriptSegment(0L, 10_000L, "Lenz opposition lecture quote")),
                        extraBlocks = listOf(ExtraBlock.TextBlock(x = 0f, y = 0f, width = 1f, height = 0.1f, content = "Displacement current derivation")),
                        updatedAtMs = 5_000L
                    )
                )
            )
            val lockedDeck = NoteDeck(
                id = "deck_locked",
                folderName = "Private",
                title = "Top Secret Diary",
                isLocked = true,
                tags = listOf("private"),
                updatedAtMs = 9_000L,
                pages = listOf(
                    NotePage(
                        pageId = "p_locked",
                        recognizedText = "LOCKEDSECRETWORD999 hidden vault contents",
                        pdfExtractedText = "SECRET_PDF_TOKEN_888",
                        transcriptSegments = listOf(TranscriptSegment(0L, 5_000L, "SECRET_AUDIO_777")),
                        extraBlocks = listOf(ExtraBlock.TextBlock(x = 0f, y = 0f, width = 1f, height = 0.1f, content = "SECRET_MD_666")),
                        updatedAtMs = 9_000L
                    )
                )
            )

            val v1 = store1.rebuildAll(listOf(unlockedDeck, lockedDeck))
            assertTrue(v1 >= 1L)
            assertEquals(2, store1.countRows())

            // Verify raw SQLite FTS5 table NEVER stores any locked plaintext (SN-09 fix).
            val rawLocked = store1.readRawRowTextForAudit("p_locked")
            assertNotNull(rawLocked)
            assertFalse(rawLocked!!.contains("LOCKEDSECRETWORD999", ignoreCase = true))
            assertFalse(rawLocked.contains("SECRET_PDF_TOKEN_888", ignoreCase = true))
            assertFalse(rawLocked.contains("SECRET_AUDIO_777", ignoreCase = true))
            assertFalse(rawLocked.contains("SECRET_MD_666", ignoreCase = true))
            assertTrue(rawLocked.startsWith(NoteSearchIndex.LOCKED_NOTE_LABEL))

            // Verify matches across title, markdown, transcript, PDF text, and confirmed HWR text.
            assertEquals(1, store1.search("Electromagnetism").size)
            assertEquals(1, store1.search("Displacement").size)
            assertEquals(1, store1.search("Lenz").size)
            assertEquals(1, store1.search("Ampere").size)
            assertEquals(1, store1.search("Faraday").size)
            assertEquals(1, store1.search("Faraday", filters = NoteSearchFilters(tag = "maxwell")).size)

            // Verify locked tokens return ZERO search hits.
            assertTrue(store1.search("LOCKEDSECRETWORD999").isEmpty())
            assertTrue(store1.search("SECRET_PDF_TOKEN_888").isEmpty())
            assertTrue(store1.search("SECRET_AUDIO_777").isEmpty())
            assertTrue(store1.search("SECRET_MD_666").isEmpty())

            // Verify blank search lists locked note strictly as "Locked note" with empty snippet.
            val recent = store1.search("")
            val lockedHit = recent.firstOrNull { it.pageId == "p_locked" }
            assertNotNull(lockedHit)
            assertEquals(NoteSearchIndex.LOCKED_NOTE_LABEL, lockedHit!!.title)
            assertEquals("", lockedHit.snippet)
            assertTrue(lockedHit.isLocked)

            // Incremental update bumps indexVersion persistently across DB close/reopen.
            val v2 = store1.upsertDeck(unlockedDeck.copy(title = "Maxwell Equations Updated"))
            assertTrue(v2 > v1)
            db1.close()

            val db2 = NoteSearchFts5Database.build(context, dbName)
            try {
                val store2 = NoteSearchFts5Store(db2)
                assertEquals(v2, store2.currentIndexVersion())
                assertEquals(1, store2.search("Maxwell").size)
                assertTrue(store2.search("LOCKEDSECRETWORD999").isEmpty())
            } finally {
                db2.close()
            }
        } finally {
            context.deleteDatabase(dbName)
        }
    }

    // -------------------------------------------------------------------------
    // G4: DockableActiveToolMenu & CanvasFocusChrome
    // -------------------------------------------------------------------------

    @Test
    fun g4DockableToolMenuSnapsToAllFourEdgesAndFocusChromeFadesWithoutRelayout() {
        assertEquals(DockEdge.BOTTOM, DockableToolMenuMath.nearestEdge(500f, 950f, 1000f, 1000f))
        assertEquals(DockEdge.TOP, DockableToolMenuMath.nearestEdge(500f, 40f, 1000f, 1000f))
        assertEquals(DockEdge.LEFT, DockableToolMenuMath.nearestEdge(30f, 500f, 1000f, 1000f))
        assertEquals(DockEdge.RIGHT, DockableToolMenuMath.nearestEdge(970f, 500f, 1000f, 1000f))
        assertTrue(DockableToolMenuMath.isHorizontal(DockEdge.BOTTOM))
        assertFalse(DockableToolMenuMath.isHorizontal(DockEdge.LEFT))

        var isStrokeActive by mutableStateOf(false)
        composeRule.setContent {
            LockedInTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    CanvasFocusChrome(isStrokeActive = isStrokeActive) {
                        DockableActiveToolMenu {
                            Text("Pen")
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithContentDescription("Dockable tool menu docked bottom").assertIsDisplayed()
        composeRule.onNodeWithText("Pen").assertIsDisplayed()

        // Mid-stroke fade keeps node composed (zero relayout via graphicsLayer alpha).
        composeRule.runOnIdle { isStrokeActive = true }
        composeRule.onNodeWithContentDescription("Canvas focus chrome").assertExists()
        composeRule.onNodeWithText("Pen").assertExists()
    }
}
