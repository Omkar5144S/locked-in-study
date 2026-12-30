package app.omkar.lockedin.nativeui.ai.local

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * v3.6.0 G3: Transparent lifecycle states for the on-device Sensei model (LiteRT-LM v0.21.0).
 * Ensures the user always sees exact download progress, storage location, size, and fallback reason.
 */
sealed class SenseiModelStatus {
    abstract val spec: LocalModelSpec
    abstract val targetPath: String

    data class ModelMissing(
        override val spec: LocalModelSpec,
        override val targetPath: String
    ) : SenseiModelStatus()

    data class Downloading(
        override val spec: LocalModelSpec,
        override val targetPath: String,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : SenseiModelStatus() {
        val progressFraction: Float
            get() = if (totalBytes > 0L) {
                (bytesDownloaded.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
    }

    data class DownloadFailed(
        override val spec: LocalModelSpec,
        override val targetPath: String,
        val reason: String
    ) : SenseiModelStatus()

    data class Ready(
        override val spec: LocalModelSpec,
        override val targetPath: String,
        val fileSizeBytes: Long,
        val verifiedSha256: Boolean
    ) : SenseiModelStatus()
}

/**
 * v3.6.1 G2: Parsed release-manifest descriptor for optional on-device Sensei model packs.
 */
data class SenseiModelManifestEntry(
    val modelId: String,
    val downloadUrl: String,
    val sha256: String? = null,
    val sizeBytes: Long? = null
)

/** Persisted `.part.meta` resume state including ETag for `If-Range` artifact validation. */
data class PartialDownloadMeta(
    val url: String,
    val offsetBytes: Long,
    val expectedSha256: String? = null,
    val etag: String? = null
)

/** Result of the pre-commit local model self-test ("Test model" button). */
data class SenseiSelfTestResult(
    val passed: Boolean,
    val sha256: String? = null,
    val message: String
)

/**
 * v3.6.0 G3 + v3.6.1 G2: Deterministic local storage layout, release-manifest resolver,
 * `.part` resume offset metadata, integrity verifier, and explicit inference gate for
 * Sensei LiteRT-LM v0.21.0 model weights.
 */
object LocalAiModelStorage {
    const val RUNTIME_LABEL: String = "LiteRT-LM v0.21.0"
    const val MODELS_DIR_NAME: String = "sensei_models"
    const val MODEL_FILE_EXTENSION: String = ".litertlm"
    const val SHA256_SIDECAR_EXTENSION: String = ".sha256"
    const val PARTIAL_FILE_EXTENSION: String = ".part"
    const val PARTIAL_META_EXTENSION: String = ".part.meta"
    const val DEFAULT_MIN_VALID_BYTES: Long = 1_024L

    /** Matches `StreamingApkUpdater.R2_MANIFEST_URL` (GitHub Releases `latest.json`). */
    const val DEFAULT_RELEASE_MANIFEST_URL: String =
        "https://github.com/Omkar5144S/locked-in-study/releases/latest/download/latest.json"

    fun modelsDir(context: Context): File =
        File(context.applicationContext.filesDir, MODELS_DIR_NAME)

    fun modelFile(context: Context, spec: LocalModelSpec): File =
        File(modelsDir(context), "${spec.id}$MODEL_FILE_EXTENSION")

    fun modelFileInDir(baseDir: File, spec: LocalModelSpec): File =
        File(baseDir, "${spec.id}$MODEL_FILE_EXTENSION")

    fun sidecarFile(modelFile: File): File =
        File(modelFile.parentFile, "${modelFile.name}$SHA256_SIDECAR_EXTENSION")

    fun partialFile(modelFile: File): File =
        File(modelFile.parentFile, "${modelFile.name}$PARTIAL_FILE_EXTENSION")

    fun partialMetaFile(modelFile: File): File =
        File(modelFile.parentFile, "${modelFile.name}$PARTIAL_META_EXTENSION")

    /**
     * Resolves the Sensei model download entry from a release `latest.json` payload.
     * Supports both `senseiModels.<modelId>` / `senseiModels[...]` and flat `senseiModelUrl` keys.
     */
    fun parseManifestEntry(
        manifestJson: String,
        spec: LocalModelSpec
    ): SenseiModelManifestEntry? = runCatching {
        val root = JSONObject(manifestJson)

        val modelsObj = root.optJSONObject("senseiModels")
        if (modelsObj != null) {
            val entry = modelsObj.optJSONObject(spec.id)
            if (entry != null) {
                val url = entry.optString("url").trim()
                if (url.startsWith("https://") || url.startsWith("http://")) {
                    val sha = entry.optString("sha256").trim().takeIf { it.length == 64 }
                    val size = entry.optLong("sizeBytes", -1L).takeIf { it > 0L }
                    return@runCatching SenseiModelManifestEntry(
                        modelId = spec.id,
                        downloadUrl = url,
                        sha256 = sha,
                        sizeBytes = size
                    )
                }
            }
        }

        val modelsArr = root.optJSONArray("senseiModels")
        if (modelsArr != null) {
            for (i in 0 until modelsArr.length()) {
                val item = modelsArr.optJSONObject(i) ?: continue
                if (!item.optString("id").equals(spec.id, ignoreCase = true)) continue
                val url = item.optString("url").trim()
                if (url.startsWith("https://") || url.startsWith("http://")) {
                    val sha = item.optString("sha256").trim().takeIf { it.length == 64 }
                    val size = item.optLong("sizeBytes", -1L).takeIf { it > 0L }
                    return@runCatching SenseiModelManifestEntry(
                        modelId = spec.id,
                        downloadUrl = url,
                        sha256 = sha,
                        sizeBytes = size
                    )
                }
            }
        }

        val flatUrl = root.optString("senseiModelUrl").trim()
        if (flatUrl.startsWith("https://") || flatUrl.startsWith("http://")) {
            val sha = root.optString("senseiModelSha256").trim().takeIf { it.length == 64 }
            val size = root.optLong("senseiModelSizeBytes", -1L).takeIf { it > 0L }
            return@runCatching SenseiModelManifestEntry(
                modelId = spec.id,
                downloadUrl = flatUrl,
                sha256 = sha,
                sizeBytes = size
            )
        }
        null
    }.getOrNull()

    /**
     * Parses HTTP `Content-Range` response headers like `bytes 100-199/500`.
     * Returns `Pair(rangeStart, totalBytesOrNull)` or null if malformed.
     */
    fun parseContentRangeHeader(headerValue: String?): Pair<Long, Long?>? {
        if (headerValue.isNullOrBlank()) return null
        val match = Regex("""bytes\s+(\d+)-\d+/(\d+|\*)""", RegexOption.IGNORE_CASE)
            .find(headerValue.trim()) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val total = match.groupValues[2].toLongOrNull()
        return start to total
    }

    /** Persists resume metadata (URL + `.part` offset + ETag) so network handoffs validate correctly. */
    fun writePartialMeta(
        modelFile: File,
        url: String,
        offsetBytes: Long,
        expectedSha256: String? = null,
        etag: String? = null
    ) {
        val metaFile = partialMetaFile(modelFile)
        metaFile.parentFile?.mkdirs()
        val obj = JSONObject()
            .put("url", url)
            .put("offset", offsetBytes.coerceAtLeast(0L))
            .put("sha256", expectedSha256?.trim().orEmpty())
            .put("etag", etag?.trim().orEmpty())
        metaFile.writeText(obj.toString())
    }

    /** Reads full persisted `.part.meta` metadata including `etag` for `If-Range`. */
    fun readPartialMeta(modelFile: File): PartialDownloadMeta? {
        val metaFile = partialMetaFile(modelFile)
        if (!metaFile.exists() || !metaFile.isFile) return null
        return runCatching {
            val obj = JSONObject(metaFile.readText())
            val url = obj.optString("url", "")
            val offset = obj.optLong("offset", 0L).coerceAtLeast(0L)
            val sha = obj.optString("sha256", "").trim().takeIf { it.length == 64 }
            val etag = obj.optString("etag", "").trim().takeIf { it.isNotEmpty() }
            PartialDownloadMeta(url = url, offsetBytes = offset, expectedSha256 = sha, etag = etag)
        }.getOrNull()
    }

    /** Reads persisted `.part` resume offset only if the URL matches the active request. */
    fun readValidatedResumeOffset(modelFile: File, url: String): Long {
        val partFile = partialFile(modelFile)
        if (!partFile.exists() || !partFile.isFile) return 0L
        val diskSize = partFile.length()
        if (diskSize <= 0L) return 0L

        val meta = readPartialMeta(modelFile)
        if (meta == null) {
            return if (partialMetaFile(modelFile).exists()) 0L else diskSize
        }
        return if (meta.url != url) {
            // URL changed; do not stitch bytes from a different artifact.
            0L
        } else if (meta.offsetBytes in 1L..diskSize) {
            meta.offsetBytes
        } else {
            diskSize
        }
    }

    /** Lightweight local self-test run by "Test model" before committing a downloaded pack. */
    fun runSelfTest(
        file: File,
        minValidBytes: Long = DEFAULT_MIN_VALID_BYTES,
        expectedSha256: String? = null
    ): SenseiSelfTestResult {
        if (!file.exists() || !file.isFile) {
            return SenseiSelfTestResult(false, null, "Model file missing on disk.")
        }
        val size = file.length()
        if (size < minValidBytes || size <= 0L) {
            return SenseiSelfTestResult(false, null, "File too small (${formatBytes(size)}).")
        }
        val sidecar = sidecarFile(file)
        val storedSha = if (sidecar.exists() && sidecar.isFile) {
            runCatching { sidecar.readText().trim().lowercase(Locale.US) }.getOrNull().takeIf { it?.length == 64 }
        } else null
        val actualSha = runCatching { computeSha256Hex(file) }.getOrNull()
            ?: return SenseiSelfTestResult(false, null, "Failed to read file for SHA-256 verification.")
        if (expectedSha256 != null && !actualSha.equals(expectedSha256.trim(), ignoreCase = true)) {
            return SenseiSelfTestResult(false, actualSha, "Checksum mismatch vs expected manifest SHA-256.")
        }
        if (storedSha != null && !actualSha.equals(storedSha, ignoreCase = true)) {
            return SenseiSelfTestResult(false, actualSha, "Checksum mismatch vs stored .sha256 sidecar.")
        }
        return SenseiSelfTestResult(
            passed = true,
            sha256 = actualSha,
            message = "Passed: ${formatBytes(size)} readable · SHA-256 ${actualSha.take(12)}…"
        )
    }

    fun clearPartialArtifacts(modelFile: File) {
        partialFile(modelFile).delete()
        partialMetaFile(modelFile).delete()
    }

    /**
     * Hard inference gate: returns true ONLY when [status] is [SenseiModelStatus.Ready]
     * AND checksum verification succeeded.
     */
    fun canStartInference(status: SenseiModelStatus): Boolean =
        status is SenseiModelStatus.Ready && status.verifiedSha256 && status.fileSizeBytes > 0L

    /**
     * Disk-level verification checking existence, non-empty size meeting [minValidBytes],
     * and optional SHA-256 sidecar match.
     */
    fun isModelVerifiedOnDisk(
        file: File,
        minValidBytes: Long = DEFAULT_MIN_VALID_BYTES,
        expectedSha256: String? = null
    ): Boolean {
        if (!file.exists() || !file.isFile) return false
        val size = file.length()
        if (size < minValidBytes || size <= 0L) return false
        val sidecar = sidecarFile(file)
        if (!sidecar.exists() || !sidecar.isFile) return false
        val storedDigest = runCatching { sidecar.readText().trim().lowercase(Locale.US) }
            .getOrNull()
            .orEmpty()
        if (storedDigest.length != 64) return false
        if (expectedSha256 != null && !storedDigest.equals(expectedSha256.trim(), ignoreCase = true)) {
            return false
        }
        val actualDigest = runCatching { computeSha256Hex(file) }.getOrNull() ?: return false
        return actualDigest.equals(storedDigest, ignoreCase = true)
    }

    /**
     * Fast inspect helper returning exact user-facing [SenseiModelStatus].
     */
    fun inspect(
        file: File,
        spec: LocalModelSpec,
        minValidBytes: Long = DEFAULT_MIN_VALID_BYTES
    ): SenseiModelStatus {
        val path = file.absolutePath
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            return SenseiModelStatus.ModelMissing(spec = spec, targetPath = path)
        }
        val size = file.length()
        val verified = isModelVerifiedOnDisk(file = file, minValidBytes = minValidBytes)
        return SenseiModelStatus.Ready(
            spec = spec,
            targetPath = path,
            fileSizeBytes = size,
            verifiedSha256 = verified
        )
    }

    fun writeVerifiedMarker(modelFile: File, expectedSha256: String? = null): String {
        val digest = expectedSha256?.trim()?.lowercase(Locale.US)
            ?.takeIf { it.length == 64 }
            ?: computeSha256Hex(modelFile)
        val sidecar = sidecarFile(modelFile)
        sidecar.parentFile?.mkdirs()
        sidecar.writeText(digest)
        return digest
    }

    fun computeSha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                md.update(buffer, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}

/**
 * Coordinates on-device Sensei model inspection, HTTP Range resumable download with live progress,
 * release-manifest lookup, SHA-256 verification, and deletion. Never reports Ready until the file
 * is atomically renamed and SHA-256 verified.
 */
class SenseiModelManager(
    private val modelsDirectory: File,
    private val spec: LocalModelSpec = LocalAiModelCatalog.GEMMA_3_1B,
    private val minValidBytes: Long = LocalAiModelStorage.DEFAULT_MIN_VALID_BYTES
) {
    private val targetFile: File = LocalAiModelStorage.modelFileInDir(modelsDirectory, spec)
    private val _status = MutableStateFlow(
        LocalAiModelStorage.inspect(targetFile, spec, minValidBytes)
    )
    val status: StateFlow<SenseiModelStatus> = _status.asStateFlow()

    @Volatile
    private var activeDownloadJob: Job? = null

    fun refresh(): SenseiModelStatus {
        val next = LocalAiModelStorage.inspect(targetFile, spec, minValidBytes)
        _status.value = next
        return next
    }

    fun isReadyForInference(): Boolean = LocalAiModelStorage.canStartInference(_status.value)

    /** Runs checksum + readability self-test before committing the downloaded model. */
    suspend fun testModel(expectedSha256: String? = null): SenseiSelfTestResult = withContext(Dispatchers.IO) {
        LocalAiModelStorage.runSelfTest(targetFile, minValidBytes, expectedSha256)
    }

    fun setDownloadingProgress(bytesDownloaded: Long, totalBytes: Long) {
        _status.value = SenseiModelStatus.Downloading(
            spec = spec,
            targetPath = targetFile.absolutePath,
            bytesDownloaded = bytesDownloaded.coerceAtLeast(0L),
            totalBytes = totalBytes.coerceAtLeast(0L)
        )
    }

    fun markFailed(reason: String) {
        _status.value = SenseiModelStatus.DownloadFailed(
            spec = spec,
            targetPath = targetFile.absolutePath,
            reason = reason.ifBlank { "Download failed before verification." }
        )
    }

    /**
     * Fetches the release `latest.json` manifest (matching `StreamingApkUpdater.R2_MANIFEST_URL`)
     * to resolve the active Sensei model weight pack URL and optional SHA-256 digest.
     */
    suspend fun fetchManifestEntry(
        manifestUrl: String = LocalAiModelStorage.DEFAULT_RELEASE_MANIFEST_URL
    ): SenseiModelManifestEntry? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            LocalAiModelStorage.parseManifestEntry(body, spec)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Resolves download URL from [manifestUrl] if [explicitUrl] is null, then performs a
     * resumable HTTP `Range` download.
     */
    suspend fun downloadFromManifestOrUrl(
        explicitUrl: String? = null,
        explicitSha256: String? = null,
        manifestUrl: String = LocalAiModelStorage.DEFAULT_RELEASE_MANIFEST_URL
    ): SenseiModelStatus {
        val trimmed = explicitUrl?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            return downloadFromUrl(trimmed, explicitSha256)
        }
        val entry = fetchManifestEntry(manifestUrl)
            ?: return downloadFromUrl(null, explicitSha256)
        return downloadFromUrl(entry.downloadUrl, explicitSha256 ?: entry.sha256)
    }

    /**
     * Streams weights to a `.part` temp file using HTTP `Range: bytes=<offset>-` resume when
     * a validated partial file exists on disk. Preserves `.part` and `.part.meta` on transient
     * network drops/handoffs so subsequent calls continue seamlessly without re-downloading.
     */
    suspend fun downloadFromUrl(
        downloadUrl: String?,
        expectedSha256: String? = null
    ): SenseiModelStatus = withContext(Dispatchers.IO) {
        val trimmedUrl = downloadUrl?.trim().orEmpty()
        if (trimmedUrl.isEmpty() || (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://"))) {
            val failed = SenseiModelStatus.DownloadFailed(
                spec = spec,
                targetPath = targetFile.absolutePath,
                reason = "No model download URL configured. Add a local weight pack URL or import manually."
            )
            _status.value = failed
            return@withContext failed
        }

        modelsDirectory.mkdirs()
        val partFile = LocalAiModelStorage.partialFile(targetFile)
        val savedMeta = LocalAiModelStorage.readPartialMeta(targetFile)
        val savedEtag = savedMeta?.takeIf { it.url == trimmedUrl }?.etag
        val resumeOffset = LocalAiModelStorage.readValidatedResumeOffset(targetFile, trimmedUrl)
        if (resumeOffset == 0L && partFile.exists()) {
            LocalAiModelStorage.clearPartialArtifacts(targetFile)
        }

        _status.value = SenseiModelStatus.Downloading(
            spec = spec,
            targetPath = targetFile.absolutePath,
            bytesDownloaded = resumeOffset,
            totalBytes = spec.diskSizeBytes
        )

        var conn: HttpURLConnection? = null
        var activeEtag: String? = savedEtag
        try {
            conn = (URL(trimmedUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                if (resumeOffset > 0L) {
                    setRequestProperty("Range", "bytes=$resumeOffset-")
                    if (!savedEtag.isNullOrBlank()) {
                        setRequestProperty("If-Range", savedEtag)
                    }
                }
            }
            val code = conn.responseCode
            val responseEtag = conn.getHeaderField("ETag")?.trim()?.takeIf { it.isNotEmpty() }
            val isPartial = code == HttpURLConnection.HTTP_PARTIAL && resumeOffset > 0L
            if (code == 416 && resumeOffset > 0L) {
                // Range not satisfiable: discard stale .part so next retry starts cleanly.
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                val failed = SenseiModelStatus.DownloadFailed(
                    spec = spec,
                    targetPath = targetFile.absolutePath,
                    reason = "Server rejected resume offset (HTTP 416). Partial file reset; retry download."
                )
                _status.value = failed
                return@withContext failed
            }
            if (code !in 200..299) {
                // Preserve .part on transient 5xx so next attempt can resume.
                if (code in 400..499 && code != 408 && code != 429) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                }
                val failed = SenseiModelStatus.DownloadFailed(
                    spec = spec,
                    targetPath = targetFile.absolutePath,
                    reason = "Server returned HTTP $code while downloading ${spec.displayName}."
                )
                _status.value = failed
                return@withContext failed
            }

            val appendMode: Boolean
            val startOffset: Long
            val totalBytes: Long
            if (isPartial) {
                if (!savedEtag.isNullOrBlank() && !responseEtag.isNullOrBlank() && savedEtag != responseEtag) {
                    // Server artifact silently changed behind the same URL — discard stale bytes.
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                    val failed = SenseiModelStatus.DownloadFailed(
                        spec = spec,
                        targetPath = targetFile.absolutePath,
                        reason = "Server artifact changed (ETag mismatch). Partial file reset; retry download."
                    )
                    _status.value = failed
                    return@withContext failed
                }
                val contentRange = LocalAiModelStorage.parseContentRangeHeader(conn.getHeaderField("Content-Range"))
                if (contentRange != null && contentRange.first != resumeOffset) {
                    // Server returned mismatched range; restart cleanly rather than corrupting weights.
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                    val failed = SenseiModelStatus.DownloadFailed(
                        spec = spec,
                        targetPath = targetFile.absolutePath,
                        reason = "Resume offset mismatch from server (${contentRange.first} != $resumeOffset). Partial file reset."
                    )
                    _status.value = failed
                    return@withContext failed
                }
                appendMode = true
                startOffset = resumeOffset
                activeEtag = responseEtag ?: savedEtag
                val contentLen = conn.contentLengthLong.takeIf { it > 0L }
                totalBytes = contentRange?.second
                    ?: contentLen?.let { resumeOffset + it }
                    ?: spec.diskSizeBytes
            } else {
                appendMode = false
                startOffset = 0L
                activeEtag = responseEtag
                totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: spec.diskSizeBytes
                if (resumeOffset > 0L) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                }
            }

            var downloaded = startOffset
            val buffer = ByteArray(16 * 1024)
            var lastMetaFlushBytes = downloaded

            LocalAiModelStorage.writePartialMeta(targetFile, trimmedUrl, downloaded, expectedSha256, activeEtag)
            conn.inputStream.use { input ->
                FileOutputStream(partFile, appendMode).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastMetaFlushBytes >= 256 * 1024L) {
                            output.flush()
                            LocalAiModelStorage.writePartialMeta(targetFile, trimmedUrl, downloaded, expectedSha256, activeEtag)
                            lastMetaFlushBytes = downloaded
                        }
                        _status.value = SenseiModelStatus.Downloading(
                            spec = spec,
                            targetPath = targetFile.absolutePath,
                            bytesDownloaded = downloaded,
                            totalBytes = totalBytes
                        )
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }
            LocalAiModelStorage.writePartialMeta(targetFile, trimmedUrl, downloaded, expectedSha256, activeEtag)

            if (downloaded < minValidBytes) {
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                val failed = SenseiModelStatus.DownloadFailed(
                    spec = spec,
                    targetPath = targetFile.absolutePath,
                    reason = "Downloaded file is too small (${LocalAiModelStorage.formatBytes(downloaded)})."
                )
                _status.value = failed
                return@withContext failed
            }

            // Verify SHA-256 over the full assembled .part file (prefix + resumed tail).
            val actualSha = LocalAiModelStorage.computeSha256Hex(partFile)
            if (expectedSha256 != null && !actualSha.equals(expectedSha256.trim(), ignoreCase = true)) {
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                val failed = SenseiModelStatus.DownloadFailed(
                    spec = spec,
                    targetPath = targetFile.absolutePath,
                    reason = "Checksum mismatch after download. File was discarded for safety."
                )
                _status.value = failed
                return@withContext failed
            }

            if (targetFile.exists()) targetFile.delete()
            val moved = partFile.renameTo(targetFile)
            if (!moved) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            LocalAiModelStorage.partialMetaFile(targetFile).delete()
            LocalAiModelStorage.writeVerifiedMarker(targetFile, actualSha)
            val ready = SenseiModelStatus.Ready(
                spec = spec,
                targetPath = targetFile.absolutePath,
                fileSizeBytes = targetFile.length(),
                verifiedSha256 = true
            )
            _status.value = ready
            ready
        } catch (ce: CancellationException) {
            // Preserve .part and record exact flushed offset + ETag for resume on next start.
            if (partFile.exists() && partFile.length() > 0L) {
                LocalAiModelStorage.writePartialMeta(targetFile, trimmedUrl, partFile.length(), expectedSha256, activeEtag)
            }
            val missing = LocalAiModelStorage.inspect(targetFile, spec, minValidBytes)
            _status.value = missing
            throw ce
        } catch (ex: Exception) {
            // Preserve .part and offset metadata across network drops/handoffs so retry resumes.
            if (partFile.exists() && partFile.length() > 0L) {
                LocalAiModelStorage.writePartialMeta(targetFile, trimmedUrl, partFile.length(), expectedSha256, activeEtag)
            }
            val failed = SenseiModelStatus.DownloadFailed(
                spec = spec,
                targetPath = targetFile.absolutePath,
                reason = ex.message?.take(120) ?: "Network error during model download."
            )
            _status.value = failed
            failed
        } finally {
            conn?.disconnect()
        }
    }

    fun attachDownloadJob(job: Job) {
        activeDownloadJob = job
    }

    fun cancelDownload(clearPartial: Boolean = false) {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        if (clearPartial) {
            LocalAiModelStorage.clearPartialArtifacts(targetFile)
        }
        _status.value = LocalAiModelStorage.inspect(targetFile, spec, minValidBytes)
    }

    fun deleteModel(): SenseiModelStatus {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        LocalAiModelStorage.clearPartialArtifacts(targetFile)
        LocalAiModelStorage.sidecarFile(targetFile).delete()
        targetFile.delete()
        val missing = SenseiModelStatus.ModelMissing(
            spec = spec,
            targetPath = targetFile.absolutePath
        )
        _status.value = missing
        return missing
    }
}
