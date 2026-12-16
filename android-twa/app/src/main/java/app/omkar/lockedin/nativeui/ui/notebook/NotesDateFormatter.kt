package app.omkar.lockedin.nativeui.ui.notebook

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure-JVM date/edited label formatter for Notebook shelf cards.
 */
object NotesDateFormatter {
    fun formatEditedLabel(lastEditedMs: Long, locale: Locale = Locale.US): String {
        if (lastEditedMs <= 0L) return "No notes yet"
        val dateText = SimpleDateFormat("MMM d", locale).format(Date(lastEditedMs))
        return "Edited $dateText"
    }
}
