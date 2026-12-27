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
    fun stripMd_removesMarkdownAndUnwrapsMath() {
        assertEquals("Force is F = ma", OfflineStudyEngine.stripMd("## **Force** is \$F = ma\$ >"))
    }
}
