package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClozeMaskTest {

    @Test
    fun maskParis_createsClozePromptAndWireFormat() {
        val text = "Capital of France is Paris"
        val start = text.indexOf("Paris")
        val end = start + "Paris".length
        val mask = ExtraBlock.MaskRange(start, end)

        assertEquals("Capital of France is [___]", ClozeMaskLogic.toClozePrompt(text, mask))
        assertEquals("Capital of France is || Paris", ClozeMaskLogic.toRevisionDeckClozeWire(text, mask))

        val masked = ClozeMaskLogic.formatMaskedDisplay(text, listOf(mask))
        assertTrue(masked.startsWith("Capital of France is "))
        assertTrue(masked.contains("█████"))
    }

    @Test
    fun textBlockMasks_roundTripThroughJson() {
        val original = ExtraBlock.TextBlock(
            id = "t1",
            content = "Capital of France is Paris",
            masks = listOf(ExtraBlock.MaskRange(21, 26))
        )
        val decoded = ExtraBlock.fromJson(ExtraBlock.toJson(original)) as ExtraBlock.TextBlock
        assertEquals(original.masks, decoded.masks)
        assertEquals(original.content, decoded.content)
    }

    @Test
    fun addMaskRange_mergesOverlappingSpans() {
        val existing = listOf(ExtraBlock.MaskRange(2, 6))
        val merged = ClozeMaskLogic.addMaskRange(existing, 4, 9, 20)
        assertEquals(listOf(ExtraBlock.MaskRange(2, 9)), merged)
    }
}
