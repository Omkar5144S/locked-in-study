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
    val matchedField: String = "title",
    val contextSnippet: String = ""
)

data class NoteSearchFilters(
    val tag: String? = null,
    val kind: String? = null,
    val sinceMs: Long = 0L
)

/**
 * v3.4.1.4 G5 + v3.6.3 G3 + v3.6.5 G3: Unified per-page full-text search index with
 * inverted token index (`token -> Set<pageId>`), `<mark>` snippet highlighting, and filters:
 * tag, kind, date.
 *
 * - Explicit [currentIndexVersion] prevents stale shadow tables (Samsung SN-09 avoidance).
 * - **Pre-match locked-note exclusion**: locked note plaintext NEVER enters the index or
 *   inverted token map. Locked entries store only `title = "Locked note"` with empty body fields.
 */
@Deprecated(
    message = "RAM-only NoteSearchIndex is deprecated in v3.6.9; use NoteSearchFts5Store on Dispatchers.IO.",
    level = DeprecationLevel.WARNING
)
object NoteSearchIndex {
    const val LOCKED_NOTE_LABEL = "Locked note"

    private val index = ConcurrentHashMap<String, SearchableNoteContent>()
    private val invertedIndex = ConcurrentHashMap<String, MutableSet<String>>()
    private val TOKEN_REGEX = Regex("""[\p{L}\p{N}]{2,}""")
    private val allFoldersIndexed = AtomicBoolean(false)
    private val lazyIndexInProgress = AtomicBoolean(false)
    private val indexVersion = AtomicLong(0L)

    /** Explicit monotonic version bumped on every write, removal, rebuild, or clear. */
    fun currentIndexVersion(): Long = indexVersion.get()

    /** Number of distinct tokens currently indexed in the inverted index. */
    fun invertedTokenCount(): Int = invertedIndex.size

    /** Looks up page IDs matching [token] directly from the inverted index (never includes locked text). */
    fun lookupToken(token: String): Set<String> {
        val norm = token.trim().lowercase()
        if (norm.isEmpty()) return emptySet()
        return invertedIndex[norm]?.toSet().orEmpty()
    }

    /** Wraps case-insensitive query hits inside `<mark>...</mark>` for UI highlighting. */
    fun highlightSnippet(snippet: String, query: String): String {
        if (snippet.isBlank()) return ""
        val q = query.trim()
        if (q.isEmpty()) return snippet
        val escaped = Regex.escape(q)
        return Regex(escaped, RegexOption.IGNORE_CASE).replace(snippet) { m -> "<mark>${m.value}</mark>" }
    }

    private fun tokenizeEntry(entry: SearchableNoteContent): Set<String> {
        if (entry.isLocked) return emptySet()
        val combined = listOf(
            entry.title,
            entry.textContent,
            entry.ocrContent,
            entry.formulaContent,
            entry.transcriptContent,
            entry.pdfExtractedText,
            entry.tags.joinToString(" ")
        ).joinToString(" ")
        return TOKEN_REGEX.findAll(combined.lowercase())
            .map { it.value }
            .toSet()
    }

    private fun removeFromInverted(pageId: String) {
        val iter = invertedIndex.entries.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.value.remove(pageId)
            if (e.value.isEmpty()) iter.remove()
        }
    }

    private fun putInInverted(entry: SearchableNoteContent) {
        removeFromInverted(entry.pageId)
        if (entry.isLocked) return
        for (tok in tokenizeEntry(entry)) {
            invertedIndex.getOrPut(tok) { ConcurrentHashMap.newKeySet() }.add(entry.pageId)
        }
    }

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
            removeFromInverted(page.pageId)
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

        val stored = SearchableNoteContent(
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
        index[page.pageId] = stored
        putInInverted(stored)
        indexVersion.incrementAndGet()
    }

    fun indexDeck(deck: NoteDeck) {
        // Remove stale pages belonging to this deck before indexing current pages (no stale hits).
        val currentPageIds = deck.pages.mapTo(HashSet()) { it.pageId }
        val staleKeys = index.values
            .filter { it.deckId == deck.id && it.pageId !in currentPageIds }
            .map { it.pageId }
        staleKeys.forEach {
            index.remove(it)
            removeFromInverted(it)
        }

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
            removeFromInverted(pageId)
            indexVersion.incrementAndGet()
        }
    }

    fun removeDeck(deckId: String) {
        val keys = index.values.filter { it.deckId == deckId }.map { it.pageId }
        if (keys.isNotEmpty()) {
            keys.forEach {
                index.remove(it)
                removeFromInverted(it)
            }
            indexVersion.incrementAndGet()
        }
    }

    /** Full canonical rebuild — replaces all entries and inverted tokens, bumping [currentIndexVersion]. */
    fun rebuildAll(decks: List<NoteDeck>) {
        index.clear()
        invertedIndex.clear()
        for (deck in decks) {
            if (!deck.isTrashed) {
                indexDeck(deck)
            }
        }
        allFoldersIndexed.set(true)
        indexVersion.incrementAndGet()
    }

    fun search(query: String, limit: Int = 20, filters: NoteSearchFilters = NoteSearchFilters()): List<NoteSearchResult> =
        searchInternal(query = query, deckIdFilter = null, limit = limit, filters = filters)

    /** Search strictly within a single notebook [deckId]. */
    fun searchInDeck(deckId: String, query: String, limit: Int = 20, filters: NoteSearchFilters = NoteSearchFilters()): List<NoteSearchResult> =
        searchInternal(query = query, deckIdFilter = deckId, limit = limit, filters = filters)

    private fun searchInternal(
        query: String,
        deckIdFilter: String?,
        limit: Int,
        filters: NoteSearchFilters = NoteSearchFilters()
    ): List<NoteSearchResult> {
        val q = query.trim().lowercase()
        val tagNorm = filters.tag?.let { TagFilterLogic.normalizeTag(it) }?.takeIf { it.isNotEmpty() }
        val kindNorm = filters.kind?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val entries = index.values.filter { e ->
            (deckIdFilter == null || e.deckId == deckIdFilter) &&
                (filters.sinceMs <= 0L || e.updatedAtMs >= filters.sinceMs) &&
                (tagNorm == null || (!e.isLocked && e.tags.any { it.equals(tagNorm, ignoreCase = true) }))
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
            if (field != null && (kindNorm == null || field.equals(kindNorm, ignoreCase = true))) {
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
        invertedIndex.clear()
        allFoldersIndexed.set(false)
        lazyIndexInProgress.set(false)
        indexVersion.incrementAndGet()
    }
}
