package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BulkImportExportLogicTest {
    @Test
    fun detectsFormatsAndRoundTripsCsv() {
        assertEquals(BulkImportExportLogic.Format.ANKI_APKG, BulkImportExportLogic.detectFormat("jee.apkg"))
        assertEquals(BulkImportExportLogic.Format.LOCKEDIN_JSON, BulkImportExportLogic.detectFormat("backup.json"))
        assertEquals(BulkImportExportLogic.Format.CSV, BulkImportExportLogic.detectFormat("cards.csv"))

        val cards = listOf(
            BulkImportExportLogic.CardRow("What is F?", "m*a, in Newtons", "Physics"),
            BulkImportExportLogic.CardRow("pH of water", "7", "Chemistry")
        )
        val csv = BulkImportExportLogic.exportCsv(cards)
        val parsed = BulkImportExportLogic.parseCsv(csv)
        assertEquals(2, parsed.size)
        assertEquals("m*a, in Newtons", parsed[0].back)
        assertEquals("7", parsed[1].back)
    }
}
