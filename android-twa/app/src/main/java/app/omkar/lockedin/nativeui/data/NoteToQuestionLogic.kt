package app.omkar.lockedin.nativeui.data

import java.security.MessageDigest

/**
 * Milestone D4: Note -> Question.
 *
 * Sibling of [LassoCardLogic] for notebook text selections. Uses
 * `sourceType = "NOTE_TEXT"` and the spec sourceId shape
 * `note_<noteId>_<selectionHash>`, so re-saving the same selection dedups
 * through [RevisionDeckStore.addAutoCard].
 */
object NoteToQuestionLogic {
    const val SOURCE_TYPE_NOTE_TEXT = "NOTE_TEXT"

    fun computeSelectionHash(text: String, strokeIds: Collection<String>): String {
        val canonical = buildString {
            append(text.trim())
            append('|')
            append(strokeIds.sorted().joinToString(","))
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(16)
    }

    fun computeSourceId(noteId: String, selectionHash: String): String =
        "note_${noteId}_$selectionHash"

    fun buildCard(
        noteId: String,
        subject: String,
        selectedText: String,
        backText: String = "",
        strokeIds: Collection<String>,
        noteTitle: String = "Notebook",
        deckId: String = LassoCardLogic.LASSO_DECK_ID,
        sourceNoteId: String? = noteId.takeIf { it.isNotBlank() },
        sourcePageId: String? = null,
        sourceBlockId: String? = null
    ): FlashcardItem {
        val hash = computeSelectionHash(selectedText, strokeIds)
        val sourceId = computeSourceId(noteId, hash)
        val normalizedStrokeIds = strokeIds
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .ifEmpty { null }
        return FlashcardItem(
            id = sourceId,
            deckId = deckId,
            subject = subject.ifBlank { "General" },
            front = selectedText.trim(),
            back = backText.trim(),
            sourceTag = "Note · ${noteTitle.ifBlank { "Notebook" }}",
            sourceId = sourceId,
            sourceType = SOURCE_TYPE_NOTE_TEXT,
            sourceNoteId = sourceNoteId?.trim()?.takeIf { it.isNotEmpty() },
            sourcePageId = sourcePageId?.trim()?.takeIf { it.isNotEmpty() },
            sourceBlockId = sourceBlockId?.trim()?.takeIf { it.isNotEmpty() },
            sourceStrokeIds = normalizedStrokeIds
        )
    }
}
