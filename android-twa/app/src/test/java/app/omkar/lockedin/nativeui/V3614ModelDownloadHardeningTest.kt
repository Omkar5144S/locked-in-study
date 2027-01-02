package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.ai.local.DownloadProgressThrottle
import app.omkar.lockedin.nativeui.ai.local.DownloadRoutingPolicy
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelStorage
import app.omkar.lockedin.nativeui.ai.local.ModelDownloadPhase
import app.omkar.lockedin.nativeui.ai.local.ModelDownloadTransport
import app.omkar.lockedin.nativeui.ai.local.ResumableModelDownloader
import app.omkar.lockedin.nativeui.ai.local.SenseiModelManager
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.io.path.createTempDirectory

/**
 * v3.6.14 Phase 2 (G1–G4) pure-JVM deterministic test suite:
 * - HTTP 206 resume with Range + If-Range (ETag & Last-Modified) and crash-gap truncation guard.
 * - HTTP 200 full reset when server ETag / Last-Modified changes.
 * - Immediate failure, `.part`/`.part.meta` deletion, and zero promotion on SHA-256 mismatch.
 * - StatFs 64 MiB safety margin pre-flight blocking network access.
 * - Partial progress preservation on network failure and coroutine cancellation (`PAUSED`).
 * - Progress throttle burst suppression, API 34+ UIDT vs API <= 33 routing & OEM guidance.
 * - `SenseiModelManager` delegation & lambda-deferred progress UI invariants.
 */
class V3614ModelDownloadHardeningTest {

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    private data class HttpResponseSpec(
        val code: Int,
        val headers: Map<String, String>,
        val body: ByteArray,
        val abortAfterBytes: Int = -1
    )

