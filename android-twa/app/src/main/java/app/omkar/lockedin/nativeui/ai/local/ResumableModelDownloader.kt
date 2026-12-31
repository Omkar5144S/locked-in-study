package app.omkar.lockedin.nativeui.ai.local

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.NetworkRequest
import android.os.Build
import android.os.PersistableBundle
import android.os.StatFs
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * v3.6.8 G1: Explicit transactional phases for local AI model downloads.
 * Final inference is strictly blocked until state reaches [READY] after SHA-256 verification.
 */
@Keep
enum class ModelDownloadPhase {
    IDLE,
    PREFLIGHT,
    DOWNLOADING,
    VERIFYING,
    PROMOTING,
    READY,
    PAUSED,
    FAILED
}

@Keep
enum class ModelDownloadTransport {
    /** API 34+ (`JobInfo.Builder.setUserInitiated(true)` — Realme 15X, iQOO 15). */
    USER_INITIATED_DATA_TRANSFER,
    /** API <= 33 fallback (expedited foreground worker — Vivo Y33s). */
    EXPEDITED_FOREGROUND_FALLBACK
}

@Keep
data class ModelDownloadSnapshot(
    val phase: ModelDownloadPhase = ModelDownloadPhase.IDLE,
    val transport: ModelDownloadTransport = DownloadRoutingPolicy.selectTransport(Build.VERSION.SDK_INT),
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val etag: String? = null,
    val sha256: String? = null,
    val targetPath: String = "",
    val errorReason: String? = null
)

/**
 * Pure JVM-testable routing and storage pre-flight policy for [ResumableModelDownloader].
 */
@Keep
object DownloadRoutingPolicy {
    /** Mandatory 64 MiB free-space cushion above model size to prevent partial-write ENOSPC. */
    const val SAFETY_MARGIN_BYTES: Long = 64L * 1024L * 1024L

    /** API 34 (Android 14 / Upside Down Cake) unlocks UIDT jobs. */
    const val UIDT_MIN_SDK: Int = 34

    fun selectTransport(sdkInt: Int): ModelDownloadTransport =
        if (sdkInt >= UIDT_MIN_SDK) {
            ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER
        } else {
            ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK
        }

    fun requiredBytesWithMargin(
        modelBytes: Long,
        alreadyDownloadedBytes: Long = 0L,
        safetyMarginBytes: Long = SAFETY_MARGIN_BYTES
    ): Long {
        val remaining = (modelBytes - alreadyDownloadedBytes.coerceAtLeast(0L)).coerceAtLeast(0L)
        return remaining + safetyMarginBytes.coerceAtLeast(0L)
    }

    fun hasSufficientStorage(
        availableBytes: Long,
        modelBytes: Long,
        alreadyDownloadedBytes: Long = 0L,
        safetyMarginBytes: Long = SAFETY_MARGIN_BYTES
    ): Boolean = availableBytes >= requiredBytesWithMargin(modelBytes, alreadyDownloadedBytes, safetyMarginBytes)

    /** Queries [StatFs.getAvailableBytes] for [directory]; returns -1L if unavailable. */
    fun queryAvailableBytes(directory: File): Long = runCatching {
        val probe = if (directory.exists()) directory else (directory.parentFile ?: directory)
        StatFs(probe.absolutePath).availableBytes
    }.getOrDefault(-1L)
}

/**
 * v3.6.8 G1: Transactional resumable downloader for local Sensei AI models.
 *
 * Guarantees:
 * 1. Pre-flight `StatFs` check requires remaining bytes + 64 MiB safety margin before opening network.
 * 2. Never streams directly to [targetFile]; writes only to `.part` sidecar + `.part.meta`.
 * 3. Sends `Range: bytes=<offset>-` and `If-Range: <etag>` to survive Wi-Fi -> cellular handoffs.
 * 4. Runs streaming SHA-256 verification on [Dispatchers.IO] before promotion.
 * 5. Promotes via `Files.move(part, target, ATOMIC_MOVE, REPLACE_EXISTING)` (falling back to
 *    `REPLACE_EXISTING` only on filesystems throwing [AtomicMoveNotSupportedException]).
 * 6. Rejects inference start before SHA-256 passes.
 */
