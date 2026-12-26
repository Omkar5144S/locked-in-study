package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [PdfExporter] filenames, header validation, and print-template geometry.
 * Note: Robolectric 4.18.1 ships no ShadowPdfDocument (neither shadows-framework nor nativeruntime
 * implements android.graphics.pdf.PdfDocument), so real %PDF- byte emission is device-verified.
 */
class PdfExporterTest {

    @Test
    fun filenames_followTimestampedPdfConvention() {
        val ts = 1766700000000L // deterministic epoch ms
        val noteName = PdfExporter.buildNoteFilename("Mechanics / Laws of Motion", ts)
        assertTrue("Expected Mechanics slug, got $noteName", noteName.startsWith("Mechanics_Laws_of_Motion_"))
        assertTrue("Expected .pdf suffix, got $noteName", noteName.endsWith(".pdf"))

        val formulaName = PdfExporter.buildFormulaSheetFilename("Physics", ts)
        assertTrue("Expected FormulaSheet prefix, got $formulaName", formulaName.startsWith("FormulaSheet_Physics_"))
        assertTrue("Expected .pdf suffix, got $formulaName", formulaName.endsWith(".pdf"))

        val cheatName = PdfExporter.buildCheatSheetFilename("All Subjects", ts)
        assertTrue("Expected CheatSheet prefix, got $cheatName", cheatName.startsWith("CheatSheet_All_Subjects_"))
        assertTrue("Expected .pdf suffix, got $cheatName", cheatName.endsWith(".pdf"))
    }

    @Test
    fun isValidPdfHeader_acceptsStandardHeaderAndRejectsGarbage() {
        assertTrue(PdfExporter.isValidPdfHeader("%PDF-1.4\n".toByteArray(Charsets.US_ASCII)))
        assertFalse(PdfExporter.isValidPdfHeader("NOTPDF".toByteArray(Charsets.US_ASCII)))
        assertFalse(PdfExporter.isValidPdfHeader(ByteArray(0)))
        assertFalse(PdfExporter.isValidPdfHeader("%PDF".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun a4PageTemplateGeometry_generatesCommandsMatchingPrintDimensions() {
        val commands = PageTemplateGeometry.computeCommands(
            template = PageTemplate.CORNELL,
            widthPx = PdfExporter.A4_WIDTH_PT.toFloat(),
            heightPx = PdfExporter.A4_HEIGHT_PT.toFloat(),
            density = 1f
        )
        assertTrue("Cornell template should emit ruled + cue + summary lines", commands.size > 10)
    }
}
