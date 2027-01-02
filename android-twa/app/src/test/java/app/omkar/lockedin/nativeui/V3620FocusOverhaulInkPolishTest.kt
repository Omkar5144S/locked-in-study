package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.data.FocusSessionStore
import app.omkar.lockedin.nativeui.ui.home.FocusBreakPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * v3.6.20 Phase 3 (G1–G4) pure-JVM deterministic verification suite:
 * - G1 Dynamic Focus/Break durations & limits (no hardcoded caps), QuickFocusSubjectSheet,
 *      Regain-style distraction nudge notification, and landscape date/day label.
 * - G2 InkViewportState passed directly to InkCanvasSurface (no raw pan/zoom floats),
 *      setDeckLocked upsertDeck deduplication, and all saveDeck calls off-main on Dispatchers.IO.
 * - G4 Version 3.6.20 / versionCode 415, CHANGELOG entry & ProGuard hard pins untouched.
 */
class V3620FocusOverhaulInkPolishTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    @Test
    fun g1FocusBreakPolicySupportsDynamicUncappedDurationsAndLimits() {
        assertEquals(1, FocusBreakPolicy.normalizeFocusMinutes(0))
        assertEquals(240, FocusBreakPolicy.normalizeFocusMinutes(240))
        assertEquals(1, FocusBreakPolicy.normalizeBreakMinutes(-5))
        assertEquals(45, FocusBreakPolicy.normalizeBreakMinutes(45))
        assertEquals(0, FocusBreakPolicy.normalizeBreaksPerSession(-1))
        assertEquals(12, FocusBreakPolicy.normalizeBreaksPerSession(12))

        // 0 = unlimited breaks; positive = enforce user-defined session limit.
        assertTrue(FocusBreakPolicy.canStartBreak(breaksUsed = 99, breaksLimit = 0))
        assertTrue(FocusBreakPolicy.canStartBreak(breaksUsed = 1, breaksLimit = 3))
        assertFalse(FocusBreakPolicy.canStartBreak(breaksUsed = 3, breaksLimit = 3))
        assertEquals("∞", FocusBreakPolicy.remainingBreaksLabel(breaksUsed = 2, breaksLimit = 0))
        assertEquals("2/3", FocusBreakPolicy.remainingBreaksLabel(breaksUsed = 1, breaksLimit = 3))

        val dateLabel = FocusBreakPolicy.formatLandscapeDateDay(1_798_900_000_000L, Locale.US)
        assertTrue("Date label should not be blank", dateLabel.isNotBlank())

        // FocusSessionStore round-trips dynamic break fields.
        val anchor = FocusSessionStore.Anchor(
            mode = "Custom",
            totalDurationMs = 60 * 60_000L,
            remainingMs = 45 * 60_000L,
            isRunning = true,
            customBreakMinutes = 30,
            breaksPerSessionLimit = 4,
            breaksUsedThisSession = 2
        )
        val parsed = FocusSessionStore.mapToAnchor(FocusSessionStore.anchorToMap(anchor))
        assertNotNull(parsed)
        assertEquals(30, parsed!!.customBreakMinutes)
        assertEquals(4, parsed.breaksPerSessionLimit)
        assertEquals(2, parsed.breaksUsedThisSession)
    }

    @Test
    fun g1QuickSubjectSheetDistractionNudgeAndLandscapeDateWired() {
        val tileSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusEngineTile.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusEngineTile.kt"
        ).readText()
        assertTrue(tileSrc.contains("fun QuickFocusSubjectSheet("))
        assertTrue(tileSrc.contains("R.string.focus_subject_selector_title"))
        assertTrue(tileSrc.contains("R.string.focus_subject_other_custom"))

        val homeSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt"
        ).readText()
        assertTrue(homeSrc.contains("QuickFocusSubjectSheet("))
        assertTrue(homeSrc.contains("showQuickStartSheet = true"))
        assertTrue(homeSrc.contains("currentDateLabel = currentDateLabel"))
        assertFalse("Hardcoded 5/10/15 break chips must be replaced", homeSrc.contains("listOf(5, 10, 15).forEach"))

        val landSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/home/LandscapeDashboard.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/LandscapeDashboard.kt"
        ).readText()
        assertTrue(landSrc.contains("currentDateLabel: String = \"\""))

        val monitorSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/FocusMonitorService.java",
            "android-twa/app/src/main/java/app/omkar/lockedin/FocusMonitorService.java"
        ).readText()
        assertTrue(monitorSrc.contains("sendGentleDistractionNudgeNotification("))
        assertTrue(monitorSrc.contains("for a while. Want to get back to focus?"))
        assertTrue(monitorSrc.contains("lockedin_nudge_channel"))

        val vmSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt"
        ).readText()
        assertTrue(vmSrc.contains("fun setCustomFocusMinutes("))
        assertTrue(vmSrc.contains("fun setCustomBreakMinutes("))
        assertTrue(vmSrc.contains("fun setBreaksPerSessionLimit("))
        assertFalse("startPowerBreak must not hardcode setOf(5, 10, 15)", vmSrc.contains("in setOf(5, 10, 15)"))
    }

    @Test
    fun g2InkViewportStatePassedDirectlyAndDbWritesOffMain() {
        val nbSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        val callIdx = nbSrc.indexOf("InkCanvasSurface(")
        assertTrue("InkCanvasSurface call missing", callIdx >= 0)
        val callSlice = nbSrc.substring(callIdx, (callIdx + 1200).coerceAtMost(nbSrc.length))
        assertTrue("InkCanvasSurface must receive viewportState directly", callSlice.contains("viewportState = inkViewportState"))
        assertFalse("InkCanvasSurface must not receive raw wbState.zoomScale", callSlice.contains("zoomScale = wbState.zoomScale"))
        assertFalse("InkCanvasSurface must not receive raw wbState.panOffsetX", callSlice.contains("panOffsetX = wbState.panOffsetX"))
        assertFalse("InkCanvasSurface must not receive raw wbState.panOffsetY", callSlice.contains("panOffsetY = wbState.panOffsetY"))

        val vmSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt"
        ).readText()
        assertTrue("setDeckLocked must deduplicate via fts5SkipNextSaveIds", vmSrc.contains("fts5SkipNextSaveIds"))

        // Verify all target saveDeck mutations launch on Dispatchers.IO.
        val targets = listOf(
            "fun setPaperBackgroundColor(",
            "fun setWhiteboardGridMode(",
            "fun setPageTemplateAt(",
            "fun setCanvasFormat(",
            "fun moveNotePage(",
            "fun attachAudioToActivePage(",
            "fun clearActivePageAudio(",
            "fun restoreNoteVersion("
        )
        targets.forEach { signature ->
            val idx = vmSrc.indexOf(signature)
            assertTrue("Missing $signature", idx >= 0)
            val saveIdx = vmSrc.indexOf("NotesStorage.saveDeck", idx)
            val between = vmSrc.substring(idx, saveIdx)
            assertTrue(
                "$signature must wrap NotesStorage.saveDeck inside Dispatchers.IO",
                between.contains("Dispatchers.IO")
            )
        }
    }

    @Test
    fun g4VersionChangelogAndProguardPinsAligned() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 416"))
        assertTrue(gradle.contains("versionName \"3.6.21\""))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))

        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))

        val changelog = resolveRepoFile("../../CHANGELOG.md", "CHANGELOG.md").readText()
        assertTrue(changelog.contains("## [3.6.20]"))
        assertTrue(
            changelog.contains(
                "Phase 3: Dynamic Regain-style Focus mode with custom breaks and distraction nudges, ink recomposition leaks fixed, DB writes moved off-main."
            )
        )
    }
}
