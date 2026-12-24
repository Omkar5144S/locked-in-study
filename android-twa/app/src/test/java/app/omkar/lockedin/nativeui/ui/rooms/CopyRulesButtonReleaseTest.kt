package app.omkar.lockedin.nativeui.ui.rooms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CopyRulesButtonReleaseTest {

    @Test
    fun copyRulesButton_hiddenInReleaseBuild() {
        assertFalse(shouldShowCopyRulesButton(isDebug = false))
    }

    @Test
    fun copyRulesButton_visibleInDebugBuild() {
        assertTrue(shouldShowCopyRulesButton(isDebug = true))
    }

    @Test
    fun roomsScreen_gatesAllCopyRulesReferencesBehindShouldShowHelper() {
        val candidates = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("RoomsScreen.kt not found")
        val content = file.readText()
        val occurrences = Regex("PUBLIC_ROOMS_FIRESTORE_RULES").findAll(content).count()
        val gates = Regex("if \\(shouldShowCopyRulesButton\\(\\)\\)").findAll(content).count()
        assertTrue("Expected at least 2 PUBLIC_ROOMS_FIRESTORE_RULES sites, found $occurrences", occurrences >= 2)
        assertTrue("Expected at least $occurrences gates, found $gates", gates >= occurrences)
    }
}
