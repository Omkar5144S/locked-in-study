package app.omkar.lockedin.nativeui.data

/**
 * S2: WhatsApp / external app IN/OUT routing and safe share text templates.
 * Pure Kotlin for deterministic JVM unit testing.
 */
enum class ShareInTarget {
    AI_DOUBT_EXPLAIN,
    PYQ_IMPORT,
    PHOTO_QUESTION,
    DOCUMENT_IMPORT_PDF,
    IGNORE
}

object ShareInRouter {
    const val ACTION_SEND = "android.intent.action.SEND"
    const val ACTION_SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE"

    fun route(action: String?, mimeType: String?, sharedText: String?): ShareInTarget {
        val mime = mimeType?.lowercase()?.trim().orEmpty()
        return when (action) {
            ACTION_SEND -> when {
                mime.startsWith("image/") -> ShareInTarget.PHOTO_QUESTION
                mime == "application/pdf" -> ShareInTarget.DOCUMENT_IMPORT_PDF
                mime == "text/plain" || mime.startsWith("text/") -> {
                    val text = sharedText?.trim().orEmpty()
                    if (text.isEmpty()) ShareInTarget.IGNORE
                    else if (looksLikeQuestion(text)) ShareInTarget.PYQ_IMPORT
                    else ShareInTarget.AI_DOUBT_EXPLAIN
                }
                else -> ShareInTarget.IGNORE
            }
            ACTION_SEND_MULTIPLE -> when {
                mime.startsWith("image/") -> ShareInTarget.PHOTO_QUESTION
                mime == "application/pdf" -> ShareInTarget.DOCUMENT_IMPORT_PDF
                else -> ShareInTarget.IGNORE
            }
            else -> ShareInTarget.IGNORE
        }
    }

    /** Heuristic: text containing a question mark, MCQ options, or exam keywords routes to PYQ import. */
    fun looksLikeQuestion(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        val hasMcqOptions = Regex("""(\(\s*[a-d]\s*\)|\b[a-d]\s*[.)])\s+\S+""", RegexOption.IGNORE_CASE)
            .findAll(trimmed)
            .count() >= 2
        if (hasMcqOptions) return true
        if (trimmed.contains("?") && (lower.contains("find") || lower.contains("calculate") || lower.contains("which") || lower.contains("what is") || lower.contains("pyq") || lower.contains("jee") || lower.contains("neet"))) {
            return true
        }
        return lower.contains("pyq:") || lower.startsWith("q.") || lower.startsWith("q:")
    }

    fun conceptOfTheDayShareText(title: String, chapter: String, summary: String): String = buildString {
        append("Concept of the Day: ").append(title.trim())
        if (chapter.isNotBlank()) append(" (").append(chapter.trim()).append(")")
        if (summary.isNotBlank()) append("\n\n").append(summary.trim())
        append("\n\nvia LockedIn Study")
    }

    fun streakShareText(streakDays: Int): String {
        val days = streakDays.coerceAtLeast(0)
        return "I'm on a $days-day study streak on LockedIn Study!"
    }

    fun mockResultShareText(scoreText: String, accuracyPct: Int): String {
        val pct = accuracyPct.coerceIn(0, 100)
        return "Mock test result: ${scoreText.trim()} ($pct% accuracy) via LockedIn"
    }
}
