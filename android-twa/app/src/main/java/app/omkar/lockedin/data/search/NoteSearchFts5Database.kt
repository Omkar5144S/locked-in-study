package app.omkar.lockedin.data.search

import android.content.Context
import androidx.annotation.Keep
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transactor
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.NoteSearchFilters
import app.omkar.lockedin.nativeui.ink.NoteSearchResult
import app.omkar.lockedin.nativeui.ui.notebook.Fts5IncrementalDiff
import app.omkar.lockedin.nativeui.ui.notebook.TagFilterLogic
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * v3.6.8 G3: Durable monotonic `indexVersion` state preventing stale FTS5 shadow tables.
 */
@Entity(tableName = "search_index_meta")
data class SearchIndexMetaEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "index_version") val indexVersion: Long = 0L,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long = 0L
)

@Dao
interface SearchIndexMetaDao {
    @Query("SELECT * FROM search_index_meta WHERE id = 1 LIMIT 1")
    suspend fun getMeta(): SearchIndexMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: SearchIndexMetaEntity)
}

/**
 * v3.6.8 G3: Persistent Room SQLite FTS5 search database backed by [BundledSQLiteDriver]
 * so `USING fts5(...)` is guaranteed available on API 26–36 without modifying the 22-version
 * legacy `AppDatabase` schema.
 *
 * CRITICAL (SN-09 Fix):
 * Locked note plaintext is **strictly excluded pre-match**. Locked rows insert only
 * `title = "Locked note"`, empty content columns (`""`), and `is_locked = '1'`.
 */
@Database(
    entities = [SearchIndexMetaEntity::class],
    version = 1,
    exportSchema = true
)
abstract class NoteSearchFts5Database : RoomDatabase() {
    abstract fun metaDao(): SearchIndexMetaDao

    companion object {
        const val DB_NAME = "note_search_fts5.db"
        const val FTS_TABLE = "note_search_fts5"

        const val CREATE_FTS5_SQL = """
            CREATE VIRTUAL TABLE IF NOT EXISTS note_search_fts5 USING fts5(
                page_id UNINDEXED,
                deck_id UNINDEXED,
                page_index UNINDEXED,
                title,
                markdown,
                transcript,
                pdf_text,
                hwr_text,
                tags,
                updated_at_ms UNINDEXED,
                is_locked UNINDEXED,
                tokenize='porter unicode61'
            )
        """

        fun createCallback(): Callback = object : Callback() {
            override fun onCreate(connection: SQLiteConnection) {
                connection.execSQL(CREATE_FTS5_SQL)
            }

            override fun onOpen(connection: SQLiteConnection) {
                connection.execSQL("PRAGMA journal_mode=WAL")
                connection.execSQL("PRAGMA synchronous=NORMAL")
                connection.execSQL("PRAGMA busy_timeout=5000")
            }
        }

        fun build(
            context: Context,
            name: String = DB_NAME,
            driver: SQLiteDriver = BundledSQLiteDriver()
        ): NoteSearchFts5Database =
            Room.databaseBuilder(context.applicationContext, NoteSearchFts5Database::class.java, name)
                .setDriver(driver)
                .addCallback(createCallback())
                .build()

        fun buildInMemory(
            context: Context,
            driver: SQLiteDriver = BundledSQLiteDriver()
        ): NoteSearchFts5Database =
            Room.inMemoryDatabaseBuilder(context.applicationContext, NoteSearchFts5Database::class.java)
                .setDriver(driver)
                .addCallback(createCallback())
                .build()
    }
}

/**
 * Canonical document row inserted into `note_search_fts5`.
 * Locked entries ALWAYS strip all plaintext before hitting SQLite (SN-09 pre-match exclusion).
 */
