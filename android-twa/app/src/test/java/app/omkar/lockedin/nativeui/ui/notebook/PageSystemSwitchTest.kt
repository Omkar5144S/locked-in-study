package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NotebookCanvasFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.5.42 G1 tests:
 * - Guards `NativeMainActivity.kt` wiring of `onSetCanvasFormat` into `ProNotebookStudio`
 *   (missing parameter silently defaulted to `{}` in v3.5.34–v3.5.41).
 * - Verifies `NotebookScreen.kt` `PaperAndGridDialog` uses `attachedVm.setCanvasFormat(fmt)` fallback.
 * - Verifies `LockedInChip` places `.hapticClickable` before `.padding(...)` so the full pill is tappable.
 * - Verifies `NotebookViewModel.setCanvasFormat` syncs both `activeDeck` and `decks` list.
 * - Verifies `NotebookCanvasFormat` persistence round-trip and `isInfiniteCanvas` switching across page flips.
 */
class PageSystemSwitchTest {

    private fun resolveRepoFile(relativeFromAndroidApp: String): File = listOf(
        File(relativeFromAndroidApp),
        File("android-twa/app/$relativeFromAndroidApp")
    ).first { it.exists() }

    @Test
    fun mainActivityWiresSetCanvasFormatIntoProNotebookStudio() {
        val mainActivity = resolveRepoFile("src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt").readText()
        assertTrue(
            "NativeMainActivity must wire onSetCanvasFormat = notebookViewModel::setCanvasFormat",
            mainActivity.contains("onSetCanvasFormat = notebookViewModel::setCanvasFormat")
        )
        assertTrue(
            "NativeMainActivity must wire onMovePage = notebookViewModel::moveNotePage",
            mainActivity.contains("onMovePage = notebookViewModel::moveNotePage")
        )
        assertTrue(
            "NativeMainActivity must wire onSetPageTemplateAt = notebookViewModel::setPageTemplateAt",
            mainActivity.contains("onSetPageTemplateAt = notebookViewModel::setPageTemplateAt")
        )
    }

    @Test
    fun paperAndGridDialogAndChipClickTargetAreProperlyWired() {
        val notebookScreen = resolveRepoFile("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt").readText()
        assertTrue(
            "PaperAndGridDialog must call attachedVm.setCanvasFormat(fmt) when attached",
            notebookScreen.contains("if (attachedVm != null) attachedVm.setCanvasFormat(fmt) else onSetCanvasFormat(fmt)")
        )

        val components = resolveRepoFile("src/main/java/app/omkar/lockedin/nativeui/ui/theme/LockedInComponents.kt").readText()
        val chipBlock = components.substringAfter("fun LockedInChip(").substringBefore("verticalAlignment = Alignment.CenterVertically")
        val clickIdx = chipBlock.indexOf("hapticClickable")
        val padIdx = chipBlock.indexOf(".padding(")
        assertTrue("LockedInChip must attach hapticClickable", clickIdx >= 0)
        assertTrue("LockedInChip hapticClickable must precede padding so full pill is tappable", clickIdx < padIdx)
    }

    @Test
    fun setCanvasFormatSyncsActiveDeckAndDecksListAcrossPageFlips() {
        val vmSrc = resolveRepoFile("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt").readText()
        val fnBlock = vmSrc.substringAfter("fun setCanvasFormat(").substringBefore("private fun currentCommandState()")
        assertTrue("setCanvasFormat must persist deck via NotesStorage.saveDeck", fnBlock.contains("NotesStorage.saveDeck"))
        assertTrue("setCanvasFormat must update activeDeck", fnBlock.contains("activeDeck = updatedDeck"))
        assertTrue("setCanvasFormat must also update decks list", fnBlock.contains("decks = it.decks.map"))

        val p1 = NotePage(pageId = "p1")
        val p2 = NotePage(pageId = "p2")
        val a4Deck = NoteDeck(
            id = "deck-1",
            folderName = "JEE",
            title = "Physics",
            canvasFormat = NotebookCanvasFormat.A4_PORTRAIT,
            pages = listOf(p1, p2),
            currentPageIndex = 0
        )
        assertFalse(a4Deck.isInfiniteCanvas)

        // Tap-to-switch A4 Portrait -> Infinite Board
        val infiniteDeck = a4Deck.copy(canvasFormat = NotebookCanvasFormat.fromId(NotebookCanvasFormat.INFINITE_BOARD.id))
        assertTrue(infiniteDeck.isInfiniteCanvas)
        assertEquals(NotebookCanvasFormat.INFINITE_BOARD, infiniteDeck.canvasFormat)

        // Mode persists across page flips (p1 -> p2 -> p1)
        val flippedToP2 = infiniteDeck.copy(currentPageIndex = 1)
        assertTrue(flippedToP2.isInfiniteCanvas)
        assertEquals(NotebookCanvasFormat.INFINITE_BOARD, flippedToP2.canvasFormat)

        // Tap-to-switch back Infinite Board -> A4 Landscape
        val landscapeDeck = flippedToP2.copy(canvasFormat = NotebookCanvasFormat.fromId(NotebookCanvasFormat.A4_LANDSCAPE.id))
        assertFalse(landscapeDeck.isInfiniteCanvas)
        assertEquals(NotebookCanvasFormat.A4_LANDSCAPE, landscapeDeck.canvasFormat)

        // Round-trip every format id
        for (fmt in NotebookCanvasFormat.entries) {
            assertEquals(fmt, NotebookCanvasFormat.fromId(fmt.id))
            assertEquals(fmt == NotebookCanvasFormat.INFINITE_BOARD, a4Deck.copy(canvasFormat = fmt).isInfiniteCanvas)
        }
    }
}
