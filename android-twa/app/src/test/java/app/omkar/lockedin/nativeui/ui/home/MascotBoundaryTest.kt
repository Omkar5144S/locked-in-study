package app.omkar.lockedin.nativeui.ui.home

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MascotBoundaryTest {

    @Test
    fun arlunaCanvasPetCallSites_haveNoBoundaryModifiers() {
        val roots = listOf(File("src/main/java"), File("android-twa/app/src/main/java"))
        val srcRoot = roots.firstOrNull { it.exists() } ?: error("src/main/java not found")

        val forbidden = listOf(".size(", ".requiredSize(", ".clip(", ".border(")
        val violations = mutableListOf<String>()

        srcRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "ArlunaCanvasPet.kt" }
            .forEach { file ->
                val text = file.readText()
                val regex = Regex("ArlunaCanvasPet\\s*\\((.*?)\\)", setOf(RegexOption.DOT_MATCHES_ALL))
                regex.findAll(text).forEach { match ->
                    val callArgs = match.groupValues[1]
                    forbidden.forEach { mod ->
                        if (callArgs.contains(mod)) {
                            violations.add("${file.name} uses forbidden boundary modifier '$mod'")
                        }
                    }
                }
            }

        assertTrue(
            "ArlunaCanvasPet boundary violations: ${violations.joinToString("; ")}",
            violations.isEmpty()
        )
    }
}