@Keep
data class Fts5NoteDoc(
    val pageId: String,
    val deckId: String,
    val pageIndex: Int,
    val title: String,
    val markdown: String,
    val transcript: String,
    val pdfText: String,
    val hwrText: String,
    val tags: String,
    val updatedAtMs: Long,
    val isLocked: Boolean
) {
    companion object {
        fun fromPage(
            deckId: String,
            deckTitle: String,
            pageIndex: Int,
            page: NotePage,
            isLocked: Boolean,
            tags: List<String>
        ): Fts5NoteDoc {
            if (isLocked) {
                // CRITICAL (SN-09): zero locked plaintext may ever enter the FTS5 table.
                return Fts5NoteDoc(
                    pageId = page.pageId,
                    deckId = deckId,
                    pageIndex = pageIndex,
                    title = NoteSearchFts5Store.LOCKED_NOTE_LABEL,
                    markdown = "",
                    transcript = "",
                    pdfText = "",
                    hwrText = "",
                    tags = "",
                    updatedAtMs = page.updatedAtMs,
                    isLocked = true
                )
            }
            val blockText = page.extraBlocks
                .filterIsInstance<ExtraBlock.TextBlock>()
                .joinToString(" ") { it.content }
            val strokeText = page.strokes
                .filter { it.shape in setOf("text", "cloze", "mindmap_hub", "mindmap_branch") && it.text.isNotBlank() }
                .joinToString(" ") { it.text.trim() }
            val markdown = listOf(blockText, strokeText).filter { it.isNotBlank() }.joinToString(" ")
            val transcript = page.transcriptSegments.joinToString(" ") { it.text.trim() }.trim()
            val normalizedTags = TagFilterLogic.normalizeTags(tags).joinToString(" ")
            return Fts5NoteDoc(
                pageId = page.pageId,
                deckId = deckId,
                pageIndex = pageIndex,
                title = deckTitle,
                markdown = markdown,
                transcript = transcript,
                pdfText = page.pdfExtractedText,
                hwrText = page.recognizedText,
                tags = normalizedTags,
                updatedAtMs = page.updatedAtMs,
                isLocked = false
            )
        }
    }
}

/**
 * v3.6.8 G3: Persistent Room FTS5 search store managing incremental reindex, monotonic
 * `indexVersion` state, and SN-09 locked-note pre-match exclusion.
 */
