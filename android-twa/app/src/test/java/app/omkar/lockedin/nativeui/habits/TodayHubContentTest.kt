package app.omkar.lockedin.nativeui.habits

import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.ui.habits.NextChapterInfo
import app.omkar.lockedin.nativeui.ui.habits.RecentErrorChip
import app.omkar.lockedin.nativeui.ui.habits.SuggestedFocusAction
import app.omkar.lockedin.nativeui.ui.habits.TodayHubLogic
import app.omkar.lockedin.nativeui.ui.habits.TodayHubSnapshot
import app.omkar.lockedin.nativeui.ui.habits.resolveInitialTodayHubState
import app.omkar.lockedin.nativeui.ui.habits.shouldObserveTodayHubLifecycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayHubContentTest {
    private val sampleError = RecentErrorChip(
        cardId = "c1",
        reason = "Concept Gap",
        chapter = "Rotational Motion",
        label = "Concept Gap — Rotational Motion"
    )
    private val inProgressChapter = NextChapterInfo("Electrostatics", "In progress", isInProgress = true)
    private val notStartedChapter = NextChapterInfo("Optics", "Not started", isInProgress = false)

    @Test
    fun dueCardsTakeHighestPriority() {
        val focus = TodayHubLogic.resolveSuggestedFocus(
            dueCardCount = 6,
            recentErrors = listOf(sampleError),
            nextChapter = inProgressChapter
        )
        assertEquals(SuggestedFocusAction.REVIEW_CARDS, focus.action)
        assertEquals("Focus on: Review 6 cards (~3 min)", focus.label)
    }

    @Test
    fun recentErrorsBeatInProgressChapter() {
        val focus = TodayHubLogic.resolveSuggestedFocus(
            dueCardCount = 0,
            recentErrors = listOf(sampleError),
            nextChapter = inProgressChapter
        )
        assertEquals(SuggestedFocusAction.WORK_ON_ERROR, focus.action)
        assertEquals("Focus on: Rotational Motion — Concept Gap", focus.label)
    }

    @Test
    fun inProgressChapterBeatsFallback() {
        val focus = TodayHubLogic.resolveSuggestedFocus(
            dueCardCount = 0,
            recentErrors = emptyList(),
            nextChapter = inProgressChapter
        )
        assertEquals(SuggestedFocusAction.CONTINUE_CHAPTER, focus.action)
        assertEquals("Focus on: Electrostatics — Lectures done, practice left", focus.label)
    }

    @Test
    fun fallbackStartFocusWhenEmptyOrOnlyNotStarted() {
        val focus = TodayHubLogic.resolveSuggestedFocus(
            dueCardCount = 0,
            recentErrors = emptyList(),
            nextChapter = notStartedChapter
        )
        assertEquals(SuggestedFocusAction.START_FOCUS, focus.action)
        assertEquals("Start a focus session", focus.label)
    }

    @Test
    fun extractRecentErrorsFiltersSevenDaysAndCapsAtThree() {
        val now = 10_000_000_000L
        val dayMs = 86_400_000L
        val cards = listOf(
            FlashcardItem(id = "old", deckId = "d", subject = "OldCh", front = "q", back = "a", errorTag = "SILLY_ERROR", lastReviewedAtMs = now - 8 * dayMs),
            FlashcardItem(id = "1", deckId = "d", subject = "Ch1", front = "q", back = "a", errorTag = "CONCEPT_GAP", lastReviewedAtMs = now - dayMs),
            FlashcardItem(id = "2", deckId = "d", subject = "Ch2", front = "q", back = "a", errorTag = "SILLY_ERROR", lastReviewedAtMs = now - 2 * dayMs),
            FlashcardItem(id = "3", deckId = "d", subject = "Ch3", front = "q", back = "a", errorTag = "FORGOT_FORMULA", lastReviewedAtMs = now - 3 * dayMs),
            FlashcardItem(id = "4", deckId = "d", subject = "Ch4", front = "q", back = "a", errorTag = "TIME_PRESSURE", lastReviewedAtMs = now - 4 * dayMs)
        )
        val result = TodayHubLogic.extractRecentErrors(cards, nowMs = now, limit = 3)
        assertEquals(3, result.size)
        assertTrue(result.none { it.cardId == "old" })
        assertEquals("Ch1", result.first().chapter)
    }

    @Test
    fun resolveNextChapterPrefersInProgress() {
        val stages = mapOf(
            "Optics" to ChapterStage.NOT_STARTED,
            "Electrostatics" to ChapterStage.LECTURES_DONE_PRACTICE_LEFT
        )
        val next = TodayHubLogic.resolveNextChapter(stages)
        assertEquals("Electrostatics", next?.chapterId)
        assertEquals(true, next?.isInProgress)
    }

    @Test
    fun emptySnapshotAndOverrideSkipInitialShimmerState() {
        val empty = TodayHubSnapshot.empty()
        assertEquals(0, empty.currentStreak)
        assertEquals(0, empty.dueCardCount)
        assertFalse(empty.hasAnyHistory)
        assertTrue(empty.hasNotes)
        assertTrue(empty.hasCheatSheetItems)

        val (overrideSnap, overrideLoaded) = resolveInitialTodayHubState(empty)
        assertEquals(empty, overrideSnap)
        assertTrue(overrideLoaded)

        val custom = TodayHubSnapshot(currentStreak = 5, hasAnyHistory = true)
        val (customSnap, customLoaded) = resolveInitialTodayHubState(custom)
        assertEquals(custom, customSnap)
        assertTrue(customLoaded)

        val (defaultSnap, defaultLoaded) = resolveInitialTodayHubState(null)
        assertEquals(empty, defaultSnap)
        assertFalse(defaultLoaded)
    }

    @Test
    fun snapshotOverrideSkipsLifecycleDisposableEffect() {
        assertTrue(shouldObserveTodayHubLifecycle(null))
        assertFalse(shouldObserveTodayHubLifecycle(TodayHubSnapshot.empty()))

        val candidates = listOf(
            java.io.File("src/main/java/app/omkar/lockedin/nativeui/ui/habits/TodayHubScreen.kt"),
            java.io.File("app/src/main/java/app/omkar/lockedin/nativeui/ui/habits/TodayHubScreen.kt"),
            java.io.File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/habits/TodayHubScreen.kt")
        )
        val screen = candidates.firstOrNull { it.exists() }?.readText()
            ?: error("Could not locate TodayHubScreen.kt from ${java.io.File(".").absolutePath}")
        assertTrue(
            "TodayHubScreen must guard DisposableEffect(lifecycleOwner) with shouldObserveTodayHubLifecycle(snapshotOverride)",
            screen.contains("if (shouldObserveTodayHubLifecycle(snapshotOverride)) {\n        DisposableEffect(lifecycleOwner)")
        )
    }
}
