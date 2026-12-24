package app.omkar.lockedin.nativeui.capture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ShortcutTargetTest {

    @Test
    fun shortcutsXml_containsQuickCaptureAndStartFocus() {
        val candidates = listOf(
            File("src/main/res/xml/shortcuts.xml"),
            File("android-twa/app/src/main/res/xml/shortcuts.xml")
        )
        val file = candidates.firstOrNull { it.exists() } ?: error("shortcuts.xml not found")
        val xml = file.readText()
        assertTrue(xml.contains("quick_capture"))
        assertTrue(xml.contains("lockedin://capture"))
        assertTrue(xml.contains("start_focus"))
        assertTrue(xml.contains("lockedin://focus?action=start"))
        assertTrue(xml.contains("app.omkar.lockedin.nativeui.NativeMainActivity"))
    }
}
