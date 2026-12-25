package app.omkar.lockedin.nativeui.ai

import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.data.ErrorReasonTag
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.focus.MicroRetroRating
import app.omkar.lockedin.nativeui.focus.MicroRetroRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SenseiContextAssemblerTest {

    private val now = 1_700_000_000_000L

    private fun card(
        id: String,
        dueAtMs: Long,
        errorTag: String?
    ) = FlashcardItem(
        id = id,
        deckId = "deck-1",
        subject = "Physics",
        front = "Q$id",
        back = "A$id",
        dueAtMs = dueAtMs,
        errorTag = errorTag
    )

    @Test
    fun emptyStateReturnsEmptyStringAndDoesNotMutateSystemPrompt() {
        val block = SenseiContextAssembler.assemble(nowMs = now)
        assertEquals("", block)

        val base = "You are Sensei, a focused JEE tutor."
        assertEquals(base, SenseiContextAssembler.appendToSystemPrompt(base, block))
    }

    @Test
    fun includesOnlyLecturesDonePracticeLeftChapters() {
        val stages = mapOf(
            "Electrostatics" to ChapterStage.LECTURES_DONE_PRACTICE_LEFT,
            "Rotational Motion" to ChapterStage.NOT_STARTED,
            "Thermodynamics" to ChapterStage.REVISED,
            "Optics" to ChapterStage.LECTURES_DONE_PRACTICE_LEFT,
            "   " to ChapterStage.LECTURES_DONE_PRACTICE_LEFT
        )

        val block = SenseiContextAssembler.assemble(chapterStages = stages, nowMs = now)
        assertTrue(block.contains("skip L1"))
        assertTrue(block.contains("Electrostatics"))
        assertTrue(block.contains("Optics"))
        assertFalse(block.contains("Rotational Motion"))
        assertFalse(block.contains("Thermodynamics"))
    }

    @Test
    fun summarizesDueErrorTagCountAndTopTagsOnly() {
        val cards = listOf(
            card("1", now - 1000, ErrorReasonTag.CONCEPT_GAP.wire),
            card("2", now - 2000, ErrorReasonTag.CONCEPT_GAP.wire),
            card("3", now - 3000, ErrorReasonTag.CONCEPT_GAP.wire),
            card("4", now - 1000, ErrorReasonTag.SILLY_ERROR.wire),
            card("5", now - 1000, ErrorReasonTag.SILLY_ERROR.wire),
            card("6", now - 1000, ErrorReasonTag.TIME_PRESSURE.wire),
            card("7", now + 60_000, ErrorReasonTag.FORGOT_FORMULA.wire), // not due yet
            card("8", now - 1000, null) // legacy untagged card
        )

        val snap = SenseiContextAssembler.snapshot(cards = cards, nowMs = now)
        assertEquals(6, snap.dueErrorCount)
        assertEquals(
            listOf(
                ErrorReasonTag.CONCEPT_GAP to 3,
                ErrorReasonTag.SILLY_ERROR to 2,
                ErrorReasonTag.TIME_PRESSURE to 1
            ),
            snap.topErrorTags
        )

        val block = SenseiContextAssembler.formatBlock(snap)
        assertTrue(block.contains("Due error retries: 6 (CONCEPT_GAP=3, SILLY_ERROR=2, TIME_PRESSURE=1)"))
        assertFalse(block.contains("FORGOT_FORMULA"))
    }

    @Test
    fun takesLatestThreeRetrosWithCleanNotes() {
        val retros = listOf(
            MicroRetroRecord("s1", MicroRetroRating.SOLID, "oldest ignored", 1000L),
            MicroRetroRecord("s2", MicroRetroRating.STUCK, "Torque sign\nconfusion", 4000L),
            MicroRetroRecord("s3", MicroRetroRating.PARTIAL, "  slow on integrals  ", 3000L),
            MicroRetroRecord("s4", MicroRetroRating.SOLID, "", 2000L)
        )

        val block = SenseiContextAssembler.assemble(retros = retros, nowMs = now)
        assertTrue(block.contains("Recent retros: STUCK: Torque sign confusion; PARTIAL: slow on integrals; SOLID"))
        assertFalse(block.contains("oldest ignored"))
    }

    @Test
    fun combinesAllSectionsAndAppendsToSystemPrompt() {
        val block = SenseiContextAssembler.assemble(
            chapterStages = mapOf("Modern Physics" to ChapterStage.LECTURES_DONE_PRACTICE_LEFT),
            cards = listOf(card("1", now - 500, ErrorReasonTag.FORGOT_FORMULA.wire)),
            retros = listOf(MicroRetroRecord("s1", MicroRetroRating.PARTIAL, "missed photoelectric cutoff", now)),
            nowMs = now
        )
        val merged = SenseiContextAssembler.appendToSystemPrompt("Base prompt.", block)
        assertTrue(merged.startsWith("Base prompt.\n\n[Student Context]"))
        assertTrue(merged.contains("Modern Physics"))
        assertTrue(merged.contains("FORGOT_FORMULA=1"))
        assertTrue(merged.contains("PARTIAL: missed photoelectric cutoff"))
    }
}
