package app.omkar.lockedin.nativeui.ai.local

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.os.StatFs
import android.provider.Settings
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import app.omkar.lockedin.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap

/**
 * v3.6.8 G1 / v3.6.14 G2: Explicit transactional phases for local AI model downloads.
 * Final inference is strictly blocked until state reaches [READY] after SHA-256 verification.
 * Lifecycle: IDLE -> QUEUED -> PREFLIGHT -> DOWNLOADING -> VERIFYING -> PROMOTING -> READY
 * (or PAUSED / FAILED at any interruptible point).
 */
@Keep
enum class ModelDownloadPhase {
    IDLE,
    QUEUED,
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
    /**
     * API <= 33 fallback (expedited JobScheduler / foreground-safe fallback — Vivo Y33s).
     * Uses `JobInfo.Builder.setExpedited(true)` on API 31-33 without adding a redundant
     * `androidx.work:work-runtime` dependency (keeping debug arm64 APK under budget).
     */
    EXPEDITED_FOREGROUND_FALLBACK
}

@Keep
data class ModelDownloadSnapshot(
    val phase: ModelDownloadPhase = ModelDownloadPhase.IDLE,
    val transport: ModelDownloadTransport = DownloadRoutingPolicy.selectTransport(Build.VERSION.SDK_INT),
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val etag: String? = null,
    val lastModified: String? = null,
    val sha256: String? = null,
    val targetPath: String = "",
    val errorReason: String? = null,
    val resumedFromBytes: Long = 0L,
    val didResetFromServer: Boolean = false,
    val oemGuidance: String? = null
)

@Keep
data class ModelDownloadScheduleResult(
    val transport: ModelDownloadTransport,
    val scheduled: Boolean,
    val oemRestricted: Boolean = false,
    val userGuidance: String? = null
)

/**
 * Per-target-file mutex registry ensuring concurrent JobService and in-dialog downloads
 * never clobber the same `.part` sidecar simultaneously.
 */
internal object ModelDownloadLocks {
    private val locks = ConcurrentHashMap<String, Mutex>()

    fun lockFor(targetFile: File): Mutex =
        locks.computeIfAbsent(targetFile.absolutePath) { Mutex() }
}

/**
 * Pure JVM-testable routing and storage pre-flight policy for [ResumableModelDownloader].
 */
@Keep
object DownloadRoutingPolicy {
    /** Mandatory 64 MiB free-space cushion above model size to prevent partial-write ENOSPC. */
    const val SAFETY_MARGIN_BYTES: Long = 64L * 1024L * 1024L

    /** API 34 (Android 14 / Upside Down Cake) unlocks UIDT jobs. */
    const val UIDT_MIN_SDK: Int = 34

    /** API 31 (Android 12 / Snow Cone) unlocks `JobInfo.Builder.setExpedited(true)`. */
    const val EXPEDITED_JOB_MIN_SDK: Int = 31

    fun selectTransport(sdkInt: Int): ModelDownloadTransport =
        if (sdkInt >= UIDT_MIN_SDK) {
            ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER
        } else {
            ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK
        }

    fun transportDisplayLabel(transport: ModelDownloadTransport): String = when (transport) {
        ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER ->
            "Android 14+ User-Initiated Data Transfer"
        ModelDownloadTransport.EXPEDITED_FOREGROUND_FALLBACK ->
            "Expedited background fallback (API 33 and below)"
    }

    /**
     * Resolves the HTTP `If-Range` validator preferring a strong/weak ETag and falling back
     * to `Last-Modified` when the server omits `ETag`.
     */
    fun resolveIfRangeValidator(etag: String?, lastModified: String?): String? {
        val cleanEtag = etag?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanEtag != null) return cleanEtag
        return lastModified?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * Returns clear user guidance when background execution is restricted by the OEM/OS or
     * when expedited scheduling fails on API 33 and below (or API 34+ UIDT).
     */
    fun oemRestrictionGuidance(
        sdkInt: Int,
        isBackgroundRestricted: Boolean,
        scheduleSucceeded: Boolean
    ): String? {
        if (!isBackgroundRestricted && scheduleSucceeded) return null
        return if (sdkInt < UIDT_MIN_SDK) {
            "Your device restricts background downloads. Set Battery usage to Unrestricted in App settings, or keep this dialog open while the model finishes downloading."
        } else if (isBackgroundRestricted) {
            "Background activity is restricted in Battery settings. Allow Unrestricted usage so Android 14+ User-Initiated Data Transfer can continue after you leave the app."
        } else {
            "Could not schedule background transfer with the system. Keep this screen open until the download completes; partial progress is saved automatically."
        }
    }

