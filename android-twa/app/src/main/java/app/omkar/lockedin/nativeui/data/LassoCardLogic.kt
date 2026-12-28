package app.omkar.lockedin.nativeui.data

import java.security.MessageDigest

/**
 * Pure JVM helper for creating idempotent flashcards from notebook lasso selections
 * (Milestone B3). Uses `sourceType = "NOTE_LASSO"` and saves via `RevisionDeckStore.addAutoCard`.
 */
object LassoCardLogic {
    const val SOURCE_TYPE_NOTE_LASSO = "NOTE_LASSO"
    const val LASSO_DECK_ID = "note_lasso"
    const val LASSO_DECK_TITLE = "Notebook Flashcards"
    const val BACK_PLACEHOLDER = "Tap to add answer"

    fun computeSourceId(noteId: String, strokeIds: Collection<String>): String {
        val canonical = buildString {
            append(noteId)
            append('|')
            append(strokeIds.sorted().joinToString(","))
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(16)
        return "lasso_$hex"
    }

    fun fallbackFrontText(strokeCount: Int): String =
        if (strokeCount == 1) "Lasso note (1 stroke)" else "Lasso note ($strokeCount strokes)"

    fun buildDraftCard(
        noteId: String,
        subject: String,
        extractedText: String,
        backText: String = "",
        strokeIds: Collection<String>,
        noteTitle: String = "Notebook",
        deckId: String = LASSO_DECK_ID,
        sourceNoteId: String? = noteId.takeIf { it.isNotBlank() },
        sourcePageId: String? = null
    ): FlashcardItem {
        val sourceId = computeSourceId(noteId, strokeIds)
        val trimmedFront = extractedText.trim().ifBlank { fallbackFrontText(strokeIds.size) }
        val trimmedBack = backText.trim()
        val normalizedStrokeIds = strokeIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { null }
        return FlashcardItem(
            id = sourceId,
            deckId = deckId,
            subject = subject.ifBlank { "General" },
            front = trimmedFront,
            back = trimmedBack,
            sourceTag = "Lasso · ${noteTitle.ifBlank { "Notebook" }}",
            sourceId = sourceId,
            sourceType = SOURCE_TYPE_NOTE_LASSO,
            sourceNoteId = sourceNoteId?.trim()?.takeIf { it.isNotEmpty() },
            sourcePageId = sourcePageId?.trim()?.takeIf { it.isNotEmpty() },
            sourceBlockId = null,
            sourceStrokeIds = normalizedStrokeIds
        )
    }
}
