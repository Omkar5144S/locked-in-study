package app.omkar.lockedin.nativeui.ai

import java.io.File
import java.security.MessageDigest

enum class AiArtifactFeature(val key: String) {
    ROADMAP("roadmap"),
    WHITEBOARD("whiteboard"),
    MIND_MAP("mindmap"),
    COPILOT("copilot")
}

data class CachedArtifactEntry(
    val key: String,
    val featureLabel: String,
    val preview: String,
    val cachedAtMs: Long
)

/**
 * File-backed, schema-versioned, size-capped cache for AI-generated study artifacts
 * (Roadmap, Socratic Whiteboard, Mind-Map). Pure JVM (no org.json or Android types).
 */
class AiArtifactCache(
    private val cacheDir: File,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
    private val ttlMs: Long = DEFAULT_TTL_MS
) {
    companion object {
        const val SCHEMA_VERSION = 1
        const val DEFAULT_MAX_BYTES = 2L * 1024L * 1024L // 2 MB
        const val DEFAULT_TTL_MS = 30L * 24L * 60L * 60L * 1000L // 30 days
        private const val HEADER_PREFIX = "LOCKEDIN_CACHE_V1"

        fun contentHash(raw: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(raw.trim().toByteArray(Charsets.UTF_8))
            return digest.take(12).joinToString("") { "%02x".format(it) }
        }

        fun buildCacheKey(contentId: String, feature: AiArtifactFeature): String {
            return "${feature.key}_${contentHash(contentId)}"
        }
    }

    private fun fileFor(contentId: String, feature: AiArtifactFeature): File {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        return File(cacheDir, "${buildCacheKey(contentId, feature)}.cache")
    }

    @Synchronized
    fun get(
        contentId: String,
        feature: AiArtifactFeature,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        val file = fileFor(contentId, feature)
        if (!file.exists() || !file.isFile) return null
        return try {
            val text = file.readText(Charsets.UTF_8)
            val nl = text.indexOf('\n')
            if (nl <= 0) return null
            val parts = text.substring(0, nl).split('|')
            if (parts.size < 4 || parts[0] != HEADER_PREFIX) {
                file.delete()
                return null
            }
            val schema = parts[1].toIntOrNull() ?: -1
            val createdAt = parts[2].toLongOrNull() ?: 0L
            if (schema != SCHEMA_VERSION) {
                file.delete()
                return null
            }
            if (ttlMs > 0L && nowMs - createdAt > ttlMs) {
                file.delete()
                return null
            }
            val payload = text.substring(nl + 1)
            if (payload.isBlank()) return null
            // Touch lastAccessMs for LRU eviction
            val updatedHeader = "$HEADER_PREFIX|$SCHEMA_VERSION|$createdAt|$nowMs"
            writeAtomic(file, "$updatedHeader\n$payload")
            payload
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun put(
        contentId: String,
        feature: AiArtifactFeature,
        payload: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (payload.isBlank()) return
        val file = fileFor(contentId, feature)
        val header = "$HEADER_PREFIX|$SCHEMA_VERSION|$nowMs|$nowMs"
        writeAtomic(file, "$header\n$payload")
        enforceSizeCap()
    }

    @Synchronized
    fun totalBytes(): Long {
        if (!cacheDir.exists()) return 0L
        return cacheDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".cache") }
            ?.sumOf { it.length() } ?: 0L
    }

    @Synchronized
    fun listCachedSummaries(limit: Int = 12, nowMs: Long = System.currentTimeMillis()): List<CachedArtifactEntry> {
        if (!cacheDir.exists()) return emptyList()
        return cacheDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".cache") }
            ?.mapNotNull { file ->
                try {
                    val text = file.readText(Charsets.UTF_8)
                    val nl = text.indexOf('\n')
                    if (nl <= 0) return@mapNotNull null
                    val parts = text.substring(0, nl).split('|')
                    if (parts.size < 4 || parts[0] != HEADER_PREFIX) return@mapNotNull null
                    val createdAt = parts[2].toLongOrNull() ?: 0L
                    if (ttlMs > 0L && nowMs - createdAt > ttlMs) return@mapNotNull null
                    val payload = text.substring(nl + 1).trim()
                    if (payload.isBlank()) return@mapNotNull null
                    val featureKey = file.name.substringBefore('_')
                    val label = when (featureKey) {
                        AiArtifactFeature.ROADMAP.key -> "Roadmap"
                        AiArtifactFeature.WHITEBOARD.key -> "Whiteboard"
                        AiArtifactFeature.MIND_MAP.key -> "Mind-Map"
                        // internal enum key kept for cache compat; user-facing = Sensei
                        AiArtifactFeature.COPILOT.key -> "Sensei"
                        else -> "Study Cache"
                    }
                    CachedArtifactEntry(
                        key = file.nameWithoutExtension,
                        featureLabel = label,
                        preview = payload.take(400),
                        cachedAtMs = createdAt
                    )
                } catch (_: Exception) {
                    null
                }
            }
            ?.sortedByDescending { it.cachedAtMs }
            ?.take(limit.coerceAtLeast(1))
            ?: emptyList()
    }

    @Synchronized
    fun clear() {
        if (!cacheDir.exists()) return
        cacheDir.listFiles()?.forEach { if (it.isFile) it.delete() }
    }

    private fun enforceSizeCap() {
        if (maxBytes <= 0L || !cacheDir.exists()) return
        val files = cacheDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".cache") }
            ?.toMutableList() ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return

        val withAccess = files.map { file ->
            val access = try {
                val firstLine = file.bufferedReader().use { it.readLine() } ?: ""
                firstLine.split('|').getOrNull(3)?.toLongOrNull() ?: file.lastModified()
            } catch (_: Exception) {
                file.lastModified()
            }
            file to access
        }.sortedBy { it.second }

        for ((file, _) in withAccess) {
            if (total <= maxBytes) break
            val len = file.length()
            if (file.delete()) {
                total -= len
            }
        }
    }

    private fun writeAtomic(target: File, content: String) {
        val parent = target.parentFile ?: return
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }
}
