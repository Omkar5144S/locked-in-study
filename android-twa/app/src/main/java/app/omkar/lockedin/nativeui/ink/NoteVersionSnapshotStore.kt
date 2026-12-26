package app.omkar.lockedin.nativeui.ink

import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Metadata + serialized JSON for a single per-page version snapshot.
 */
data class PageSnapshot(
    val timestampMs: Long,
    val pageJson: String,
    val previewText: String
)

/**
 * v3.4.1.4 G3: Additive per-page version snapshot store under `filesDir/note_versions/<pageId>/<timestamp>.json`.
 * Keeps the last [MAX_SNAPSHOTS] snapshots per page (drops oldest) and skips duplicate content hashes.
 * Uses atomic `.tmp` -> rename writes so existing notes and snapshots can never be torn.
 */
object NoteVersionSnapshotStore {
    const val DIR_NAME = "note_versions"
    const val MAX_SNAPSHOTS = 5
    const val SNAPSHOT_SCHEMA_VERSION = OiiXBinding.SNAPSHOT_SCHEMA_VERSION

    private val lastSnapshotContentHash = ConcurrentHashMap<String, Int>()

    private fun safeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "page" }.take(80)

    private fun pageDir(filesDir: File, pageId: String): File =
        File(File(filesDir, DIR_NAME), safeId(pageId))

    fun snapshot(
        filesDir: File,
        pageId: String,
        pageJson: String,
        timestampMs: Long = System.currentTimeMillis(),
        force: Boolean = false
    ): File? {
        if (pageId.isBlank() || pageJson.isBlank()) return null
        val contentHash = pageJson.hashCode()
        if (!force && lastSnapshotContentHash[pageId] == contentHash) return null

        val dir = pageDir(filesDir, pageId).apply { if (!exists()) mkdirs() }
        var targetName = "${timestampMs}.json"
        var target = File(dir, targetName)
        var seq = 1
        while (target.exists()) {
            targetName = "${timestampMs}_${seq}.json"
            target = File(dir, targetName)
            seq++
        }
        val tmp = File(dir, "$targetName.tmp")
        return runCatching {
            tmp.writeText(pageJson)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            lastSnapshotContentHash[pageId] = contentHash
            pruneOldest(dir)
            target
        }.onFailure {
            tmp.delete()
        }.getOrNull()
    }

    private fun pruneOldest(dir: File) {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedByDescending { parseTimestamp(it.name) }
            ?: return
        if (files.size > MAX_SNAPSHOTS) {
            files.drop(MAX_SNAPSHOTS).forEach { it.delete() }
        }
    }

    private fun parseTimestamp(fileName: String): Long {
        val base = fileName.removeSuffix(".json").substringBefore("_")
        return base.toLongOrNull() ?: 0L
    }

    fun getSnapshots(filesDir: File, pageId: String): List<PageSnapshot> {
        val dir = pageDir(filesDir, pageId)
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: return emptyList()
        return files
            .sortedByDescending { it.name }
            .mapNotNull { file ->
                val json = runCatching { file.readText() }.getOrNull() ?: return@mapNotNull null
                PageSnapshot(
                    timestampMs = parseTimestamp(file.name),
                    pageJson = json,
                    previewText = buildPreview(json)
                )
            }
    }

    fun restoreSnapshot(filesDir: File, pageId: String, timestampMs: Long): String? {
        val dir = pageDir(filesDir, pageId)
        val exact = File(dir, "${timestampMs}.json")
        if (exact.isFile) return runCatching { exact.readText() }.getOrNull()
        val match = dir.listFiles { f ->
            f.isFile && f.name.endsWith(".json") && parseTimestamp(f.name) == timestampMs
        }?.maxByOrNull { it.name } ?: return null
        return runCatching { match.readText() }.getOrNull()
    }

    private fun buildPreview(pageJson: String): String {
        val strokesCount = Regex("\"id\"").findAll(pageJson).count()
        val recognized = Regex("\"recognizedText\"\\s*:\\s*\"([^\"]{0,60})")
            .find(pageJson)?.groupValues?.getOrNull(1)?.trim()
        if (!recognized.isNullOrBlank()) return recognized
        val content = Regex("\"content\"\\s*:\\s*\"([^\"]{0,60})")
            .find(pageJson)?.groupValues?.getOrNull(1)?.trim()
        if (!content.isNullOrBlank()) return content
        return "$strokesCount item(s)"
    }

    /** Returns the snapshot schema version embedded in [pageJson] (defaults to 1 for legacy snapshots). */
    fun readSnapshotVersion(pageJson: String): Int =
        Regex("\"snapshotVersion\"\\s*:\\s*(\\d+)")
            .find(pageJson)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1

    internal fun clearCache() {
        lastSnapshotContentHash.clear()
    }
}
