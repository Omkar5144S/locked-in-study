package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** R2 Step 3: export filename + page-range resolution (pure logic). */
class PdfExportOptionsTest {

    @Test
    fun fileNameUsesFolderTitleAndDate() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 12, 10, 0, 0)
        }
        assertEquals(
            "Physics-Electrostatics-2026-12-12.pdf",
            NotesStorage.exportFileName("Physics", "Electrostatics", cal.timeInMillis)
        )
    }

    @Test
    fun fileNameSlugsWeirdTitles() {
        val name = NotesStorage.exportFileName("Informatics Practices", "Atomic  Structure!! / Lab", 0L)
        assertEquals("Informatics-Practices-Atomic-Structure-Lab-1970-01-01.pdf", name)
    }

    @Test
    fun rangeDefaultsToWholeNotebook() {
        assertEquals(0..9, NotesStorage.resolveExportRange(10, NotesStorage.PdfExportOptions()))
    }

    @Test
    fun rangeClampsToBounds() {
        assertEquals(
            0..9,
            NotesStorage.resolveExportRange(10, NotesStorage.PdfExportOptions(firstPage = -5, lastPage = 99))
        )
        assertEquals(
            4..4,
            NotesStorage.resolveExportRange(10, NotesStorage.PdfExportOptions(firstPage = 4, lastPage = 4))
        )
        assertEquals(
            0..0,
            NotesStorage.resolveExportRange(0, NotesStorage.PdfExportOptions(firstPage = 3, lastPage = 7))
        )
    }
}
