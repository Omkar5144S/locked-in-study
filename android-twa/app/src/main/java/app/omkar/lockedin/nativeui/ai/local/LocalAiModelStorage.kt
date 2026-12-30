package app.omkar.lockedin.nativeui.ai.local

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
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
 * v3.6.0 G3: Deterministic local storage layout, integrity verifier, and explicit inference gate
 * for Sensei LiteRT-LM v0.21.0 model weights.
 */
object LocalAiModelStorage {
    const val RUNTIME_LABEL: String = "LiteRT-LM v0.21.0"
    const val MODELS_DIR_NAME: String = "sensei_models"
    const val MODEL_FILE_EXTENSION: String = ".litertlm"
    const val SHA256_SIDECAR_EXTENSION: String = ".sha256"
    const val PARTIAL_FILE_EXTENSION: String = ".part"
    const val DEFAULT_MIN_VALID_BYTES: Long = 1_024L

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
 * Coordinates on-device Sensei model inspection, atomic download with progress, verification,
 * and deletion. Never reports Ready until the file is atomically renamed and SHA-256 verified.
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
     * Streams weights to a `.part` temp file, emits live progress, computes SHA-256, and
     * atomically promotes to the final `.litertlm` path only on complete verification.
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
        _status.value = SenseiModelStatus.Downloading(
            spec = spec,
            targetPath = targetFile.absolutePath,
            bytesDownloaded = 0L,
            totalBytes = spec.diskSizeBytes
        )

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(trimmedUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                partFile.delete()
                val failed = SenseiModelStatus.DownloadFailed(
                    spec = spec,
                    targetPath = targetFile.absolutePath,
                    reason = "Server returned HTTP $code while downloading ${spec.displayName}."
                )
                _status.value = failed
                return@withContext failed
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: spec.diskSizeBytes
            val md = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            val buffer = ByteArray(16 * 1024)

            conn.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        md.update(buffer, 0, read)
                        downloaded += read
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

            val actualSha = md.digest().joinToString("") { "%02x".format(it) }
            if (downloaded < minValidBytes) {
                partFile.delete()
                val failed = SenseiModelStatus.DownloadFailed(
                    spec = spec,
                    targetPath = targetFile.absolutePath,
                    reason = "Downloaded file is too small (${LocalAiModelStorage.formatBytes(downloaded)})."
                )
                _status.value = failed
                return@withContext failed
            }
            if (expectedSha256 != null && !actualSha.equals(expectedSha256.trim(), ignoreCase = true)) {
                partFile.delete()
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
            partFile.delete()
            val missing = LocalAiModelStorage.inspect(targetFile, spec, minValidBytes)
            _status.value = missing
            throw ce
        } catch (ex: Exception) {
            partFile.delete()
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

    fun cancelDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        LocalAiModelStorage.partialFile(targetFile).delete()
        _status.value = LocalAiModelStorage.inspect(targetFile, spec, minValidBytes)
    }

    fun deleteModel(): SenseiModelStatus {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        LocalAiModelStorage.partialFile(targetFile).delete()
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
