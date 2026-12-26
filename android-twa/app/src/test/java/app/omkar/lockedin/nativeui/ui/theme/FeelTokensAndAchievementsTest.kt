package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.ui.graphics.Color
import app.omkar.lockedin.nativeui.data.AppThemeId
import app.omkar.lockedin.nativeui.habits.AchievementEvent
import app.omkar.lockedin.nativeui.habits.AchievementTrigger
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.habits.AchievementCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for v3.4.1.8 ("Feel"):
 * G1 tokens, G2 elevation helpers, G3 texture reduced-motion gate, G7 achievement catalog.
 */
class FeelTokensAndAchievementsTest {

    @Test
    fun motionSpecsAliasCanonicalMotionObject() {
        val specs = MotionSpecs.Default
        assertEquals(Motion.FAST_MS, specs.shortMs)
        assertEquals(Motion.STANDARD_MS, specs.mediumMs)
        assertEquals(Motion.EMPHASIZED_MS, specs.longMs)
    }

    @Test
    fun colorRolesExposeAllSixCoreThemes() {
        val themes = listOf(
            AppThemeId.OBSIDIAN_TEAL,
            AppThemeId.WARM_EMBER,
            AppThemeId.NORDIC_SLATE,
            AppThemeId.VIOLET_FOCUS,
            AppThemeId.DAYBREAK_PAPER,
            AppThemeId.CLEAN_SLATE
        )
        for (id in themes) {
            val palette = paletteForTheme(id)
            val roles = colorRolesFromPalette(palette)
            assertEquals(palette.surface1, roles.surface)
            assertEquals(palette.surface2, roles.surfaceVariant)
            assertEquals(palette.surface3, roles.surfaceRaised)
            assertEquals(palette.primary, roles.primary)
            assertEquals(palette.primaryBright, roles.primaryBright)
            assertEquals(palette.primaryDim, roles.primaryDim)
            assertEquals(palette.border, roles.outline)
            assertEquals(palette.isLight, roles.isLight)
        }
    }

    @Test
    fun elevationScaleFollowsL0ToL4Spec() {
        assertEquals(0f, elevationShadowDp(ElevationLevel.L0), 0.001f)
        assertEquals(1f, elevationShadowDp(ElevationLevel.L1), 0.001f)
        assertEquals(4f, elevationShadowDp(ElevationLevel.L2), 0.001f)
        assertEquals(8f, elevationShadowDp(ElevationLevel.L3), 0.001f)
        assertEquals(16f, elevationShadowDp(ElevationLevel.L4), 0.001f)

        assertEquals(0f, elevationTintAlpha(ElevationLevel.L0), 0.001f)
        assertEquals(0.02f, elevationTintAlpha(ElevationLevel.L1), 0.001f)
        assertEquals(0.04f, elevationTintAlpha(ElevationLevel.L2), 0.001f)
        assertEquals(0.06f, elevationTintAlpha(ElevationLevel.L3), 0.001f)
        assertEquals(0.10f, elevationTintAlpha(ElevationLevel.L4), 0.001f)

        assertFalse(elevationHasBorder(ElevationLevel.L0))
        assertTrue(elevationHasBorder(ElevationLevel.L1))
        assertTrue(elevationHasBorder(ElevationLevel.L2))
        assertTrue(elevationHasBorder(ElevationLevel.L3))
        assertTrue(elevationHasBorder(ElevationLevel.L4))
    }

    @Test
    fun tintedSurfaceColorReturnsBaseAtZeroAlpha() {
        val base = Color(0xFF12141F)
        val tint = Color(0xFF10B981)
        assertEquals(base, tintedSurfaceColor(base, tint, 0f))
        val l2 = tintedSurfaceColor(base, tint, 0.04f)
        assertTrue(l2 != base)
    }

    @Test
    fun textureRespectsReducedMotionAndClampsAlpha() {
        assertTrue(shouldRenderNoiseOverlay(reducedMotion = false))
        assertFalse(shouldRenderNoiseOverlay(reducedMotion = true))
        assertEquals(0.03f, clampNoiseAlpha(0.001f), 0.0001f)
        assertEquals(0.04f, clampNoiseAlpha(0.04f), 0.0001f)
        assertEquals(0.06f, clampNoiseAlpha(0.50f), 0.0001f)
    }

    @Test
    fun achievementCatalogOrdersUnlockedFirstAndFlagsMostRecent() {
        val history = listOf(
            AchievementEvent(AchievementTrigger.FIRST_CARD_TODAY.type, "First card reviewed today!", 1_000L),
            AchievementEvent(AchievementTrigger.STREAK_HIT.type, "7-day streak achieved!", 5_000L),
            AchievementEvent(AchievementTrigger.CHAPTER_COMPLETED.type, "Chapter completed: Electrostatics", 3_000L)
        )
        val entries = AchievementCatalog.buildEntries(history)
        assertEquals(AchievementCatalog.ALL.size, entries.size)
        assertTrue(entries[0].isUnlocked)
        assertEquals("streak_7", entries[0].spec.id)
        assertTrue(entries[0].isMostRecent)
        assertEquals(5_000L, entries[0].unlockedAtMs)

        val locked30 = entries.first { it.spec.id == "streak_30" }
        assertFalse(locked30.isUnlocked)
        assertNull(locked30.unlockedAtMs)
        assertFalse(locked30.isMostRecent)

        val chapter = entries.first { it.spec.id == "chapter_completed" }
        assertNotNull(chapter.unlockedAtMs)
        assertFalse(chapter.isMostRecent)
    }

    @Test
    fun noIndigoBrightOrDimLiteralsRemainOutsideThemeDefinitions() {
        val allowed = setOf("Color.kt", "ScreenColors.kt", "Theme.kt")
        val regex = Regex("\\b(IndigoBright|IndigoDim)\\b")
        val root = java.io.File("src/main/java/app/omkar/lockedin/nativeui")
        if (!root.exists()) return
        val violations = mutableListOf<String>()
        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name !in allowed }
            .forEach { file ->
                if (regex.containsMatchIn(file.readText())) {
                    violations.add(file.path)
                }
            }
        assertTrue("Unexpected IndigoBright/Dim references: $violations", violations.isEmpty())
    }

    @Test
    fun hapticClickableAdoptedOnAtLeastOneHundredSurfaces() {
        val regex = Regex("\\.hapticClickable\\s*\\{")
        val root = java.io.File("src/main/java/app/omkar/lockedin/nativeui/ui")
        if (!root.exists()) return
        val count = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sumOf { regex.findAll(it.readText()).count() }
        assertTrue("Expected >=100 hapticClickable sites, found $count", count >= 100)
    }
}
