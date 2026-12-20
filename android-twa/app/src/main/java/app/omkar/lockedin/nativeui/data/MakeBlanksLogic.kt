package app.omkar.lockedin.nativeui.data

/**
 * Milestone E7: Whiteboard Lasso -> 3 Fill-in-the-Blanks active-recall MCQs.
 */
object MakeBlanksLogic {
    const val FALLBACK_OCR = "Couldn't read your writing"
    const val SOURCE_TYPE = "NOTE_BLANKS"
    const val DECK_ID = "blanks"

    data class BlankQuestion(
        val stem: String,
        val options: List<String>,
        val answer: String
    )

    fun prompt(extractedText: String): String =
        "Convert this to 3 fill-in-blank questions. Return MCQs with blanks. " +
            "Format: Q1: ... A) ... B) ... C) ... D) ... Answer: X\n\nContent:\n${extractedText.trim()}"

    fun parseResponse(raw: String): List<BlankQuestion> {
        val text = raw.trim()
        if (text.isEmpty()) return emptyList()
        val blocks = text.split(Regex("(?=Q\\d+[:.])")).map { it.trim() }.filter { it.startsWith("Q") }
        return blocks.mapNotNull { block ->
            val answerMatch = Regex("Answer\\s*:\\s*([A-D])", RegexOption.IGNORE_CASE).find(block)
            val answer = answerMatch?.groupValues?.get(1)?.uppercase().orEmpty()
            val body = block.replace(Regex("Answer\\s*:\\s*[A-D].*", RegexOption.IGNORE_CASE), "").trim()
            val stem = body.substringBefore("A)").replace(Regex("^Q\\d+[:.]\\s*"), "").trim()
            val optA = extractOption(body, "A)", "B)")
            val optB = extractOption(body, "B)", "C)")
            val optC = extractOption(body, "C)", "D)")
            val optD = body.substringAfter("D)", "").trim()
            if (stem.isBlank()) null
            else BlankQuestion(stem, listOfNotNull(optA, optB, optC, optD.takeIf { it.isNotBlank() }), answer)
        }.take(3)
    }

    private fun extractOption(text: String, start: String, end: String): String? {
        if (!text.contains(start)) return null
        val after = text.substringAfter(start)
        return after.substringBefore(end).trim().takeIf { it.isNotBlank() }
    }
}