@Keep
class NoteSearchFts5Store(
    private val db: NoteSearchFts5Database
) {
    private val allFoldersIndexed = AtomicBoolean(false)
    private val lazyIndexInProgress = AtomicBoolean(false)
    private val _isIndexing = MutableStateFlow(false)
    val isIndexing: StateFlow<Boolean> = _isIndexing.asStateFlow()

    /** Reads the durable monotonic `indexVersion` stored in `search_index_meta`. */
    suspend fun currentIndexVersion(): Long = withContext(Dispatchers.IO) {
        db.metaDao().getMeta()?.indexVersion ?: 0L
    }

    fun isAllFoldersIndexed(): Boolean = allFoldersIndexed.get()

    /**
     * Lazily indexes all decks once on `Dispatchers.IO` using durable Room FTS5.
     * On warm starts with existing rows, performs an incremental diff sync instead of a full
     * table wipe/rebuild so 1,000+ note libraries stay instantaneous.
     * Enforces SN-09 locked-note pre-match exclusion on every row.
     */
    suspend fun ensureAllFoldersIndexedLazy(
        deckLoader: suspend () -> List<NoteDeck>,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        if (allFoldersIndexed.get()) return@withContext false
        if (!lazyIndexInProgress.compareAndSet(false, true)) return@withContext false
        _isIndexing.value = true
        val previousPriority = runCatching {
            android.os.Process.getThreadPriority(android.os.Process.myTid())
        }.getOrNull()
        runCatching {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
        }
        try {
            val decks = deckLoader()
            val existingVersion = db.metaDao().getMeta()?.indexVersion ?: 0L
            val existingStamps = if (existingVersion > 0L) readDeckUpdatedStamps() else emptyMap()
            if (existingStamps.isEmpty()) {
                rebuildAll(decks, nowMs)
            } else {
                val liveDecks = decks.filterNot { it.isTrashed }
                val plan = Fts5IncrementalDiff.computePlan(
                    existingDeckMaxUpdatedMs = existingStamps,
                    currentDecks = liveDecks.map { deck ->
                        val maxPageMs = deck.pages.maxOfOrNull { it.updatedAtMs } ?: 0L
                        deck.id to maxOf(deck.updatedAtMs, maxPageMs)
                    }
                )
                if (!plan.isNoOp) {
                    val toUpsert = liveDecks.filter { it.id in plan.upsertDeckIds }
                    applyIncrementalBatchInternal(toUpsert, plan.removeDeckIds)
                    bumpVersionInternal(nowMs)
                }
            }
            allFoldersIndexed.set(true)
            true
        } catch (_: Throwable) {
            false
        } finally {
            if (previousPriority != null) {
                runCatching { android.os.Process.setThreadPriority(previousPriority) }
            }
            _isIndexing.value = false
            lazyIndexInProgress.set(false)
        }
    }

    /** Closes the underlying Room FTS5 database cleanly when its owner clears. */
    fun close() {
        runCatching { db.close() }
    }

    /** Incrementally replaces all indexed pages belonging to [deck] in one transaction and bumps `indexVersion`. */
    suspend fun upsertDeck(deck: NoteDeck, nowMs: Long = System.currentTimeMillis()): Long =
        withContext(Dispatchers.IO) {
            if (deck.isTrashed) {
                removeDeckInternal(deck.id)
            } else {
                applyIncrementalBatchInternal(listOf(deck), emptySet())
            }
            bumpVersionInternal(nowMs)
        }

    /** Removes all rows for [deckId] from FTS5 and bumps `indexVersion`. */
    suspend fun removeDeck(deckId: String, nowMs: Long = System.currentTimeMillis()): Long =
        withContext(Dispatchers.IO) {
            removeDeckInternal(deckId)
            bumpVersionInternal(nowMs)
        }

    /** Full canonical rebuild replacing the single FTS5 table in one atomic transaction and bumping `indexVersion`. */
    suspend fun rebuildAll(decks: List<NoteDeck>, nowMs: Long = System.currentTimeMillis()): Long =
        withContext(Dispatchers.IO) {
            db.useWriterConnection { conn ->
                conn.withTransaction(Transactor.SQLiteTransactionType.IMMEDIATE) {
                    usePrepared("DELETE FROM ${NoteSearchFts5Database.FTS_TABLE}") { stmt ->
                        stmt.step()
                    }
                    usePrepared(INSERT_DOC_SQL) { stmt ->
                        for (deck in decks) {
                            if (deck.isTrashed) continue
                            deck.pages.forEachIndexed { idx, page ->
                                val doc = Fts5NoteDoc.fromPage(
                                    deckId = deck.id,
                                    deckTitle = deck.title,
                                    pageIndex = idx,
                                    page = page,
                                    isLocked = deck.isLocked,
                                    tags = deck.tags
                                )
                                bindAndStepDoc(stmt, doc)
                            }
                        }
                    }
                }
            }
            bumpVersionInternal(nowMs)
        }

    /** Executes an FTS5 MATCH query (or recent listing when blank). */
    suspend fun search(
        query: String,
        limit: Int = 20,
        filters: NoteSearchFilters = NoteSearchFilters()
    ): List<NoteSearchResult> = searchInternal(query = query, deckIdFilter = null, limit = limit, filters = filters)

    /** Executes an FTS5 MATCH query scoped strictly to [deckId] with SN-09 locked-note exclusion. */
    suspend fun searchInDeck(
        deckId: String,
        query: String,
        limit: Int = 20,
        filters: NoteSearchFilters = NoteSearchFilters()
    ): List<NoteSearchResult> = searchInternal(query = query, deckIdFilter = deckId, limit = limit, filters = filters)

    private suspend fun searchInternal(
        query: String,
        deckIdFilter: String?,
        limit: Int,
        filters: NoteSearchFilters = NoteSearchFilters()
    ): List<NoteSearchResult> = withContext(Dispatchers.IO) {
        val safeLimit = limit.coerceIn(1, 200)
        val trimmed = query.trim()
        val matchExpr = sanitizeFtsQuery(trimmed)
        val tagNorm = filters.tag?.let { TagFilterLogic.normalizeTag(it) }?.takeIf { it.isNotEmpty() }
        val kindNorm = filters.kind?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val results = ArrayList<NoteSearchResult>()

        db.useReaderConnection { conn ->
            if (matchExpr.isEmpty()) {
                val sql = if (deckIdFilter != null) {
                    "SELECT page_id, deck_id, page_index, title, markdown, updated_at_ms, is_locked, tags " +
                        "FROM ${NoteSearchFts5Database.FTS_TABLE} " +
                        "WHERE deck_id = ? AND updated_at_ms >= ? " +
                        "ORDER BY page_index ASC LIMIT ?"
                } else {
                    "SELECT page_id, deck_id, page_index, title, markdown, updated_at_ms, is_locked, tags " +
                        "FROM ${NoteSearchFts5Database.FTS_TABLE} " +
                        "WHERE updated_at_ms >= ? " +
                        "ORDER BY updated_at_ms DESC LIMIT ?"
                }
                conn.usePrepared(sql) { stmt ->
                    var param = 1
                    if (deckIdFilter != null) stmt.bindText(param++, deckIdFilter)
                    stmt.bindLong(param++, filters.sinceMs.coerceAtLeast(0L))
                    stmt.bindLong(param, safeLimit.toLong())
                    while (stmt.step()) {
                        val isLocked = stmt.getText(6) == "1"
                        val rowTags = stmt.getText(7)
                        if (tagNorm != null && (isLocked || !rowTags.split(' ').any { it.equals(tagNorm, ignoreCase = true) })) {
                            continue
                        }
                        val title = if (isLocked) NoteSearchFts5Store.LOCKED_NOTE_LABEL else stmt.getText(3)
                        val rawMarkdown = if (isLocked) "" else stmt.getText(4)
                        val snippet = if (isLocked) "" else rawMarkdown.take(80)
                        val contextSnippet = if (isLocked) "" else rawMarkdown.replace(Regex("""\s+"""), " ").trim().take(120)
                        results.add(
                            NoteSearchResult(
                                pageId = stmt.getText(0),
                                deckId = stmt.getText(1),
                                pageIndex = stmt.getLong(2).toInt(),
                                title = title,
                                snippet = snippet,
                                pageNumber = stmt.getLong(2).toInt() + 1,
                                isLocked = isLocked,
                                matchedField = if (isLocked) "locked" else "title",
                                contextSnippet = contextSnippet
                            )
                        )
                    }
                }
            } else {
                val sql = if (deckIdFilter != null) {
                    "SELECT page_id, deck_id, page_index, title, " +
                        "snippet(${NoteSearchFts5Database.FTS_TABLE}, 4, '<mark>', '</mark>', '…', 20), " +
                        "is_locked, tags, transcript, pdf_text, hwr_text, markdown " +
                        "FROM ${NoteSearchFts5Database.FTS_TABLE} " +
                        "WHERE ${NoteSearchFts5Database.FTS_TABLE} MATCH ? " +
                        "AND deck_id = ? AND updated_at_ms >= ? " +
                        "ORDER BY bm25(${NoteSearchFts5Database.FTS_TABLE}) ASC LIMIT ?"
                } else {
                    "SELECT page_id, deck_id, page_index, title, " +
                        "snippet(${NoteSearchFts5Database.FTS_TABLE}, 4, '<mark>', '</mark>', '…', 20), " +
                        "is_locked, tags, transcript, pdf_text, hwr_text, markdown " +
                        "FROM ${NoteSearchFts5Database.FTS_TABLE} " +
                        "WHERE ${NoteSearchFts5Database.FTS_TABLE} MATCH ? " +
                        "AND updated_at_ms >= ? " +
                        "ORDER BY bm25(${NoteSearchFts5Database.FTS_TABLE}) ASC LIMIT ?"
                }
                conn.usePrepared(sql) { stmt ->
                    var param = 1
                    stmt.bindText(param++, matchExpr)
                    if (deckIdFilter != null) stmt.bindText(param++, deckIdFilter)
                    stmt.bindLong(param++, filters.sinceMs.coerceAtLeast(0L))
                    stmt.bindLong(param, safeLimit.toLong())
                    while (stmt.step()) {
                        val isLocked = stmt.getText(5) == "1"
                        val rowTags = stmt.getText(6)
                        if (tagNorm != null && (isLocked || !rowTags.split(' ').any { it.equals(tagNorm, ignoreCase = true) })) {
                            continue
                        }
                        val title = if (isLocked) NoteSearchFts5Store.LOCKED_NOTE_LABEL else stmt.getText(3)
                        val snippet = if (isLocked) "" else stmt.getText(4)
                        val transcriptText = if (isLocked) "" else stmt.getText(7)
                        val pdfText = if (isLocked) "" else stmt.getText(8)
                        val hwrText = if (isLocked) "" else stmt.getText(9)
                        val markdownText = if (isLocked) "" else stmt.getText(10)
                        val qLower = trimmed.lowercase()
                        val matchedField = when {
                            isLocked -> "locked"
                            title.lowercase().contains(qLower) -> "title"
                            snippet.lowercase().contains(qLower) || markdownText.lowercase().contains(qLower) -> "body"
                            transcriptText.lowercase().contains(qLower) -> "transcript"
                            pdfText.lowercase().contains(qLower) -> "pdf"
                            hwrText.lowercase().contains(qLower) -> "hwr"
                            rowTags.lowercase().contains(qLower) -> "tag"
                            else -> "fts5"
                        }
                        if (kindNorm != null && !matchedField.equals(kindNorm, ignoreCase = true)) {
                            continue
                        }
                        val contextSnippet = if (isLocked) {
                            ""
                        } else {
                            val matchSource = when (matchedField) {
                                "transcript" -> transcriptText
                                "pdf" -> pdfText
                                "hwr" -> hwrText
                                else -> markdownText
                            }
                            extractContextSnippet(matchSource, trimmed, radiusChars = CONTEXT_SNIPPET_RADIUS_CHARS)
                                .ifBlank { snippet }
                        }
                        results.add(
                            NoteSearchResult(
                                pageId = stmt.getText(0),
                                deckId = stmt.getText(1),
                                pageIndex = stmt.getLong(2).toInt(),
                                title = title,
                                snippet = snippet,
                                pageNumber = stmt.getLong(2).toInt() + 1,
                                isLocked = isLocked,
                                matchedField = matchedField,
                                contextSnippet = contextSnippet
                            )
                        )
                    }
                }
            }
        }
        results
    }

    /** Counts raw rows in `note_search_fts5` (useful for verification tests). */
    suspend fun countRows(): Int = withContext(Dispatchers.IO) {
        db.useReaderConnection { conn ->
            conn.usePrepared("SELECT COUNT(*) FROM ${NoteSearchFts5Database.FTS_TABLE}") { stmt ->
                if (stmt.step()) stmt.getLong(0).toInt() else 0
            }
        }
    }

    /** Debug/verification helper returning concatenated raw indexed text for [pageId]. */
    suspend fun readRawRowTextForAudit(pageId: String): String? = withContext(Dispatchers.IO) {
        db.useReaderConnection { conn ->
            conn.usePrepared(
                "SELECT title, markdown, transcript, pdf_text, hwr_text, tags, is_locked " +
                    "FROM ${NoteSearchFts5Database.FTS_TABLE} WHERE page_id = ? LIMIT 1"
            ) { stmt ->
                stmt.bindText(1, pageId)
                if (stmt.step()) {
                    (0..6).joinToString("|") { stmt.getText(it) }
                } else {
                    null
                }
            }
        }
    }

    private suspend fun readDeckUpdatedStamps(): Map<String, Long> =
        db.useReaderConnection { conn ->
            val out = HashMap<String, Long>()
            conn.usePrepared(
                "SELECT deck_id, MAX(updated_at_ms) FROM ${NoteSearchFts5Database.FTS_TABLE} GROUP BY deck_id"
            ) { stmt ->
                while (stmt.step()) {
                    out[stmt.getText(0)] = stmt.getLong(1)
                }
            }
            out
        }

    private suspend fun applyIncrementalBatchInternal(
        decksToUpsert: List<NoteDeck>,
        deckIdsToRemove: Set<String>
    ) {
        if (decksToUpsert.isEmpty() && deckIdsToRemove.isEmpty()) return
        db.useWriterConnection { conn ->
            conn.withTransaction(Transactor.SQLiteTransactionType.IMMEDIATE) {
                usePrepared("DELETE FROM ${NoteSearchFts5Database.FTS_TABLE} WHERE deck_id = ?") { deleteStmt ->
                    for (deckId in deckIdsToRemove) {
                        deleteStmt.reset()
                        deleteStmt.bindText(1, deckId)
                        deleteStmt.step()
                    }
                    for (deck in decksToUpsert) {
                        deleteStmt.reset()
                        deleteStmt.bindText(1, deck.id)
                        deleteStmt.step()
                    }
                }
                if (decksToUpsert.isNotEmpty()) {
                    usePrepared(INSERT_DOC_SQL) { insertStmt ->
                        for (deck in decksToUpsert) {
                            if (deck.isTrashed) continue
                            deck.pages.forEachIndexed { idx, page ->
                                val doc = Fts5NoteDoc.fromPage(
                                    deckId = deck.id,
                                    deckTitle = deck.title,
                                    pageIndex = idx,
                                    page = page,
                                    isLocked = deck.isLocked,
                                    tags = deck.tags
                                )
                                bindAndStepDoc(insertStmt, doc)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun bindAndStepDoc(stmt: androidx.sqlite.SQLiteStatement, doc: Fts5NoteDoc) {
        stmt.reset()
        stmt.bindText(1, doc.pageId)
        stmt.bindText(2, doc.deckId)
        stmt.bindLong(3, doc.pageIndex.toLong())
        // Double-enforce SN-09 exclusion even if caller constructed Fts5NoteDoc manually.
        stmt.bindText(4, if (doc.isLocked) LOCKED_NOTE_LABEL else doc.title)
        stmt.bindText(5, if (doc.isLocked) "" else doc.markdown)
        stmt.bindText(6, if (doc.isLocked) "" else doc.transcript)
        stmt.bindText(7, if (doc.isLocked) "" else doc.pdfText)
        stmt.bindText(8, if (doc.isLocked) "" else doc.hwrText)
        stmt.bindText(9, if (doc.isLocked) "" else doc.tags)
        stmt.bindLong(10, doc.updatedAtMs)
        stmt.bindText(11, if (doc.isLocked) "1" else "0")
        stmt.step()
    }

    private suspend fun removeDeckInternal(deckId: String) {
        db.useWriterConnection { conn ->
            conn.usePrepared("DELETE FROM ${NoteSearchFts5Database.FTS_TABLE} WHERE deck_id = ?") { stmt ->
                stmt.bindText(1, deckId)
                stmt.step()
            }
        }
    }

    private suspend fun bumpVersionInternal(nowMs: Long): Long {
        val next = (db.metaDao().getMeta()?.indexVersion ?: 0L) + 1L
        db.metaDao().upsertMeta(SearchIndexMetaEntity(id = 1, indexVersion = next, updatedAtMs = nowMs))
        return next
    }

    companion object {
        const val LOCKED_NOTE_LABEL = "Locked note"
        const val CONTEXT_SNIPPET_RADIUS_CHARS = 50
        private val COLLAPSE_WS_REGEX = Regex("""\s+""")
        private const val INSERT_DOC_SQL = "INSERT INTO ${NoteSearchFts5Database.FTS_TABLE}(" +
            "page_id, deck_id, page_index, title, markdown, transcript, pdf_text, hwr_text, tags, updated_at_ms, is_locked" +
            ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"

        /**
         * v3.6.22: Extracts an edge-safe context window (~[radiusChars] chars before and after
         * the match) with `<mark>...</mark>` highlighting. Safely handles matches at index 0,
         * end of document, very short documents, and missing tokens.
         */
        fun extractContextSnippet(
            source: String,
            query: String,
            radiusChars: Int = CONTEXT_SNIPPET_RADIUS_CHARS
        ): String {
            if (source.isBlank()) return ""
            val normalized = source.replace(COLLAPSE_WS_REGEX, " ").trim()
            if (normalized.isEmpty()) return ""
            val safeRadius = radiusChars.coerceAtLeast(10)
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) {
                val end = normalized.length.coerceAtMost(safeRadius * 2)
                return if (end < normalized.length) "${normalized.substring(0, end).trimEnd()}…" else normalized
            }

            // Try full phrase first, then fall back to first matching alphanumeric token.
            var matchStart = normalized.indexOf(cleanQuery, ignoreCase = true)
            var matchLen = cleanQuery.length
            if (matchStart < 0) {
                val tokens = Regex("""[\p{L}\p{N}]+""").findAll(cleanQuery).map { it.value }.toList()
                for (tok in tokens) {
                    val idx = normalized.indexOf(tok, ignoreCase = true)
                    if (idx >= 0) {
                        matchStart = idx
                        matchLen = tok.length
                        break
                    }
                }
            }
            if (matchStart < 0) {
                val end = normalized.length.coerceAtMost(safeRadius * 2)
                return if (end < normalized.length) "${normalized.substring(0, end).trimEnd()}…" else normalized
            }

            val matchEnd = (matchStart + matchLen).coerceAtMost(normalized.length)
            var start = (matchStart - safeRadius).coerceAtLeast(0)
            var end = (matchEnd + safeRadius).coerceAtMost(normalized.length)

            // Snap gently to whitespace boundaries without crossing match bounds.
            if (start > 0) {
                val ws = normalized.indexOf(' ', startIndex = start)
                if (ws in start until matchStart) start = ws + 1
            }
            if (end < normalized.length) {
                val ws = normalized.lastIndexOf(' ', startIndex = end)
                if (ws in matchEnd until end) end = ws
            }

            val prefix = if (start > 0) "…" else ""
            val suffix = if (end < normalized.length) "…" else ""
            val before = normalized.substring(start, matchStart)
            val hit = normalized.substring(matchStart, matchEnd)
            val after = normalized.substring(matchEnd, end)
            return "$prefix$before<mark>$hit</mark>$after$suffix"
        }

        /** Wraps case-insensitive query hits inside `<mark>...</mark>` for UI highlighting. */
        fun highlightSnippet(snippet: String, query: String): String {
            if (snippet.isBlank()) return ""
            val q = query.trim()
            if (q.isEmpty()) return snippet
            // Avoid double-wrapping existing FTS5 <mark> tags.
            if (snippet.contains("<mark>", ignoreCase = true)) return snippet
            val escaped = Regex.escape(q)
            return Regex(escaped, RegexOption.IGNORE_CASE).replace(snippet) { m -> "<mark>${m.value}</mark>" }
        }

        /** Escapes raw user queries into safe prefix FTS5 terms (no syntax errors on punctuation). */
        fun sanitizeFtsQuery(raw: String): String {
            val tokens = Regex("""[\p{L}\p{N}]+""")
                .findAll(raw.trim().lowercase())
                .map { "\"${it.value}\"*" }
                .toList()
            return tokens.joinToString(" AND ")
        }
    }
}
