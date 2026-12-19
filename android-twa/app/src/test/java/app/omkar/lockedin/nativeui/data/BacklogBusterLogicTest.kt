package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class BacklogBusterLogicTest {

    private fun sundayMs(): Long {
        var date = Instant.parse("2026-12-14T10:00:00Z").atZone(ZoneId.systemDefault()).toLocalDate()
        while (date.dayOfWeek.value != 7) date = date.plusDays(1)
        return date.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun acc(chapter: String, accuracy: Int, subject: String = "Physics", attempted: Int = 5) =
        PyqChapterAccuracy(chapter, subject, attempted, attempted * accuracy / 100, accuracy)

    @Test
    fun sundayOnly() {
        val sunday = sundayMs()
        assertTrue(BacklogBusterLogic.isSunday(sunday))
        assertFalse(BacklogBusterLogic.isSunday(sunday + 24L * 60L * 60L * 1000L))
    }

    @Test
    fun weakestThreeBelowSixty() {
        val result = BacklogBusterLogic.weakestThree(
            listOf(
                acc("A", 55),
                acc("B", 20),
                acc("C", 59),
                acc("D", 60),
                acc("E", 10),
                acc("F", 80)
            )
        )
        assertEquals(listOf("E", "B", "A"), result.map { it.chapter })
    }

    @Test
    fun noAttemptsExcluded() {
        val result = BacklogBusterLogic.weakestThree(listOf(acc("A", 10, attempted = 0)))
        assertTrue(result.isEmpty())
    }

    @Test
    fun dismissKeyPerIsoWeek() {
        val sunday = sundayMs()
        val monday = sunday - 6 * 24L * 60L * 60L * 1000L
        assertEquals(BacklogBusterLogic.dismissKey(sunday), BacklogBusterLogic.dismissKey(monday))
        val nextWeek = sunday + 7 * 24L * 60L * 60L * 1000L
        assertTrue(BacklogBusterLogic.dismissKey(nextWeek) != BacklogBusterLogic.dismissKey(sunday))
    }

    @Test
    fun dismissedWeekHides() {
        val sunday = sundayMs()
        val accuracies = listOf(acc("A", 20))
        assertEquals(1, BacklogBusterLogic.shouldShow(sunday, accuracies, emptySet()).size)
        assertTrue(
            BacklogBusterLogic.shouldShow(
                sunday,
                accuracies,
                setOf(BacklogBusterLogic.dismissKey(sunday))
            ).isEmpty()
        )
    }
}