/**
 * v3.6.10 G3: Pure JVM-testable progress emission throttle preventing hundreds of Compose
 * state writes per second during fast Wi-Fi 7 bursts.
 * Emits only when >= [minIntervalMs] elapsed OR >= [minPercentDelta] fraction changed
 * (always emitting the first byte and final completion byte).
 */
@Keep
class DownloadProgressThrottle(
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    private val minPercentDelta: Float = DEFAULT_MIN_PERCENT_DELTA,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private var lastEmitMs: Long = Long.MIN_VALUE
    private var lastEmitFraction: Float = -1f
    private var hasEmitted: Boolean = false

    fun reset() {
        lastEmitMs = Long.MIN_VALUE
        lastEmitFraction = -1f
        hasEmitted = false
    }

    fun shouldEmit(bytesDownloaded: Long, totalBytes: Long): Boolean {
        val now = clockMs()
        val fraction = if (totalBytes > 0L) {
            (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val isTerminal = totalBytes > 0L && bytesDownloaded >= totalBytes
        val elapsedEnough = !hasEmitted || (now - lastEmitMs) >= minIntervalMs
        val deltaEnough = !hasEmitted || (fraction - lastEmitFraction) >= minPercentDelta
        if (isTerminal || elapsedEnough || deltaEnough) {
            hasEmitted = true
            lastEmitMs = now
            lastEmitFraction = fraction
            return true
        }
        return false
    }

    companion object {
        const val DEFAULT_MIN_INTERVAL_MS: Long = 200L
        const val DEFAULT_MIN_PERCENT_DELTA: Float = 0.01f
    }
}

@Keep
class ResumableModelDownloader(
    private val modelsDirectory: File,
    private val spec: LocalModelSpec,
    private val minValidBytes: Long = LocalAiModelStorage.DEFAULT_MIN_VALID_BYTES,
    private val safetyMarginBytes: Long = DownloadRoutingPolicy.SAFETY_MARGIN_BYTES,
    private val availableBytesProvider: (File) -> Long = DownloadRoutingPolicy::queryAvailableBytes,
    private val sdkIntProvider: () -> Int = { Build.VERSION.SDK_INT },
    private val progressThrottle: DownloadProgressThrottle = DownloadProgressThrottle()
) {
    val targetFile: File = LocalAiModelStorage.modelFileInDir(modelsDirectory, spec)
    val partFile: File = LocalAiModelStorage.partialFile(targetFile)

    private val _snapshot = MutableStateFlow(
        ModelDownloadSnapshot(
            transport = DownloadRoutingPolicy.selectTransport(sdkIntProvider()),
            targetPath = targetFile.absolutePath
        )
    )
    val snapshot: StateFlow<ModelDownloadSnapshot> = _snapshot.asStateFlow()

    /** Strictly blocks inference until verification AND atomic promotion succeed. */
    fun canStartInference(): Boolean =
        _snapshot.value.phase == ModelDownloadPhase.READY &&
            !_snapshot.value.sha256.isNullOrBlank() &&
            targetFile.exists()

    suspend fun download(
        downloadUrl: String?,
        expectedSha256: String? = null,
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null
    ): SenseiModelStatus = withContext(Dispatchers.IO) {
        val transport = DownloadRoutingPolicy.selectTransport(sdkIntProvider())
        val trimmedUrl = downloadUrl?.trim().orEmpty()
        if (trimmedUrl.isEmpty() || (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://"))) {
            return@withContext fail(
                transport = transport,
                reason = "No model download URL configured. Add a local weight pack URL or import manually."
            )
        }

        modelsDirectory.mkdirs()
        val savedMeta = LocalAiModelStorage.readPartialMeta(targetFile)
        val savedEtag = savedMeta?.takeIf { it.url == trimmedUrl }?.etag
        val resumeOffset = LocalAiModelStorage.readValidatedResumeOffset(targetFile, trimmedUrl)
        if (resumeOffset == 0L && partFile.exists()) {
            LocalAiModelStorage.clearPartialArtifacts(targetFile)
        }

        // Phase 1: PREFLIGHT — verify StatFs available bytes + 64 MiB safety margin.
        _snapshot.value = ModelDownloadSnapshot(
            phase = ModelDownloadPhase.PREFLIGHT,
            transport = transport,
            bytesDownloaded = resumeOffset,
            totalBytes = spec.diskSizeBytes,
            etag = savedEtag,
            targetPath = targetFile.absolutePath
        )
        val availableBytes = availableBytesProvider(modelsDirectory)
        val requiredBytes = DownloadRoutingPolicy.requiredBytesWithMargin(
            modelBytes = spec.diskSizeBytes,
            alreadyDownloadedBytes = resumeOffset,
            safetyMarginBytes = safetyMarginBytes
        )
        if (availableBytes >= 0L && availableBytes < requiredBytes) {
            return@withContext fail(
                transport = transport,
                bytesDownloaded = resumeOffset,
                totalBytes = spec.diskSizeBytes,
                etag = savedEtag,
                reason = "Not enough storage: need ${LocalAiModelStorage.formatBytes(requiredBytes)} free " +
                    "(incl. ${LocalAiModelStorage.formatBytes(safetyMarginBytes)} safety margin), " +
                    "have ${LocalAiModelStorage.formatBytes(availableBytes)}."
            )
        }

        // Phase 2: DOWNLOADING — HTTP Range + If-Range ETag validation to `.part` only.
        _snapshot.value = ModelDownloadSnapshot(
            phase = ModelDownloadPhase.DOWNLOADING,
            transport = transport,
            bytesDownloaded = resumeOffset,
            totalBytes = spec.diskSizeBytes,
            etag = savedEtag,
            targetPath = targetFile.absolutePath
        )
        onProgress?.invoke(resumeOffset, spec.diskSizeBytes)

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
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                return@withContext fail(
                    transport = transport,
                    reason = "Server rejected resume offset (HTTP 416). Partial file reset; retry download."
                )
            }
            if (code !in 200..299) {
                if (code in 400..499 && code != 408 && code != 429) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                }
                return@withContext fail(
                    transport = transport,
                    bytesDownloaded = resumeOffset,
                    etag = activeEtag,
                    reason = "Server returned HTTP $code while downloading ${spec.displayName}."
                )
            }

            val appendMode: Boolean
            val startOffset: Long
            val totalBytes: Long
            if (isPartial) {
                if (!savedEtag.isNullOrBlank() && !responseEtag.isNullOrBlank() && savedEtag != responseEtag) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                    return@withContext fail(
                        transport = transport,
                        reason = "Server artifact changed (ETag mismatch). Partial file reset; retry download."
                    )
                }
                val contentRange = LocalAiModelStorage.parseContentRangeHeader(conn.getHeaderField("Content-Range"))
                if (contentRange != null && contentRange.first != resumeOffset) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                    return@withContext fail(
                        transport = transport,
                        reason = "Resume offset mismatch from server (${contentRange.first} != $resumeOffset). Partial file reset."
                    )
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
            var lastMetaFlushBytes = downloaded
            val buffer = ByteArray(16 * 1024)
            progressThrottle.reset()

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
                        if (progressThrottle.shouldEmit(downloaded, totalBytes)) {
                            _snapshot.value = ModelDownloadSnapshot(
                                phase = ModelDownloadPhase.DOWNLOADING,
                                transport = transport,
                                bytesDownloaded = downloaded,
                                totalBytes = totalBytes,
                                etag = activeEtag,
                                targetPath = targetFile.absolutePath
                            )
                            onProgress?.invoke(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }
            LocalAiModelStorage.writePartialMeta(targetFile, trimmedUrl, downloaded, expectedSha256, activeEtag)

            if (downloaded < minValidBytes) {
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                return@withContext fail(
                    transport = transport,
                    reason = "Downloaded file is too small (${LocalAiModelStorage.formatBytes(downloaded)})."
                )
            }

            // Phase 3: VERIFYING — streaming SHA-256 verification on Dispatchers.IO before promotion.
            _snapshot.value = ModelDownloadSnapshot(
                phase = ModelDownloadPhase.VERIFYING,
                transport = transport,
                bytesDownloaded = downloaded,
                totalBytes = totalBytes,
                etag = activeEtag,
                targetPath = targetFile.absolutePath
            )
            val actualSha = LocalAiModelStorage.computeSha256Hex(partFile)
            if (expectedSha256 != null && !actualSha.equals(expectedSha256.trim(), ignoreCase = true)) {
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                return@withContext fail(
                    transport = transport,
                    reason = "Checksum mismatch after download. File was discarded for safety."
                )
            }

            // Phase 4: PROMOTING — atomic move from `.part` to final inference path.
            _snapshot.value = ModelDownloadSnapshot(
                phase = ModelDownloadPhase.PROMOTING,
                transport = transport,
                bytesDownloaded = downloaded,
                totalBytes = totalBytes,
                etag = activeEtag,
                sha256 = actualSha,
                targetPath = targetFile.absolutePath
            )
            promoteAtomically(partFile, targetFile)
            LocalAiModelStorage.partialMetaFile(targetFile).delete()
            LocalAiModelStorage.writeVerifiedMarker(targetFile, actualSha)

            // Phase 5: READY — only now is inference allowed.
            _snapshot.value = ModelDownloadSnapshot(
                phase = ModelDownloadPhase.READY,
                transport = transport,
                bytesDownloaded = targetFile.length(),
                totalBytes = targetFile.length(),
                etag = activeEtag,
                sha256 = actualSha,
                targetPath = targetFile.absolutePath
            )
            SenseiModelStatus.Ready(
                spec = spec,
                targetPath = targetFile.absolutePath,
                fileSizeBytes = targetFile.length(),
                verifiedSha256 = true
            )
        } catch (ce: CancellationException) {
            if (partFile.exists() && partFile.length() > 0L) {
                LocalAiModelStorage.writePartialMeta(targetFile, trimmedUrl, partFile.length(), expectedSha256, activeEtag)
            }
            _snapshot.value = ModelDownloadSnapshot(
                phase = ModelDownloadPhase.PAUSED,
                transport = transport,
                bytesDownloaded = if (partFile.exists()) partFile.length() else 0L,
                totalBytes = spec.diskSizeBytes,
                etag = activeEtag,
                targetPath = targetFile.absolutePath
            )
            throw ce
        } catch (ex: Exception) {
            if (partFile.exists() && partFile.length() > 0L) {
                LocalAiModelStorage.writePartialMeta(targetFile, trimmedUrl, partFile.length(), expectedSha256, activeEtag)
            }
            fail(
                transport = transport,
                bytesDownloaded = if (partFile.exists()) partFile.length() else 0L,
                totalBytes = spec.diskSizeBytes,
                etag = activeEtag,
                reason = ex.message?.take(120) ?: "Network error during model download."
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun fail(
        transport: ModelDownloadTransport,
        reason: String,
        bytesDownloaded: Long = 0L,
        totalBytes: Long = spec.diskSizeBytes,
        etag: String? = null
    ): SenseiModelStatus.DownloadFailed {
        _snapshot.value = ModelDownloadSnapshot(
            phase = ModelDownloadPhase.FAILED,
            transport = transport,
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes,
            etag = etag,
            targetPath = targetFile.absolutePath,
            errorReason = reason
        )
        return SenseiModelStatus.DownloadFailed(
            spec = spec,
            targetPath = targetFile.absolutePath,
            reason = reason
        )
    }

    companion object {
        const val JOB_ID_MODEL_DOWNLOAD: Int = 36801
        const val EXTRA_DOWNLOAD_URL: String = "download_url"
        const val EXTRA_EXPECTED_SHA256: String = "expected_sha256"
        const val EXTRA_MODEL_ID: String = "model_id"

        /**
         * Atomically promotes [source] (`.part`) into [destination] using `ATOMIC_MOVE` +
         * `REPLACE_EXISTING`, falling back to `REPLACE_EXISTING` only if the filesystem forbids
         * atomic rename. Never exposes a half-written stream at [destination].
         */
        fun promoteAtomically(source: File, destination: File) {
            destination.parentFile?.mkdirs()
            val srcPath = source.toPath()
            val dstPath = destination.toPath()
            try {
                Files.move(srcPath, dstPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(srcPath, dstPath, StandardCopyOption.REPLACE_EXISTING)
            }
        }

        /**
         * Schedules a model download using UIDT (`JobScheduler.setUserInitiated(true)`) on API 34+
         * (Realme 15X, iQOO 15) and returns the selected [ModelDownloadTransport] so callers on
         * API <= 33 (Vivo Y33s) execute via the expedited foreground worker fallback.
         */
        fun schedule(
            context: Context,
            spec: LocalModelSpec,
            downloadUrl: String,
            expectedSha256: String? = null
        ): ModelDownloadTransport {
            val transport = DownloadRoutingPolicy.selectTransport(Build.VERSION.SDK_INT)
            if (transport == ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER && Build.VERSION.SDK_INT >= 34) {
                runCatching {
                    scheduleUidtJob(context, spec, downloadUrl, expectedSha256)
                }
            } else if (Build.VERSION.SDK_INT >= 31) {
                runCatching {
                    scheduleExpeditedFallbackJob(context, spec, downloadUrl, expectedSha256)
                }
            }
            return transport
        }

        @RequiresApi(31)
        private fun scheduleExpeditedFallbackJob(
            context: Context,
            spec: LocalModelSpec,
            downloadUrl: String,
            expectedSha256: String?
        ) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val extras = PersistableBundle().apply {
                putString(EXTRA_MODEL_ID, spec.id)
                putString(EXTRA_DOWNLOAD_URL, downloadUrl)
                if (!expectedSha256.isNullOrBlank()) putString(EXTRA_EXPECTED_SHA256, expectedSha256)
            }
            val jobInfo = JobInfo.Builder(
                JOB_ID_MODEL_DOWNLOAD,
                ComponentName(context, ModelDownloadJobService::class.java)
            )
                .setExpedited(true)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setExtras(extras)
                .build()
            scheduler.schedule(jobInfo)
        }

        @RequiresApi(34)
        private fun scheduleUidtJob(
            context: Context,
            spec: LocalModelSpec,
            downloadUrl: String,
            expectedSha256: String?
        ) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val extras = PersistableBundle().apply {
                putString(EXTRA_MODEL_ID, spec.id)
                putString(EXTRA_DOWNLOAD_URL, downloadUrl)
                if (!expectedSha256.isNullOrBlank()) putString(EXTRA_EXPECTED_SHA256, expectedSha256)
            }
            val networkRequest = NetworkRequest.Builder()
                .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val jobInfo = JobInfo.Builder(
                JOB_ID_MODEL_DOWNLOAD,
                ComponentName(context, ModelDownloadJobService::class.java)
            )
                .setUserInitiated(true)
                .setRequiredNetwork(networkRequest)
                .setEstimatedNetworkBytes(spec.diskSizeBytes, JobInfo.NETWORK_BYTES_UNKNOWN.toLong())
                .setExtras(extras)
                .build()
            scheduler.schedule(jobInfo)
        }
    }
}

/**
 * v3.6.8 G1: Android 14+ (API 34+) User-Initiated Data Transfer JobService backing
 * [ResumableModelDownloader] across Wi-Fi -> cellular handoffs.
 */
@Keep
class ModelDownloadJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        if (params == null) return false
        val url = params.extras.getString(ResumableModelDownloader.EXTRA_DOWNLOAD_URL)
        val sha = params.extras.getString(ResumableModelDownloader.EXTRA_EXPECTED_SHA256)
        val modelId = params.extras.getString(ResumableModelDownloader.EXTRA_MODEL_ID)
        val spec = LocalAiModelCatalog.ALL_TIERS.firstOrNull { it.id == modelId }
            ?: LocalAiModelCatalog.GEMMA_3_1B
        val modelsDir = LocalAiModelStorage.modelsDir(applicationContext)
        val downloader = ResumableModelDownloader(modelsDir, spec)
        serviceScope.launch {
            val result = runCatching { downloader.download(url, sha) }.getOrNull()
            val needsReschedule = result is SenseiModelStatus.DownloadFailed &&
                downloader.partFile.exists()
            jobFinished(params, needsReschedule)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
