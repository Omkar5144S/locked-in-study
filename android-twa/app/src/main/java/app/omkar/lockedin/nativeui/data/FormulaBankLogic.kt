package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.FormulaBankEntryEntity

/**
 * Milestone D3: Forgot Formula Auto-Bank.
 *
 * Pure mapping from a wrongly-tagged PYQ to a formula card. The Room DAO
 * dedups by primary key ([entryId] is stable per question), so re-tagging the
 * same question never duplicates a card.
 */
object FormulaBankLogic {

    fun entryId(sourceId: String): String = "formula_$sourceId"

    /** Non-null only for a FORGOT_FORMULA tag on a question with a solution. */
    fun draftFor(
        question: PyqQuestion,
        chip: MistakeErrorClass,
        nowMs: Long
    ): FormulaBankEntryEntity? {
        if (chip != MistakeErrorClass.FORGOT_FORMULA) return null
        val text = question.solution.trim()
        if (text.isEmpty()) return null
        return FormulaBankEntryEntity(
            id = entryId(question.id),
            subject = question.subject,
            chapter = question.chapter,
            formulaText = text,
            sourceId = question.id,
            createdAt = nowMs
        )
    }

    /** Subject -> newest-first cards, subjects alphabetical. */
    fun groupBySubject(entries: List<FormulaBankEntryEntity>): Map<String, List<FormulaBankEntryEntity>> =
        entries
            .sortedWith(compareBy({ it.subject }, { -it.createdAt }))
            .groupBy { it.subject }

    fun search(entries: List<FormulaBankEntryEntity>, query: String): List<FormulaBankEntryEntity> {
        val q = query.trim()
        if (q.isEmpty()) return entries
        return entries.filter {
            it.formulaText.contains(q, ignoreCase = true) ||
                it.chapter.contains(q, ignoreCase = true) ||
                it.subject.contains(q, ignoreCase = true)
        }
    }
}
