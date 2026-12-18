package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.io.File
import java.util.zip.GZIPOutputStream

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class PyqWrongCardSeederTest {
    private lateinit var context: Context

    private val question = PyqQuestion(
        id = "q1",
        subject = "Physics",
        chapter = "Kinematics",
        exam = "JEE Main",
        difficulty = "medium",
        q = "A body moves with constant velocity. What is its acceleration?",
        opts = listOf("Zero", "9.8", "Increasing", "Negative"),
        ans = 0,
        solution = "Constant velocity means no change in speed or direction, so acceleration is zero.",
        trap = "Confusing velocity with acceleration",
        tags = listOf("kinematics"),
        source = "original"
    )

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        File(context.filesDir, "revision-decks").deleteRecursively()
    }

    @After
    fun tearDown() {
        File(context.filesDir, "revision-decks").deleteRecursively()
    }

    @Test
    fun wrongAnswerCreatesCardWithQuestionOptionsAnswerAndSource() {
        assertTrue(PyqWrongCardSeeder.seedForAttempt(context, question, correct = false))

        val deck = RevisionDeckStore.loadDeck(context, PyqWrongCardSeeder.DECK_ID)!!
        assertEquals("PYQ Wrong Answers", deck.title)
        val card = deck.cards.single()
        assertEquals("pyq_wrong_q1", card.id)
        assertEquals("q1", card.sourceId)
        assertEquals("pyq_wrong", card.sourceType)
        assertEquals("Physics", card.subject)
        assertTrue(card.front.startsWith(question.q))
        assertTrue(card.front.contains("- Zero"))
        assertTrue(card.front.contains("- Negative"))
        assertEquals(
            "Correct: Zero\n\n" +
                "Constant velocity means no change in speed or direction, so acceleration is zero.",
            card.back
        )
        assertTrue(card.dueAtMs > 0L)
    }

    @Test
    fun repeatWrongAnswerDoesNotDuplicate() {
        assertTrue(PyqWrongCardSeeder.seedForAttempt(context, question, correct = false))
        assertTrue(!PyqWrongCardSeeder.seedForAttempt(context, question, correct = false))

        val deck = RevisionDeckStore.loadDeck(context, PyqWrongCardSeeder.DECK_ID)!!
        assertEquals(1, deck.cards.size)
    }

    @Test
    fun correctAnswerCreatesNoCard() {
        assertTrue(!PyqWrongCardSeeder.seedForAttempt(context, question, correct = true))
        assertNull(RevisionDeckStore.loadDeck(context, PyqWrongCardSeeder.DECK_ID))
    }

    @Test
    fun blankSolutionKeepsAnswerOnBackAndLongTextIsTrimmed() {
        val long = question.copy(
            q = "Q".repeat(800),
            solution = "   ",
            opts = emptyList(),
            ans = 3
        )
        PyqWrongCardSeeder.seedForAttempt(context, long, correct = false)

        val card = RevisionDeckStore.loadDeck(context, PyqWrongCardSeeder.DECK_ID)!!.cards.single()
        assertEquals(PyqWrongCardSeeder.MAX_TEXT_LENGTH, card.front.length)
        assertEquals("Correct: ?", card.back)
    }

    @Test
    fun oldDeckJsonWithoutSourceFieldsStillLoads() {
        val dir = File(context.filesDir, "revision-decks").apply { mkdirs() }
        val legacy = JSONObject()
            .put("deckId", "legacy")
            .put("title", "Legacy Deck")
            .put("subject", "All")
            .put(
                "cards",
                org.json.JSONArray().put(
                    JSONObject()
                        .put("id", "c1")
                        .put("deckId", "legacy")
                        .put("subject", "Physics")
                        .put("front", "old front")
                        .put("back", "old back")
                )
            )
            .toString()
        GZIPOutputStream(File(dir, "legacy.json.gz").outputStream()).use {
            it.write(legacy.toByteArray(Charsets.UTF_8))
        }

        val deck = RevisionDeckStore.loadDeck(context, "legacy")!!
        val card = deck.cards.single()
        assertEquals("old front", card.front)
        assertEquals("old back", card.back)
        assertNull(card.sourceId)
        assertNull(card.sourceType)
    }

    @Test
    fun sourceFieldsRoundTripThroughDeckStorage() {
        RevisionDeckStore.addAutoCard(
            context,
            "custom",
            FlashcardItem(
                id = "c1",
                deckId = "custom",
                subject = "Maths",
                front = "f",
                back = "b",
                sourceId = "src-1",
                sourceType = "pyq_wrong"
            )
        )

        val card = RevisionDeckStore.loadDeck(context, "custom")!!.cards.single()
        assertEquals("src-1", card.sourceId)
        assertEquals("pyq_wrong", card.sourceType)
    }
}
