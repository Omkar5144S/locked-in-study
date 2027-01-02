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
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale

/**
 * v3.6.0 G3 / v3.6.14 G2: Transparent lifecycle states for the on-device Sensei model (LiteRT-LM v0.21.0).
 * Ensures the user always sees exact download progress, storage location, size, and fallback reason.
 */
sealed class SenseiModelStatus {
    abstract val spec: LocalModelSpec
    abstract val targetPath: String

    data class ModelMissing(
        override val spec: LocalModelSpec,
        override val targetPath: String
    ) : SenseiModelStatus()

    data class Queued(
        override val spec: LocalModelSpec,
        override val targetPath: String,
        val bytesDownloaded: Long = 0L,
        val totalBytes: Long = 0L,
        val transportLabel: String = ""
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

    data class Verifying(
        override val spec: LocalModelSpec,
        override val targetPath: String,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : SenseiModelStatus()

    data class Paused(
        override val spec: LocalModelSpec,
        override val targetPath: String,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val reason: String? = null
    ) : SenseiModelStatus()

    data class DownloadFailed(
        override val spec: LocalModelSpec,
        override val targetPath: String,
        val reason: String,
        val bytesDownloaded: Long = 0L,
        val totalBytes: Long = 0L,
        val oemRestrictedGuidance: String? = null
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

/** Persisted `.part.meta` resume state including ETag and Last-Modified for `If-Range` validation. */
data class PartialDownloadMeta(
    val url: String,
    val offsetBytes: Long,
    val expectedSha256: String? = null,
    val etag: String? = null,
    val lastModified: String? = null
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

    /** Persists resume metadata atomically (URL + `.part` offset + ETag/Last-Modified). */
    fun writePartialMeta(
        modelFile: File,
        url: String,
        offsetBytes: Long,
        expectedSha256: String? = null,
        etag: String? = null,
        lastModified: String? = null
    ) {
        val metaFile = partialMetaFile(modelFile)
        val obj = JSONObject()
            .put("url", url)
            .put("offset", offsetBytes.coerceAtLeast(0L))
            .put("sha256", expectedSha256?.trim().orEmpty())
            .put("etag", etag?.trim().orEmpty())
            .put("lastModified", lastModified?.trim().orEmpty())
        writeTextAtomically(metaFile, obj.toString())
    }

    /** Reads full persisted `.part.meta` metadata including `etag` and `lastModified` for `If-Range`. */
    fun readPartialMeta(modelFile: File): PartialDownloadMeta? {
        val metaFile = partialMetaFile(modelFile)
        if (!metaFile.exists() || !metaFile.isFile) return null
        return runCatching {
            val obj = JSONObject(metaFile.readText())
            val url = obj.optString("url", "")
            val offset = obj.optLong("offset", 0L).coerceAtLeast(0L)
            val sha = obj.optString("sha256", "").trim().takeIf { it.length == 64 }
            val etag = obj.optString("etag", "").trim().takeIf { it.isNotEmpty() }
            val lastModified = obj.optString("lastModified", "").trim().takeIf { it.isNotEmpty() }
            PartialDownloadMeta(
                url = url,
                offsetBytes = offset,
                expectedSha256 = sha,
                etag = etag,
                lastModified = lastModified
            )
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

    /**
     * Inspects target file and surfaces [SenseiModelStatus.Paused] when an incomplete `.part`
     * artifact exists on disk so users see exact saved progress and a Resume action on reopen.
     */
    fun inspectWithPartial(
        file: File,
        spec: LocalModelSpec,
        minValidBytes: Long = DEFAULT_MIN_VALID_BYTES
    ): SenseiModelStatus {
        val base = inspect(file, spec, minValidBytes)
        if (base !is SenseiModelStatus.ModelMissing) return base
        val part = partialFile(file)
        if (part.exists() && part.isFile && part.length() > 0L) {
            return SenseiModelStatus.Paused(
                spec = spec,
                targetPath = file.absolutePath,
                bytesDownloaded = part.length(),
                totalBytes = spec.diskSizeBytes
            )
        }
        return base
    }

    fun writeVerifiedMarker(modelFile: File, expectedSha256: String? = null): String {
        val digest = expectedSha256?.trim()?.lowercase(Locale.US)
            ?.takeIf { it.length == 64 }
            ?: computeSha256Hex(modelFile)
        val sidecar = sidecarFile(modelFile)
        writeTextAtomically(sidecar, digest)
        return digest
    }

    private fun writeTextAtomically(destination: File, content: String) {
        destination.parentFile?.mkdirs()
        val tmp = File(destination.parentFile, "${destination.name}.tmp")
        FileOutputStream(tmp, false).use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
            runCatching { out.fd.sync() }
        }
        try {
            Files.move(tmp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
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
 * Coordinates on-device Sensei model inspection, resumable download delegation to
 * [ResumableModelDownloader], release-manifest lookup, SHA-256 verification, and deletion.
 * Never reports Ready until the file is atomically promoted and SHA-256 verified.
 */
class SenseiModelManager(
    private val modelsDirectory: File,
    private val spec: LocalModelSpec = LocalAiModelCatalog.GEMMA_3_1B,
    private val minValidBytes: Long = LocalAiModelStorage.DEFAULT_MIN_VALID_BYTES,
    private val safetyMarginBytes: Long = DownloadRoutingPolicy.SAFETY_MARGIN_BYTES,
    private val availableBytesProvider: (File) -> Long = DownloadRoutingPolicy::queryAvailableBytes,
    private val sdkIntProvider: () -> Int = { android.os.Build.VERSION.SDK_INT },
    private val progressThrottle: DownloadProgressThrottle = DownloadProgressThrottle(),
    private val oemGuidanceProvider: () -> String? = { null }
) {
    private val targetFile: File = LocalAiModelStorage.modelFileInDir(modelsDirectory, spec)
    private val downloader: ResumableModelDownloader = ResumableModelDownloader(
        modelsDirectory = modelsDirectory,
        spec = spec,
        minValidBytes = minValidBytes,
        safetyMarginBytes = safetyMarginBytes,
        availableBytesProvider = availableBytesProvider,
        sdkIntProvider = sdkIntProvider,
        progressThrottle = progressThrottle,
        oemGuidanceProvider = oemGuidanceProvider
    )
    private val _status = MutableStateFlow(
        LocalAiModelStorage.inspectWithPartial(targetFile, spec, minValidBytes)
    )
    val status: StateFlow<SenseiModelStatus> = _status.asStateFlow()

    val downloadSnapshot: StateFlow<ModelDownloadSnapshot> = downloader.snapshot

    @Volatile
    private var activeDownloadJob: Job? = null

    fun refresh(): SenseiModelStatus {
        val next = LocalAiModelStorage.inspectWithPartial(targetFile, spec, minValidBytes)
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

    fun markFailed(reason: String, bytesDownloaded: Long = 0L, totalBytes: Long = spec.diskSizeBytes) {
        _status.value = SenseiModelStatus.DownloadFailed(
            spec = spec,
            targetPath = targetFile.absolutePath,
            reason = reason.ifBlank { "Download failed before verification." },
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes,
            oemRestrictedGuidance = oemGuidanceProvider()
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
     * transactional resumable HTTP `Range` download via [ResumableModelDownloader].
     */
    suspend fun downloadFromManifestOrUrl(
        explicitUrl: String? = null,
        explicitSha256: String? = null,
        manifestUrl: String = LocalAiModelStorage.DEFAULT_RELEASE_MANIFEST_URL
    ): SenseiModelStatus {
        val trimmed = explicitUrl?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            return downloadFromUrl(trimmed, explicitSha256 ?: spec.expectedSha256)
        }
        val entry = fetchManifestEntry(manifestUrl)
        if (entry != null) {
            return downloadFromUrl(entry.downloadUrl, explicitSha256 ?: entry.sha256 ?: spec.expectedSha256)
        }
        val catalogUrl = spec.downloadUrl?.trim()?.takeIf { it.isNotEmpty() }
        return downloadFromUrl(catalogUrl, explicitSha256 ?: spec.expectedSha256)
    }

    /**
     * Delegates to [ResumableModelDownloader] so every UI download benefits from StatFs
     * 64 MiB pre-flight, HTTP `Range` + `If-Range` (ETag/Last-Modified) resume, throttled
     * progress emissions, streaming SHA-256 verification, and atomic file promotion.
     */
    suspend fun downloadFromUrl(
        downloadUrl: String?,
        expectedSha256: String? = null
    ): SenseiModelStatus {
        val result = downloader.download(
            downloadUrl = downloadUrl,
            expectedSha256 = expectedSha256,
            onStateChanged = { snap ->
                _status.value = mapSnapshotToStatus(snap)
            }
        )
        _status.value = result
        return result
    }

    private fun mapSnapshotToStatus(snap: ModelDownloadSnapshot): SenseiModelStatus = when (snap.phase) {
        ModelDownloadPhase.IDLE -> LocalAiModelStorage.inspectWithPartial(targetFile, spec, minValidBytes)
        ModelDownloadPhase.QUEUED,
        ModelDownloadPhase.PREFLIGHT -> SenseiModelStatus.Queued(
            spec = spec,
            targetPath = targetFile.absolutePath,
            bytesDownloaded = snap.bytesDownloaded,
            totalBytes = snap.totalBytes,
            transportLabel = DownloadRoutingPolicy.transportDisplayLabel(snap.transport)
        )
        ModelDownloadPhase.DOWNLOADING -> SenseiModelStatus.Downloading(
            spec = spec,
            targetPath = targetFile.absolutePath,
            bytesDownloaded = snap.bytesDownloaded,
            totalBytes = snap.totalBytes
        )
        ModelDownloadPhase.VERIFYING,
        ModelDownloadPhase.PROMOTING -> SenseiModelStatus.Verifying(
            spec = spec,
            targetPath = targetFile.absolutePath,
            bytesDownloaded = snap.bytesDownloaded,
            totalBytes = snap.totalBytes
        )
        ModelDownloadPhase.READY -> SenseiModelStatus.Ready(
            spec = spec,
            targetPath = targetFile.absolutePath,
            fileSizeBytes = targetFile.length(),
            verifiedSha256 = !snap.sha256.isNullOrBlank()
        )
        ModelDownloadPhase.PAUSED -> SenseiModelStatus.Paused(
            spec = spec,
            targetPath = targetFile.absolutePath,
            bytesDownloaded = snap.bytesDownloaded,
            totalBytes = snap.totalBytes,
            reason = if (snap.bytesDownloaded > 0L) {
                DownloadRoutingPolicy.formatPartialProgressMessage(snap.bytesDownloaded)
            } else null
        )
        ModelDownloadPhase.FAILED -> SenseiModelStatus.DownloadFailed(
            spec = spec,
            targetPath = targetFile.absolutePath,
            reason = snap.errorReason ?: "Download failed before verification.",
            bytesDownloaded = snap.bytesDownloaded,
            totalBytes = snap.totalBytes,
            oemRestrictedGuidance = snap.oemGuidance
        )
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
        _status.value = LocalAiModelStorage.inspectWithPartial(targetFile, spec, minValidBytes)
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
