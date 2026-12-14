package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.data.PyqChapterAccuracy
import app.omkar.lockedin.nativeui.focus.FocusTileService
import app.omkar.lockedin.nativeui.ui.ai.StudyCoachEngine
import app.omkar.lockedin.nativeui.ui.ai.StudyCoachInput
import app.omkar.lockedin.nativeui.ui.focus.AppUsageWindow
import app.omkar.lockedin.nativeui.ui.focus.FocusReplayCalculator
import app.omkar.lockedin.nativeui.ui.focus.FocusReplaySegmentKind
import app.omkar.lockedin.nativeui.ui.theme.AmbientFocusState
import app.omkar.lockedin.nativeui.ui.theme.TimeOfDayTone
import app.omkar.lockedin.nativeui.ui.theme.ambientGradientColors
import app.omkar.lockedin.nativeui.ui.theme.resolveTimeOfDayTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Release204InnovationsTest {

    @Test
    fun focusReplay_withoutPermission_showsSessionWindowOnly() {
        val start = 1_700_000_000_000L
        val end = start + 50 * 60_000L
        val summary = FocusReplayCalculator.buildTimeline(
            sessionStartMs = start,
            sessionEndMs = end,
            subjectTag = "Physics",
            appSwitches = listOf(
                AppUsageWindow("com.instagram.android", "Instagram", start + 10 * 60_000L, start + 14 * 60_000L)
            ),
            hasUsagePermission = false
        )
        assertFalse(summary.hasUsagePermission)
        assertEquals(1, summary.segments.size)
        assertEquals(FocusReplaySegmentKind.FOCUS, summary.segments.first().kind)
        assertEquals(50, summary.focusedMinutes)
        assertEquals(0, summary.distractedMinutes)
    }

    @Test
    fun focusReplay_withPermission_mapsUnlockAndDistractionSegments() {
        val start = 1_700_000_000_000L
        val end = start + 60 * 60_000L
        val launcher = "com.android.launcher3"
        val summary = FocusReplayCalculator.buildTimeline(
            sessionStartMs = start,
            sessionEndMs = end,
            subjectTag = "Maths",
            appSwitches = listOf(
                AppUsageWindow(launcher, "Launcher", start + 24 * 60_000L, start + 26 * 60_000L),
                AppUsageWindow("com.instagram.android", "Instagram", start + 41 * 60_000L, start + 45 * 60_000L)
            ),
            hasUsagePermission = true,
            launcherPackages = setOf(launcher)
        )
        assertTrue(summary.hasUsagePermission)
        assertEquals(5, summary.segments.size)
        assertEquals(FocusReplaySegmentKind.FOCUS, summary.segments[0].kind)
        assertEquals(FocusReplaySegmentKind.PHONE_UNLOCKED, summary.segments[1].kind)
        assertEquals("Phone unlocked", summary.segments[1].label)
        assertEquals(FocusReplaySegmentKind.FOCUS, summary.segments[2].kind)
        assertEquals(FocusReplaySegmentKind.DISTRACTION, summary.segments[3].kind)
        assertEquals("Instagram 4 min", summary.segments[3].label)
        assertEquals(FocusReplaySegmentKind.FOCUS, summary.segments[4].kind)
        assertEquals(56, summary.focusedMinutes)
        assertEquals(4, summary.distractedMinutes)
    }

    @Test
    fun studyCoach_ruleBasedPlan_prioritizesWeakAndNeglected() {
        val input = StudyCoachInput(
            last14DaysMinutes = 840,
            subjectMinutes14d = mapOf("Physics" to 400, "Maths" to 440, "Chemistry" to 0),
            daysSinceSubjectStudied = mapOf("Physics" to 1, "Maths" to 0, "Chemistry" to 9),
            chapterAccuracies = listOf(
                PyqChapterAccuracy("Electrostatics", "Physics", attempted = 10, correct = 4, accuracyPercent = 40),
                PyqChapterAccuracy("Probability", "Maths", attempted = 12, correct = 11, accuracyPercent = 91)
            ),
            streakDays = 6
        )

        val prompt = StudyCoachEngine.buildAggregatePrompt(input)
        assertTrue(prompt.contains("840"))
        assertTrue(prompt.contains("Electrostatics"))

        val plan = StudyCoachEngine.buildRuleBasedPlan(input)
        assertFalse(plan.usedAi)
        assertEquals(7, plan.days.size)
        assertTrue(plan.days.any { it.focusDetail.contains("Electrostatics") && it.focusDetail.contains("40%") })
        assertTrue(plan.days.any { it.subject == "Chemistry" && it.focusDetail.contains("9 days") })
    }

    @Test
    fun studyCoach_parseAiPlan_parsesValidAndFallsBackOnMalformed() {
        val fallback = StudyCoachEngine.buildRuleBasedPlan(
            StudyCoachInput(300, emptyMap(), emptyMap(), emptyList(), 2)
        )
        val rawValid = """
            Mon | Physics | Electrostatics (weak, 42% accuracy) | 90 min
            Tue | Maths | Probability (strong) | 45 min
            Wed | Chemistry | Organic Reactions (not studied in 9 days) | 60 min
            Thu | Physics | Current Electricity | 60 min
            Fri | Maths | Integration PYQs | 75 min
            Sat | Chemistry | Chemical Bonding | 60 min
            Sun | Physics | Mixed Mock Review | 90 min
        """.trimIndent()
        val parsed = StudyCoachEngine.parseAiPlan(rawValid, fallback)
        assertTrue(parsed.usedAi)
        assertEquals(7, parsed.days.size)
        assertEquals(90, parsed.days.first().targetMinutes)

        val malformed = StudyCoachEngine.parseAiPlan("Just study hard!", fallback)
        assertFalse(malformed.usedAi)
        assertEquals(7, malformed.days.size)
    }

    @Test
    fun adaptiveTheme_scheduleAndAlphaBounds() {
        assertEquals(TimeOfDayTone.WARM_AMBER, resolveTimeOfDayTone(5))
        assertEquals(TimeOfDayTone.WARM_AMBER, resolveTimeOfDayTone(8))
        assertEquals(TimeOfDayTone.NEUTRAL_COOL, resolveTimeOfDayTone(9))
        assertEquals(TimeOfDayTone.NEUTRAL_COOL, resolveTimeOfDayTone(16))
        assertEquals(TimeOfDayTone.VIOLET, resolveTimeOfDayTone(17))
        assertEquals(TimeOfDayTone.VIOLET, resolveTimeOfDayTone(20))
        assertEquals(TimeOfDayTone.DEEP_BLUE, resolveTimeOfDayTone(21))
        assertEquals(TimeOfDayTone.DEEP_BLUE, resolveTimeOfDayTone(3))

        for (tone in TimeOfDayTone.entries) {
            val (top, bottom) = ambientGradientColors(AmbientFocusState.IDLE, isLight = false, timeOfDayTone = tone)
            assertTrue("Top alpha out of bounds for $tone: ${top.alpha}", top.alpha in 0.06f..0.10f)
            assertTrue("Bottom alpha out of bounds for $tone: ${bottom.alpha}", bottom.alpha in 0.06f..0.10f)
        }
    }

    @Test
    fun quickSettingsTile_subtitleFormatting() {
        assertEquals("Start 25 min focus", FocusTileService.formatTileSubtitle(isActive = false, isPaused = false, formattedTime = "25:00"))
        assertEquals("24:10 left", FocusTileService.formatTileSubtitle(isActive = true, isPaused = false, formattedTime = "24:10"))
        assertEquals("Paused · 18:00", FocusTileService.formatTileSubtitle(isActive = true, isPaused = true, formattedTime = "18:00"))
    }
}
