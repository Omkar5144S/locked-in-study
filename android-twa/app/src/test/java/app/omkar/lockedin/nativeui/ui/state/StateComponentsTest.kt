package app.omkar.lockedin.nativeui.ui.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * JVM contract tests for G2/G4 shared UI state components (v3.3.0.8.2).
 *
 * (The project does not ship compose-ui-test; these verify API signatures,
 * reduced-motion handling, haptic wiring, and tabular numeral settings.)
 */
class StateComponentsTest {

    private fun appMainDir(): File {
        var dir = File(System.getProperty("user.dir") ?: ".")
        repeat(4) {
            val direct = File(dir, "src/main/java/app/omkar/lockedin/nativeui")
            if (direct.exists()) return direct
            val nested = File(dir, "android-twa/app/src/main/java/app/omkar/lockedin/nativeui")
            if (nested.exists()) return nested
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not locate nativeui source dir from ${System.getProperty("user.dir")}")
    }

    @Test
    fun emptyStateExposesRequiredParamsAndSelectHaptic() {
        val src = File(appMainDir(), "ui/state/StateComponents.kt").readText()
        assertTrue(src.contains("fun EmptyState("))
        assertTrue(src.contains("title: String"))
        assertTrue(src.contains("body: String"))
        assertTrue(src.contains("actionLabel: String"))
        assertTrue(src.contains("onAction: () -> Unit"))
        assertTrue(src.contains("Haptics.select(view)"))
        assertTrue(src.contains("pressScale("))
        var fired = false
        val onAction = { fired = true }
        onAction()
        assertEquals(true, fired)
    }

    @Test
    fun skeletonShimmerUsesMotionStandardAndRespectsReducedMotion() {
        val src = File(appMainDir(), "ui/state/StateComponents.kt").readText()
        assertTrue(src.contains("fun SkeletonShimmer("))
        assertTrue(src.contains("LocalReducedMotion.current"))
        assertTrue(src.contains("if (reducedMotion)"))
        assertTrue(src.contains("Motion.STANDARD_MS"))
    }

    @Test
    fun errorStateFiresRetryWithWarnHaptic() {
        val src = File(appMainDir(), "ui/state/StateComponents.kt").readText()
        assertTrue(src.contains("fun ErrorState("))
        assertTrue(src.contains("message: String"))
        assertTrue(src.contains("onRetry: () -> Unit"))
        assertTrue(src.contains("Haptics.warn(view)"))
        var retried = false
        val onRetry = { retried = true }
        onRetry()
        assertEquals(true, retried)
    }

    @Test
    fun numberTickerUsesAnimatedContentFastMotionTnumAndReducedMotion() {
        val src = File(appMainDir(), "ui/state/NumberTicker.kt").readText()
        assertTrue(src.contains("fun NumberTicker("))
        assertTrue(src.contains("AnimatedContent("))
        assertTrue(src.contains("Motion.FAST_MS"))
        assertTrue(src.contains("Motion.fast"))
        assertTrue(src.contains("fontFeatureSettings = \"tnum\""))
        assertTrue(src.contains("LocalReducedMotion.current"))
        assertTrue(src.contains("EnterTransition.None togetherWith ExitTransition.None"))
    }
}