    /** Formats a consistent actionable paused message preserving exact byte progress. */
    fun formatPartialProgressMessage(bytesDownloaded: Long): String {
        val formatted = LocalAiModelStorage.formatBytes(bytesDownloaded.coerceAtLeast(0L))
        return "Paused at $formatted. Your partial progress is saved."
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

    /**
     * Queries [StatFs.getAvailableBytes] for [directory]; when `StatFs` throws or returns a
     * non-positive stub value (for example under Robolectric), falls back to [File.getUsableSpace].
     */
    fun queryAvailableBytes(directory: File): Long = runCatching {
        val probe = if (directory.exists()) directory else (directory.parentFile ?: directory)
        val statBytes = runCatching { StatFs(probe.absolutePath).availableBytes }.getOrDefault(-1L)
        if (statBytes > 0L) {
            statBytes
        } else {
            val fileUsable = probe.usableSpace
            if (fileUsable > 0L) fileUsable else statBytes
        }
    }.getOrDefault(-1L)
}

/**
 * v3.6.10 G3: Pure JVM-testable progress emission throttle preventing hundreds of Compose
 * state writes per second during fast Wi-Fi bursts.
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

/**
 * v3.6.8 G1 / v3.6.14 G2: Transactional resumable downloader for local Sensei AI models.
 *
 * Guarantees:
 * 1. Explicit state machine: IDLE -> QUEUED -> PREFLIGHT -> DOWNLOADING -> VERIFYING -> PROMOTING -> READY (or PAUSED/FAILED).
 * 2. Pre-flight `StatFs` check requires remaining bytes + 64 MiB safety margin before opening network.
 * 3. Never streams directly to [targetFile]; writes only to `.part` sidecar + atomic `.part.meta`.
 * 4. Sends `Range: bytes=<offset>-` and `If-Range: <etag|lastModified>` to survive Wi-Fi -> cellular handoffs.
 * 5. Truncates `.part` to exact validated meta offset before appending if a crash left extra trailing bytes.
 * 6. Resets cleanly on HTTP 200 when server ignores `Range` or `If-Range` fails (ETag/Last-Modified changed).
 * 7. Runs streaming SHA-256 verification on [Dispatchers.IO] before promotion; deletes `.part` on mismatch.
 * 8. Promotes via `Files.move(part, target, ATOMIC_MOVE, REPLACE_EXISTING)` (falling back to
 *    `REPLACE_EXISTING` only on filesystems throwing [AtomicMoveNotSupportedException]).
 * 9. Throttles progress state emissions (>= 200ms or >= 1% delta) so Compose UI is never flooded.
 * 10. Rejects inference start before SHA-256 verification and atomic promotion succeed.
 */
@Keep
class ResumableModelDownloader(
    private val modelsDirectory: File,
    private val spec: LocalModelSpec,
    private val minValidBytes: Long = LocalAiModelStorage.DEFAULT_MIN_VALID_BYTES,
    private val safetyMarginBytes: Long = DownloadRoutingPolicy.SAFETY_MARGIN_BYTES,
    private val availableBytesProvider: (File) -> Long = DownloadRoutingPolicy::queryAvailableBytes,
    private val sdkIntProvider: () -> Int = { Build.VERSION.SDK_INT },
    private val progressThrottle: DownloadProgressThrottle = DownloadProgressThrottle(),
    private val oemGuidanceProvider: () -> String? = { null }
) {
    val targetFile: File = LocalAiModelStorage.modelFileInDir(modelsDirectory, spec)
    val partFile: File = LocalAiModelStorage.partialFile(targetFile)

    private val _snapshot = MutableStateFlow(
        ModelDownloadSnapshot(
            transport = DownloadRoutingPolicy.selectTransport(sdkIntProvider()),
            targetPath = targetFile.absolutePath,
            oemGuidance = oemGuidanceProvider()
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
        onStateChanged: ((ModelDownloadSnapshot) -> Unit)? = null,
        onProgress: ((downloaded: Long, total: Long) -> Unit)? = null
    ): SenseiModelStatus = withContext(Dispatchers.IO) {
        ModelDownloadLocks.lockFor(targetFile).withLock {
            runDownloadLocked(
                downloadUrl = downloadUrl,
                expectedSha256 = expectedSha256,
                onStateChanged = onStateChanged,
                onProgress = onProgress
            )
        }
    }

    private fun emitSnapshot(
        snapshot: ModelDownloadSnapshot,
        onStateChanged: ((ModelDownloadSnapshot) -> Unit)?
    ) {
        _snapshot.value = snapshot
        onStateChanged?.invoke(snapshot)
    }

    private fun runDownloadLocked(
        downloadUrl: String?,
        expectedSha256: String?,
        onStateChanged: ((ModelDownloadSnapshot) -> Unit)?,
        onProgress: ((downloaded: Long, total: Long) -> Unit)?
    ): SenseiModelStatus {
        val transport = DownloadRoutingPolicy.selectTransport(sdkIntProvider())
        val oemGuidance = oemGuidanceProvider()
        val trimmedUrl = downloadUrl?.trim().orEmpty()
        if (trimmedUrl.isEmpty() || (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://"))) {
            return fail(
                transport = transport,
                reason = "No model download URL configured. Add a local weight pack URL or import manually.",
                oemGuidance = oemGuidance,
                onStateChanged = onStateChanged
            )
        }

        modelsDirectory.mkdirs()
        val savedMeta = LocalAiModelStorage.readPartialMeta(targetFile)?.takeIf { it.url == trimmedUrl }
        val savedEtag = savedMeta?.etag
        val savedLastModified = savedMeta?.lastModified
        val resolvedExpectedSha = expectedSha256?.trim()?.takeIf { it.isNotEmpty() }
            ?: savedMeta?.expectedSha256
        val resumeOffset = LocalAiModelStorage.readValidatedResumeOffset(targetFile, trimmedUrl)
        if (resumeOffset == 0L && partFile.exists()) {
            LocalAiModelStorage.clearPartialArtifacts(targetFile)
        }

        // Phase 0: QUEUED — explicit queued transition before pre-flight storage probe.
        emitSnapshot(
            ModelDownloadSnapshot(
                phase = ModelDownloadPhase.QUEUED,
                transport = transport,
                bytesDownloaded = resumeOffset,
                totalBytes = spec.diskSizeBytes,
                etag = savedEtag,
                lastModified = savedLastModified,
                targetPath = targetFile.absolutePath,
                resumedFromBytes = resumeOffset,
                oemGuidance = oemGuidance
            ),
            onStateChanged
        )

        // Phase 1: PREFLIGHT — verify StatFs available bytes + 64 MiB safety margin.
        emitSnapshot(
            ModelDownloadSnapshot(
                phase = ModelDownloadPhase.PREFLIGHT,
                transport = transport,
                bytesDownloaded = resumeOffset,
                totalBytes = spec.diskSizeBytes,
                etag = savedEtag,
                lastModified = savedLastModified,
                targetPath = targetFile.absolutePath,
                resumedFromBytes = resumeOffset,
                oemGuidance = oemGuidance
            ),
            onStateChanged
        )
        val availableBytes = availableBytesProvider(modelsDirectory)
        val requiredBytes = DownloadRoutingPolicy.requiredBytesWithMargin(
            modelBytes = spec.diskSizeBytes,
            alreadyDownloadedBytes = resumeOffset,
            safetyMarginBytes = safetyMarginBytes
        )
        if (availableBytes >= 0L && availableBytes < requiredBytes) {
            return fail(
                transport = transport,
                bytesDownloaded = resumeOffset,
                totalBytes = spec.diskSizeBytes,
                etag = savedEtag,
                lastModified = savedLastModified,
                reason = "Not enough storage: need ${LocalAiModelStorage.formatBytes(requiredBytes)} free " +
                    "(incl. ${LocalAiModelStorage.formatBytes(safetyMarginBytes)} safety margin), " +
                    "have ${LocalAiModelStorage.formatBytes(availableBytes)}.",
                oemGuidance = oemGuidance,
                onStateChanged = onStateChanged
            )
        }

        // Phase 2: DOWNLOADING — HTTP Range + If-Range (ETag/Last-Modified) to `.part` only.
        emitSnapshot(
            ModelDownloadSnapshot(
                phase = ModelDownloadPhase.DOWNLOADING,
                transport = transport,
                bytesDownloaded = resumeOffset,
                totalBytes = spec.diskSizeBytes,
                etag = savedEtag,
                lastModified = savedLastModified,
                targetPath = targetFile.absolutePath,
                resumedFromBytes = resumeOffset,
                oemGuidance = oemGuidance
            ),
            onStateChanged
        )
        onProgress?.invoke(resumeOffset, spec.diskSizeBytes)

        var conn: HttpURLConnection? = null
        var activeEtag: String? = savedEtag
        var activeLastModified: String? = savedLastModified
        var didResetFromServer = false
        var activeTotalBytes = spec.diskSizeBytes
        try {
            val ifRangeValidator = DownloadRoutingPolicy.resolveIfRangeValidator(savedEtag, savedLastModified)
            // Follow cross-host redirects explicitly (e.g. huggingface.co -> cdn-lfs.hf.co) so
            // Range and If-Range headers are preserved on every hop.
            var hopUrl = trimmedUrl
            var hopCount = 0
            var code: Int
            while (true) {
                val hopConn = (URL(hopUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    if (resumeOffset > 0L) {
                        setRequestProperty("Range", "bytes=$resumeOffset-")
                        if (!ifRangeValidator.isNullOrBlank()) {
                            setRequestProperty("If-Range", ifRangeValidator)
                        }
                    }
                }
                val hopCode = hopConn.responseCode
                if (hopCode == 301 || hopCode == 302 || hopCode == 303 || hopCode == 307 || hopCode == 308) {
                    val location = hopConn.getHeaderField("Location")?.trim()
                    hopConn.disconnect()
                    if (location.isNullOrEmpty() || ++hopCount > 6) {
                        return fail(
                            transport = transport,
                            bytesDownloaded = if (partFile.exists()) partFile.length() else 0L,
                            totalBytes = spec.diskSizeBytes,
                            etag = activeEtag,
                            lastModified = activeLastModified,
                            reason = "Redirect failed while downloading ${spec.displayName}.",
                            oemGuidance = oemGuidance,
                            onStateChanged = onStateChanged
                        )
                    }
                    hopUrl = URL(URL(hopUrl), location).toString()
                    continue
                }
                conn = hopConn
                code = hopCode
                break
            }
            val responseEtag = conn.getHeaderField("ETag")?.trim()?.takeIf { it.isNotEmpty() }
            val responseLastModified = conn.getHeaderField("Last-Modified")?.trim()?.takeIf { it.isNotEmpty() }
            val isPartial = code == HttpURLConnection.HTTP_PARTIAL && resumeOffset > 0L

            if (code == 416 && resumeOffset > 0L) {
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                return fail(
                    transport = transport,
                    reason = "Server rejected resume offset (HTTP 416). Partial file reset; retry download.",
                    oemGuidance = oemGuidance,
                    onStateChanged = onStateChanged
                )
            }
            if (code !in 200..299) {
                if (code in 400..499 && code != 408 && code != 429) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                }
                val preservedBytes = if (partFile.exists()) partFile.length() else 0L
                return fail(
                    transport = transport,
                    bytesDownloaded = preservedBytes,
                    totalBytes = spec.diskSizeBytes,
                    etag = activeEtag,
                    lastModified = activeLastModified,
                    reason = "Server returned HTTP $code while downloading ${spec.displayName}.",
                    oemGuidance = oemGuidance,
                    onStateChanged = onStateChanged
                )
            }

            val appendMode: Boolean
            val startOffset: Long
            val totalBytes: Long
            if (isPartial) {
                if (!savedEtag.isNullOrBlank() && !responseEtag.isNullOrBlank() && savedEtag != responseEtag) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                    return fail(
                        transport = transport,
                        reason = "Server artifact changed (ETag mismatch). Partial file reset; retry download.",
                        oemGuidance = oemGuidance,
                        onStateChanged = onStateChanged
                    )
                }
                if (savedEtag.isNullOrBlank() &&
                    !savedLastModified.isNullOrBlank() &&
                    !responseLastModified.isNullOrBlank() &&
                    savedLastModified != responseLastModified
                ) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                    return fail(
                        transport = transport,
                        reason = "Server artifact changed (Last-Modified mismatch). Partial file reset; retry download.",
                        oemGuidance = oemGuidance,
                        onStateChanged = onStateChanged
                    )
                }
                val contentRange = LocalAiModelStorage.parseContentRangeHeader(conn.getHeaderField("Content-Range"))
                if (contentRange != null && contentRange.first != resumeOffset) {
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                    return fail(
                        transport = transport,
                        reason = "Resume offset mismatch from server (${contentRange.first} != $resumeOffset). Partial file reset.",
                        oemGuidance = oemGuidance,
                        onStateChanged = onStateChanged
                    )
                }
                // Guard against a crash between writing bytes and flushing `.part.meta`.
                if (partFile.exists() && partFile.length() > resumeOffset) {
                    RandomAccessFile(partFile, "rw").use { it.setLength(resumeOffset) }
                }
                appendMode = true
                startOffset = resumeOffset
                activeEtag = responseEtag ?: savedEtag
                activeLastModified = responseLastModified ?: savedLastModified
                val contentLen = conn.contentLengthLong.takeIf { it > 0L }
                totalBytes = contentRange?.second
                    ?: contentLen?.let { resumeOffset + it }
                    ?: spec.diskSizeBytes
            } else {
                appendMode = false
                startOffset = 0L
                activeEtag = responseEtag
                activeLastModified = responseLastModified
                totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: spec.diskSizeBytes
                if (resumeOffset > 0L) {
                    didResetFromServer = true
                    LocalAiModelStorage.clearPartialArtifacts(targetFile)
                }
            }
            activeTotalBytes = totalBytes

            var downloaded = startOffset
            var lastMetaFlushBytes = downloaded
            val buffer = ByteArray(16 * 1024)
            progressThrottle.reset()

            LocalAiModelStorage.writePartialMeta(
                modelFile = targetFile,
                url = trimmedUrl,
                offsetBytes = downloaded,
                expectedSha256 = resolvedExpectedSha,
                etag = activeEtag,
                lastModified = activeLastModified
            )
            if (didResetFromServer) {
                emitSnapshot(
                    ModelDownloadSnapshot(
                        phase = ModelDownloadPhase.DOWNLOADING,
                        transport = transport,
                        bytesDownloaded = 0L,
                        totalBytes = totalBytes,
                        etag = activeEtag,
                        lastModified = activeLastModified,
                        targetPath = targetFile.absolutePath,
                        resumedFromBytes = 0L,
                        didResetFromServer = true,
                        oemGuidance = oemGuidance
                    ),
                    onStateChanged
                )
                onProgress?.invoke(0L, totalBytes)
            }

            conn.inputStream.use { input ->
                FileOutputStream(partFile, appendMode).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastMetaFlushBytes >= 256 * 1024L) {
                            output.flush()
                            runCatching { output.fd.sync() }
                            LocalAiModelStorage.writePartialMeta(
                                modelFile = targetFile,
                                url = trimmedUrl,
                                offsetBytes = downloaded,
                                expectedSha256 = resolvedExpectedSha,
                                etag = activeEtag,
                                lastModified = activeLastModified
                            )
                            lastMetaFlushBytes = downloaded
                        }
                        if (progressThrottle.shouldEmit(downloaded, totalBytes)) {
                            emitSnapshot(
                                ModelDownloadSnapshot(
                                    phase = ModelDownloadPhase.DOWNLOADING,
                                    transport = transport,
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalBytes,
                                    etag = activeEtag,
                                    lastModified = activeLastModified,
                                    targetPath = targetFile.absolutePath,
                                    resumedFromBytes = if (didResetFromServer) 0L else resumeOffset,
                                    didResetFromServer = didResetFromServer,
                                    oemGuidance = oemGuidance
                                ),
                                onStateChanged
                            )
                            onProgress?.invoke(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }
            LocalAiModelStorage.writePartialMeta(
                modelFile = targetFile,
                url = trimmedUrl,
                offsetBytes = downloaded,
                expectedSha256 = resolvedExpectedSha,
                etag = activeEtag,
                lastModified = activeLastModified
            )

            if (downloaded < minValidBytes) {
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                return fail(
                    transport = transport,
                    totalBytes = totalBytes,
                    reason = "Downloaded file is too small (${LocalAiModelStorage.formatBytes(downloaded)}).",
                    didResetFromServer = didResetFromServer,
                    oemGuidance = oemGuidance,
                    onStateChanged = onStateChanged
                )
            }

            // Phase 3: VERIFYING — streaming SHA-256 verification on Dispatchers.IO before promotion.
            emitSnapshot(
                ModelDownloadSnapshot(
                    phase = ModelDownloadPhase.VERIFYING,
                    transport = transport,
                    bytesDownloaded = downloaded,
                    totalBytes = totalBytes,
                    etag = activeEtag,
                    lastModified = activeLastModified,
                    targetPath = targetFile.absolutePath,
                    resumedFromBytes = if (didResetFromServer) 0L else resumeOffset,
                    didResetFromServer = didResetFromServer,
                    oemGuidance = oemGuidance
                ),
                onStateChanged
            )
            val actualSha = LocalAiModelStorage.computeSha256Hex(partFile)
            if (resolvedExpectedSha != null && !actualSha.equals(resolvedExpectedSha, ignoreCase = true)) {
                LocalAiModelStorage.clearPartialArtifacts(targetFile)
                return fail(
                    transport = transport,
                    totalBytes = totalBytes,
                    reason = "Checksum mismatch after download. Corrupted partial file was deleted for safety.",
                    didResetFromServer = didResetFromServer,
                    oemGuidance = oemGuidance,
                    onStateChanged = onStateChanged
                )
            }

            // Phase 4: PROMOTING — atomic move from `.part` to final inference path.
            emitSnapshot(
                ModelDownloadSnapshot(
                    phase = ModelDownloadPhase.PROMOTING,
                    transport = transport,
                    bytesDownloaded = downloaded,
                    totalBytes = totalBytes,
                    etag = activeEtag,
                    lastModified = activeLastModified,
                    sha256 = actualSha,
                    targetPath = targetFile.absolutePath,
                    resumedFromBytes = if (didResetFromServer) 0L else resumeOffset,
                    didResetFromServer = didResetFromServer,
                    oemGuidance = oemGuidance
                ),
                onStateChanged
            )
            promoteAtomically(partFile, targetFile)
            LocalAiModelStorage.partialMetaFile(targetFile).delete()
            LocalAiModelStorage.writeVerifiedMarker(targetFile, actualSha)

            // Phase 5: READY — only now is inference allowed.
            val finalSize = targetFile.length()
            emitSnapshot(
                ModelDownloadSnapshot(
                    phase = ModelDownloadPhase.READY,
                    transport = transport,
                    bytesDownloaded = finalSize,
                    totalBytes = finalSize,
                    etag = activeEtag,
                    lastModified = activeLastModified,
                    sha256 = actualSha,
                    targetPath = targetFile.absolutePath,
                    resumedFromBytes = if (didResetFromServer) 0L else resumeOffset,
                    didResetFromServer = didResetFromServer,
                    oemGuidance = oemGuidance
                ),
                onStateChanged
            )
            return SenseiModelStatus.Ready(
                spec = spec,
                targetPath = targetFile.absolutePath,
                fileSizeBytes = finalSize,
                verifiedSha256 = true
            )
        } catch (ce: CancellationException) {
            val savedBytes = if (partFile.exists()) partFile.length() else 0L
            if (savedBytes > 0L) {
                LocalAiModelStorage.writePartialMeta(
                    modelFile = targetFile,
                    url = trimmedUrl,
                    offsetBytes = savedBytes,
                    expectedSha256 = resolvedExpectedSha,
                    etag = activeEtag,
                    lastModified = activeLastModified
                )
            }
            emitSnapshot(
                ModelDownloadSnapshot(
                    phase = ModelDownloadPhase.PAUSED,
                    transport = transport,
                    bytesDownloaded = savedBytes,
                    totalBytes = activeTotalBytes,
                    etag = activeEtag,
                    lastModified = activeLastModified,
                    targetPath = targetFile.absolutePath,
                    resumedFromBytes = if (didResetFromServer) 0L else resumeOffset,
                    didResetFromServer = didResetFromServer,
                    oemGuidance = oemGuidance
                ),
                onStateChanged
            )
            throw ce
        } catch (ex: Exception) {
            val savedBytes = if (partFile.exists()) partFile.length() else 0L
            if (savedBytes > 0L) {
                LocalAiModelStorage.writePartialMeta(
                    modelFile = targetFile,
                    url = trimmedUrl,
                    offsetBytes = savedBytes,
                    expectedSha256 = resolvedExpectedSha,
                    etag = activeEtag,
                    lastModified = activeLastModified
                )
            }
            return fail(
                transport = transport,
                bytesDownloaded = savedBytes,
                totalBytes = activeTotalBytes,
                etag = activeEtag,
                lastModified = activeLastModified,
                reason = ex.message?.take(120) ?: "Network error during model download.",
                didResetFromServer = didResetFromServer,
                oemGuidance = oemGuidance,
                onStateChanged = onStateChanged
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
        etag: String? = null,
        lastModified: String? = null,
        didResetFromServer: Boolean = false,
        oemGuidance: String? = null,
        onStateChanged: ((ModelDownloadSnapshot) -> Unit)? = null
    ): SenseiModelStatus.DownloadFailed {
        emitSnapshot(
            ModelDownloadSnapshot(
                phase = ModelDownloadPhase.FAILED,
                transport = transport,
                bytesDownloaded = bytesDownloaded,
                totalBytes = totalBytes,
                etag = etag,
                lastModified = lastModified,
                targetPath = targetFile.absolutePath,
                errorReason = reason,
                didResetFromServer = didResetFromServer,
                oemGuidance = oemGuidance
            ),
            onStateChanged
        )
        return SenseiModelStatus.DownloadFailed(
            spec = spec,
            targetPath = targetFile.absolutePath,
            reason = reason,
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes,
            oemRestrictedGuidance = oemGuidance
        )
    }

    companion object {
        const val JOB_ID_MODEL_DOWNLOAD: Int = 36801
        const val NOTIFICATION_ID_MODEL_DOWNLOAD: Int = 36802
        const val NOTIFICATION_CHANNEL_ID: String = "sensei_model_downloads"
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

        /** Checks Android 9+ background restriction flag and returns OEM guidance when restricted. */
        fun checkBackgroundRestrictionGuidance(context: Context): String? {
            val restricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    am?.isBackgroundRestricted == true
                }.getOrDefault(false)
            } else {
                false
            }
            return DownloadRoutingPolicy.oemRestrictionGuidance(
                sdkInt = Build.VERSION.SDK_INT,
                isBackgroundRestricted = restricted,
                scheduleSucceeded = true
            )
        }

        /** Opens standard app details settings so the user can allow unrestricted background activity. */
        fun openBatterySettings(context: Context) {
            runCatching {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }

        /**
         * Schedules a model download using UIDT (`JobScheduler.setUserInitiated(true)`) on API 34+
         * and expedited/standard `JobScheduler` fallback on API <= 33. Returns full result
         * including OEM background-restriction guidance.
         */
        fun scheduleWithResult(
            context: Context,
            spec: LocalModelSpec,
            downloadUrl: String,
            expectedSha256: String? = null
        ): ModelDownloadScheduleResult {
            val transport = DownloadRoutingPolicy.selectTransport(Build.VERSION.SDK_INT)
            val isBackgroundRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    am?.isBackgroundRestricted == true
                }.getOrDefault(false)
            } else {
                false
            }
            val scheduled = runCatching {
                when {
                    transport == ModelDownloadTransport.USER_INITIATED_DATA_TRANSFER && Build.VERSION.SDK_INT >= 34 ->
                        scheduleUidtJob(context, spec, downloadUrl, expectedSha256)
                    Build.VERSION.SDK_INT >= DownloadRoutingPolicy.EXPEDITED_JOB_MIN_SDK ->
                        scheduleExpeditedFallbackJob(context, spec, downloadUrl, expectedSha256)
                    else ->
                        scheduleLegacyFallbackJob(context, spec, downloadUrl, expectedSha256)
                }
            }.getOrDefault(false)
            val guidance = DownloadRoutingPolicy.oemRestrictionGuidance(
                sdkInt = Build.VERSION.SDK_INT,
                isBackgroundRestricted = isBackgroundRestricted,
                scheduleSucceeded = scheduled
            )
            return ModelDownloadScheduleResult(
                transport = transport,
                scheduled = scheduled,
                oemRestricted = isBackgroundRestricted || !scheduled,
                userGuidance = guidance
            )
        }

        /** Backward-compatible helper returning the selected [ModelDownloadTransport]. */
        fun schedule(
            context: Context,
            spec: LocalModelSpec,
            downloadUrl: String,
            expectedSha256: String? = null
        ): ModelDownloadTransport = scheduleWithResult(context, spec, downloadUrl, expectedSha256).transport

        private fun buildExtras(spec: LocalModelSpec, downloadUrl: String, expectedSha256: String?): PersistableBundle =
            PersistableBundle().apply {
                putString(EXTRA_MODEL_ID, spec.id)
                putString(EXTRA_DOWNLOAD_URL, downloadUrl)
                if (!expectedSha256.isNullOrBlank()) putString(EXTRA_EXPECTED_SHA256, expectedSha256)
            }

        private fun scheduleLegacyFallbackJob(
            context: Context,
            spec: LocalModelSpec,
            downloadUrl: String,
            expectedSha256: String?
        ): Boolean {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return false
            val jobInfo = JobInfo.Builder(
                JOB_ID_MODEL_DOWNLOAD,
                ComponentName(context, ModelDownloadJobService::class.java)
            )
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setExtras(buildExtras(spec, downloadUrl, expectedSha256))
                .build()
            return scheduler.schedule(jobInfo) == JobScheduler.RESULT_SUCCESS
        }

        @RequiresApi(31)
        private fun scheduleExpeditedFallbackJob(
            context: Context,
            spec: LocalModelSpec,
            downloadUrl: String,
            expectedSha256: String?
        ): Boolean {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return false
            val jobInfo = JobInfo.Builder(
                JOB_ID_MODEL_DOWNLOAD,
                ComponentName(context, ModelDownloadJobService::class.java)
            )
                .setExpedited(true)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setExtras(buildExtras(spec, downloadUrl, expectedSha256))
                .build()
            return scheduler.schedule(jobInfo) == JobScheduler.RESULT_SUCCESS
        }

        @RequiresApi(34)
        private fun scheduleUidtJob(
            context: Context,
            spec: LocalModelSpec,
            downloadUrl: String,
            expectedSha256: String?
        ): Boolean {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return false
            val networkRequest = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val jobInfo = JobInfo.Builder(
                JOB_ID_MODEL_DOWNLOAD,
                ComponentName(context, ModelDownloadJobService::class.java)
            )
                .setUserInitiated(true)
                .setRequiredNetwork(networkRequest)
                .setEstimatedNetworkBytes(spec.diskSizeBytes, JobInfo.NETWORK_BYTES_UNKNOWN.toLong())
                .setExtras(buildExtras(spec, downloadUrl, expectedSha256))
                .build()
            return scheduler.schedule(jobInfo) == JobScheduler.RESULT_SUCCESS
        }
    }
}

/**
 * v3.6.8 G1 / v3.6.14 G2: System JobService backing [ResumableModelDownloader] across
 * Wi-Fi -> cellular handoffs. Posts the mandatory ongoing notification for API 34+ UIDT jobs
 * and cancels the in-flight coroutine cleanly in [onStopJob] so `.part` flushes before reschedule.
 */
@Keep
class ModelDownloadJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (params == null) return false
        val url = params.extras.getString(ResumableModelDownloader.EXTRA_DOWNLOAD_URL)
        val sha = params.extras.getString(ResumableModelDownloader.EXTRA_EXPECTED_SHA256)
        val modelId = params.extras.getString(ResumableModelDownloader.EXTRA_MODEL_ID)
        val spec = LocalAiModelCatalog.ALL_TIERS.firstOrNull { it.id == modelId }
            ?: LocalAiModelCatalog.GEMMA_3_1B

