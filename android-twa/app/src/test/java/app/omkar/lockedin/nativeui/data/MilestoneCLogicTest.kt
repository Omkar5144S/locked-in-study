package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class MilestoneCLogicTest {

    // ---- C6 last session resume chip ----
    @Test
    fun c6_chipUsesLastSessionAndHidesWhenAbsent() {
        val last = LastSessionResumeLogic.LastSession("Physics", 25, "Pomodoro", 100L)
        val chip = LastSessionResumeLogic.chipFor(last, inProgress = false, dismissedToday = false)
        assertEquals("Resume · Physics · 25m", chip?.label)
        assertEquals("Physics", chip?.subject)
        assertEquals(25, chip?.minutes)
        assertNull(LastSessionResumeLogic.chipFor(null, false, false))
        assertNull(LastSessionResumeLogic.chipFor(last, false, true))
    }

    @Test
    fun c6_inProgressSessionChipAndPrefill() {
        val last = LastSessionResumeLogic.LastSession("Maths", 50, "DeepWork", 100L)
        val chip = LastSessionResumeLogic.chipFor(last, inProgress = true, dismissedToday = false)
        assertEquals("Resume (in progress) · Maths", chip?.label)
        assertTrue(chip!!.inProgress)
        val prefill = LastSessionResumeLogic.prefill(chip)
        assertEquals("Maths", prefill.subject)
        assertEquals(50, prefill.minutes)
        // Minutes clamped for prefill safety.
        assertEquals(180, LastSessionResumeLogic.prefill(chip.copy(minutes = 999)).minutes)
    }

    @Test
    fun c6_lastFromHistoryPicksNewestPositiveSession() {
        val history = mapOf(
            "2026-12-18" to listOf(
                StudySessionRecord("a", "2026-12-18", 25, "Physics", "Pomodoro", 100L),
                StudySessionRecord("b", "2026-12-18", 0, "Empty", "Notebook", 200L)
            ),
            "2026-12-17" to listOf(
                StudySessionRecord("c", "2026-12-17", 50, "Chemistry", "DeepWork", 900L)
            )
        )
        val last = LastSessionResumeLogic.lastFromHistory(history)
        assertEquals("Chemistry", last?.subject)
        assertEquals(50, last?.minutes)
    }

    // ---- C7 grace period ----
    @Test
    fun c7_gapUnder10sIsNoOp() {
        var s = GracePeriodLogic.State(isRunning = true)
        s = GracePeriodLogic.onBackground(s, 100_000L)
        assertEquals(GracePeriodLogic.ForegroundAction.NO_OP, GracePeriodLogic.onForeground(s, 109_999L))
        assertEquals(GracePeriodLogic.State(isRunning = true, lastBackgroundMs = 100_000L),
            GracePeriodLogic.afterGraceDelay(s, 109_999L))
    }

    @Test
    fun c7_after10sPauseAndAutoResumeWithin30s() {
        var s = GracePeriodLogic.State(isRunning = true)
        s = GracePeriodLogic.onBackground(s, 100_000L)
        val paused = GracePeriodLogic.afterGraceDelay(s, 110_000L)
        assertFalse(paused.isRunning)
        assertTrue(paused.isPaused)
        assertTrue(paused.pausedByGrace)
        assertEquals(110_000L, paused.pausedAtMs)
        assertEquals(GracePeriodLogic.ForegroundAction.AUTO_RESUME,
            GracePeriodLogic.onForeground(paused, 129_999L))
        // Above 30s -> prompt instead.
        assertEquals(GracePeriodLogic.ForegroundAction.PROMPT_RESUME,
            GracePeriodLogic.onForeground(paused, 130_001L))
    }

    @Test
    fun c7_classifyBoundaries() {
        assertEquals(GracePeriodLogic.ForegroundAction.NO_OP, GracePeriodLogic.classifyGap(9_999L))
        assertEquals(GracePeriodLogic.ForegroundAction.AUTO_RESUME, GracePeriodLogic.classifyGap(10_000L))
        assertEquals(GracePeriodLogic.ForegroundAction.AUTO_RESUME, GracePeriodLogic.classifyGap(29_999L))
        assertEquals(GracePeriodLogic.ForegroundAction.PROMPT_RESUME, GracePeriodLogic.classifyGap(30_000L))
        assertEquals(GracePeriodLogic.ForegroundAction.PROMPT_RESUME, GracePeriodLogic.classifyGap(60_000L))
    }

    // ---- C8 parking lot ----
    @Test
    fun c8_parkingLotRoundTripAndSummary() {
        val empty = ParkingLotLogic.parse(null)
        assertTrue(empty.isEmpty())
        var list = ParkingLotLogic.addThought(empty, "Check units of R")
        list = ParkingLotLogic.addThought(list, "  ")
        list = ParkingLotLogic.addThought(list, "Revise Nernst equation")
        assertEquals(2, list.size)
        val json = ParkingLotLogic.serialize(list)
        assertEquals(list, ParkingLotLogic.parse(json))
        assertEquals(2, ParkingLotLogic.parse(ParkingLotLogic.serialize(list)).size)
        assertEquals("You had 2 parked thoughts — review?", ParkingLotLogic.summaryCard(list))
        assertEquals("You had 1 parked thought — review?", ParkingLotLogic.summaryCard(list.take(1)))
        assertNull(ParkingLotLogic.summaryCard(emptyList()))
    }

    // ---- C9 why wrong? tagging ----
    @Test
    fun c9_extendedEnumValuesAndChipsMapToCorrectEnum() {
        assertEquals("Forgot Formula", MistakeErrorClass.FORGOT_FORMULA.label)
        assertEquals("Silly Mistake", MistakeErrorClass.SILLY_MISTAKE.label)
        assertEquals(
            listOf("Concept", "Silly Mistake", "Forgot Formula", "Time Pressure"),
            WhyWrongLogic.chips.map { it.label }
        )
        assertEquals(MistakeErrorClass.SILLY_MISTAKE, WhyWrongLogic.tagForChip("Silly Mistake"))
        assertEquals(MistakeErrorClass.FORGOT_FORMULA, WhyWrongLogic.tagForChip("Forgot Formula"))
        val targets = WhyWrongLogic.targetsFor(MistakeErrorClass.FORGOT_FORMULA)
        assertEquals("FORGOT_FORMULA", targets.roomErrorClass)
        assertEquals(MistakeErrorClass.FORGOT_FORMULA, targets.flaggedErrorClass)
        // Untagged legacy rows remain CONCEPT.
        assertEquals(MistakeErrorClass.CONCEPT, WhyWrongLogic.existingOrThrow(null))
        assertEquals(MistakeErrorClass.CONCEPT, MistakeErrorClass.fromTag(""))
        assertEquals(MistakeErrorClass.SILLY_MISTAKE, MistakeErrorClass.fromTag("silly mistake"))
    }

    // ---- C10 speed vs accuracy dot ----
    @Test
    fun c10_thresholdTiersAndColors() {
        assertEquals(SpeedAccuracyDotLogic.Tier.GREEN, SpeedAccuracyDotLogic.tierFor(9_999L))
        assertEquals(SpeedAccuracyDotLogic.Tier.AMBER, SpeedAccuracyDotLogic.tierFor(10_000L))
        assertEquals(SpeedAccuracyDotLogic.Tier.AMBER, SpeedAccuracyDotLogic.tierFor(30_000L))
        assertEquals(SpeedAccuracyDotLogic.Tier.RED, SpeedAccuracyDotLogic.tierFor(30_001L))
        assertNull(SpeedAccuracyDotLogic.tierFor(-1L))
        assertEquals(SpeedAccuracyDotLogic.Tier.GREEN, SpeedAccuracyDotLogic.tierFor(0L))
        assertEquals(
            app.omkar.lockedin.core.design.VividTokens.Dark.recovery,
            SpeedAccuracyDotLogic.colorForTime(5_000L)
        )
        assertEquals(
            app.omkar.lockedin.core.design.VividTokens.Dark.warmingStreak,
            SpeedAccuracyDotLogic.colorForTime(20_000L)
        )
        assertEquals(
            app.omkar.lockedin.core.design.VividTokens.Dark.error,
            SpeedAccuracyDotLogic.colorForTime(45_000L)
        )
        assertNull(SpeedAccuracyDotLogic.colorForTime(-1L))
    }

    @Test
    fun c10_aggregatedAveragePerChapterIgnoresUnmeasured() {
        val physics = "Physics" to "Optics"
        val attempts = listOf(
            physics to 8_000L,
            physics to 40_000L,
            physics to -1L,
            ("Maths" to "Calculus") to 12_000L
        )
        val avg = SpeedAccuracyDotLogic.averageTimeByChapter(attempts)
        assertEquals(24_000L, avg[physics])
        assertEquals(12_000L, avg["Maths" to "Calculus"])
        // 24s avg -> AMBER.
        val color = SpeedAccuracyDotLogic.aggregatedColor(attempts, "Physics", "Optics")
        assertEquals(app.omkar.lockedin.core.design.VividTokens.Dark.warmingStreak, color)
    }

    // ---- C11 weak chapter nudge ----
    @Test
    fun c11_badgeThresholdsAndTooltip() {
        assertTrue(WeakChapterNudgeLogic.shouldShow(49, 3))
        assertFalse(WeakChapterNudgeLogic.shouldShow(50, 3))
        assertFalse(WeakChapterNudgeLogic.shouldShow(20, 2))
        assertTrue(WeakChapterNudgeLogic.shouldShow(0, 10))
        assertEquals("Accuracy 42% (5 attempts)", WeakChapterNudgeLogic.tooltip(42, 5))
        assertEquals("!", WeakChapterNudgeLogic.BADGE)
    }

    // ---- C12 adaptive break ----
    @Test
    fun c12_breakSuggestionPerDuration() {
        assertNull(AdaptiveBreakLogic.suggestBreakMinutes(24))
        assertEquals(5, AdaptiveBreakLogic.suggestBreakMinutes(25))
        assertEquals(5, AdaptiveBreakLogic.suggestBreakMinutes(49))
        assertEquals(10, AdaptiveBreakLogic.suggestBreakMinutes(50))
        assertEquals(10, AdaptiveBreakLogic.suggestBreakMinutes(89))
        assertEquals(15, AdaptiveBreakLogic.suggestBreakMinutes(90))
        assertEquals(15, AdaptiveBreakLogic.suggestBreakMinutes(120))
        assertEquals("Nice work — take 10 min?", AdaptiveBreakLogic.suggestionText(50))
        assertNull(AdaptiveBreakLogic.suggestionText(10))
    }

    // ---- C13 hint ladder ----
    @Test
    fun c13_escalationCacheAndFallback() {
        var state = HintLadderLogic.start("q-1")
        assertEquals(HintLadderLogic.Level.L1, state.level)
        assertFalse(state.revealed)
        state = HintLadderLogic.escalate(state)
        assertEquals(HintLadderLogic.Level.L2, state.level)
        assertTrue(state.revealed)
        state = HintLadderLogic.escalate(state)
        assertEquals(HintLadderLogic.Level.L3, state.level)
        state = HintLadderLogic.escalate(state)
        assertEquals(HintLadderLogic.Level.L3, state.level)

        assertEquals("q-1_L1", HintLadderLogic.cacheKey("q-1", HintLadderLogic.Level.L1))
        assertEquals("q-1_L3", HintLadderLogic.cacheKey("q-1", HintLadderLogic.Level.L3))
        val cache = mutableMapOf<String, String>()
        HintLadderLogic.storeCache(cache, "q-1", HintLadderLogic.Level.L1, "nudge")
        assertEquals("nudge", HintLadderLogic.parseCached(cache, "q-1", HintLadderLogic.Level.L1))
        assertNull(HintLadderLogic.parseCached(cache, "q-1", HintLadderLogic.Level.L2))

        assertEquals("The answer is 5", HintLadderLogic.fallback(HintLadderLogic.Level.L3, "The answer is 5"))
        assertTrue(HintLadderLogic.fallback(HintLadderLogic.Level.L1, "The answer is 5").contains("Re-read"))
        assertTrue(HintLadderLogic.fallback(HintLadderLogic.Level.L2, "The answer is 5").contains("formula"))
    }

    @Test
    fun c13_systemPromptCarriesContextAndTutorRules() {
        val sys = HintLadderLogic.systemPrompt("{\"weakChapters\":[]}")
        assertTrue(sys.contains("STUDENT CONTEXT (JSON):"))
        assertTrue(sys.contains("Do not solve at L1/L2"))
        assertTrue(sys.contains("At L3, solve step-by-step"))
        val l1 = HintLadderLogic.userPrompt("Find acceleration", listOf("1", "2", "3", "4"), HintLadderLogic.Level.L1)
        assertTrue(l1.contains("Do not solve or reveal"))
        assertTrue(l1.contains("Find acceleration"))
        assertTrue(l1.contains("A. 1"))
        val l3 = HintLadderLogic.userPrompt("Find acceleration", listOf("1", "2"), HintLadderLogic.Level.L3)
        assertTrue(l3.contains("complete solution step by step"))
    }

    // ---- C14 floating pill ----
    @Test
    fun c14_pillToggleAndOptions() {
        val withKey = FloatingPillLogic.actionsFor(true, FloatingPillLogic.PillScreen.FOCUS)
        assertEquals(
            listOf("Explain Step", "Make Card", "Quiz Me", "Dump Thought"),
            withKey.map { it.label }
        )
        val noKey = FloatingPillLogic.actionsFor(false, FloatingPillLogic.PillScreen.FOCUS)
        assertEquals(listOf("Dump Thought"), noKey.map { it.label })
        var state = FloatingPillLogic.PillState()
        assertFalse(state.expanded)
        state = FloatingPillLogic.toggle(state)
        assertTrue(state.expanded)
        state = FloatingPillLogic.toggle(state)
        assertFalse(state.expanded)
        assertEquals(false, FloatingPillLogic.collapse(FloatingPillLogic.toggle(state)).expanded)
        assertTrue(FloatingPillLogic.explainPrompt("Optics", "{}", FloatingPillLogic.PillScreen.FOCUS).contains("Optics"))
        assertTrue(FloatingPillLogic.quizPrompt("Optics", "{}").contains("3 MCQs"))
    }

    // ---- C15 streak freeze ----
    @Test
    fun c15_earnAfterSevenCleanDaysSilently() {
        var state = StreakFreezeLogic.State()
        for (day in 1..6) {
            val r = StreakFreezeLogic.onCleanDay(state, "2026-12-0$day")
            assertFalse(r.earnedFreeze)
            state = r.state
        }
        assertEquals(6, state.cleanDays)
        val seventh = StreakFreezeLogic.onCleanDay(state, "2026-12-07")
        assertTrue(seventh.earnedFreeze)
        assertEquals(1, seventh.state.available)
        assertEquals(0, seventh.state.cleanDays)
        // Same date re-evaluated is idempotent.
        val again = StreakFreezeLogic.onCleanDay(seventh.state, "2026-12-07")
        assertFalse(again.earnedFreeze)
        assertEquals(1, again.state.available)
    }

    @Test
    fun c15_capAtTwoFreezes() {
        var state = StreakFreezeLogic.State(available = 2, cleanDays = 6)
        val r = StreakFreezeLogic.onCleanDay(state, "2026-12-08")
        assertFalse(r.earnedFreeze)
        assertEquals(2, r.state.available)
        state = StreakFreezeLogic.State(available = 5)
        assertEquals(2, state.normalized().available)
    }

    @Test
    fun c15_missedDayAutoConsumesAndPreservesStreakDate() {
        val state = StreakFreezeLogic.State(available = 1, cleanDays = 3)
        val r = StreakFreezeLogic.onMissedDay(state, "2026-12-10")
        assertTrue(r.consumed)
        assertEquals(StreakFreezeLogic.CONSUME_TOAST, r.toast)
        assertEquals(0, r.state.available)
        assertEquals(0, r.state.cleanDays)
        assertTrue("2026-12-10" in r.state.frozenDates)
        // Re-running same missed day doesn't double-consume.
        val s2 = StreakFreezeLogic.State(available = 1, frozenDates = setOf("2026-12-10"))
        val r2 = StreakFreezeLogic.onMissedDay(s2, "2026-12-10")
        assertFalse(r2.consumed)
        assertEquals(1, r2.state.available)
        // No freeze -> no consume, clean days reset.
        val r3 = StreakFreezeLogic.onMissedDay(StreakFreezeLogic.State(available = 0, cleanDays = 4), "2026-12-11")
        assertFalse(r3.consumed)
        assertEquals(0, r3.state.cleanDays)
        // Frozen dates feed RetentionLogic recovery for timezone-compatible dateKeys.
        val dailyMap = mapOf("2026-12-08" to 30, "2026-12-09" to 25)
        val recovered = StreakFreezeLogic.recoveredDatesWithFreezes(emptySet(), r.state)
        assertEquals(3, RetentionLogic.computeStreakWithRecovery(dailyMap, recovered, "2026-12-10"))
    }

    @Test
    fun c15_shieldLineSubtleCopy() {
        assertNull(StreakFreezeLogic.shieldLine(0))
        assertEquals("1 shield", StreakFreezeLogic.shieldLine(1))
        assertEquals("2 shields", StreakFreezeLogic.shieldLine(2))
        assertEquals(2, StreakFreezeLogic.MAX_FREEZES)
        assertEquals(7, StreakFreezeLogic.CLEAN_DAYS_TO_EARN)
    }
}
