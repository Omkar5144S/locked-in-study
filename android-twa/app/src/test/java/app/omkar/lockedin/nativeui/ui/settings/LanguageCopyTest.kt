package app.omkar.lockedin.nativeui.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LanguageCopyTest {

    private fun readRes(relative: String): String {
        val candidates = listOf(
            File("src/main/res/$relative"),
            File("android-twa/app/src/main/res/$relative")
        )
        return candidates.firstOrNull { it.exists() }?.readText()
            ?: error("Could not locate $relative")
    }

    @Test
    fun noExamLanguageCouplingStringsRemain() {
        val en = readRes("values/strings.xml")
        val hi = readRes("values-hi/strings.xml")
        val forbidden = listOf("JEE→ENG", "NEET→हिंदी", "JEE->ENG", "NEET->HI")
        for (token in forbidden) {
            assertFalse("Found forbidden coupling token '$token' in EN strings.xml", en.contains(token))
            assertFalse("Found forbidden coupling token '$token' in HI strings.xml", hi.contains(token))
        }
        assertTrue(en.contains("They don\\'t have to match."))
        assertTrue(hi.contains("दोनों का एक होना ज़रूरी नहीं।"))
    }
}
