package app.omkar.lockedin.nativeui.ai

import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.data.ErrorReasonTag
import app.omkar.lockedin.nativeui.data.ErrorTagSpacedReview
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.focus.MicroRetroRecord

/**
 * Compact, read-only snapshot of student study state for Sensei (v3.4.0 prep).
 */
data class SenseiContextSnapshot(
    val chaptersPracticeOnly: List<String> = emptyList(),
    val dueErrorCount: Int = 0,
    val topErrorTags: List<Pair<ErrorReasonTag, Int>> = emptyList(),
    val recentRetros: List<MicroRetroRecord> = emptyList()
) {
    val isEmpty: Boolean
        get() = chaptersPracticeOnly.isEmpty() && dueErrorCount == 0 && recentRetros.isEmpty()
}

/**
 * Pure, read-only, token-efficient context assembler for Sensei (v3.3.0.9.4 / v3.4.0 prep).
 * Reads chapter stages, due [ErrorTagSpacedReview] cards, and latest [MicroRetroRecord]s
 * without mutating any store or altering existing Sensei prompts.
 */
object SenseiContextAssembler {
    const val MAX_CHAPTERS = 8
    const val MAX_ERROR_TAGS = 3
    const val MAX_RETROS = 3
    const val MAX_NOTE_CHARS = 80

    fun snapshot(
        chapterStages: Map<String, ChapterStage> = emptyMap(),
        cards: List<FlashcardItem> = emptyList(),
        retros: List<MicroRetroRecord> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): SenseiContextSnapshot {
        val practiceOnly = chapterStages.entries
            .asSequence()
            .filter { (id, stage) ->
                id.isNotBlank() && stage == ChapterStage.LECTURES_DONE_PRACTICE_LEFT
            }
            .map { it.key.trim() }
            .distinct()
            .sorted()
            .take(MAX_CHAPTERS)
            .toList()

        val dueCountsByTag = ErrorTagSpacedReview.dueCountByTag(cards, nowMs)
        val totalDue = dueCountsByTag.values.sum()
        val topTags = dueCountsByTag.entries
            .sortedWith(compareByDescending<Map.Entry<ErrorReasonTag, Int>> { it.value }.thenBy { it.key.wire })
            .take(MAX_ERROR_TAGS)
            .map { it.key to it.value }

        val latestRetros = retros
            .sortedByDescending { it.timestampMs }
            .take(MAX_RETROS)

        return SenseiContextSnapshot(
            chaptersPracticeOnly = practiceOnly,
            dueErrorCount = totalDue,
            topErrorTags = topTags,
            recentRetros = latestRetros
        )
    }

    /**
     * Builds a compact context block suitable for prepending/appending to Sensei system prompts.
     * Returns an empty string when there is no signal so prompts stay zero-bloat.
     */
    fun assemble(
        chapterStages: Map<String, ChapterStage> = emptyMap(),
        cards: List<FlashcardItem> = emptyList(),
        retros: List<MicroRetroRecord> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): String = formatBlock(snapshot(chapterStages, cards, retros, nowMs))

    fun formatBlock(snapshot: SenseiContextSnapshot): String {
        if (snapshot.isEmpty) return ""

        val lines = mutableListOf<String>()
        lines += "[Student Context]"

        if (snapshot.chaptersPracticeOnly.isNotEmpty()) {
            val joined = snapshot.chaptersPracticeOnly.joinToString(", ")
            lines += "Lectures done (skip L1, focus on PYQs/practice): $joined"
        }

        if (snapshot.dueErrorCount > 0) {
            val tagSummary = if (snapshot.topErrorTags.isEmpty()) {
                ""
            } else {
                " (" + snapshot.topErrorTags.joinToString(", ") { (tag, count) ->
                    "${tag.wire}=$count"
                } + ")"
            }
            lines += "Due error retries: ${snapshot.dueErrorCount}$tagSummary"
        }

        if (snapshot.recentRetros.isNotEmpty()) {
            val retroSummary = snapshot.recentRetros.joinToString("; ") { retro ->
                val cleanNote = retro.note
                    .replace('\n', ' ')
                    .replace('\r', ' ')
                    .trim()
                    .take(MAX_NOTE_CHARS)
                if (cleanNote.isEmpty()) {
                    retro.rating.wireValue
                } else {
                    "${retro.rating.wireValue}: $cleanNote"
                }
            }
            lines += "Recent retros: $retroSummary"
        }

        return lines.joinToString("\n")
    }

    /**
     * Additive helper for v3.4.0 callers. Preserves [baseSystemPrompt] verbatim when
     * [contextBlock] is blank.
     */
    fun appendToSystemPrompt(baseSystemPrompt: String, contextBlock: String): String {
        val cleanContext = contextBlock.trim()
        if (cleanContext.isEmpty()) return baseSystemPrompt
        val cleanBase = baseSystemPrompt.trimEnd()
        return if (cleanBase.isEmpty()) cleanContext else "$cleanBase\n\n$cleanContext"
    }
}
