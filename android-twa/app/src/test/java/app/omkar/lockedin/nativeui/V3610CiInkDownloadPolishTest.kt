package app.omkar.lockedin.nativeui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import app.omkar.lockedin.nativeui.ai.local.DownloadProgressThrottle
import app.omkar.lockedin.nativeui.ai.local.DownloadRoutingPolicy
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelStorage
import app.omkar.lockedin.nativeui.ai.local.ModelDownloadPhase
import app.omkar.lockedin.nativeui.ai.local.ModelDownloadTransport
import app.omkar.lockedin.nativeui.ai.local.ResumableModelDownloader
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import app.omkar.lockedin.nativeui.ink.HistoricalSampleBuffer
import app.omkar.lockedin.nativeui.ink.InkCanvasLayerPolicy
import app.omkar.lockedin.nativeui.ink.InkFrameBudgetPolicy
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.components.DownloadDidYouKnowTipCard
import app.omkar.lockedin.nativeui.ui.components.DownloadTipCatalog
import app.omkar.lockedin.nativeui.ui.components.LinearWavyProgressIndicator
import app.omkar.lockedin.nativeui.ui.components.SpotlightGeometry
import app.omkar.lockedin.nativeui.ui.components.ThemeAwareSpotlightOverlay
import app.omkar.lockedin.nativeui.ui.notebook.CanvasFocusChrome
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.io.path.createTempDirectory

