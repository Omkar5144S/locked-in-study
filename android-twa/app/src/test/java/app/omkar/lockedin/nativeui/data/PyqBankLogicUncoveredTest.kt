package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PyqBankLogicUncoveredTest {
    @Test fun coveredAliasIsRemovedAndUncoveredSortsByWeightThenOrder() {
        val chapters = listOf(
            SyllabusChapterEntity("a", "physics", "A", "a", 1f, 0),
            SyllabusChapterEntity("b", "physics", "B", "b", 1.2f, 2),
            SyllabusChapterEntity("c", "physics", "C", "c", 1.2f, 1)
        )
        val aliases = chapters.map { ChapterAliasEntity("Physics", it.name, it.id) }
        val accuracy = listOf(PyqChapterAccuracy("A", "Physics", 1, 1, 100))
        assertEquals(listOf("c", "b"), PyqBankLogic.weakestUncoveredChapters(accuracy, chapters, aliases, 2).map { it.id })
        assertEquals(33.333336f, PyqBankLogic.masteryPercent(1, 3), 0.001f)
    }
}
