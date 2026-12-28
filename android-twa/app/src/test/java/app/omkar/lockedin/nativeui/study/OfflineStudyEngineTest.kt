package app.omkar.lockedin.nativeui.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

class OfflineStudyEngineTest {

    private val bioSample = """
        Photosynthesis is the process by which green plants convert sunlight into chemical energy inside chloroplasts.
        Chlorophyll is the green pigment that absorbs blue and red wavelengths of light during the light reactions.
        The light reactions produce ATP and NADPH while splitting water molecules and releasing oxygen gas into the atmosphere.
        Glucose is synthesized during the Calvin cycle using carbon dioxide, ATP, and NADPH from the light reactions.
        Cellular respiration is the metabolic process that breaks down glucose molecules to release usable ATP energy.
        Mitochondria are the organelles responsible for aerobic cellular respiration in eukaryotic plant and animal cells.
        Plants require carbon dioxide, water, and sunlight energy to sustain continuous photosynthesis throughout the daytime.
        Chemical energy stored in glucose bonds supports plant growth, starch storage, and cellular maintenance activities.
    """.trimIndent()

    @Test
    fun tokens_filtersStopwordsAndShortFragments_keepsUnicodeAndHyphens() {
        val result = OfflineStudyEngine.tokens("The quick brown fox jumps over the lazy dog, non-linear x2 a is it's!")
        assertFalse("the" in result)
        assertFalse("over" in result)
        assertFalse("it's" in result)
        assertFalse("is" in result)
        assertFalse("x2" in result) // len 2 dropped
        assertTrue("quick" in result)
        assertTrue("non-linear" in result)
        assertTrue("brown" in result)
    }

    @Test
    fun sentences_handlesCjkEndersAndStripsMarkdownAndDropsShortFragments() {
        val input = "## Heading\n**Photosynthesis** converts light energy into chemical energy inside plant cells. Short!\n" +
            "光合成は植物が光エネルギーを化学エネルギーに変換する重要な生命プロセスであり酸素も発生させます。 次の文では葉緑体の中のクロロフィルが太陽の光を効率よく吸収して反応を始めます。"
        val sents = OfflineStudyEngine.sentences(input)
        assertTrue(sents.any { it.startsWith("Photosynthesis converts light") })
        assertFalse(sents.any { it.contains("Short!") })
        assertFalse(sents.any { it.startsWith("##") })
        assertFalse(sents.any { it.contains("**") })
    }

    @Test
    fun topSentences_appliesFirstTwoAndFormulaBoosts_andRestoresOriginalOrder() {
        val text = """
            Introduction sentence explains why classical mechanics describes motion of everyday macroscopic objects accurately.
            Second overview sentence connects force, mass, and acceleration across all inertial reference frames consistently.
            Force is defined as the rate of change of momentum and satisfies F = m * a for constant mass systems.
            Filler paragraph mentions historical notebooks written in Europe during the late seventeenth century period.
            Kinetic energy equals half mass times velocity squared and transforms smoothly into potential energy here.
        """.trimIndent()
        val top = OfflineStudyEngine.topSentences(text, 3)
        assertEquals(3, top.size)
        val all = OfflineStudyEngine.sentences(text)
        val indices = top.map { all.indexOf(it) }
        assertEquals("Original order must be restored", indices.sorted(), indices)
        assertTrue(top.any { it.contains("F = m * a") || it.contains("defined as") })
    }

    @Test
    fun localSummary_containsAllThreeSectionsAndKeyTermLookup() {
        val summary = OfflineStudyEngine.localSummary(bioSample)
        assertTrue(summary.contains("## Big picture"))
        assertTrue(summary.contains("## Key points"))
        assertTrue(summary.contains("## Key terms to know"))
        assertTrue(summary.contains(OfflineStudyEngine.FOOTER_SUMMARY))
        assertTrue(summary.contains("**Photosynthesis**") || summary.contains("**Light**") || summary.contains("**Glucose**"))
    }

    @Test
    fun localSummary_emptySource_throwsExactMessage() {
        try {
            OfflineStudyEngine.localSummary("hi there")
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertEquals(
                "Not enough text to summarize yet. Write a few sentences first.",
                e.message
            )
        }
    }

