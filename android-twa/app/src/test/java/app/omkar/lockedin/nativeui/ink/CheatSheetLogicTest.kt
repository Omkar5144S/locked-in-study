package app.omkar.lockedin.nativeui.ink

import android.content.Context
import org.robolectric.RuntimeEnvironment
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CheatSheetLogicTest {

    @Test
    fun collectsOnlyStarredBlocksGroupsByChapterAndExportsPdf() {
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

        val ctx: Context = RuntimeEnvironment.getApplication()
        val outFile = File(ctx.cacheDir, PdfExporter.buildCheatSheetFilename("All"))
        val ok = PdfExporter.exportCheatSheetToPdf(ctx, entries, outFile, subject = "All Subjects")
        assertTrue("exportCheatSheetToPdf should succeed", ok)
        assertTrue("Cheat sheet PDF should be non-empty", outFile.exists() && outFile.length() > 100L)
        outFile.delete()
    }
}
