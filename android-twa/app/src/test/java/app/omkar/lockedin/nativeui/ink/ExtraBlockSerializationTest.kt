package app.omkar.lockedin.nativeui.ink

import androidx.compose.ui.text.style.TextDecoration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test
    fun textBlockDecorationAppliesUnderlineAndStrikeThroughInSelectedAndUnselectedStates() {
        assertEquals(TextDecoration.None, textBlockDecoration(isUnderlined = false, isStruckThrough = false))
        assertEquals(TextDecoration.Underline, textBlockDecoration(isUnderlined = true, isStruckThrough = false))
        assertEquals(TextDecoration.LineThrough, textBlockDecoration(isUnderlined = false, isStruckThrough = true))
        assertEquals(
            TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough)),
            textBlockDecoration(isUnderlined = true, isStruckThrough = true)
        )

        val candidates = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ink/ExtraBlockOverlay.kt"),
            File("app/src/main/java/app/omkar/lockedin/nativeui/ink/ExtraBlockOverlay.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ink/ExtraBlockOverlay.kt")
        )
        val overlay = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate ExtraBlockOverlay.kt from ${File(".").absolutePath}")
        val source = overlay.readText()
        val callCount = Regex("""textDecoration\s*=\s*textBlockDecoration\(""").findAll(source).count()
        assertTrue("Expected textBlockDecoration used in selected BasicTextField", callCount >= 1)
        val helperCalls = Regex("""textBlockDecoration\(block\.isUnderlined,\s*block\.isStruckThrough\)""").findAll(source).count()
        assertEquals("Expected both selected BasicTextField and unselected Text to use textBlockDecoration", 2, helperCalls)
    }
}