        ensureNotificationChannel()
        if (Build.VERSION.SDK_INT >= 34) {
            runCatching {
                setNotification(
                    params,
                    ResumableModelDownloader.NOTIFICATION_ID_MODEL_DOWNLOAD,
                    buildProgressNotification(spec.displayName, 0, 100, "Preparing download…"),
                    JobService.JOB_END_NOTIFICATION_POLICY_REMOVE
                )
            }
        }

        val modelsDir = LocalAiModelStorage.modelsDir(applicationContext)
        val downloader = ResumableModelDownloader(
            modelsDirectory = modelsDir,
            spec = spec,
            oemGuidanceProvider = { ResumableModelDownloader.checkBackgroundRestrictionGuidance(applicationContext) }
        )
        activeJob?.cancel()
        activeJob = serviceScope.launch {
            val result = runCatching {
                downloader.download(
                    downloadUrl = url,
                    expectedSha256 = sha,
                    onStateChanged = { snap ->
                        if (Build.VERSION.SDK_INT >= 34 && snap.phase == ModelDownloadPhase.VERIFYING) {
                            runCatching {
                                setNotification(
                                    params,
                                    ResumableModelDownloader.NOTIFICATION_ID_MODEL_DOWNLOAD,
                                    buildProgressNotification(spec.displayName, 100, 100, "Verifying SHA-256…"),
                                    JobService.JOB_END_NOTIFICATION_POLICY_REMOVE
                                )
                            }
                        }
                    },
                    onProgress = { downloaded, total ->
                        if (Build.VERSION.SDK_INT >= 34) {
                            val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                            runCatching {
                                setNotification(
                                    params,
                                    ResumableModelDownloader.NOTIFICATION_ID_MODEL_DOWNLOAD,
                                    buildProgressNotification(
                                        spec.displayName,
                                        pct,
                                        100,
                                        "${LocalAiModelStorage.formatBytes(downloaded)} / ${LocalAiModelStorage.formatBytes(total)}"
                                    ),
                                    JobService.JOB_END_NOTIFICATION_POLICY_REMOVE
                                )
                            }
                        }
                    }
                )
            }.getOrNull()
            val needsReschedule = result is SenseiModelStatus.DownloadFailed &&
                downloader.partFile.exists() &&
                downloader.partFile.length() > 0L
            jobFinished(params, needsReschedule)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = null
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        activeJob?.cancel()
        serviceScope.cancel()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = nm.getNotificationChannel(ResumableModelDownloader.NOTIFICATION_CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            ResumableModelDownloader.NOTIFICATION_CHANNEL_ID,
            "AI Model Downloads",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Resumable offline Sensei AI model download progress"
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildProgressNotification(
        modelName: String,
        progress: Int,
        max: Int,
        text: String
    ): Notification = Notification.Builder(this, ResumableModelDownloader.NOTIFICATION_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_icon)
        .setContentTitle("Downloading $modelName")
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setProgress(max, progress, false)
        .build()
}
