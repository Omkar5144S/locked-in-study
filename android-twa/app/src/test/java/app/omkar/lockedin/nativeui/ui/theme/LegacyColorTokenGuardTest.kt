package app.omkar.lockedin.nativeui.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards against reintroducing legacy hardcoded `IndigoPrimary` / `SlateSurface`
 * tokens outside theme definitions, or duplicating `rememberReducedMotionFlag()`.
 */
class LegacyColorTokenGuardTest {

    private fun mainJavaDir(): File {
        val candidates = listOf(
            File("src/main/java"),
            File("android-twa/app/src/main/java")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate src/main/java from ${File(".").absolutePath}")
    }

    private val allowedThemeFiles = setOf(
        "Color.kt",
        "Theme.kt",
        "ScreenColors.kt"
    )

    @Test
    fun noIndigoPrimaryOrSlateSurfaceOutsideThemeDefinitions() {
        val root = mainJavaDir()
        val forbidden = Regex("""\b(IndigoPrimary|SlateSurface)\b""")
        val violations = mutableListOf<String>()

        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name !in allowedThemeFiles }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    if (forbidden.containsMatchIn(line)) {
                        violations += "${file.relativeTo(root)}:${idx + 1}: ${line.trim()}"
                    }
                }
            }

        assertTrue(
            "Found legacy IndigoPrimary/SlateSurface outside theme definitions:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun noDuplicateRememberReducedMotionFlagHelpers() {
        val root = mainJavaDir()
        val pattern = Regex("""\brememberReducedMotionFlag\b""")
        val violations = mutableListOf<String>()

        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    if (pattern.containsMatchIn(line)) {
                        violations += "${file.relativeTo(root)}:${idx + 1}: ${line.trim()}"
                    }
                }
            }

        assertTrue(
            "Found duplicate rememberReducedMotionFlag (use LocalReducedMotion.current):\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }
}
