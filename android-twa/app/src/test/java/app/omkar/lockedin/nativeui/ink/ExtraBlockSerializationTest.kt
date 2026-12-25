package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtraBlockSerializationTest {

    @Test
    fun roundTripsTextImageAndFormulaBlocks() {
        val text = ExtraBlock.TextBlock(
            id = "t1",
            x = 0.1f,
            y = 0.2f,
            width = 0.5f,
            height = 0.15f,
            content = "Newton's 2nd law",
            fontSizeSp = 18f,
            colorHex = 0xFF123456L
        )
        val image = ExtraBlock.ImageBlock(
            id = "i1",
            x = 0.2f,
            y = 0.3f,
            width = 0.45f,
            height = 0.3f,
            uri = "/data/files/images/i1.webp",
            aspectRatio = 1.5f
        )
        val formula = ExtraBlock.FormulaBlock(
            id = "f1",
            x = 0.15f,
            y = 0.6f,
            width = 0.6f,
            height = 0.12f,
            latex = "\\frac{a}{b} = c",
            displayLatex = ExtraBlock.formatDisplayLatex("\\frac{a}{b} = c"),
            createdAtMs = 1700000000000L,
            subject = "Physics",
            chapter = "Kinematics"
        )

        val arr = ExtraBlock.listToJson(listOf(text, image, formula))
        val parsed = ExtraBlock.listFromJson(arr)
        assertEquals(3, parsed.size)

        val pText = parsed[0] as? ExtraBlock.TextBlock
        assertNotNull(pText)
        assertEquals(text, pText)

        val pImg = parsed[1] as? ExtraBlock.ImageBlock
        assertNotNull(pImg)
        assertEquals(image, pImg)

        val pFormula = parsed[2] as? ExtraBlock.FormulaBlock
        assertNotNull(pFormula)
        assertEquals(formula, pFormula)
        assertEquals("a/b = c", pFormula!!.displayLatex)
        assertTrue(arr.getJSONObject(0).getString("type") == ExtraBlock.TYPE_TEXT)
        assertTrue(arr.getJSONObject(1).getString("type") == ExtraBlock.TYPE_IMAGE)
        assertTrue(arr.getJSONObject(2).getString("type") == ExtraBlock.TYPE_FORMULA)
    }
}
