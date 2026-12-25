package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageBlockInsertTest {

    @Test
    fun imageBlockAddPersistsUriAndDeleteRemoves() {
        val img = ExtraBlock.ImageBlock(
            id = "img_1",
            x = 0.2f,
            y = 0.25f,
            width = 0.5f,
            height = 0.33f,
            uri = "/data/user/0/app.omkar.lockedin/files/images/img_1.webp",
            aspectRatio = 1.5f
        )
        val deck = NoteDeck(
            id = "d_img",
            folderName = "Chemistry",
            title = "Diagrams",
            pages = listOf(NotePage(pageId = "p1", extraBlocks = listOf(img)))
        )

        val restored = NotesStorage.deserializeDeck(NotesStorage.serializeDeck(deck).toString())
        assertNotNull(restored)
        val restoredImg = restored!!.pages[0].extraBlocks.single() as ExtraBlock.ImageBlock
        assertEquals(img.uri, restoredImg.uri)
        assertEquals(img.aspectRatio, restoredImg.aspectRatio, 0.001f)

        val deletedPage = restored.pages[0].copy(
            extraBlocks = restored.pages[0].extraBlocks.filterNot { it.id == img.id }
        )
        val restoredAfterDelete = NotesStorage.deserializeDeck(
            NotesStorage.serializeDeck(restored.copy(pages = listOf(deletedPage))).toString()
        )
        assertTrue(restoredAfterDelete!!.pages[0].extraBlocks.isEmpty())
    }
}
