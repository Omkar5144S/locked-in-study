package app.omkar.lockedin.nativeui

import app.omkar.lockedin.core.model.SubjectAmbientTheme
import app.omkar.lockedin.nativeui.ai.AiArtifactCache
import app.omkar.lockedin.nativeui.ai.AiArtifactFeature
import app.omkar.lockedin.nativeui.data.AppThemeId
import app.omkar.lockedin.nativeui.ui.theme.AmbientFocusState
import app.omkar.lockedin.nativeui.ui.theme.ambientGradientColors
import app.omkar.lockedin.nativeui.ui.theme.paletteForTheme
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class R5AscendantRegressionTest {

    @Test
    fun v3ThemesAreFreeAndResolveValidPalettes() {
        val v3Themes = listOf(
            AppThemeId.AURORA_PRISM,
            AppThemeId.PRISM_DAYLIGHT,
            AppThemeId.DEEP_NEBULA
        )
        v3Themes.forEach { id ->
            assertEquals(0, id.priceCoins)
            val p = paletteForTheme(id)
            assertEquals(id, p.id)
        }
    }

    @Test
    fun subjectCodedAmbientFocusStaysSubtleWithinAlphaBounds() {
        SubjectAmbientTheme.entries.forEach { subject ->
            val (c1, c2) = ambientGradientColors(
                state = AmbientFocusState.FOCUSING,
                isLight = false,
                subject = subject
            )
            assertTrue(c1.alpha in 0.03f..0.10f)
            assertTrue(c2.alpha in 0.03f..0.10f)
        }
    }

    @Test
    fun artifactCacheListsCopilotAndStudyArtifactsNewestFirst() {
        val dir = Files.createTempDirectory("r5_copilot_cache").toFile()
        try {
            val cache = AiArtifactCache(dir)
            cache.put("focus:gauss", AiArtifactFeature.COPILOT, "Gauss law summary", nowMs = 1000L)
            cache.put("notes:kinematics", AiArtifactFeature.WHITEBOARD, "Kinematics steps", nowMs = 2000L)

            val list = cache.listCachedSummaries(limit = 10, nowMs = 3000L)
            assertEquals(2, list.size)
            assertEquals("Whiteboard", list[0].featureLabel)
            assertEquals("Copilot", list[1].featureLabel)
        } finally {
            dir.deleteRecursively()
        }
    }
}