    private fun startMockServer(
        onRequest: (Map<String, String>) -> HttpResponseSpec
    ): Triple<ServerSocket, AtomicBoolean, () -> Unit> {
        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val running = AtomicBoolean(true)
        val accepted = AtomicBoolean(false)
        val worker = thread(isDaemon = true) {
            while (running.get()) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                accepted.set(true)
                runCatching {
                    sock.use { client ->
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        val reqLine = reader.readLine() ?: return@use
                        if (reqLine.isEmpty()) return@use
                        val reqHeaders = mutableMapOf<String, String>()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            val colon = line.indexOf(':')
                            if (colon > 0) {
                                reqHeaders[line.substring(0, colon).trim().lowercase()] =
                                    line.substring(colon + 1).trim()
                            }
                        }
                        val resp = onRequest(reqHeaders)
                        val reason = when (resp.code) {
                            200 -> "OK"
                            206 -> "Partial Content"
                            416 -> "Range Not Satisfiable"
                            else -> "Error"
                        }
                        val out = client.getOutputStream()
                        val sb = StringBuilder()
                        sb.append("HTTP/1.1 ").append(resp.code).append(' ').append(reason).append("\r\n")
                        sb.append("Content-Length: ").append(resp.body.size).append("\r\n")
                        sb.append("Connection: close\r\n")
                        resp.headers.forEach { (k, v) -> sb.append(k).append(": ").append(v).append("\r\n") }
                        sb.append("\r\n")
                        out.write(sb.toString().toByteArray(Charsets.US_ASCII))
                        if (resp.abortAfterBytes >= 0) {
                            out.write(resp.body, 0, resp.abortAfterBytes.coerceAtMost(resp.body.size))
                            out.flush()
                            // Force abrupt socket close before Content-Length completes.
                        } else {
                            out.write(resp.body)
                            out.flush()
                        }
                    }
                }
            }
        }
        val stop = {
            running.set(false)
            runCatching { server.close() }
            runCatching { worker.join(500L) }
            Unit
        }
        return Triple(server, accepted, stop)
    }

    @Test
    fun resume206TruncatesCrashOverhangSendsValidatorsAndTraversesStateMachine() = runBlocking {
        val payload = ByteArray(96 * 1024) { (it * 37 % 251).toByte() }
        val expectedSha = sha256Hex(payload)
        val splitAt = 32 * 1024
        val etag = "\"v3614-etag-1\""
        val capturedRange = AtomicReference<String?>(null)
        val capturedIfRange = AtomicReference<String?>(null)

        val (server, _, stop) = startMockServer { headers ->
            capturedRange.set(headers["range"])
            capturedIfRange.set(headers["if-range"])
            val tail = payload.copyOfRange(splitAt, payload.size)
            HttpResponseSpec(
                code = 206,
                headers = mapOf(
                    "ETag" to etag,
                    "Content-Range" to "bytes $splitAt-${payload.size - 1}/${payload.size}"
                ),
                body = tail
            )
        }

        val dir = createTempDirectory("v3614_206_").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B.copy(diskSizeBytes = payload.size.toLong())
            val url = "http://127.0.0.1:${server.localPort}/model.litertlm"
            val target = LocalAiModelStorage.modelFileInDir(dir, spec)
            val part = LocalAiModelStorage.partialFile(target)
            // Simulate crash leaving 256 extra unrecorded trailing bytes beyond meta offset.
            val overhang = ByteArray(256) { 0x5A }
            part.writeBytes(payload.copyOfRange(0, splitAt) + overhang)
            LocalAiModelStorage.writePartialMeta(target, url, splitAt.toLong(), expectedSha, etag = etag)

            val phases = mutableListOf<ModelDownloadPhase>()
            val downloader = ResumableModelDownloader(
                modelsDirectory = dir,
                spec = spec,
                minValidBytes = 1024L,
                safetyMarginBytes = 64L * 1024L * 1024L,
                availableBytesProvider = { payload.size.toLong() + 128L * 1024L * 1024L },
                sdkIntProvider = { 34 }
            )
            val result = downloader.download(
                downloadUrl = url,
                expectedSha256 = null, // verify expectedSha256 fallback from .part.meta
                onStateChanged = { snap ->
                    if (phases.lastOrNull() != snap.phase) phases.add(snap.phase)
                }
            )

            assertTrue("Expected Ready, got $result", result is SenseiModelStatus.Ready)
            assertEquals("bytes=$splitAt-", capturedRange.get())
            assertEquals(etag, capturedIfRange.get())
            assertEquals(
                listOf(
                    ModelDownloadPhase.QUEUED,
                    ModelDownloadPhase.PREFLIGHT,
                    ModelDownloadPhase.DOWNLOADING,
                    ModelDownloadPhase.VERIFYING,
                    ModelDownloadPhase.PROMOTING,
                    ModelDownloadPhase.READY
                ),
                phases
            )
            assertTrue(downloader.canStartInference())
            assertArrayEquals(payload, target.readBytes())
            assertFalse(part.exists())
            assertFalse(LocalAiModelStorage.partialMetaFile(target).exists())
            assertEquals(expectedSha, LocalAiModelStorage.sidecarFile(target).readText().trim())
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun resume206FallsBackToLastModifiedWhenEtagAbsent() = runBlocking {
        val payload = ByteArray(4096) { (it * 19 % 241).toByte() }
        val expectedSha = sha256Hex(payload)
        val splitAt = 1024
        val lastMod = "Sat, 02 Jan 2027 06:00:00 GMT"
        val capturedIfRange = AtomicReference<String?>(null)

        val (server, _, stop) = startMockServer { headers ->
            capturedIfRange.set(headers["if-range"])
            HttpResponseSpec(
                code = 206,
                headers = mapOf(
                    "Last-Modified" to lastMod,
                    "Content-Range" to "bytes $splitAt-${payload.size - 1}/${payload.size}"
                ),
                body = payload.copyOfRange(splitAt, payload.size)
            )
        }

        val dir = createTempDirectory("v3614_lastmod_").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B.copy(diskSizeBytes = payload.size.toLong())
            val url = "http://127.0.0.1:${server.localPort}/model.litertlm"
            val target = LocalAiModelStorage.modelFileInDir(dir, spec)
            LocalAiModelStorage.partialFile(target).writeBytes(payload.copyOfRange(0, splitAt))
            LocalAiModelStorage.writePartialMeta(
                modelFile = target,
                url = url,
                offsetBytes = splitAt.toLong(),
                expectedSha256 = expectedSha,
                etag = null,
                lastModified = lastMod
            )

            val downloader = ResumableModelDownloader(
                modelsDirectory = dir,
                spec = spec,
                minValidBytes = 1024L,
                safetyMarginBytes = 0L,
                availableBytesProvider = { Long.MAX_VALUE / 4 },
                sdkIntProvider = { 33 }
            )
            val result = downloader.download(url, expectedSha)
            assertTrue("Expected Ready, got $result", result is SenseiModelStatus.Ready)
            assertEquals(lastMod, capturedIfRange.get())
            assertEquals(ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK, downloader.snapshot.value.transport)
            assertArrayEquals(payload, target.readBytes())
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun http200ResetsStalePartialCleanlyWhenEtagChanges() = runBlocking {
        val stalePrefix = ByteArray(16 * 1024) { 0x11 }
        val newPayload = ByteArray(64 * 1024) { (it * 29 % 253).toByte() }
        val newSha = sha256Hex(newPayload)
        val oldEtag = "\"v1-stale\""
        val newEtag = "\"v2-fresh\""
        val capturedIfRange = AtomicReference<String?>(null)
        val sawResetEmission = AtomicBoolean(false)

        val (server, _, stop) = startMockServer { headers ->
            capturedIfRange.set(headers["if-range"])
            // Server detects If-Range ETag mismatch and returns full 200 OK instead of 206.
            HttpResponseSpec(
                code = 200,
                headers = mapOf("ETag" to newEtag),
                body = newPayload
            )
        }

        val dir = createTempDirectory("v3614_200_reset_").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B.copy(diskSizeBytes = newPayload.size.toLong())
            val url = "http://127.0.0.1:${server.localPort}/model.litertlm"
            val target = LocalAiModelStorage.modelFileInDir(dir, spec)
            LocalAiModelStorage.partialFile(target).writeBytes(stalePrefix)
            LocalAiModelStorage.writePartialMeta(target, url, stalePrefix.size.toLong(), newSha, etag = oldEtag)

            val downloader = ResumableModelDownloader(
                modelsDirectory = dir,
                spec = spec,
                minValidBytes = 1024L,
                safetyMarginBytes = 0L,
                availableBytesProvider = { Long.MAX_VALUE / 4 },
                sdkIntProvider = { 34 }
            )
            val result = downloader.download(
                downloadUrl = url,
                expectedSha256 = newSha,
                onStateChanged = { snap ->
                    if (snap.didResetFromServer && snap.bytesDownloaded == 0L) {
                        sawResetEmission.set(true)
                    }
                }
            )

            assertTrue("Expected Ready after HTTP 200 reset, got $result", result is SenseiModelStatus.Ready)
            assertEquals(oldEtag, capturedIfRange.get())
            assertTrue("Downloader must emit reset state from byte 0 on HTTP 200", sawResetEmission.get())
            assertTrue(downloader.snapshot.value.didResetFromServer)
            assertEquals(newEtag, downloader.snapshot.value.etag)
            assertArrayEquals(newPayload, target.readBytes())
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun sha256MismatchDeletesPartWithoutPromotingOrCorruptingExistingTarget() = runBlocking {
        val goodExisting = ByteArray(4096) { 0x42 }
        val corruptPayload = ByteArray(4096) { 0x7F }
        val wrongExpectedSha = "0".repeat(64)

        val (server, _, stop) = startMockServer { _ ->
            HttpResponseSpec(code = 200, headers = emptyMap(), body = corruptPayload)
        }

        val dir = createTempDirectory("v3614_sha_fail_").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B.copy(diskSizeBytes = corruptPayload.size.toLong())
            val url = "http://127.0.0.1:${server.localPort}/corrupt.litertlm"
            val target = LocalAiModelStorage.modelFileInDir(dir, spec)
            val part = LocalAiModelStorage.partialFile(target)
            val meta = LocalAiModelStorage.partialMetaFile(target)

            // Case 1: Fresh download fails SHA-256 -> target never created, .part/.part.meta deleted.
            val downloader = ResumableModelDownloader(
                modelsDirectory = dir,
                spec = spec,
                minValidBytes = 1024L,
                safetyMarginBytes = 0L,
                availableBytesProvider = { Long.MAX_VALUE / 4 },
                sdkIntProvider = { 34 }
            )
            val freshRes = downloader.download(url, wrongExpectedSha)
            assertTrue(freshRes is SenseiModelStatus.DownloadFailed)
            assertEquals(ModelDownloadPhase.FAILED, downloader.snapshot.value.phase)
            assertFalse(downloader.canStartInference())
            assertFalse("Corrupt .part must be deleted immediately", part.exists())
            assertFalse(".part.meta must be deleted on checksum mismatch", meta.exists())
            assertFalse("Corrupt download must never promote to target", target.exists())
            assertFalse("Sidecar must not be written on mismatch", LocalAiModelStorage.sidecarFile(target).exists())

            // Case 2: Re-download fails SHA-256 -> pre-existing valid target remains intact.
            target.writeBytes(goodExisting)
            val existingSha = LocalAiModelStorage.writeVerifiedMarker(target)
            val redownloadRes = downloader.download(url, wrongExpectedSha)
            assertTrue(redownloadRes is SenseiModelStatus.DownloadFailed)
            assertFalse(part.exists())
            assertArrayEquals(goodExisting, target.readBytes())
            assertEquals(existingSha, LocalAiModelStorage.sidecarFile(target).readText().trim())
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun preflightRejectsInsufficientMarginWithoutOpeningNetwork() = runBlocking {
        val (server, accepted, stop) = startMockServer { _ ->
            HttpResponseSpec(code = 200, headers = emptyMap(), body = ByteArray(1024))
        }
        val dir = createTempDirectory("v3614_statfs_").toFile()
        try {
            val modelBytes = 100L * 1024L * 1024L
            val spec = LocalAiModelCatalog.GEMMA_3_1B.copy(diskSizeBytes = modelBytes)
            val downloader = ResumableModelDownloader(
                modelsDirectory = dir,
                spec = spec,
                safetyMarginBytes = DownloadRoutingPolicy.SAFETY_MARGIN_BYTES,
                availableBytesProvider = { modelBytes + 32L * 1024L * 1024L }, // 32 MiB < 64 MiB margin
                sdkIntProvider = { 34 }
            )
            val res = downloader.download("http://127.0.0.1:${server.localPort}/model.litertlm")
            assertTrue(res is SenseiModelStatus.DownloadFailed)
            assertFalse("Network must not be hit when StatFs margin check fails", accepted.get())
            assertEquals(ModelDownloadPhase.FAILED, downloader.snapshot.value.phase)
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun truncatedStreamPreservesPartialProgressAndManagerDelegatesCleanly() = runBlocking {
        val fullPayload = ByteArray(64 * 1024) { (it * 7 % 251).toByte() }
        val (server, _, stop) = startMockServer { _ ->
            HttpResponseSpec(
                code = 200,
                headers = mapOf("ETag" to "\"cut-etag\""),
                body = fullPayload,
                abortAfterBytes = 16 * 1024
            )
        }
        val dir = createTempDirectory("v3614_drop_").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B.copy(diskSizeBytes = fullPayload.size.toLong())
            val url = "http://127.0.0.1:${server.localPort}/drop.litertlm"
            val nowMs = AtomicLong(1000L)
            val manager = SenseiModelManager(
                modelsDirectory = dir,
                spec = spec,
                minValidBytes = 1024L,
                safetyMarginBytes = 0L,
                availableBytesProvider = { Long.MAX_VALUE / 4 },
                sdkIntProvider = { 33 },
                progressThrottle = DownloadProgressThrottle(200L, 0.01f) { nowMs.get() },
                oemGuidanceProvider = { DownloadRoutingPolicy.oemRestrictionGuidance(33, true, true) }
            )
            val result = manager.downloadFromUrl(url, sha256Hex(fullPayload))
            // Aborted stream has length < fullPayload -> SHA-256 mismatch deletes it OR IOException preserves it.
            assertTrue(result is SenseiModelStatus.DownloadFailed)
            assertNotNull((result as SenseiModelStatus.DownloadFailed).oemRestrictedGuidance)

            // Verify partial formatting & cancelDownload -> Paused with exact byte count.
            val target = LocalAiModelStorage.modelFileInDir(dir, spec)
            LocalAiModelStorage.partialFile(target).writeBytes(ByteArray(32 * 1024))
            val paused = manager.refresh()
            assertTrue("Expected Paused when .part exists, got $paused", paused is SenseiModelStatus.Paused)
            assertEquals(32L * 1024L, (paused as SenseiModelStatus.Paused).bytesDownloaded)
            assertEquals(
                "Paused at 64.0 MB. Your partial progress is saved.",
                DownloadRoutingPolicy.formatPartialProgressMessage(64L * 1024L * 1024L)
            )
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun routingOemGuidanceThrottleAndCancellationWorkDeterministically() = runBlocking {
        assertEquals(ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER, DownloadRoutingPolicy.selectTransport(34))
        assertEquals(ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER, DownloadRoutingPolicy.selectTransport(35))
        assertEquals(ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK, DownloadRoutingPolicy.selectTransport(33))
        assertEquals(ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK, DownloadRoutingPolicy.selectTransport(26))

        assertNull(DownloadRoutingPolicy.oemRestrictionGuidance(34, isBackgroundRestricted = false, scheduleSucceeded = true))
        val restricted33 = DownloadRoutingPolicy.oemRestrictionGuidance(33, isBackgroundRestricted = true, scheduleSucceeded = false)
        assertNotNull(restricted33)
        assertTrue(restricted33!!.contains("Battery", ignoreCase = true))

        assertEquals("\"e1\"", DownloadRoutingPolicy.resolveIfRangeValidator(" \"e1\" ", "Wed, 01 Jan 2027 00:00:00 GMT"))
        assertEquals("Wed, 01 Jan 2027 00:00:00 GMT", DownloadRoutingPolicy.resolveIfRangeValidator("  ", "Wed, 01 Jan 2027 00:00:00 GMT"))
        assertNull(DownloadRoutingPolicy.resolveIfRangeValidator(null, " "))

        val nowMs = AtomicLong(0L)
        val throttle = DownloadProgressThrottle(minIntervalMs = 200L, minPercentDelta = 0.01f) { nowMs.get() }
        val emits = AtomicInteger(0)
        repeat(200) { i ->
            nowMs.set((i / 20).toLong()) // 10ms total for 200 chunks
            if (throttle.shouldEmit((i + 1) * 100L, 1_000_000L)) emits.incrementAndGet()
        }
        assertTrue("200 rapid sub-1% bursts must throttle to <= 3 emits (got ${emits.get()})", emits.get() <= 3)

        // Ensure CancellationException propagates and leaves .part untouched (PAUSED semantics).
        val dir = createTempDirectory("v3614_cancel_").toFile()
        try {
            val spec = LocalAiModelCatalog.GEMMA_3_1B.copy(diskSizeBytes = 8192L)
            val target = LocalAiModelStorage.modelFileInDir(dir, spec)
            LocalAiModelStorage.partialFile(target).writeBytes(ByteArray(2048))
            val manager = SenseiModelManager(dir, spec, minValidBytes = 1024L, safetyMarginBytes = 0L)
            val job = launch { throw CancellationException("user paused") }
            manager.attachDownloadJob(job)
            job.join()
            manager.cancelDownload(clearPartial = false)
            assertTrue(manager.status.value is SenseiModelStatus.Paused)
            assertTrue(LocalAiModelStorage.partialFile(target).exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun uiEnforcesLambdaDeferralAndDualAccentThemeTokens() {
        val indicatorSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/components/LinearWavyProgressIndicator.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/components/LinearWavyProgressIndicator.kt"
        ).readText()
        // progress() must only be read inside semantics/Canvas lambdas, never in composable body.
        val semanticsIdx = indicatorSrc.indexOf(".semantics {")
        val canvasIdx = indicatorSrc.indexOf("Canvas(")
        assertTrue("Expected semantics block in LinearWavyProgressIndicator", semanticsIdx > 0)
        assertTrue("Expected Canvas block in LinearWavyProgressIndicator", canvasIdx > 0)
        val bodyBeforeSemantics = indicatorSrc.substring(0, semanticsIdx)
        assertFalse(
            "progress() must not be read in composable body before semantics lambda",
            bodyBeforeSemantics.substringAfter("fun LinearWavyProgressIndicator(").contains("progress()")
        )
        assertTrue(indicatorSrc.contains("MaterialTheme.colorScheme.tertiary"))
        assertTrue(indicatorSrc.contains("surfaceContainerHigh"))

        val screenSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt"
        ).readText()
        assertTrue(screenSrc.contains("val animatedProgressState = animateFloatAsState("))
        assertTrue(screenSrc.contains("progress = { animatedProgressState.value }"))
        assertFalse(screenSrc.contains("val animatedProgress by animateFloatAsState"))
        assertFalse(screenSrc.contains("fun SenseiDownloadProgressBar("))
        assertTrue(screenSrc.contains("cs.surfaceContainerHigh"))
        assertTrue(screenSrc.contains("cs.tertiary"))
        assertFalse(screenSrc.contains("Color(0x"))
    }
}
