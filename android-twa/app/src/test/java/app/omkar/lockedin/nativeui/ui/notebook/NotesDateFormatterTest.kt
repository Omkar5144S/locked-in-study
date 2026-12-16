package app.omkar.lockedin.nativeui.ui.notebook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class NotesDateFormatterTest {

    @Test
    fun zeroOrNegativeTimestampReturnsNoNotesYetWithoutEditedNew() {
        assertEquals("No notes yet", NotesDateFormatter.formatEditedLabel(0L))
        assertEquals("No notes yet", NotesDateFormatter.formatEditedLabel(-5L))
    }

    @Test
    fun validTimestampFormatsCleanlyWithoutDanglingComma() {
        val cal = Calendar.getInstance(TimeZone.getDefault(), Locale.US).apply {
            set(2026, Calendar.DECEMBER, 17, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val label = NotesDateFormatter.formatEditedLabel(cal.timeInMillis, Locale.US)
        assertEquals("Edited Dec 17", label)
        assertFalse(label.endsWith(","))
        assertFalse(label.contains(","))
    }
}
