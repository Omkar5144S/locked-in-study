package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class InkRendererWiringTest {
    @Test
    fun notebookScreenWiresInkRendererAndCompanionComponents() {
        val file = File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt")
        val content = file.readText()
        assertTrue("NotebookScreen must call InkRenderer(", content.contains("InkRenderer("))
        assertTrue("NotebookScreen must call InkPenPickerBar(", content.contains("InkPenPickerBar("))
        assertTrue("NotebookScreen must call InkSnapToast(", content.contains("InkSnapToast("))
        assertTrue("NotebookScreen must call MathAnswerBox(", content.contains("MathAnswerBox("))
        assertTrue("NotebookScreen must not retain old inline bakedCommittedBitmap", !content.contains("val bakedCommittedBitmap = remember"))
    }
}
