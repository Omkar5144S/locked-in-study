package app.omkar.lockedin.nativeui.ui.rooms

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** R3 Step 2: one indexed page of recognized handwriting text. */
data class NoteSearchEntry(
    val deckId: String,
    val folderName: String,
    val deckTitle: String,
    val pageId: String,
    val pageIndex: Int,
    val text: String,
    val updatedAtMs: Long
)

/** R3 Step 2: a search result with original-text offsets and a compact snippet. */
data class NoteSearchHit(
    val deckId: String,
    val folderName: String,
    val deckTitle: String,
    val pageId: String,
    val pageIndex: Int,
    val snippet: String,
    val matchStart: Int,
    val matchEnd: Int
)

/** R3 Step 6: a stored gzip snapshot of a notebook. */
data class NoteVersion(
    val id: String,
    val createdAtMs: Long,
    val byteSize: Long
)

/**
 * R3 power features: notebook full-text search index, version snapshots and audio naming.
 *
 * Every function in the SEARCH / VERSION-PURE / AUDIO sections is pure (Kotlin stdlib + project
 * data classes only) so it can be exercised by local JVM unit tests without Android stubs.
 * The Context/JSON/file helpers are intentionally isolated from those pure paths.
 */
object NotesPowerStore {

    // -----------------------------------------------------------------------------------------
    // Search index (R3 Step 2) — pure
    // -----------------------------------------------------------------------------------------

    private data class Normalized(val text: String, val indexMap: IntArray)

    /**
     * Builds the normalized text together with a map from every normalized char position back
     * to its original char position. Lowercase + collapse whitespace + trim are applied here so
     * [normalizeForSearch] and [findMatch] can never disagree.
     */
    private fun normalizeWithMap(text: String): Normalized {
        val sb = StringBuilder()
        val map = ArrayList<Int>(text.length)
        var pendingWhitespaceStart = -1
        var emittedAny = false
        for (i in text.indices) {
            val c = text[i]
            if (c.isWhitespace()) {
                // Leading whitespace is dropped by trim; runs are collapsed into one space,
                // but only once real content has been emitted (trailing runs stay dropped).
                if (emittedAny && pendingWhitespaceStart < 0) pendingWhitespaceStart = i
                continue
            }
            if (pendingWhitespaceStart >= 0) {
                sb.append(' ')
                map.add(pendingWhitespaceStart)
                pendingWhitespaceStart = -1
            }
            // Lowercasing a char may expand it; each produced char maps back to the same source.
            val lowered = c.toString().lowercase(Locale.US)
            for (lc in lowered) {
                sb.append(lc)
                map.add(i)
            }
            emittedAny = true
        }
        return Normalized(sb.toString(), map.toIntArray())
    }

    fun normalizeForSearch(text: String): String = normalizeWithMap(text).text

    /**
     * Case-insensitive, whitespace-insensitive substring match. Returns offsets into the
     * ORIGINAL [text] (half-open range), or null for a blank query / no match.
     */
    fun findMatch(text: String, query: String): Pair<Int, Int>? {
        val q = normalizeForSearch(query)
        if (q.isBlank()) return null
        val normalized = normalizeWithMap(text)
        val start = normalized.text.indexOf(q)
        if (start < 0) return null
        val endExclusive = start + q.length
        if (endExclusive > normalized.indexMap.size) return null
        val origStart = normalized.indexMap[start]
        val origEndExclusive = normalized.indexMap[endExclusive - 1] + 1
        return origStart to origEndExclusive
    }

    /** Compact, whitespace-collapsed snippet around a match, with ellipses at clipped edges. */
    fun makeSnippet(text: String, matchStart: Int, matchEnd: Int, radius: Int = 36): String {
        if (text.isEmpty()) return ""
        val safeStart = matchStart.coerceIn(0, text.length)
        val safeEnd = matchEnd.coerceIn(safeStart, text.length)
        val sliceStart = (safeStart - radius.coerceAtLeast(0)).coerceAtLeast(0)
        val sliceEnd = (safeEnd + radius.coerceAtLeast(0)).coerceAtMost(text.length)
        val core = text.substring(sliceStart, sliceEnd).replace(Regex("\\s+"), " ").trim()
        return (if (sliceStart > 0) "…" else "") + core + (if (sliceEnd < text.length) "…" else "")
    }

