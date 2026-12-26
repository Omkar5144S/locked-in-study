package app.omkar.lockedin.nativeui.habits

import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HydrationFixTest {
    @Test
    fun metadataOnlyLoaderSkipsStrokesAndKeepsMetadata() {
        val raw = """
            {
              "id": "deck_1",
              "folderName": "Physics",
              "title": "Rotational",
              "updatedAtMs": 123456,
              "pages": [
                {
                  "pageId": "p1",
                  "template": "CORNELL",
                  "recognizedText": "Torque equals r cross F",
                  "updatedAtMs": 999,
                  "strokes": [
                    {
                      "id": "s1",
                      "colorArgb": -1,
                      "thickness": 2.0,
                      "shape": "freehand",
                      "points": [{"x": 0.1, "y": 0.1}, {"x": 0.2, "y": 0.2}]
                    }
                  ],
                  "extraBlocks": [
                    {
                      "type": "text",
                      "id": "b1",
                      "x": 0.1,
                      "y": 0.2,
                      "width": 0.4,
                      "height": 0.1,
                      "content": "Starred formula note",
                      "isOnRevisionSheet": true
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val deck = NotesStorage.deserializeDeckMetadataOnly(raw)
        assertNotNull(deck)
        val page = deck!!.pages.first()
        assertFalse(page.isHydrated)
        assertTrue(page.strokes.isEmpty())
        assertTrue(page.redoStack.isEmpty())
        assertEquals("CORNELL", page.template)
        assertEquals("Torque equals r cross F", page.recognizedText)
        assertEquals(999L, page.updatedAtMs)
        assertEquals(1, page.extraBlocks.size)
    }
}
