package app.omkar.lockedin.nativeui.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class DevTermsSweepTest {

    private fun readRes(relative: String): String {
        val candidates = listOf(
            File("src/main/res/$relative"),
            File("android-twa/app/src/main/res/$relative")
        )
        return candidates.firstOrNull { it.exists() }?.readText()
            ?: error("Could not locate $relative")
    }

    @Test
    fun userFacingStringsAvoidReplacedDevTerms() {
        val en = readRes("values/strings.xml")
        val hi = readRes("values-hi/strings.xml")
        val removedEn = listOf(
            "API Key",
            "Your API key stays",
            "0 Firestore quota",
            "Firestore rules copied!",
            "Backup JSON copied",
            "Export JSON",
            "Import JSON",
            "Import Backup JSON",
            "Paste exported JSON here",
            "Invite code or UID",
            "device cache. Nothing is uploaded.",
            "handwriting model",
            "Handwriting model unavailable",
            "AI couldn\\'t reach the model"
        )
        for (phrase in removedEn) {
            assertFalse("Found removed dev phrase '$phrase' in EN strings.xml", en.contains(phrase))
        }
        val removedHi = listOf(
            "API Key",
            "आपकी API कुंजी",
            "0 Firestore कोटा",
            "Firestore rules कॉपी हो गए!",
            "इनवाइट कोड या UID",
            "AI मॉडल तक नहीं पहुँच सका"
        )
        for (phrase in removedHi) {
            assertFalse("Found removed dev phrase '$phrase' in HI strings.xml", hi.contains(phrase))
        }
    }
}
