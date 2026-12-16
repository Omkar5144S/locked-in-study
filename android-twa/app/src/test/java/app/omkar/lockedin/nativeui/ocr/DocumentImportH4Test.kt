package app.omkar.lockedin.nativeui.ocr

import app.omkar.lockedin.nativeui.data.FlaggedMistakeEntry
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.PyqQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentImportH4Test {

    @Test
    fun pdfPagePlanCapsAtTenAndTracksProgress() {
        val underCap = DocumentImportLogic.computePdfPagePlan(4)
        assertEquals(4, underCap.cappedPages)
        assertFalse(underCap.isTruncated)

        val exactCap = DocumentImportLogic.computePdfPagePlan(10)
        assertEquals(10, exactCap.cappedPages)
        assertFalse(exactCap.isTruncated)

        val overCap = DocumentImportLogic.computePdfPagePlan(24)
        assertEquals(10, overCap.cappedPages)
        assertTrue(overCap.isTruncated)

        val zeroCap = DocumentImportLogic.computePdfPagePlan(-3)
        assertEquals(0, zeroCap.cappedPages)
        assertFalse(zeroCap.isTruncated)

        val progress = PdfRenderProgress(currentPage = 5, totalRawPages = 24, cappedPages = 10, isTruncated = true)
        assertEquals(0.5f, progress.progressFraction, 0.001f)
    }

    @Test
    fun normalizeOcrTextCleansWhitespaceHyphensAndUnicode() {
        val raw = "Q1.\u00A0Find\u200B  accelera-\n  tion of “body”\r\n\r\n\r\nwhen   F = 10 N.\n"
        val normalized = DocumentImportLogic.normalizeOcrText(raw)
        assertEquals("Q1. Find acceleration of \"body\"\n\nwhen F = 10 N.", normalized)
        assertEquals("", DocumentImportLogic.normalizeOcrText("   \n\t  "))
    }

    @Test
    fun schemaValidationHandlesMissingOptionsMalformedJsonAndNonAdAnswers() {
        val malformed = DocumentImportLogic.parseExtractedQuestionsJson("{not valid json")
        assertTrue(malformed is ExtractionParseResult.Failure)

        val fencedJson = """
            ```json
            {
              "questions": [
                {
                  "q": "Find velocity at t = 2 s if x = t^2.",
                  "opts": ["2 m/s", "4 m/s"],
                  "ans": "E",
                  "chapter": "Kinematics"
                },
                {
                  "q": "What is the SI unit of force?",
                  "opts": ["Joule", "Newton", "Watt", "Pascal"],
                  "ans": "b",
                  "subject": "Physics",
                  "chapter": "Laws of Motion"
                },
                {
                  "q": "Numeric invalid answer index test",
                  "opts": ["1", "2", "3", "4"],
                  "ans": 5
                }
              ]
            }
            ```
        """.trimIndent()

        val result = DocumentImportLogic.parseExtractedQuestionsJson(fencedJson, defaultSubject = "Physics")
        assertTrue(result is ExtractionParseResult.Success)
        val success = result as ExtractionParseResult.Success
        assertEquals(3, success.questions.size)

        // Missing options stay <4 (never invented), and "E" stays unconfirmed (null)
        val q1 = success.questions[0]
        assertEquals(2, q1.opts.size)
        assertFalse(q1.hasFourOptions)
        assertNull(q1.ansIndex)
        assertFalse(q1.isAnswerConfirmed)
        assertEquals("Unconfirmed", q1.ansLetter)

        // Valid lowercase "b" -> index 1
        val q2 = success.questions[1]
        assertTrue(q2.hasFourOptions)
        assertEquals(1, q2.ansIndex)
        assertTrue(q2.isAnswerConfirmed)
        assertEquals("B", q2.ansLetter)

        // Out-of-range integer 5 -> null
        val q3 = success.questions[2]
        assertNull(q3.ansIndex)
    }

    @Test
    fun duplicateDetectionFlagsExistingPyqsAndMistakes() {
        val existingPyqs = listOf(
            PyqQuestion(
                id = "pyq_1",
                subject = "Physics",
                chapter = "Rotational Motion",
                exam = "JEE Main",
                difficulty = "medium",
                q = "A solid sphere rolls without slipping down an inclined plane of angle theta.",
                opts = listOf("g sin theta", "5/7 g sin theta", "2/5 g sin theta", "1/2 g sin theta"),
                ans = 1,
                solution = "a = g sin theta / (1 + I/mR^2)",
                trap = "Remember I = 2/5 mR^2",
                tags = emptyList(),
                source = "original"
            )
        )
        val existingMistakes = listOf(
            FlaggedMistakeEntry(
                dateKey = "2026-12-17",
                subject = "Chemistry",
                note = "[Concept] Calculate the pH of 10^-8 M HCl aqueous solution at 25 C -> Ans (B): 6.98",
                timestampMs = 1000L,
                errorClass = MistakeErrorClass.CONCEPT
            )
        )
        val drafts = listOf(
            ExtractedQuestionDraft(
                id = "d1",
                q = "A solid sphere rolls without slipping down an inclined plane of angle theta!",
                opts = listOf("A", "B", "C", "D"),
                ansIndex = 1,
                subject = "Physics",
                chapter = "Rotational Motion",
                exam = "JEE Main",
                difficulty = "medium",
                solution = "",
                trap = ""
            ),
            ExtractedQuestionDraft(
                id = "d2",
                q = "Calculate the pH of 10^-8 M HCl aqueous solution at 25 C",
                opts = listOf("8", "6.98", "7.02", "6"),
                ansIndex = 1,
                subject = "Chemistry",
                chapter = "Ionic Equilibrium",
                exam = "JEE Main",
                difficulty = "medium",
                solution = "",
                trap = ""
            ),
            ExtractedQuestionDraft(
                id = "d3",
                q = "Find the equivalent resistance between points A and B in a Wheatstone bridge.",
                opts = listOf("R", "2R", "R/2", "4R"),
                ansIndex = 0,
                subject = "Physics",
                chapter = "Current Electricity",
                exam = "JEE Main",
                difficulty = "easy",
                solution = "",
                trap = ""
            )
        )

        val checked = DocumentImportLogic.detectDuplicates(drafts, existingPyqs, existingMistakes)
        assertNotNull(checked[0].duplicateMatch)
        assertEquals("PYQ Bank", checked[0].duplicateMatch?.sourceLabel)
        assertFalse(checked[0].isAccepted)

        assertNotNull(checked[1].duplicateMatch)
        assertEquals("Mistake Log", checked[1].duplicateMatch?.sourceLabel)
        assertFalse(checked[1].isAccepted)

        assertNull(checked[2].duplicateMatch)
        assertTrue(checked[2].isAccepted)
    }

    @Test
    fun reviewTransitionsAndCommitValidationWorkCleanly() {
        val initial = listOf(
            ExtractedQuestionDraft(
                id = "d1",
                q = "Question one with full details and options.",
                opts = listOf("1", "2", "3", "4"),
                ansIndex = null,
                subject = "Maths",
                chapter = "Calculus",
                exam = "JEE Main",
                difficulty = "medium",
                solution = "",
                trap = ""
            )
        )

        // Unconfirmed answer cannot commit to PYQ bank
        assertNotNull(DocumentImportLogic.validateForPyqCommit(initial[0]))
        assertNull(DocumentImportLogic.toPyqQuestion(initial[0]))

        // Edit answer to C (2) -> valid PYQ
        val edited = DocumentImportLogic.updateDraft(initial, "d1") { it.copy(ansIndex = 2) }
        assertNull(DocumentImportLogic.validateForPyqCommit(edited[0]))
        val pyq = DocumentImportLogic.toPyqQuestion(edited[0], uniqueId = "imported_1")
        assertNotNull(pyq)
        assertEquals(2, pyq?.ans)
        assertEquals("imported", pyq?.source)

        // Toggle / reject / accept non-duplicates
        val toggled = DocumentImportLogic.toggleAccept(edited, "d1")
        assertTrue(DocumentImportLogic.acceptedDrafts(toggled).isEmpty())
        val accepted = DocumentImportLogic.acceptAllNonDuplicates(toggled)
        assertEquals(1, DocumentImportLogic.acceptedDrafts(accepted).size)
        val rejected = DocumentImportLogic.rejectAll(accepted)
        assertEquals(0, DocumentImportLogic.acceptedDrafts(rejected).size)

        // Pending serialization round-trip
        val pending = listOf(
            PendingExtractionItem(
                id = "p1",
                createdAtMs = 12345L,
                purpose = DocumentImportPurpose.PYQ_BANK,
                sourceLabel = "DPP-4.pdf",
                rawOcrText = "Find integral of sin(x) dx",
                subjectHint = "Maths"
            )
        )
        val roundTripped = DocumentImportLogic.parsePendingItems(DocumentImportLogic.serializePendingItems(pending))
        assertEquals(1, roundTripped.size)
        assertEquals("DPP-4.pdf", roundTripped[0].sourceLabel)
        assertEquals(DocumentImportPurpose.PYQ_BANK, roundTripped[0].purpose)
    }
}
