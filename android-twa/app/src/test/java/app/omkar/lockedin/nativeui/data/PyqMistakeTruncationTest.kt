package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PyqMistakeTruncationTest {

    @Test
    fun mistakeNotePreservesUpTo200CharsOfQuestionAndTruncatesBeyond() {
        val qText = "A".repeat(250)
        val q = PyqQuestion(
            id = "q1",
            subject = "Physics",
            chapter = "Kinematics",
            exam = "JEE Main 2024",
            difficulty = "Medium",
            q = qText,
            opts = listOf("10", "20", "30", "40"),
            ans = 1,
            solution = "sol",
            trap = "",
            tags = emptyList(),
            source = "test"
        )
        val note = PyqBankStore.formatMistakeNote(q)
        assertTrue(note.contains("A".repeat(200)))
        assertFalse(note.contains("A".repeat(201)))
        assertTrue(note.endsWith("Ans: 20"))
    }
}
