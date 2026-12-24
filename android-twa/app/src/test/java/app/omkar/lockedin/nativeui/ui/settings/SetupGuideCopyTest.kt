package app.omkar.lockedin.nativeui.ui.settings

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SetupGuideCopyTest {

    private val stringEntryRegex = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
    private val forbiddenRegex = Regex("""firebase|firestore|firestore\.rules""", RegexOption.IGNORE_CASE)

    private fun readRes(relative: String): String {
        val candidates = listOf(
            File("src/main/res/$relative"),
            File("android-twa/app/src/main/res/$relative")
        )
        return candidates.firstOrNull { it.exists() }?.readText()
            ?: error("Could not locate $relative")
    }

    private fun findViolations(xml: String): List<String> =
        stringEntryRegex.findAll(xml).mapNotNull { match ->
            val name = match.groupValues[1]
            val value = match.groupValues[2]
            if (!name.startsWith("diag_") && forbiddenRegex.containsMatchIn(value)) {
                "$name: $value"
            } else {
                null
            }
        }.toList()

    @Test
    fun nonDiagStringsHaveNoFirebaseOrFirestoreTermsEn() {
        val violations = findViolations(readRes("values/strings.xml"))
        assertTrue(
            "Found forbidden terms in non-diag EN strings:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun nonDiagStringsHaveNoFirebaseOrFirestoreTermsHi() {
        val violations = findViolations(readRes("values-hi/strings.xml"))
        assertTrue(
            "Found forbidden terms in non-diag HI strings:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }
}
