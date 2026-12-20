package app.omkar.lockedin.nativeui.data

/**
 * Milestone F8: Note Structuring (BYOK AI).
 * Converts messy pasted/selected notes into a structured markdown outline.
 */
object NoteStructuringLogic {

    data class StructuredNote(
        val title: String,
        val markdown: String
    )

    fun isAvailable(hasByokKey: Boolean): Boolean = hasByokKey

    fun prompt(rawText: String): String =
        "Convert this into a structured outline. Use headings, bullets, examples. " +
            "Preserve all facts. Output markdown.\n\n${rawText.trim().take(6000)}"

    fun parse(markdown: String, fallbackTitle: String = "Structured Note"): StructuredNote {
        val clean = markdown.trim()
        val firstHeading = clean.lines()
            .firstOrNull { it.trimStart().startsWith("#") }
            ?.trimStart('#', ' ')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        return StructuredNote(
            title = firstHeading ?: fallbackTitle,
            markdown = clean
        )
    }
}
