package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PyqBankLogicTest {

    @Test
    fun normalizeSupportsLegacyAndNewSchemas() {
        val legacy = PyqBankLogic.normalizeQuestion(
            exam = "JEE Main 2024",
            chapter = "Rotational Motion",
            q = "Legacy question text?",
            opts = listOf("A", "B", "C", "D"),
            ans = 1,
            trap = "Legacy trap explanation.",
            index = 0
        )!!
        assertEquals("legacy-0", legacy.id)
        assertEquals("Physics", legacy.subject)
        assertEquals("medium", legacy.difficulty)
        assertEquals("Legacy trap explanation.", legacy.solution)
        assertEquals(1, legacy.ans)

        val modern = PyqBankLogic.normalizeQuestion(
            id = "phy-elc-001",
            subject = "Physics",
            chapter = "Electrostatics",
            exam = "JEE Main",
            difficulty = "hard",
            q = "New schema question text?",
            opts = listOf("1", "2", "3", "4"),
            ans = 2,
            solution = "Detailed worked solution.",
            trap = "Common mistake.",
            tags = listOf("field"),
            source = "original",
            index = 1
        )!!
        assertEquals("phy-elc-001", modern.id)
        assertEquals("Physics", modern.subject)
        assertEquals("hard", modern.difficulty)
        assertEquals("Detailed worked solution.", modern.solution)
        assertEquals(listOf("field"), modern.tags)
    }

    @Test
    fun dailyQuestionIsDeterministicByDayOfYear() {
        val list = (0 until 5).map { idx ->
            PyqQuestion(
                id = "q-$idx",
                subject = "Physics",
                chapter = "Kinematics",
                exam = "JEE Main",
                difficulty = "medium",
                q = "Question $idx",
                opts = listOf("A", "B", "C", "D"),
                ans = 0,
                solution = "Sol",
                trap = "Trap",
                tags = listOf("tag"),
                source = "original"
            )
        }
        assertNull(PyqBankLogic.dailyQuestion(emptyList(), 10))
        assertEquals("q-2", PyqBankLogic.dailyQuestion(list, 7)?.id)
        assertEquals("q-2", PyqBankLogic.dailyQuestion(list, 7)?.id)
        assertEquals("q-0", PyqBankLogic.dailyQuestion(list, 5)?.id)
    }

    @Test
    fun chapterAccuracyAndWeakestChaptersRankLowestFirst() {
        val questions = listOf(
            PyqQuestion("1", "Physics", "Kinematics", "JEE Main", "easy", "Q1", listOf("A", "B", "C", "D"), 0, "S", "T", listOf("t"), "original"),
            PyqQuestion("2", "Physics", "Optics", "JEE Main", "medium", "Q2", listOf("A", "B", "C", "D"), 0, "S", "T", listOf("t"), "original"),
            PyqQuestion("3", "Maths", "Limits", "JEE Main", "medium", "Q3", listOf("A", "B", "C", "D"), 0, "S", "T", listOf("t"), "original")
        )
        val stats = mapOf(
            "1" to PyqAttemptStat(attempted = 4, correct = 4), // 100%
            "2" to PyqAttemptStat(attempted = 4, correct = 1), // 25%
            "3" to PyqAttemptStat(attempted = 2, correct = 1)  // 50%
        )
        val acc = PyqBankLogic.chapterAccuracy(questions, stats)
        assertEquals(3, acc.size)
        val weakest = PyqBankLogic.weakestChapters(acc, limit = 2)
        assertEquals(listOf("Optics", "Limits"), weakest.map { it.chapter })
        assertEquals(25, weakest[0].accuracyPercent)

        val deck = PyqBankLogic.buildRevisionDeckForChapters(questions, weakest.map { it.chapter })
        assertEquals(2, deck.cards.size)
        assertTrue(deck.cards.all { it.front.contains("Optics") || it.front.contains("Limits") })
        assertNotNull(deck.deckId)
    }
}
