package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [CheatSheetLogic] aggregation, subject filtering, chapter grouping,
 * and filename format sanity. Real %PDF- byte emission via android.graphics.pdf.PdfDocument
 * is device-verified because Robolectric 4.18.1 ships no ShadowPdfDocument.
 */
class CheatSheetLogicTest {

    @Test
    fun collectsOnlyStarredBlocksAndGroupsByChapter() {
        val d1 = NoteDeck(
            id = "d1",
            folderName = "Physics",
            title = "Electrostatics",
            pages = listOf(
                NotePage(
                    pageId = "p1",
                    extraBlocks = listOf(
                        ExtraBlock.TextBlock(id = "t1", content = "Gauss law summary", isOnRevisionSheet = true),
                        ExtraBlock.TextBlock(id = "t_skip", content = "Rough draft", isOnRevisionSheet = false),
                        ExtraBlock.FormulaBlock(id = "f1", latex = "E = kq/r^2", displayLatex = "E = kq/r²", isOnRevisionSheet = true)
                    )
                )
            )
        )
        val d2 = NoteDeck(
            id = "d2",
            folderName = "Chemistry",
            title = "Thermodynamics",
            pages = listOf(
                NotePage(
                    pageId = "p2",
                    extraBlocks = listOf(
                        ExtraBlock.ImageBlock(id = "i1", uri = "/nonexistent/diag.webp", isOnRevisionSheet = true)
                    )
                )
            )
        )

        val entries = CheatSheetLogic.collectCheatSheetEntries(listOf(d1, d2))
        assertEquals(3, entries.size)

        val subjects = CheatSheetLogic.collectSubjects(entries)
        assertEquals(listOf("Chemistry", "Physics"), subjects)

        val phyOnly = CheatSheetLogic.filterBySubject(entries, "Physics")
        assertEquals(2, phyOnly.size)

        val grouped = CheatSheetLogic.groupByChapter(entries)
        assertEquals(2, grouped.size)
        assertEquals(2, grouped["Electrostatics"]?.size)
        assertEquals(1, grouped["Thermodynamics"]?.size)

        val filename = PdfExporter.buildCheatSheetFilename("All Subjects")
        assertTrue(filename.startsWith("CheatSheet_All_Subjects_") && filename.endsWith(".pdf"))
    }
}
