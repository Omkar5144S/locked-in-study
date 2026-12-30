package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.notebook.TagFilterLogic
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class SearchableNoteContent(
    val pageId: String,
    val deckId: String,
    val pageIndex: Int,
    val title: String,
    val textContent: String,
    val ocrContent: String,
    val formulaContent: String,
    val updatedAtMs: Long = 0L,
    val strokeIds: List<UUID> = emptyList(),
    val transcriptContent: String = "",
    val pdfExtractedText: String = "",
    val tags: List<String> = emptyList(),
    val isLocked: Boolean = false
)

data class NoteSearchResult(
    val pageId: String,
    val deckId: String,
    val pageIndex: Int,
    val title: String,
    val snippet: String,
    val strokeIds: List<UUID> = emptyList(),
    val pageNumber: Int = pageIndex + 1,
    val isLocked: Boolean = false,
    val matchedField: String = "title"
)

/**
 * v3.4.1.4 G5 + v3.6.3 G3: Unified per-page full-text search index derived from canonical docs:
 * title, Markdown/text body, transcript segments, PDF extracted text, confirmed HWR text,
 * formulas, and tags.
 *
 * - Explicit [currentIndexVersion] prevents stale shadow tables (Samsung SN-09 avoidance).
 * - **Pre-match locked-note exclusion**: locked note plaintext NEVER enters the index.
 *   Locked entries store only `title = "Locked note"` with empty body fields and `isLocked = true`.
 */
object NoteSearchIndex {
    const val LOCKED_NOTE_LABEL = "Locked note"

    private val index = ConcurrentHashMap<String, SearchableNoteContent>()
    private val allFoldersIndexed = AtomicBoolean(false)
    private val lazyIndexInProgress = AtomicBoolean(false)
    private val indexVersion = AtomicLong(0L)

    /** Explicit monotonic version bumped on every write, removal, rebuild, or clear. */
    fun currentIndexVersion(): Long = indexVersion.get()

    fun ensureAllFoldersIndexedLazy(deckLoader: () -> List<NoteDeck>): Boolean {
        if (allFoldersIndexed.get()) return false
        if (!lazyIndexInProgress.compareAndSet(false, true)) return false
        return try {
            val decks = deckLoader()
            for (deck in decks) {
                indexDeck(deck)
            }
            allFoldersIndexed.set(true)
            true
        } catch (_: Throwable) {
            false
        } finally {
            lazyIndexInProgress.set(false)
        }
    }

    fun isAllFoldersIndexed(): Boolean = allFoldersIndexed.get()

    fun indexPage(
        deckId: String,
        title: String,
        pageIndex: Int,
        page: NotePage,
        isLocked: Boolean = false,
        tags: List<String> = emptyList()
    ) {
        if (isLocked) {
            // CRITICAL: Never persist locked plaintext anywhere in the search index (pre-match exclusion).
            index[page.pageId] = SearchableNoteContent(
                pageId = page.pageId,
                deckId = deckId,
                pageIndex = pageIndex,
                title = LOCKED_NOTE_LABEL,
                textContent = "",
                ocrContent = "",
                formulaContent = "",
                updatedAtMs = page.updatedAtMs,
                strokeIds = emptyList(),
                transcriptContent = "",
                pdfExtractedText = "",
                tags = emptyList(),
                isLocked = true
            )
            indexVersion.incrementAndGet()
            return
        }

        val blockText = page.extraBlocks
            .filterIsInstance<ExtraBlock.TextBlock>()
            .joinToString(" ") { it.content }
        val strokeText = page.strokes
            .filter { it.shape in setOf("text", "cloze", "mindmap_hub", "mindmap_branch") && it.text.isNotBlank() }
            .joinToString(" ") { it.text.trim() }
        val textContent = listOf(blockText, strokeText).filter { it.isNotBlank() }.joinToString(" ")
        val formulaContent = page.extraBlocks
            .filterIsInstance<ExtraBlock.FormulaBlock>()
            .joinToString(" ") { "${it.displayLatex} ${it.latex}".trim() }
        val transcriptContent = page.transcriptSegments
            .joinToString(" ") { it.text.trim() }
            .trim()
        val boundStrokeIds = page.extraBlocks.flatMap { it.strokeIds }.distinct()

        index[page.pageId] = SearchableNoteContent(
            pageId = page.pageId,
            deckId = deckId,
            pageIndex = pageIndex,
            title = title,
            textContent = textContent,
            ocrContent = page.recognizedText,
            formulaContent = formulaContent,
            updatedAtMs = page.updatedAtMs,
            strokeIds = boundStrokeIds,
            transcriptContent = transcriptContent,
            pdfExtractedText = page.pdfExtractedText,
            tags = TagFilterLogic.normalizeTags(tags),
            isLocked = false
        )
        indexVersion.incrementAndGet()
    }

    fun indexDeck(deck: NoteDeck) {
        // Remove stale pages belonging to this deck before indexing current pages (no stale hits).
        val currentPageIds = deck.pages.mapTo(HashSet()) { it.pageId }
        val staleKeys = index.values
            .filter { it.deckId == deck.id && it.pageId !in currentPageIds }
            .map { it.pageId }
        staleKeys.forEach { index.remove(it) }

        if (deck.isTrashed) {
            removeDeck(deck.id)
            return
        }
        deck.pages.forEachIndexed { idx, page ->
            indexPage(
                deckId = deck.id,
                title = deck.title,
                pageIndex = idx,
                page = page,
                isLocked = deck.isLocked,
                tags = deck.tags
            )
        }
    }

