package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.FormulaBankEntryEntity

data class FormulaSprintCard(
    val id: String,
    val subject: String,
    val chapter: String,
    val prompt: String,
    val answer: String
)

data class FormulaSprintSession(
    val cards: List<FormulaSprintCard>,
    val currentIndex: Int = 0,
    val revealed: Boolean = false,
    val gotItIds: Set<String> = emptySet(),
    val missedIds: Set<String> = emptySet(),
    val durationSeconds: Int = FormulaSprintLogic.DEFAULT_DURATION_SECONDS
) {
    val activeCard: FormulaSprintCard?
        get() = cards.getOrNull(currentIndex)

    val isComplete: Boolean
        get() = cards.isEmpty() || currentIndex >= cards.size

    val answeredCount: Int
        get() = gotItIds.size + missedIds.size

    val accuracyPercent: Int
        get() = if (answeredCount == 0) 0 else ((gotItIds.size * 100f) / answeredCount).toInt()
}

/**
 * Pure 5-minute formula sprint engine (v3.3.0.9).
 * Pulls up to 5 masked active-recall cards from the current chapter's formulas/cards.
 */
object FormulaSprintLogic {
    const val DEFAULT_LIMIT = 5
    const val DEFAULT_DURATION_SECONDS = 5 * 60

    /** Masks equation RHS (`F = ma` -> `F = ?`) for active recall when possible. */
    fun maskFormula(raw: String): Pair<String, String> {
        val clean = raw.trim()
        val eqIdx = clean.indexOf('=')
        return if (eqIdx in 1 until clean.lastIndex) {
            val lhs = clean.substring(0, eqIdx).trim()
            "$lhs = ?" to clean
        } else {
            clean to clean
        }
    }

    /**
     * Builds up to [limit] sprint cards, prioritizing [chapterFilter] matches first
     * and falling back to remaining formula bank entries then flashcards.
     */
    fun buildSprintCards(
        formulaEntries: List<FormulaBankEntryEntity>,
        fallbackCards: List<FlashcardItem> = emptyList(),
        chapterFilter: String? = null,
        limit: Int = DEFAULT_LIMIT
    ): List<FormulaSprintCard> {
        if (limit <= 0) return emptyList()
        val chapterKey = chapterFilter?.trim().orEmpty()
        val prioritized = if (chapterKey.isNotEmpty()) {
            val matching = formulaEntries.filter { it.chapter.equals(chapterKey, ignoreCase = true) }
            val others = formulaEntries.filterNot { it.chapter.equals(chapterKey, ignoreCase = true) }
            matching + others
        } else {
            formulaEntries
        }

        val result = ArrayList<FormulaSprintCard>(limit)
        val seenIds = HashSet<String>()

        for (entry in prioritized) {
            if (result.size >= limit) break
            if (!seenIds.add(entry.id)) continue
            val (prompt, answer) = maskFormula(entry.formulaText)
            result += FormulaSprintCard(
                id = entry.id,
                subject = entry.subject,
                chapter = entry.chapter,
                prompt = prompt,
                answer = answer
            )
        }

        if (result.size < limit) {
            for (card in fallbackCards) {
                if (result.size >= limit) break
                if (!seenIds.add(card.id)) continue
                result += FormulaSprintCard(
                    id = card.id,
                    subject = card.subject,
                    chapter = chapterKey.ifBlank { card.sourceTag },
                    prompt = card.front.trim(),
                    answer = card.back.trim()
                )
            }
        }
        return result
    }

    fun startSession(cards: List<FormulaSprintCard>): FormulaSprintSession =
        FormulaSprintSession(cards = cards.take(DEFAULT_LIMIT))

    fun reveal(session: FormulaSprintSession): FormulaSprintSession =
        if (session.isComplete) session else session.copy(revealed = true)

    fun markGotIt(session: FormulaSprintSession): FormulaSprintSession {
        val card = session.activeCard ?: return session
        return session.copy(
            currentIndex = session.currentIndex + 1,
            revealed = false,
            gotItIds = session.gotItIds + card.id,
            missedIds = session.missedIds - card.id
        )
    }

    fun markMissed(session: FormulaSprintSession): FormulaSprintSession {
        val card = session.activeCard ?: return session
        return session.copy(
            currentIndex = session.currentIndex + 1,
            revealed = false,
            missedIds = session.missedIds + card.id,
            gotItIds = session.gotItIds - card.id
        )
    }
}