    /** All matching entries, newest first, tie-broken by deck id then page index, capped at [limit]. */
    fun searchEntries(
        entries: List<NoteSearchEntry>,
        query: String,
        limit: Int = 50
    ): List<NoteSearchHit> {
        if (limit <= 0) return emptyList()
        val q = normalizeForSearch(query)
        if (q.isBlank()) return emptyList()
        return entries
            .sortedWith(
                compareByDescending<NoteSearchEntry> { it.updatedAtMs }
                    .thenBy { it.deckId }
                    .thenBy { it.pageIndex }
            )
            .mapNotNull { entry ->
                val match = findMatch(entry.text, q) ?: return@mapNotNull null
                NoteSearchHit(
                    deckId = entry.deckId,
                    folderName = entry.folderName,
                    deckTitle = entry.deckTitle,
                    pageId = entry.pageId,
                    pageIndex = entry.pageIndex,
                    snippet = makeSnippet(entry.text, match.first, match.second),
                    matchStart = match.first,
                    matchEnd = match.second
                )
            }
            .take(limit)
    }

    /** One entry per page with nonblank recognized text (hydrated or unhydrated). */
    fun entriesForDeckFromDeck(deck: NoteDeck): List<NoteSearchEntry> =
        if (deck.isLocked) emptyList() else deck.pages.mapIndexedNotNull { index, page ->
            val text = page.recognizedText
            if (text.isBlank()) return@mapIndexedNotNull null
            NoteSearchEntry(
                deckId = deck.id,
                folderName = deck.folderName,
                deckTitle = deck.title,
                pageId = page.pageId,
                pageIndex = index,
                text = text,
                updatedAtMs = if (page.updatedAtMs != 0L) page.updatedAtMs else deck.updatedAtMs
            )
        }

    fun upsertDeckEntries(entries: List<NoteSearchEntry>, deck: NoteDeck): List<NoteSearchEntry> =
        removeDeckEntries(entries, deck.id) + entriesForDeckFromDeck(deck)

    fun removeDeckEntries(entries: List<NoteSearchEntry>, deckId: String): List<NoteSearchEntry> =
        entries.filterNot { it.deckId == deckId }

    // -----------------------------------------------------------------------------------------
    // Search index (R3 Step 2) — file-backed (not unit tested)
    // -----------------------------------------------------------------------------------------

    fun indexFile(context: Context): File = File(context.filesDir, "notes-search-index.json")

