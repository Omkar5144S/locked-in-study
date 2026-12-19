package app.omkar.lockedin.nativeui.data

/** Milestone C12: adaptive break suggestion after a completed session. */
object AdaptiveBreakLogic {
    fun suggestBreakMinutes(sessionMinutes: Int): Int? = when {
        sessionMinutes < 25 -> null
        sessionMinutes < 50 -> 5
        sessionMinutes < 90 -> 10
        else -> 15
    }

    fun suggestionText(sessionMinutes: Int): String? =
        suggestBreakMinutes(sessionMinutes)?.let { "Nice work — take $it min?" }

    fun canStartBreak(sessionMinutes: Int): Boolean = suggestBreakMinutes(sessionMinutes) != null
}
