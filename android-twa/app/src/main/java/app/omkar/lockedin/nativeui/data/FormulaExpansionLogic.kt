package app.omkar.lockedin.nativeui.data

/**
 * Milestone I-20: AI-suggested related formulas for the Formula Bank with deduplication.
 */
object FormulaExpansionLogic {

    data class FormulaSuggestion(
        val formulaText: String,
        val chapter: String,
        val subject: String
    )

    fun prompt(formulaText: String, chapter: String, subject: String): String =
        "Given the $subject ($chapter) formula '$formulaText', suggest 2 to 4 closely related exam formulas. " +
            "Return one formula per line, plain text only, no numbering or commentary."

    fun parseSuggestions(raw: String, chapter: String, subject: String): List<FormulaSuggestion> =
        raw.lineSequence()
            .map { line ->
                line.trim()
                    .removePrefix("-").removePrefix("*").removePrefix("•")
                    .replace(Regex("""^\d+[.)]\s*"""), "")
                    .trim()
            }
            .filter { it.length in 3..140 && !it.startsWith("```") }
            .distinctBy { normalizeKey(it) }
            .take(4)
            .map { FormulaSuggestion(it, chapter, subject) }
            .toList()

    fun dedupe(
        existingFormulas: Collection<String>,
        candidates: List<FormulaSuggestion>
    ): List<FormulaSuggestion> {
        val seen = existingFormulas.map(::normalizeKey).toHashSet()
        return candidates.filter { seen.add(normalizeKey(it.formulaText)) }
    }

    private fun normalizeKey(text: String): String =
        text.lowercase().replace(Regex("""\s+"""), "").trim()
}
