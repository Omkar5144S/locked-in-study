package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrereqReminderLogicTest {

    private val edges = listOf(ConceptGraphLogic.Edge("work_energy_power", "rotational_motion"))

    @Test
    fun showsChipWhenPrereqBelow30PctAndNoRecentAttempts() {
        val gap = PrereqReminderLogic.checkGap(
            enabled = true,
            chapterId = "rotational_motion",
            edges = edges,
            accuracyByChapter = mapOf("work_energy_power" to 0.2f),
            attemptsLast7DaysByChapter = mapOf("work_energy_power" to 0)
        )
        assertNotNull(gap)
        assertTrue(gap!!.message.contains("Work Energy Power"))
    }

    @Test
    fun hiddenWhenDisabledOrRecentlyAttempted() {
        assertNull(
            PrereqReminderLogic.checkGap(
                enabled = false,
                chapterId = "rotational_motion",
                edges = edges,
                accuracyByChapter = mapOf("work_energy_power" to 0.1f),
                attemptsLast7DaysByChapter = emptyMap()
            )
        )
        assertNull(
            PrereqReminderLogic.checkGap(
                enabled = true,
                chapterId = "rotational_motion",
                edges = edges,
                accuracyByChapter = mapOf("work_energy_power" to 0.1f),
                attemptsLast7DaysByChapter = mapOf("work_energy_power" to 2)
            )
        )
    }
}
