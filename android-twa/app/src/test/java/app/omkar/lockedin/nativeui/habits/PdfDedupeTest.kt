package app.omkar.lockedin.nativeui.habits

import app.omkar.lockedin.nativeui.ink.PdfExporter
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfDedupeTest {
    @Test
    fun notesStorageExportDeckToPdfRemovedAndConsolidatedIntoPdfExporter() {
        val notesMethods = NotesStorage::class.java.declaredMethods.map { it.name }
        val exporterMethods = PdfExporter::class.java.declaredMethods.map { it.name }
        assertFalse(notesMethods.contains("exportDeckToPdf"))
        assertTrue(exporterMethods.contains("exportDeckToPdf"))
        assertTrue(exporterMethods.contains("exportNoteToPdf"))
    }
}
