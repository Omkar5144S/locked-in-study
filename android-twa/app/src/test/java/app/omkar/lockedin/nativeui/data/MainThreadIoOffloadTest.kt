package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.TodaysThreeWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Verifies the 4 hot-path IO stores work correctly when invoked from Dispatchers.IO
 * (preserving stats_json shape, recordSession return pair, saveDeck round-trip, and widget formatting).
 */
@RunWith(RobolectricTestRunner::class)
class MainThreadIoOffloadTest {

    @Test
    fun pyqRecordAttemptRunsOnIoAndPreservesStatsJsonShape() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val q = PyqQuestion(
            id = "io-test-q1",
            subject = "Physics",
            chapter = "Optics",
            exam = "JEE Main 2024",
            difficulty = "Easy",
            q = "Test question?",
            opts = listOf("A", "B", "C", "D"),
            ans = 1,
            solution = "Because B.",
            trap = "",
            tags = emptyList(),
            source = "test"
        )
        val correct = withContext(Dispatchers.IO) {
            PyqBankStore.recordAttempt(ctx, q, selectedOption = 1)
        }
        assertTrue(correct)
        val stat = withContext(Dispatchers.IO) { PyqBankStore.getStats(ctx)["io-test-q1"] }
        assertEquals(1, stat?.attempted)
        assertEquals(1, stat?.correct)
    }

    @Test
    fun recordSessionRunsOnIoAndReturnsTodayAndStreak() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val (todayMins, streak) = withContext(Dispatchers.IO) {
            StudyHistoryStore.recordSession(
                ctx = ctx,
                dateKey = StudyHistoryStore.todayKey(),
                minutes = 25,
                subject = "Maths",
                mode = "Pomodoro"
            )
        }
        assertTrue(todayMins >= 25)
        assertTrue(streak >= 0)
    }

    @Test
    fun saveDeckRoundTripsOnIo() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val deck = RevisionDeck(
            deckId = "io-test-deck",
            title = "IO Test",
            subject = "Chemistry",
            cards = listOf(
                FlashcardItem(
                    id = "c1",
                    deckId = "io-test-deck",
                    subject = "Chemistry",
                    front = "H2O",
                    back = "Water"
                )
            )
        )
        withContext(Dispatchers.IO) { RevisionDeckStore.saveDeck(ctx, deck) }
        val loaded = withContext(Dispatchers.IO) { RevisionDeckStore.loadDeck(ctx, "io-test-deck") }
        assertEquals(1, loaded?.cards?.size)
        assertEquals("Water", loaded?.cards?.firstOrNull()?.back)
    }

    @Test
    fun widgetMissionLinesFallbackProducesThreeLines() {
        val lines = TodaysThreeWidgetProvider.formatMissionLines(emptyList())
        assertEquals(3, lines.size)
        assertTrue(lines[0].startsWith("1."))
    }
}
