package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class SearchableNoteContent(
    val pageId: String,
    val deckId: String,
    val pageIndex: Int,
    val title: String,
    val textContent: String,
    val ocrContent: String,
    val formulaContent: String,
    val updatedAtMs: Long = 0L,
    val strokeIds: List<UUID> = emptyList()
)

data class NoteSearchResult(
    val pageId: String,
    val deckId: String,
    val pageIndex: Int,
    val title: String,
    val snippet: String,
    val strokeIds: List<UUID> = emptyList()
)

/**
 * v3.4.1.4 G5: In-memory full-text search index fallback (avoids Room v17->v18 FTS4 migration risk).
 * Fast for <500 notes, rebuilt incrementally on load and every [NotesStorage.saveDeck].
 */
object NoteSearchIndex {
    private val index = ConcurrentHashMap<String, SearchableNoteContent>()
    private val allFoldersIndexed = AtomicBoolean(false)
    private val lazyIndexInProgress = AtomicBoolean(false)

    /**
     * v3.4.1.5 G1: Concurrency-safe one-shot lazy indexing across all existing folders.
     * Keeps the in-memory [ConcurrentHashMap] (Room FTS4 remains deferred until 13.json cleanup).
     */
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

    fun indexPage(deckId: String, title: String, pageIndex: Int, page: NotePage) {
        val textContent = page.extraBlocks
            .filterIsInstance<ExtraBlock.TextBlock>()
            .joinToString(" ") { it.content }
        val formulaContent = page.extraBlocks
            .filterIsInstance<ExtraBlock.FormulaBlock>()
            .joinToString(" ") { "${it.displayLatex} ${it.latex}".trim() }
        val boundStrokeIds = page.extraBlocks.flatMap { it.strokeIds }.distinct()
        val entry = SearchableNoteContent(
            pageId = page.pageId,
            deckId = deckId,
            pageIndex = pageIndex,
            title = title,
            textContent = textContent,
            ocrContent = page.recognizedText,
            formulaContent = formulaContent,
            updatedAtMs = page.updatedAtMs,
            strokeIds = boundStrokeIds
        )
        index[page.pageId] = entry
    }

    fun indexDeck(deck: NoteDeck) {
        deck.pages.forEachIndexed { idx, page ->
            indexPage(deck.id, deck.title, idx, page)
        }
    }

    fun removePage(pageId: String) {
        index.remove(pageId)
    }

    fun search(query: String, limit: Int = 20): List<NoteSearchResult> {
        val q = query.trim().lowercase()
        val entries = index.values
        if (q.isEmpty()) {
            return entries
                .sortedByDescending { it.updatedAtMs }
                .take(limit)
                .map { e ->
                    NoteSearchResult(
                        pageId = e.pageId,
                        deckId = e.deckId,
                        pageIndex = e.pageIndex,
                        title = e.title,
                        snippet = buildSnippet(e, ""),
                        strokeIds = e.strokeIds
                    )
                }
        }
        return entries
            .filter { e ->
                e.title.lowercase().contains(q) ||
                    e.textContent.lowercase().contains(q) ||
                    e.ocrContent.lowercase().contains(q) ||
                    e.formulaContent.lowercase().contains(q)
            }
            .sortedByDescending { it.updatedAtMs }
            .take(limit)
            .map { e ->
                NoteSearchResult(
                    pageId = e.pageId,
                    deckId = e.deckId,
                    pageIndex = e.pageIndex,
                    title = e.title,
                    snippet = buildSnippet(e, q),
                    strokeIds = e.strokeIds
                )
            }
    }

    private fun buildSnippet(entry: SearchableNoteContent, queryLower: String): String {
        val candidates = listOf(entry.textContent, entry.formulaContent, entry.ocrContent, entry.title)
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
    }
}
