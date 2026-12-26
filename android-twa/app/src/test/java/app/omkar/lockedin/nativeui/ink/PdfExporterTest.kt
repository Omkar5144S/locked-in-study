package app.omkar.lockedin.nativeui.ink

import android.content.Context
import org.robolectric.RuntimeEnvironment
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PdfExporterTest {

    private fun context(): Context = RuntimeEnvironment.getApplication()

    @Test
    fun exportNoteToPdf_producesNonEmptyPdfWithHeader() {
        val page = NotePage(
            pageId = "p_pdf",
            template = PageTemplate.CORNELL.name,
            strokes = listOf(
                SharedStroke(
                    id = "s1",
                    colorArgb = 0xFF0F172AL,
                    thickness = 3f,
                    points = listOf(
                        NormalizedPoint(0.1f, 0.2f),
                        NormalizedPoint(0.3f, 0.3f),
                        NormalizedPoint(0.5f, 0.25f)
                    )
                )
            ),
            extraBlocks = listOf(
                ExtraBlock.TextBlock(id = "t1", content = "Newton second law notes"),
                ExtraBlock.FormulaBlock(id = "f1", latex = "F = ma", displayLatex = "F = ma")
            )
        )
        val outFile = File(context().cacheDir, PdfExporter.buildNoteFilename("Mechanics Test"))
        val ok = PdfExporter.exportNoteToPdf(context(), page, outFile, title = "Mechanics Test")
        assertTrue("exportNoteToPdf should succeed", ok)
        assertTrue("PDF should exist and be non-empty", outFile.exists() && outFile.length() > 100L)
        val header = outFile.inputStream().use { ins ->
            val buf = ByteArray(5)
            ins.read(buf)
            String(buf, Charsets.US_ASCII)
        }
        assertTrue("Expected %PDF- header, got $header", header.startsWith("%PDF-"))
        outFile.delete()
    }

    @Test
    fun exportFormulaSheetToPdf_producesNonEmptyPdf() {
        val formulas = (1..18).map { i ->
            ExtraBlock.FormulaBlock(
                id = "f_$i",
                latex = "E_$i = mc^2 + $i",
                displayLatex = "E_$i = mc² + $i",
                subject = "Physics",
                chapter = "Modern Physics"
            )
        }
        val outFile = File(context().cacheDir, PdfExporter.buildFormulaSheetFilename("Physics"))
        val ok = PdfExporter.exportFormulaSheetToPdf(context(), formulas, outFile, subject = "Physics")
        assertTrue("exportFormulaSheetToPdf should succeed", ok)
        assertTrue("Formula PDF should be non-empty", outFile.exists() && outFile.length() > 100L)
        val header = outFile.inputStream().use { ins ->
            val buf = ByteArray(5)
            ins.read(buf)
            String(buf, Charsets.US_ASCII)
        }
        assertTrue("Expected %PDF- header, got $header", header.startsWith("%PDF-"))
        outFile.delete()
    }
}
