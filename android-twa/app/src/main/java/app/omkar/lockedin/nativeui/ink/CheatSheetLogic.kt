package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck

/**
 * v3.4.1.5 G6: Exam Eve cheat sheet aggregation, filtering, and chapter grouping.
 * Collects all Text, Formula, and Image blocks marked `isOnRevisionSheet == true`.
 */
object CheatSheetLogic {

    fun collectCheatSheetEntries(decks: List<NoteDeck>): List<CheatSheetEntry> {
        val entries = ArrayList<CheatSheetEntry>()
        for (deck in decks) {
            val defaultSubject = deck.folderName.takeIf { it.isNotBlank() }
            val defaultChapter = deck.title.takeIf { it.isNotBlank() }
            deck.pages.forEachIndexed { pageIdx, page ->
                for (block in page.extraBlocks) {
                    when (block) {
                        is ExtraBlock.TextBlock -> if (block.isOnRevisionSheet) {
                            entries.add(
                                CheatSheetEntry(
                                    blockId = block.id,
                                    type = ExtraBlock.TYPE_TEXT,
                                    content = block.content.trim(),
                                    subject = defaultSubject,
                                    chapter = defaultChapter,
                                    noteTitle = deck.title,
                                    deckId = deck.id,
                                    pageIndex = pageIdx
                                )
                            )
                        }
                        is ExtraBlock.FormulaBlock -> if (block.isOnRevisionSheet) {
                            entries.add(
                                CheatSheetEntry(
                                    blockId = block.id,
                                    type = ExtraBlock.TYPE_FORMULA,
                                    content = block.displayLatex.ifBlank { block.latex }.trim(),
                                    subject = block.subject?.takeIf { it.isNotBlank() } ?: defaultSubject,
                                    chapter = block.chapter?.takeIf { it.isNotBlank() } ?: defaultChapter,
                                    noteTitle = deck.title,
                                    deckId = deck.id,
                                    pageIndex = pageIdx
                                )
                            )
                        }
                        is ExtraBlock.ImageBlock -> if (block.isOnRevisionSheet) {
                            entries.add(
                                CheatSheetEntry(
                                    blockId = block.id,
                                    type = ExtraBlock.TYPE_IMAGE,
                                    content = deck.title,
                                    subject = defaultSubject,
                                    chapter = defaultChapter,
                                    noteTitle = deck.title,
                                    deckId = deck.id,
                                    pageIndex = pageIdx,
                                    imageUri = block.uri
                                )
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }
        return entries.sortedWith(
            compareBy<CheatSheetEntry>(
                { it.subject.orEmpty().lowercase() },
                { it.chapter.orEmpty().lowercase() },
                { it.noteTitle.lowercase() },
                { it.pageIndex }
            )
        )
    }

    fun collectSubjects(entries: List<CheatSheetEntry>): List<String> =
        entries.mapNotNull { it.subject?.trim()?.takeIf(String::isNotEmpty) }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }

    fun filterBySubject(entries: List<CheatSheetEntry>, subject: String?): List<CheatSheetEntry> {
        val clean = subject?.trim().orEmpty()
        if (clean.isEmpty() || clean.equals("All", ignoreCase = true)) return entries
        return entries.filter { it.subject.equals(clean, ignoreCase = true) }
    }

    fun groupByChapter(entries: List<CheatSheetEntry>): Map<String, List<CheatSheetEntry>> =
        entries.groupBy { entry ->
            entry.chapter?.takeIf { it.isNotBlank() }
                ?: entry.noteTitle.takeIf { it.isNotBlank() }
                ?: "General"
        }
}
