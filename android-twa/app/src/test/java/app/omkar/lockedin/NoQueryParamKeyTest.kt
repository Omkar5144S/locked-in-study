package app.omkar.lockedin

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NoQueryParamKeyTest {
    @Test
    fun zeroQueryParamKeysInAiPackage() {
        val candidates = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ai"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai")
        )
        val aiDir = candidates.first { it.exists() }
        val offenders = mutableListOf<String>()
        aiDir.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "java") }.forEach { f ->
            f.readLines().forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("//") && !trimmed.startsWith("*") && line.contains("?key=")) {
                    offenders += "${f.name}:${idx + 1}: $trimmed"
                }
            }
        }
        assertTrue("Found ?key= in ai/: $offenders", offenders.isEmpty())
    }
}
