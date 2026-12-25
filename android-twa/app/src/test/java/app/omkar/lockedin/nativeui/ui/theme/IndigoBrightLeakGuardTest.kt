package app.omkar.lockedin.nativeui.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IndigoBrightLeakGuardTest {

    private fun resolveSourceFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
            File("android-twa/app/$relativePath"),
            File("../$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from cwd=${File(".").absolutePath}")
    }

    @Test
    fun sweptFilesHaveZeroIndigoBrightOrIndigoDimReferences() {
        val targets = listOf(
            "src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsActiveRoom.kt",
            "src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsWhiteboardDialogs.kt",
            "src/main/java/app/omkar/lockedin/nativeui/ui/insights/ConstellationScreen.kt",
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "src/main/java/app/omkar/lockedin/nativeui/ui/rooms/ImmersiveFloatingPenPill.kt",
            "src/main/java/app/omkar/lockedin/nativeui/ui/audio/SoundscapesSheet.kt"
        )
        val pattern = Regex("""\b(IndigoBright|IndigoDim)\b""")
        targets.forEach { rel ->
            val file = resolveSourceFile(rel)
            assertTrue("Expected file to exist: ${file.path}", file.exists())
            val matches = pattern.findAll(file.readText()).count()
            assertEquals("Expected 0 IndigoBright/IndigoDim references in $rel", 0, matches)
        }
    }
}
