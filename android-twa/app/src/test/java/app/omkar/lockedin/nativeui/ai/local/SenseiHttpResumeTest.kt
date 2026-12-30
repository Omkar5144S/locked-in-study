package app.omkar.lockedin.nativeui.ai.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.io.path.createTempDirectory

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class SenseiHttpResumeTest {

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun startMiniHttpServer(
        handler: (rangeHeader: String?) -> Triple<Int, Map<String, String>, ByteArray>
    ): Pair<ServerSocket, () -> Unit> {
        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val running = AtomicBoolean(true)
        val worker = thread(isDaemon = true) {
            while (running.get()) {
                val sock = runCatching { server.accept() }.getOrNull() ?: break
                runCatching {
                    sock.use { client ->
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        val reqLine = reader.readLine() ?: return@use
                        if (reqLine.isEmpty()) return@use
                        var rangeHeader: String? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                rangeHeader = line.substringAfter(":").trim()
                            }
                        }
                        val (code, headers, body) = handler(rangeHeader)
                        val reason = when (code) {
                            200 -> "OK"
                            206 -> "Partial Content"
                            416 -> "Range Not Satisfiable"
                            else -> "Error"
                        }
                        val out = client.getOutputStream()
                        val sb = StringBuilder()
                        sb.append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
                        sb.append("Content-Length: ").append(body.size).append("\r\n")
                        sb.append("Connection: close\r\n")
                        headers.forEach { (k, v) -> sb.append(k).append(": ").append(v).append("\r\n") }
                        sb.append("\r\n")
                        out.write(sb.toString().toByteArray(Charsets.US_ASCII))
                        out.write(body)
                        out.flush()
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
        return server to stop
    }

    @Test
    fun parseManifestEntrySupportsObjectArrayAndFlatKeys() {
        val spec = LocalAiModelCatalog.GEMMA_3_1B

        val objJson = """
            {
              "senseiModels": {
                "${spec.id}": {
                  "url": "https://example.com/gemma.litertlm",
                  "sha256": "${"a".repeat(64)}",
                  "sizeBytes": 123456
                }
              }
            }
        """.trimIndent()
        val parsedObj = LocalAiModelStorage.parseManifestEntry(objJson, spec)
        assertNotNull(parsedObj)
        assertEquals("https://example.com/gemma.litertlm", parsedObj!!.downloadUrl)
        assertEquals(123456L, parsedObj.sizeBytes)

        val arrJson = """
            {
              "senseiModels": [
                { "id": "${spec.id}", "url": "https://example.com/arr.litertlm" }
              ]
            }
        """.trimIndent()
        assertEquals("https://example.com/arr.litertlm", LocalAiModelStorage.parseManifestEntry(arrJson, spec)?.downloadUrl)

        val flatJson = """{ "senseiModelUrl": "https://example.com/flat.litertlm" }"""
        assertEquals("https://example.com/flat.litertlm", LocalAiModelStorage.parseManifestEntry(flatJson, spec)?.downloadUrl)
    }

    @Test
    fun downloadResumesWithRangeHeaderAndVerifiesFullSha256() = runBlocking {
        val payload = ByteArray(4096) { (it * 31 % 251).toByte() }
        val expectedSha = sha256Hex(payload)
        val receivedRange = AtomicReference<String?>(null)

        val (server, stop) = startMiniHttpServer { range ->
            receivedRange.set(range)
            if (range != null && range.startsWith("bytes=")) {
                val start = range.removePrefix("bytes=").substringBefore("-").toInt()
                val slice = payload.copyOfRange(start, payload.size)
                Triple(
                    206,
                    mapOf("Content-Range" to "bytes $start-${payload.size - 1}/${payload.size}"),
                    slice
                )
            } else {
                Triple(200, emptyMap(), payload)
            }
        }

        val dir = createTempDirectory("sensei_resume_").toFile()
        try {
            val url = "http://127.0.0.1:${server.localPort}/model.litertlm"
            val spec = LocalAiModelCatalog.GEMMA_3_1B
            val targetFile = LocalAiModelStorage.modelFileInDir(dir, spec)
            val partFile = LocalAiModelStorage.partialFile(targetFile)

            partFile.writeBytes(payload.copyOfRange(0, 1500))
            LocalAiModelStorage.writePartialMeta(targetFile, url, 1500L, expectedSha)

            val manager = SenseiModelManager(dir, spec, minValidBytes = 1024L)
            val result = manager.downloadFromUrl(url, expectedSha)

            assertEquals("bytes=1500-", receivedRange.get())
            assertTrue("Expected Ready, got $result", result is SenseiModelStatus.Ready)
            assertTrue((result as SenseiModelStatus.Ready).verifiedSha256)
            assertArrayEquals(payload, targetFile.readBytes())
            assertFalse(partFile.exists())
            assertFalse(LocalAiModelStorage.partialMetaFile(targetFile).exists())
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun downloadRestartsCleanlyWhenServerIgnoresRangeWith200() = runBlocking {
        val payload = ByteArray(2048) { (it * 17 % 239).toByte() }
        val expectedSha = sha256Hex(payload)

        val (server, stop) = startMiniHttpServer { _ ->
            Triple(200, emptyMap(), payload)
        }

        val dir = createTempDirectory("sensei_200_fallback_").toFile()
        try {
            val url = "http://127.0.0.1:${server.localPort}/full-only.litertlm"
            val spec = LocalAiModelCatalog.GEMMA_3_1B
            val targetFile = LocalAiModelStorage.modelFileInDir(dir, spec)
            val partFile = LocalAiModelStorage.partialFile(targetFile)
            partFile.writeBytes(payload.copyOfRange(0, 512))
            LocalAiModelStorage.writePartialMeta(targetFile, url, 512L, expectedSha)

            val manager = SenseiModelManager(dir, spec, minValidBytes = 1024L)
            val result = manager.downloadFromUrl(url, expectedSha)

            assertTrue("Expected Ready, got $result", result is SenseiModelStatus.Ready)
            assertArrayEquals(payload, targetFile.readBytes())
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun downloadResetsStalePartialOn416() = runBlocking {
        val (server, stop) = startMiniHttpServer { _ ->
            Triple(416, emptyMap(), ByteArray(0))
        }
        val dir = createTempDirectory("sensei_416_").toFile()
        try {
            val url = "http://127.0.0.1:${server.localPort}/stale.litertlm"
            val spec = LocalAiModelCatalog.GEMMA_3_1B
            val targetFile = LocalAiModelStorage.modelFileInDir(dir, spec)
            val partFile = LocalAiModelStorage.partialFile(targetFile)
            partFile.writeBytes(ByteArray(2048))
            LocalAiModelStorage.writePartialMeta(targetFile, url, 2048L)

            val manager = SenseiModelManager(dir, spec, minValidBytes = 1024L)
            val result = manager.downloadFromUrl(url)

            assertTrue("Expected DownloadFailed, got $result", result is SenseiModelStatus.DownloadFailed)
            assertFalse("Stale .part should be deleted on 416", partFile.exists())
        } finally {
            stop()
            dir.deleteRecursively()
        }
    }

    @Test
    fun mismatchedMetaUrlResetsResumeOffset() {
        val dir = createTempDirectory("sensei_url_mismatch_").toFile()
        try {
            val target = LocalAiModelStorage.modelFileInDir(dir, LocalAiModelCatalog.GEMMA_3_1B)
            LocalAiModelStorage.partialFile(target).writeBytes(ByteArray(500))
            LocalAiModelStorage.writePartialMeta(target, "https://example.com/old.litertlm", 500L)
            assertEquals(0L, LocalAiModelStorage.readValidatedResumeOffset(target, "https://example.com/new.litertlm"))
            assertEquals(500L, LocalAiModelStorage.readValidatedResumeOffset(target, "https://example.com/old.litertlm"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