/**
 * v3.6.10 G5 verification suite:
 * - G1: Parallel CI sharding (`unit-tests`, `lint`, `roborazzi-screenshots`), gradle-build-action@v3,
 *       and impact-based path filtering.
 * - G2: 4-layer InkCanvasSurface frame budgets (60Hz/144Hz), DPR cap (<6 GB RAM), zero blur/noise.
 * - G3: DownloadProgressThrottle (200ms / 1% delta), HTTP Range + If-Range ETag resume,
 *       streaming SHA-256 verification, atomic promotion, UIDT (API 34+) vs fallback (API 33).
 * - G4: ThemeAwareSpotlightOverlay (Offscreen + BlendMode.Clear + surfaceContainerHigh/onSurface),
 *       LinearWavyProgressIndicator + DownloadDidYouKnowTipCard, and CanvasFocusChrome fade.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w480dp-h1000dp-mdpi")
class V3610CiInkDownloadPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun resolveRepoFile(relativeFromRoot: String): File = listOf(
        File(relativeFromRoot),
        File("../$relativeFromRoot"),
        File("../../$relativeFromRoot")
    ).first { it.exists() }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    // -------------------------------------------------------------------------
    // G1: CI Optimization & Sharding
    // -------------------------------------------------------------------------

    @Test
    fun g1WorkflowsShardUnitTestsLintAndImpactFilterScreenshots() {
        val unitYml = resolveRepoFile(".github/workflows/android-unit-tests.yml").readText()
        val shotYml = resolveRepoFile(".github/workflows/screenshot-tests.yml").readText()
        val apkYml = resolveRepoFile(".github/workflows/android-apk.yml").readText()

        assertTrue("android-unit-tests.yml must define unit-tests job", unitYml.contains("  unit-tests:"))
        assertTrue("android-unit-tests.yml must define independent parallel lint job", unitYml.contains("  lint:"))
        assertTrue("unit-tests must use gradle/gradle-build-action@v3", unitYml.contains("gradle/gradle-build-action@v3"))
        assertTrue("lint must not wait on unit-tests", !unitYml.contains("needs: unit-tests"))

        assertTrue("screenshot-tests.yml must define roborazzi-screenshots job", shotYml.contains("  roborazzi-screenshots:"))
        assertTrue("screenshot-tests.yml must use gradle/gradle-build-action@v3", shotYml.contains("gradle/gradle-build-action@v3"))
        assertTrue("screenshot-tests.yml must filter ui/ path", shotYml.contains("**/ui/**"))
        assertTrue("screenshot-tests.yml must filter canvas/ path", shotYml.contains("**/canvas/**"))
        assertTrue("screenshot-tests.yml must filter theme/ path", shotYml.contains("**/theme/**"))

        assertTrue("android-apk.yml must use gradle/gradle-build-action@v3", apkYml.contains("gradle/gradle-build-action@v3"))
        assertFalse("android-apk.yml must not duplicate lintDebug", apkYml.contains("./gradlew lintDebug assembleDebug"))
    }

    // -------------------------------------------------------------------------
    // G2: Ink Performance & Frame Budget
    // -------------------------------------------------------------------------

    @Test
    fun g2FrameBudgetsDprCapAndFourLayerInvariants() {
        assertEquals(16.666f, InkFrameBudgetPolicy.targetFrameTimeMs(InkFrameBudgetPolicy.VIVO_Y33S_REFRESH_HZ), 0.05f)
        assertEquals(6.944f, InkFrameBudgetPolicy.targetFrameTimeMs(InkFrameBudgetPolicy.REALME_15X_REFRESH_HZ), 0.05f)
        assertTrue(InkFrameBudgetPolicy.meetsFrameBudget(14.2f, 60))
        assertFalse(InkFrameBudgetPolicy.meetsFrameBudget(17.1f, 60))
        assertTrue(InkFrameBudgetPolicy.meetsFrameBudget(6.2f, 144))
        assertFalse(InkFrameBudgetPolicy.meetsFrameBudget(7.5f, 144))

        // <6 GB RAM caps DPR to 2.0f.
        val fourGb = 4L * 1024L * 1024L * 1024L
        val eightGb = 8L * 1024L * 1024L * 1024L
        assertEquals(2.0f, InkCanvasLayerPolicy.cappedDpr(3.0f, fourGb), 0.001f)
        assertEquals(3.0f, InkCanvasLayerPolicy.cappedDpr(3.0f, eightGb), 0.001f)

        // Primitive buffer stores 180Hz/360Hz samples without boxing.
        val buf = HistoricalSampleBuffer(16)
        repeat(64) { i -> buf.append(i.toFloat(), i * 2f, 0.5f, i * 3L) }
        assertEquals(64, buf.size)
        assertEquals(63f, buf.xAt(63), 0.001f)

        // Source code invariants (strip comments first).
        val src = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ink/InkCanvasSurface.kt").readText()
        val codeOnly = src.replace(Regex("""/\*[\s\S]*?\*/"""), "").replace(Regex("""//.*"""), "")
        assertTrue(codeOnly.contains("BitmapShader"))
        assertTrue(codeOnly.contains("ImageBitmap"))
        assertTrue(codeOnly.contains("change.historical"))
        assertTrue(codeOnly.contains("graphicsLayer"))
        assertFalse(codeOnly.contains("RenderEffect.createBlurEffect"))
    }

    // -------------------------------------------------------------------------
    // G3: AI Download Throttle, Range Resume & SHA-256 Verification
    // -------------------------------------------------------------------------

    @Test
    fun g3ProgressThrottleRespects200msAnd1PercentDeltaAndTerminalEmit() {
        val nowMs = AtomicLong(1_000L)
        val throttle = DownloadProgressThrottle(minIntervalMs = 200L, minPercentDelta = 0.01f) { nowMs.get() }

        // First byte always emits.
        assertTrue(throttle.shouldEmit(16_384L, 10_000_000L))
        // Rapid burst within 200ms and <1% delta is suppressed.
        nowMs.set(1_050L)
        assertFalse(throttle.shouldEmit(32_768L, 10_000_000L))
        // >= 200ms elapsed emits.
        nowMs.set(1_250L)
        assertTrue(throttle.shouldEmit(49_152L, 10_000_000L))
        // < 200ms elapsed but >= 1% delta emits.
        nowMs.set(1_270L)
        assertTrue(throttle.shouldEmit(150_000L, 10_000_000L))
        // Terminal completion always emits.
        nowMs.set(1_271L)
        assertTrue(throttle.shouldEmit(10_000_000L, 10_000_000L))
    }

    @Test
    fun g3RangeResumeWithIfRangeVerifiesSha256AndPromotesAtomically(): Unit = runBlocking {
        val payload = ByteArray(128 * 1024) { (it * 31 % 251).toByte() }
        val expectedSha = sha256Hex(payload)
        val splitAt = 48 * 1024
        val etag = "\"v3610-etag-abc\""
        val capturedRange = StringBuilder()
        val capturedIfRange = StringBuilder()

        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val t = thread(isDaemon = true) {
            server.use { srv ->
                srv.accept().use { sock ->
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        if (line.startsWith("Range:", ignoreCase = true)) capturedRange.append(line.substringAfter(":").trim())
                        if (line.startsWith("If-Range:", ignoreCase = true)) capturedIfRange.append(line.substringAfter(":").trim())
                    }
                    val remaining = payload.copyOfRange(splitAt, payload.size)
                    val headers = "HTTP/1.1 206 Partial Content\r\n" +
                        "ETag: $etag\r\n" +
                        "Content-Range: bytes $splitAt-${payload.size - 1}/${payload.size}\r\n" +
                        "Content-Length: ${remaining.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    sock.getOutputStream().apply {
                        write(headers.toByteArray())
                        write(remaining)
                        flush()
                    }
                }
            }
        }

        val tmpDir = createTempDirectory("v3610_dl").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B.copy(diskSizeBytes = payload.size.toLong())
            val url = "http://127.0.0.1:${server.localPort}/model.litertlm"
            val targetFile = LocalAiModelStorage.modelFileInDir(tmpDir, spec)
            val partFile = LocalAiModelStorage.partialFile(targetFile)
            partFile.writeBytes(payload.copyOfRange(0, splitAt))
            LocalAiModelStorage.writePartialMeta(targetFile, url, splitAt.toLong(), expectedSha, etag)

            val emits = AtomicInteger(0)
            val downloader = ResumableModelDownloader(
                modelsDirectory = tmpDir,
                spec = spec,
                minValidBytes = 1024L,
                safetyMarginBytes = 0L,
                availableBytesProvider = { Long.MAX_VALUE / 4 },
                sdkIntProvider = { 34 }
            )
            assertFalse("Inference must be blocked before verification", downloader.canStartInference())
            val res = downloader.download(url, expectedSha) { _, _ -> emits.incrementAndGet() }
            t.join(5_000L)

            assertTrue("Expected Ready status, got $res", res is SenseiModelStatus.Ready)
            assertEquals("bytes=$splitAt-", capturedRange.toString())
            assertEquals(etag, capturedIfRange.toString())
            assertEquals(ModelDownloadPhase.READY, downloader.snapshot.value.phase)
            assertEquals(ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER, downloader.snapshot.value.transport)
            assertTrue(downloader.canStartInference())
            assertTrue(targetFile.exists())
            assertFalse(partFile.exists())
            assertEquals(expectedSha, sha256Hex(targetFile.readBytes()))
            assertTrue("Throttled emits must be far fewer than raw chunk count", emits.get() in 1..10)
            assertEquals(ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK, DownloadRoutingPolicy.selectTransport(33))
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // G4: Spotlight Compositing, Wavy Progress & Non-Destructive Focus Mode
    // -------------------------------------------------------------------------

    @Test
    fun g4SpotlightGeometryDarkModeOverlayAndWavyTipCardRender(): Unit {
        val clamped = SpotlightGeometry.clampCutout(
            targetRect = Rect(-20f, 10f, 500f, 120f),
            containerWidth = 400f,
            containerHeight = 800f,
            paddingPx = 10f
        )
        assertEquals(0f, clamped.left, 0.001f)
        assertEquals(400f, clamped.right, 0.001f)
        assertTrue(SpotlightGeometry.placeTooltipBelow(clamped, 800f))

        val spotlightSrc = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/components/ThemeAwareSpotlightOverlay.kt").readText()
        assertTrue(spotlightSrc.contains("CompositingStrategy.Offscreen"))
        assertTrue(spotlightSrc.contains("BlendMode.Clear"))
        assertTrue(spotlightSrc.contains("surfaceContainerHigh"))
        assertTrue(spotlightSrc.contains("onSurface"))

        assertTrue(DownloadTipCatalog.shouldShowTipCard(120L * 1024L * 1024L))
        assertFalse(DownloadTipCatalog.shouldShowTipCard(50L * 1024L * 1024L))

        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    LinearWavyProgressIndicator(progress = 0.42f)
                    DownloadDidYouKnowTipCard()
                    CanvasFocusChrome(isStrokeActive = true) {
                        Text("Focus Tool Dock")
                    }
                    ThemeAwareSpotlightOverlay(
                        title = "Offline AI Studio",
                        body = "Resumable SHA-256 verified weights.",
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("Model download progress 42 percent").assertIsDisplayed()
        composeRule.onNodeWithText("Did you know?").assertIsDisplayed()
        composeRule.onNodeWithText("Offline AI Studio").assertIsDisplayed()
        composeRule.onNodeWithText("Got it").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Canvas focus chrome").assertIsDisplayed()
    }
}