    fun removePage(pageId: String) {
        if (index.remove(pageId) != null) {
            indexVersion.incrementAndGet()
        }
    }

    fun removeDeck(deckId: String) {
        val keys = index.values.filter { it.deckId == deckId }.map { it.pageId }
        if (keys.isNotEmpty()) {
            keys.forEach { index.remove(it) }
            indexVersion.incrementAndGet()
        }
    }

    /** Full canonical rebuild — replaces all entries and bumps [currentIndexVersion]. */
    fun rebuildAll(decks: List<NoteDeck>) {
        index.clear()
        for (deck in decks) {
            if (!deck.isTrashed) {
                indexDeck(deck)
            }
        }
        allFoldersIndexed.set(true)
        indexVersion.incrementAndGet()
    }

    fun search(query: String, limit: Int = 20): List<NoteSearchResult> =
        searchInternal(query = query, deckIdFilter = null, limit = limit)

    /** Search strictly within a single notebook [deckId]. */
    fun searchInDeck(deckId: String, query: String, limit: Int = 20): List<NoteSearchResult> =
        searchInternal(query = query, deckIdFilter = deckId, limit = limit)

    private fun searchInternal(query: String, deckIdFilter: String?, limit: Int): List<NoteSearchResult> {
        val q = query.trim().lowercase()
        val entries = if (deckIdFilter != null) {
            index.values.filter { it.deckId == deckIdFilter }
        } else {
            index.values
        }
        if (q.isEmpty()) {
            return entries
                .sortedWith(
                    if (deckIdFilter != null) compareBy { it.pageIndex }
                    else compareByDescending { it.updatedAtMs }
                )
                .take(limit)
                .map { e ->
                    NoteSearchResult(
                        pageId = e.pageId,
                        deckId = e.deckId,
                        pageIndex = e.pageIndex,
                        title = if (e.isLocked) LOCKED_NOTE_LABEL else e.title,
                        snippet = if (e.isLocked) "" else buildSnippet(e, ""),
                        strokeIds = if (e.isLocked) emptyList() else e.strokeIds,
                        pageNumber = e.pageIndex + 1,
                        isLocked = e.isLocked,
                        matchedField = if (e.isLocked) "locked" else "title"
                    )
                }
        }

        val matches = ArrayList<Pair<SearchableNoteContent, String>>()
        for (e in entries) {
            if (e.isLocked) {
                // Locked notes never match secret body text; only explicit "locked" placeholder query matches.
                if (LOCKED_NOTE_LABEL.lowercase().contains(q)) {
                    matches.add(e to "locked")
                }
                continue
            }
            val field = when {
                e.title.lowercase().contains(q) -> "title"
                e.textContent.lowercase().contains(q) -> "body"
                e.transcriptContent.lowercase().contains(q) -> "transcript"
                e.pdfExtractedText.lowercase().contains(q) -> "pdf"
                e.ocrContent.lowercase().contains(q) -> "hwr"
                e.formulaContent.lowercase().contains(q) -> "formula"
                e.tags.any { it.lowercase().contains(q) } -> "tag"
                else -> null
            }
            if (field != null) {
                matches.add(e to field)
            }
        }

        return matches
            .sortedWith(
                if (deckIdFilter != null) compareBy { it.first.pageIndex }
                else compareByDescending { it.first.updatedAtMs }
            )
            .take(limit)
            .map { (e, field) ->
                NoteSearchResult(
                    pageId = e.pageId,
                    deckId = e.deckId,
                    pageIndex = e.pageIndex,
                    title = if (e.isLocked) LOCKED_NOTE_LABEL else e.title,
                    snippet = if (e.isLocked) "" else buildSnippet(e, q),
                    strokeIds = if (e.isLocked) emptyList() else e.strokeIds,
                    pageNumber = e.pageIndex + 1,
                    isLocked = e.isLocked,
                    matchedField = field
                )
            }
    }

    private fun buildSnippet(entry: SearchableNoteContent, queryLower: String): String {
        if (entry.isLocked) return ""
        val candidates = listOf(
            entry.textContent,
            entry.transcriptContent,
            entry.pdfExtractedText,
            entry.formulaContent,
            entry.ocrContent,
            entry.title
        )
        if (queryLower.isEmpty()) {
            return candidates.firstOrNull { it.isNotBlank() }?.take(80).orEmpty()
        }
        val matchSource = candidates.firstOrNull { it.lowercase().contains(queryLower) } ?: entry.title
        val idx = matchSource.lowercase().indexOf(queryLower)
        if (idx < 0) return matchSource.take(80)
        val start = (idx - 20).coerceAtLeast(0)
        val end = (idx + queryLower.length + 40).coerceAtMost(matchSource.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < matchSource.length) "…" else ""
        return "$prefix${matchSource.substring(start, end).trim()}$suffix"
    }

    fun clear() {
        index.clear()
        allFoldersIndexed.set(false)
        lazyIndexInProgress.set(false)
        indexVersion.incrementAndGet()
    }
}
