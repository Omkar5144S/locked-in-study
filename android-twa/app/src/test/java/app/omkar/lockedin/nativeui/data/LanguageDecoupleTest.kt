package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ai.SenseiPrompts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageDecoupleTest {

    @Test
    fun allFourExamLanguageCombinationsAreIndependent() {
        val jeeEn = SenseiPrompts.resolveLanguageInstruction(examLabel = "JEE Main", languagePref = "en", appLanguage = "en")
        val jeeHi = SenseiPrompts.resolveLanguageInstruction(examLabel = "JEE Main", languagePref = "hi", appLanguage = "hi")
        val neetEn = SenseiPrompts.resolveLanguageInstruction(examLabel = "NEET", languagePref = "en", appLanguage = "en")
        val neetHi = SenseiPrompts.resolveLanguageInstruction(examLabel = "NEET", languagePref = "hi", appLanguage = "hi")

        assertTrue(jeeEn.contains("English"))
        assertTrue(neetEn.contains("English"))
        assertFalse("NEET + English must never force Hindi", neetEn.contains("Devanagari"))
        assertTrue(jeeHi.contains("Devanagari"))
        assertTrue(neetHi.contains("Devanagari"))
    }

    @Test
    fun autoFallbackUsesAppLanguageNotExam() {
        val neetWithEnApp = SenseiPrompts.resolveLanguageInstruction(examLabel = "NEET", languagePref = "auto", appLanguage = "en")
        val jeeWithHiApp = SenseiPrompts.resolveLanguageInstruction(examLabel = "JEE Main", languagePref = "auto", appLanguage = "hi")

        assertTrue(neetWithEnApp.contains("English"))
        assertTrue(jeeWithHiApp.contains("Devanagari"))
    }
}
