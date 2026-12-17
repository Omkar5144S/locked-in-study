package app.omkar.lockedin.nativeui.ui.ai.mastery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterySchemasTest {

    @Test fun diagnosticRollupCompressesCounts() {
        val events = listOf(
            DiagnosticEvent(DiagnosticTag.CONCEPT_GAP, "Optics", "q1", 1L),
            DiagnosticEvent(DiagnosticTag.CONCEPT_GAP, "Optics", "q2", 2L),
            DiagnosticEvent(DiagnosticTag.CALC_SLIP, "Optics", "q3", 3L),
            DiagnosticEvent(DiagnosticTag.TRAP_MISREAD, "Waves", "q4", 4L)
        )
        val summary = DiagnosticTagRollup.summarize(events)
        assertEquals(2, summary.size)
        assertEquals("Optics", summary[0].topic)
        assertEquals(DiagnosticTag.CONCEPT_GAP, summary[0].dominant)
        assertEquals(3, summary[0].total)
        val compressed = DiagnosticTagRollup.compress(events)
        assertTrue(compressed.contains("Optics|Concept Gap:2,Calc Slip:1"))
        assertTrue(compressed.contains("Waves|Trap/Misread:1"))
    }

    @Test fun practiceSchemaValidatesStrictly() {
        val valid = """{"schemaVersion":1,"questions":[{"id":"q1","prompt":"2+2?","options":["3","4"],"answer_index":1,"explanation":"basic"}]}"""
        val parsed = PracticeQuestionSchema.parse(valid)!!
        assertEquals(1, parsed.size)
        assertEquals(1, parsed[0].answerIndex)
        // out-of-range answer index drops the question -> null overall
        val badIndex = """{"schemaVersion":1,"questions":[{"id":"q1","prompt":"p","options":["a","b"],"answer_index":5}]}"""
        assertNull(PracticeQuestionSchema.parse(badIndex))
        // blank prompt rejected
        val blank = """{"schemaVersion":1,"questions":[{"id":"q1","prompt":"","options":["a","b"],"answer_index":0}]}"""
        assertNull(PracticeQuestionSchema.parse(blank))
        // single option rejected
        val oneOpt = """{"schemaVersion":1,"questions":[{"id":"q1","prompt":"p","options":["a"],"answer_index":0}]}"""
        assertNull(PracticeQuestionSchema.parse(oneOpt))
        // more than five questions rejected
        val six = (1..6).joinToString(",") { """{"id":"q$it","prompt":"p$it","options":["a","b"],"answer_index":0}""" }
        assertNull(PracticeQuestionSchema.parse("""{"schemaVersion":1,"questions":[$six]}"""))
        assertNull(PracticeQuestionSchema.parse("garbage"))
    }

    @Test fun dedupeAndBacklink() {
        val a = FlashcardDraft("c1", "Front?", "Back")
        val dup = FlashcardDraft("c2", "front?", "back")
        val distinct = FlashcardDraft("c3", "Other?", "Back2")
        val blank = FlashcardDraft("c4", "", "x")
        val result = MasteryDedupe.dedupe(listOf(a, dup, distinct, blank))
        assertEquals(listOf("c1", "c3"), result.map { it.id })
        val linked = MasteryDedupe.withBacklink(a, "note_9", 3, "Optics Notes")
        assertEquals("note_9", linked.sourceNoteId)
        assertEquals(3, linked.sourcePage)
        assertEquals("Optics Notes", linked.sourceTitle)
        val unlinked = MasteryDedupe.withBacklink(a, null, null, null)
        assertEquals(a, unlinked)
    }

    @Test fun feynmanParseNeverScores() {
        val raw = """{"schemaVersion":1,"topic":"Optics","score":87,"gaps":[{"gap":"image distance sign","why":"used negative","fix":"draw ray first"}],"follow_up":"What changes if object moves?"}"""
        val result = FeynmanSchema.parse(raw)!!
        assertEquals(1, result.gaps.size)
        assertEquals("Optics", result.topic)
        assertTrue(result.followUp.contains("object moves"))
        val cards = FeynmanSchema.gapsToCards(result, "note_1")
        assertEquals(1, cards.size)
        assertEquals("note_1", cards[0].sourceNoteId)
        assertTrue(cards[0].front.contains("image distance sign"))
        assertNull(FeynmanSchema.parse("""{"schemaVersion":1,"gaps":[],"follow_up":""}"""))
    }

    @Test fun lectureDigestNeverClaimsMissingTranscript() {
        val raw = """{"schemaVersion":1,"transcript_used":true,"outline":["Intro"],"flashcards":[{"id":"c1","front":"F","back":"B"}],"recall_prompts":[{"text":"Recall ray rule","timestamp_sec":42}]}"""
        val withTranscript = LectureDigestSchema.parse(raw, "vid1", transcriptAvailable = true)!!
        assertTrue(withTranscript.transcriptUsed)
        assertEquals(1, withTranscript.flashcards.size)
        assertEquals(42, withTranscript.recallPrompts[0].timestampSec)
        val without = LectureDigestSchema.parse(raw, "vid1", transcriptAvailable = false)!!
        assertFalse(without.transcriptUsed)
        assertNull(LectureDigestSchema.parse("""{"schemaVersion":1,"outline":[],"flashcards":[],"recall_prompts":[]}""", "vid1", false))
    }

    @Test fun offlineQueueAndEnablement() {
        val item = PendingCapture("p1", "hello", "typed", 1L)
        val queue = MasteryOfflineQueue.enqueue(emptyList(), item)
        assertEquals(1, queue.size)
        assertTrue(MasteryOfflineQueue.drain(queue, "p1").isEmpty())
        assertEquals(queue, MasteryOfflineQueue.drain(queue, "other"))
        assertTrue(MasteryOfflineQueue.enabled(hasKey = true, offline = false))
        assertFalse(MasteryOfflineQueue.enabled(hasKey = false, offline = false))
        assertFalse(MasteryOfflineQueue.enabled(hasKey = true, offline = true))
    }

    @Test fun deckSyncFromWrongAnswerAndMerge() {
        val spec = MasteryDeckSync.fromWrongAnswer("quiz1", "Q?", "A", "Physics", "Concept Gap")
        assertEquals("wrong_" + "quiz1".hashCode().toUInt(), spec.id)
        assertEquals("Doubt • Concept Gap", spec.sourceTag)
        val updated = spec.copy(back = "A2")
        val merged = MasteryDeckSync.merge(listOf(spec), listOf(updated))
        assertEquals(1, merged.size)
        assertEquals("A2", merged[0].back)
    }

    @Test fun reviewHubOrderingAndSummary() {
        val order = ReviewHubLogic.sessionOrder(
            cards = listOf("a" to false, "b" to true, "c" to false),
            dueIds = setOf("c")
        )
        assertEquals(listOf("c", "b", "a"), order)
        val snap = ReviewHubLogic.summarize(
            listOf(
                DeckStatus("d1", "One", due = 2, total = 10, leechCount = 3),
                DeckStatus("d2", "Two", due = 5, total = 8)
            )
        )
        assertEquals(7, snap.dueTotal)
        assertEquals("d2", snap.todayDeck!!.deckId)
        assertTrue(snap.decks.first { it.deckId == "d1" }.isLeech)
    }
}
