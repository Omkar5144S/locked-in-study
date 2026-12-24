package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.ai.SenseiPrompts
import app.omkar.lockedin.nativeui.ai.SenseiTask
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestoneOFeaturesTest {

    @Test
    fun aiMockGeneratorParsesValidJsonArrayAndFlagsAiGenerated() {
        val raw = """
            ```json
            [
              {"subject":"Biology","chapter":"Cell: The Unit of Life","difficulty":"Easy","q":"Powerhouse of cell?","opts":["Golgi","Mitochondria","Ribosome","Lysosome"],"ans":1,"solution":"ATP synthesis."}
            ]
            ```
        """.trimIndent()
        val parsed = AiMockGenerator.parseGeneratedQuestions(raw)
        assertEquals(1, parsed.size)
        assertEquals("Biology", parsed[0].subject)
        assertEquals(1, parsed[0].ans)

        val entity = AiMockGenerator.toMockTestEntity(
            AiMockRequest(subject = "Biology", questionCount = 1, examLabel = "NEET"),
            parsed
        )
        assertTrue(entity.examType.contains(AiMockGenerator.SOURCE_AI_GENERATED))
        val customArr = AiMockGenerator.toCustomPyqJsonArray(parsed)
        assertTrue(customArr.getJSONObject(0).getBoolean("aiGenerated"))
    }

    @Test
    fun aiMockGeneratorIgnoresMalformedPayload() {
        assertTrue(AiMockGenerator.parseGeneratedQuestions("not json at all").isEmpty())
        assertTrue(AiMockGenerator.parseGeneratedQuestions("""[{"q":"No opts","ans":0}]""").isEmpty())
    }

    @Test
    fun photoQuestionFlowExtractsOptionsAndAppendsToCustomJson() {
        val ocr = """
            A body falls from rest under gravity. What is v after 2s?
            A) 10 m/s
            B) 20 m/s
            C) 30 m/s
            D) 40 m/s
        """.trimIndent()
        val draft = PhotoQuestionFlow.draftFromOcrText(ocr, "JEE Main")
        assertEquals(4, draft.options.size)
        assertEquals("10 m/s", draft.options[0])
        assertEquals("20 m/s", draft.options[1])

        val updatedJson = PhotoQuestionFlow.appendToCustomPyqJson("[]", draft.copy(correctIndex = 1))
        val arr = JSONArray(updatedJson)
        assertEquals(1, arr.length())
        assertEquals(1, arr.getJSONObject(0).getInt("ans"))
        assertEquals("PHOTO_OCR", arr.getJSONObject(0).getString("source"))
    }

    @Test
    fun conceptOfTheDayRotatesDeterministicallyAndBuildsFallback() {
        val chapters = listOf(
            "Physics" to "Kinematics",
            "Chemistry" to "Equilibrium",
            "Biology" to "Genetics"
        )
        assertEquals(0, ConceptOfTheDay.pickChapterIndex(1, chapters.size))
        assertEquals(1, ConceptOfTheDay.pickChapterIndex(2, chapters.size))
        assertEquals(2, ConceptOfTheDay.pickChapterIndex(3, chapters.size))
        assertEquals(0, ConceptOfTheDay.pickChapterIndex(4, chapters.size))

        val entry = ConceptOfTheDay.buildFallback("2026-12-20", 3, chapters, "q_bio_1")
        assertEquals("Biology", entry.subject)
        assertEquals("Genetics", entry.chapter)
        assertEquals(ConceptOfTheDay.SOURCE_TYPE, entry.sourceType)
        val (front, back) = ConceptOfTheDay.toFlashcardPair(entry)
        assertEquals("Genetics", front)
        assertTrue(back.isNotBlank())
    }

    @Test
    fun studyPlanEngineGeneratesRoundTripsAndFormatsMissionReason() {
        val plan = StudyPlanEngine.generateLocalPlan(
            examLabel = "NEET",
            examDateKey = "2027-05-02",
            dailyMinutes = 240,
            targetScorePct = 90,
            chapters = listOf("Kinematics", "Atomic Structure", "Cell Biology", "Optics", "Genetics", "Solutions"),
            weeksAvailable = 12,
            nowMs = 12345L
        )
        assertEquals(3, plan.months.size)
        val raw = StudyPlanEngine.serialize(plan)
        val restored = StudyPlanEngine.deserialize(raw)
        assertNotNull(restored)
        assertEquals("NEET", restored!!.examLabel)
        assertEquals(240, restored.dailyMinutes)
        assertEquals(90, restored.targetScorePct)

        val reason = StudyPlanEngine.toMissionReason(restored, monthIndex = 1, weekIndex = 2)
        assertTrue(reason.startsWith("Month 1 week 2: focus "))
    }

    @Test
    fun examFormatConfigMatchesJeeAndNeetSpecs() {
        val neet = ExamFormatConfig.forExamLabel("NEET")
        assertEquals(200, neet.totalQ)
        assertEquals(200, neet.durationMin)
        assertEquals(4, neet.marksCorrect)
        assertEquals(-1, neet.marksWrong)

        val jee = ExamFormatConfig.forExamLabel("JEE Main")
        assertEquals(75, jee.totalQ)
        assertEquals(180, jee.durationMin)
    }

    @Test
    fun senseiPromptInjectsDynamicExamLabelAndBilingualAutoMode() {
        val neetPrompt = SenseiPrompts.buildSystemPrompt(
            streamName = "Science (NEET)",
            subject = "Biology",
            task = SenseiTask.EXPLANATION,
            examLabel = "NEET",
            languagePref = SenseiPrompts.LANG_AUTO,
            appLanguage = SenseiPrompts.LANG_HI
        )
        assertTrue(neetPrompt.contains("Target exam: NEET."))
        assertTrue(neetPrompt.contains("Hindi"))

        val jeePrompt = SenseiPrompts.buildSystemPrompt(
            streamName = "Science (JEE)",
            subject = "Physics",
            task = SenseiTask.EXPLANATION,
            examLabel = "JEE Main",
            languagePref = SenseiPrompts.LANG_AUTO,
            appLanguage = SenseiPrompts.LANG_EN
        )
        assertTrue(jeePrompt.contains("Target exam: JEE Main."))
        assertTrue(jeePrompt.contains("English"))
    }

    @Test
    fun senseiLanguageOverrideWorks() {
        val forcedHi = SenseiPrompts.resolveLanguageInstruction("JEE Main", SenseiPrompts.LANG_HI)
        assertTrue(forcedHi.contains("Hindi"))
        val forcedEn = SenseiPrompts.resolveLanguageInstruction("NEET", SenseiPrompts.LANG_EN)
        assertTrue(forcedEn.contains("English"))
    }

    @Test
    fun academicStreamsIncludesBothJeeAndNeet() {
        assertEquals("Science (JEE)", AcademicStreamId.SCIENCE_JEE_NEET.displayName)
        assertEquals("Science (NEET)", AcademicStreamId.SCIENCE_NEET.displayName)
        assertTrue(AcademicStreams.SCIENCE_NEET_STREAM.subjects.contains("Biology"))
        assertTrue(AcademicStreams.SCIENCE_NEET_STREAM.targetPresets.contains("NEET 2026"))
        assertTrue(AcademicStreams.SCIENCE_NEET_STREAM.targetPresets.contains("NEET 2027"))
    }

    @Test
    fun conceptOfTheDayCacheKeyIsDateScoped() {
        assertEquals("concept_of_day_2026-12-20", ConceptOfTheDay.cacheKey("2026-12-20"))
    }
}
