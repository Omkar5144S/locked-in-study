package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class NoteSearchIndexLazyTest {

    @Test
    fun ensureAllFoldersIndexedLazy_indexesAllFoldersOnceAndResetsOnClear() {
        NoteSearchIndex.clear()
        val loads = AtomicInteger(0)
        val loader = {
            loads.incrementAndGet()
            listOf(
                NoteDeck(
                    id = "d_phy",
                    folderName = "Physics",
                    title = "Optics",
                    pages = listOf(
                        NotePage(
                            pageId = "p_phy",
                            extraBlocks = listOf(ExtraBlock.TextBlock(id = "t_phy", content = "Snell refraction law"))
                        )
                    )
                ),
                NoteDeck(
                    id = "d_chem",
                    folderName = "Chemistry",
                    title = "Equilibrium",
                    pages = listOf(
                        NotePage(
                            pageId = "p_chem",
                            extraBlocks = listOf(ExtraBlock.FormulaBlock(id = "f_chem", latex = "Kp = Kc(RT)^dn"))
                        )
                    )
                )
            )
        }

        assertFalse(NoteSearchIndex.isAllFoldersIndexed())
        assertTrue(NoteSearchIndex.ensureAllFoldersIndexedLazy(loader))
        assertTrue(NoteSearchIndex.isAllFoldersIndexed())
        assertEquals(1, loads.get())

        // Second call is a no-op
        assertFalse(NoteSearchIndex.ensureAllFoldersIndexedLazy(loader))
        assertEquals(1, loads.get())

        assertEquals(1, NoteSearchIndex.search("refraction").size)
        assertEquals(1, NoteSearchIndex.search("Kc").size)

        // clear() resets lazy flag so re-indexing works
        NoteSearchIndex.clear()
        assertFalse(NoteSearchIndex.isAllFoldersIndexed())
        assertTrue(NoteSearchIndex.ensureAllFoldersIndexedLazy(loader))
        assertEquals(2, loads.get())

        NoteSearchIndex.clear()
    }
}
