package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.ui.home.FocusBreakPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * v3.6.21 pure-JVM verification suite:
 * - AIMentorCheckInCard and CircularTimerRing extracted as top-level composables
 * - CircularTimerRing takes State<Float> (never raw Float progress)
 * - Midnight date rollover updates currentDateLabel via ON_RESUME + 60s ticker
 * - QuickFocusSubjectSheet uses string resources with no hardcoded English literals
 */
class V3621FocusHardeningTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    @Test
    fun composablesExtractedAndRecompositionStateScoped() {
        val homeSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt"
        ).readText()

        assertTrue("Top-level AIMentorCheckInCard missing", homeSrc.contains("fun AIMentorCheckInCard("))
        assertTrue("Top-level CircularTimerRing missing", homeSrc.contains("fun CircularTimerRing("))
        assertTrue(
            "CircularTimerRing must take State<Float> for draw-phase progress reads",
            homeSrc.contains("animatedProgressState: androidx.compose.runtime.State<Float>")
        )
        assertTrue("FocusHomeScreen must invoke AIMentorCheckInCard", homeSrc.contains("AIMentorCheckInCard(\n"))
        assertTrue("FocusHomeScreen must invoke CircularTimerRing", homeSrc.contains("CircularTimerRing(\n"))
        assertFalse(
            "FocusHomeScreen must not hoist momentumState.color.value in outer scope",
            homeSrc.contains("val momentumColor = momentumState.color.value")
        )
        assertFalse(
            "FocusHomeScreen must not hoist momentumState.glowAlpha.value in outer scope",
            homeSrc.contains("val momentumGlow = momentumState.glowAlpha.value")
        )
        assertTrue(
            "Leaf TimerCenterText must take State<Color> so center Column does not recompose on color frames",
            homeSrc.contains("fun TimerCenterText(") &&
                homeSrc.contains("colorState: androidx.compose.runtime.State<Color>") &&
                homeSrc.contains("colorState = momentumState.color,")
        )
        assertFalse(
            "CircularTimerRing Column must not read momentumState.color.value directly",
            homeSrc.contains("color = if (uiState.isRunning) momentumState.color.value else TextSecondary")
        )
    }

    @Test
    fun midnightDateRolloverFormatsNewDayAndRefreshWired() {
        val homeSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt"
        ).readText()

        assertTrue("Must track currentDayKey state", homeSrc.contains("var currentDayKey by remember"))
        assertTrue("Must refresh date on ON_RESUME", homeSrc.contains("LifecycleEventEffect(Lifecycle.Event.ON_RESUME)"))
        assertTrue("Must run lightweight 60s rollover ticker", homeSrc.contains("kotlinx.coroutines.delay(60_000L)"))
        assertTrue(
            "currentDateLabel must be keyed on currentDayKey and currentDateMillis",
            homeSrc.contains("remember(currentDayKey, currentDateMillis, currentLocale)")
        )

        val calBefore = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2027, Calendar.JANUARY, 2, 23, 59, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val calAfter = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2027, Calendar.JANUARY, 3, 0, 1, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val beforeLabel = FocusBreakPolicy.formatLandscapeDateDay(calBefore.timeInMillis, Locale.US)
        val afterLabel = FocusBreakPolicy.formatLandscapeDateDay(calAfter.timeInMillis, Locale.US)
        assertNotEquals("Landscape date label must advance across midnight", beforeLabel, afterLabel)
    }

    @Test
    fun quickFocusSubjectSheetUsesLocalizedResources() {
        val tileSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusEngineTile.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusEngineTile.kt"
        ).readText()

        assertFalse(tileSrc.contains("\"What are you studying?\""))
        assertFalse(tileSrc.contains("\"Other / custom topic\""))
        assertFalse(tileSrc.contains("\"Focus (m)\""))
        assertFalse(tileSrc.contains("\"Break (m)\""))
        assertFalse(tileSrc.contains("\"Breaks (0=∞)\""))
        assertFalse(tileSrc.contains("\"Study Subject & Chapter\""))
        assertTrue(tileSrc.contains("R.string.focus_subject_chapter_title"))
        assertTrue(tileSrc.contains("R.string.focus_subject_selector_title"))
        assertTrue(tileSrc.contains("R.string.focus_subject_other_custom"))
        assertTrue(tileSrc.contains("R.string.focus_subject_physics"))
        assertTrue(tileSrc.contains("R.string.focus_subject_chemistry"))
        assertTrue(tileSrc.contains("R.string.focus_subject_math"))
        assertTrue(tileSrc.contains("R.string.focus_subject_biology"))
        assertTrue(tileSrc.contains("R.string.focus_start_focus"))
    }
}