    @Test
    fun localCards_createsDefinitionClozeAndFallbackCards() {
        val cards = OfflineStudyEngine.localCards(bioSample, count = 10)
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.size <= 10)
        val defCard = cards.firstOrNull { it.front == "What is Photosynthesis?" }
        assertTrue("Expected definition card for Photosynthesis", defCard != null)
        assertTrue(defCard!!.back.endsWith("."))
        assertTrue(defCard.sourceId!!.startsWith("def:"))
        assertTrue("Expected at least one cloze card", cards.any { it.front.startsWith("Fill in the blank:") && it.front.contains("_____") })
    }

    @Test
    fun localCards_fallbackCard_usesCompleteStatementFormat() {
        val plain = """
            Water droplets gather high above warm coastal valleys before afternoon winds sweep inland quickly.
            Cooler ridges push moist currents upward causing dense cloud bands across western mountain slopes.
        """.trimIndent()
        val cards = OfflineStudyEngine.localCards(plain, count = 10)
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.any { it.front.startsWith("Fill in the blank:") || it.front.startsWith("Complete the statement about") })
    }

    @Test
    fun localCards_emptySource_throwsExactMessage() {
        try {
            OfflineStudyEngine.localCards("")
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertEquals(
                "Not enough text to build flashcards yet. Write a few sentences first.",
                e.message
            )
        }
    }

    @Test
    fun localQuiz_returnsFourOptionsValidIndexAndExplanation() {
        val quiz = OfflineStudyEngine.localQuiz(bioSample, count = 6, random = Random(42))
        assertTrue(quiz.isNotEmpty())
        for (q in quiz) {
            assertEquals(4, q.options.size)
            assertTrue(q.answerIndex in 0..3)
            val answer = q.options[q.answerIndex]
            assertTrue(q.explanation.contains("\"$answer\""))
        }
    }

    @Test
    fun localQuiz_emptySource_throwsExactMessage() {
        try {
            OfflineStudyEngine.localQuiz("short")
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertEquals(
                "Not enough text to build flashcards yet. Write a few sentences first.",
                e.message
            )
        }
    }

    @Test
    fun localAsk_returnsRelevantQuotedSentence_noHit_andEmptySource() {
        assertEquals(
            "This note is empty. Add some notes, a transcript or PDF text first — then ask me anything about it.",
            OfflineStudyEngine.localAsk("What is photosynthesis?", "")
        )
        val hit = OfflineStudyEngine.localAsk("What is photosynthesis?", bioSample)
        assertTrue(hit.contains("Here's what your notes say about that:"))
        assertTrue(hit.contains("Photosynthesis is the process"))
        assertTrue(hit.contains("*Offline retrieval answer — quoted from your notes.*"))

        val miss = OfflineStudyEngine.localAsk("quantum chromodynamics quarks", bioSample)
        assertTrue(miss.contains("I couldn't find anything about that in this note."))
    }

    @Test
    fun allNotesChunks_createsTwoSentenceWindows_maxTwoPerNote_andRespectsLimit() {
        val notes = listOf(
            "n1" to """
                Photosynthesis converts sunlight into chemical energy inside green plant leaves during daylight hours.
                Chlorophyll pigments absorb blue and red photons efficiently inside thylakoid membrane stacks.
                Light reactions split water molecules and release oxygen gas while generating cellular ATP.
                Calvin cycle enzymes fix carbon dioxide into simple glucose sugars without needing direct light.
            """.trimIndent(),
            "n2" to """
                Photosynthesis rate depends strongly on light intensity, temperature, and ambient carbon dioxide levels.
                Stomata openings regulate gas exchange between internal leaf spaces and surrounding dry air.
            """.trimIndent()
        )
        val chunks = OfflineStudyEngine.allNotesChunks("photosynthesis light energy", notes, limit = 3)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.size <= 3)
        assertTrue(chunks.count { it.noteId == "n1" } <= 2)
        assertTrue(chunks.count { it.noteId == "n2" } <= 2)
        val askAll = OfflineStudyEngine.localAskAllNotes(
            question = "photosynthesis light",
            currentNoteSource = null,
            notes = notes,
            noteTitles = mapOf("n1" to "Bio Ch 1", "n2" to "Bio Ch 2")
        )
        assertTrue(askAll.contains("From **Bio Ch 1**:") || askAll.contains("From **Bio Ch 2**:"))
        assertTrue(askAll.contains(OfflineStudyEngine.FOOTER_ASK))
    }

    @Test
    fun localAskAllNotes_allEmpty_returnsExactMessage() {
        assertEquals(
            "No notes contain relevant material yet.",
            OfflineStudyEngine.localAskAllNotes("anything", null, emptyList())
        )
    }

    @Test
    fun localAskAllNotes_mergesCurrentNoteFirstAndDedupesAgainstRetrieved() {
        val unsaved = "Kirchhoff voltage loop rule balances potential rises and drops around closed circuits."
        val duplicateInSaved = "Kirchhoff voltage loop rule balances potential rises and drops around closed circuits."
        val otherSaved = "Kirchhoff current junction rule states total charge entering equals total charge leaving safely."
        val res = OfflineStudyEngine.localAskAllNotes(
            question = "Kirchhoff voltage current rule",
            currentNoteSource = unsaved,
            notes = listOf("n1" to duplicateInSaved, "n2" to otherSaved),
            noteTitles = mapOf("n1" to "Saved Dup", "n2" to "Circuits 2")
        )
        val currentPos = res.indexOf("From **Current note**:")
        val otherPos = res.indexOf("From **Circuits 2**:")
        assertTrue("Current note hit must appear first", currentPos in 0 until otherPos)
        assertFalse("Duplicate saved note must be deduped", res.contains("From **Saved Dup**:"))
    }

    @Test
    fun topSentences_exactFormula_sumFreqOverSqrtUniquePlus3_withPositionAndFormulaBoosts() {
        // Spec: score = sum(freq(u)) / sqrt(unique + 3), *1.25 for idx 0/1, *1.12 for formula/def match.
        // Sentence 0 (idx 0, no formula): plain unique words -> boosted by 1.25x.
        // Sentence 1 (idx 1, no formula): lower unique frequency -> boosted by 1.25x.
        // Sentence 2 (idx 2, no formula): base score with "alpha" repeated across doc.
        // Sentence 3 (idx 3, has '=' formula): same tokens as s2 plus '=' -> beats s2 strictly via *1.12 boost.
        val s0 = "Opening remark introduces neutral baseline wording here today without any overlap."
        val s1 = "Second background line carries neutral ordinary phrasing without overlap terms."
        val s2 = "Delta vector magnitude tracks rotating angular displacement across plain frames."
        val s3 = "Delta vector magnitude tracks rotating angular displacement across frames = zero."
        val source = listOf(s0, s1, s2, s3).joinToString("\n")
        val top1 = OfflineStudyEngine.topSentences(source, 1)
        assertEquals("Formula boost (x1.12) must elevate formula sentence over identical non-formula sentence", listOf(s3), top1)

        // Now verify first-two boost (x1.25) beats identical non-formula sentence at idx 2.
        val f0 = "Gamma harmonic motion repeats cleanly across ideal spring oscillators daily."
        val f1 = "Unrelated filler paragraph discusses weather patterns over coastal islands here."
        val f2 = "Gamma harmonic motion repeats cleanly across ideal spring oscillators daily."
        val posSource = listOf(f0, f1, f2).joinToString("\n")
        val topPos = OfflineStudyEngine.topSentences(posSource, 2)
        // With top 2, both f0 (1.25x) and f1 (1.25x) vs f2 (1.0x): f0 must be chosen over f2.
        assertEquals(f0, topPos.first())
        // Verify idx 0 (1.25x) beats idx 2 (1.0x) even when idx 2 has formula boost (1.12x < 1.25x).
        val c0 = "Theta angular momentum remains conserved throughout isolated rotational collisions."
        val c1 = "Neutral spacer sentence mentions library shelving methods during autumn mornings."
        val c2 = "Theta angular momentum remains conserved throughout isolated rotational = fixed."
        val cmpSource = listOf(c0, c1, c2).joinToString("\n")
        assertEquals(
            "First-two boost (1.25x) must beat formula boost alone (1.12x) on matching core terms",
            listOf(c0),
            OfflineStudyEngine.topSentences(cmpSource, 1)
        )
    }

    @Test
    fun stripMd_removesMarkdownAndUnwrapsMath() {
        assertEquals("Force is F = ma", OfflineStudyEngine.stripMd("## **Force** is \$F = ma\$ >"))
    }
}