    fun loadIndex(context: Context): List<NoteSearchEntry> {
        val file = indexFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                NoteSearchEntry(
                    deckId = obj.optString("deckId"),
                    folderName = obj.optString("folderName"),
                    deckTitle = obj.optString("deckTitle"),
                    pageId = obj.optString("pageId"),
                    pageIndex = obj.optInt("pageIndex"),
                    text = obj.optString("text"),
                    updatedAtMs = obj.optLong("updatedAtMs")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveIndex(context: Context, entries: List<NoteSearchEntry>) {
        runCatching {
            val arr = JSONArray()
            entries.forEach { entry ->
                arr.put(JSONObject().apply {
                    put("deckId", entry.deckId)
                    put("folderName", entry.folderName)
                    put("deckTitle", entry.deckTitle)
                    put("pageId", entry.pageId)
                    put("pageIndex", entry.pageIndex)
                    put("text", entry.text)
                    put("updatedAtMs", entry.updatedAtMs)
                })
            }
            writeTextAtomically(indexFile(context), arr.toString())
        }
    }

    fun updateIndexForDeck(context: Context, deck: NoteDeck) {
        runCatching {
            saveIndex(context, upsertDeckEntries(loadIndex(context), deck))
        }
    }

    fun searchNotebooks(context: Context, query: String): List<NoteSearchHit> =
        searchEntries(loadIndex(context), query)

    // -----------------------------------------------------------------------------------------
    // Version history (R3 Step 6)
    // -----------------------------------------------------------------------------------------

    /** Newest first, keeping at most [keep] (keep < 1 is treated as 1). */
    fun pruneVersions(versions: List<NoteVersion>, keep: Int = 20): List<NoteVersion> {
        val limit = if (keep < 1) 1 else keep
        return versions
            .sortedWith(compareByDescending<NoteVersion> { it.createdAtMs }.thenByDescending { it.id })
            .take(limit)
    }

    private fun safeId(raw: String): String =
        raw.filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }
            .ifBlank { "unknown" }

    private fun versionsDirRaw(context: Context, deckId: String): File =
        File(context.filesDir, "versions/${safeId(deckId)}")

    fun versionsDir(context: Context, deckId: String): File =
        versionsDirRaw(context, deckId).apply { if (!exists()) mkdirs() }

    /** Stores a gzip snapshot, then prunes everything outside the newest [pruneVersions] default set. */
    fun snapshotDeck(context: Context, deck: NoteDeck, serializedJson: String) {
        runCatching {
            val dir = versionsDir(context, deck.id)
            val created = System.currentTimeMillis()
            var file = File(dir, "$created.json.gz")
            var suffix = 0
            while (file.exists()) {
                suffix++
                file = File(dir, "${created}_$suffix.json.gz")
            }
            writeBytesAtomically(file, NotesStorage.gzipCompress(serializedJson))
            val keptIds = listVersions(context, deck.id).let(::pruneVersions).map { it.id }.toSet()
            dir.listFiles { f -> f.isFile && f.name.endsWith(".json.gz") }
                ?.filter { it.name.removeSuffix(".json.gz") !in keptIds }
                ?.forEach { it.delete() }
        }
    }

    fun listVersions(context: Context, deckId: String): List<NoteVersion> =
        runCatching {
            versionsDirRaw(context, deckId)
                .listFiles { f -> f.isFile && f.name.endsWith(".json.gz") }
                ?.mapNotNull { file ->
                    val id = file.name.removeSuffix(".json.gz")
                    val createdAtMs = id.substringBefore('_').toLongOrNull() ?: return@mapNotNull null
                    NoteVersion(id = id, createdAtMs = createdAtMs, byteSize = file.length())
                }
                ?.sortedWith(compareByDescending<NoteVersion> { it.createdAtMs }.thenByDescending { it.id })
                ?: emptyList()
        }.getOrDefault(emptyList())

    fun readVersion(context: Context, deckId: String, versionId: String): String? =
        runCatching {
            val file = File(versionsDirRaw(context, deckId), "$versionId.json.gz")
            if (!file.exists()) null else NotesStorage.gzipDecompress(file.readBytes())
        }.getOrNull()

    fun restoreVersion(rawJson: String): NoteDeck? = NotesStorage.deserializeDeck(rawJson)

    fun versionLabel(createdAtMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(createdAtMs))

    // -----------------------------------------------------------------------------------------
    // Audio naming (R3 Step 3) — pure
    // -----------------------------------------------------------------------------------------

    fun pageAudioFileName(pageId: String, atMs: Long): String =
        "note_audio_${safeId(pageId)}_${atMs}.m4a"

    fun formatAudioDuration(durationMs: Long): String {
        val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "$minutes:${seconds.toString().padStart(2, '0')}"
    }

    // -----------------------------------------------------------------------------------------
    // Atomic plain-text helpers (file-backed only)
    // -----------------------------------------------------------------------------------------

    private fun writeTextAtomically(target: File, text: String) {
        writeBytesAtomically(target, text.toByteArray(Charsets.UTF_8))
    }

    private fun writeBytesAtomically(target: File, bytes: ByteArray) {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${target.name}.tmp")
        tmp.outputStream().use { fos ->
            fos.write(bytes)
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }
}
