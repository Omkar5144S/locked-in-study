package app.omkar.lockedin.nativeui.data

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [34], application = android.app.Application::class)
class AddAutoCardsBatchTest {
    private lateinit var context: Context

    private fun card(id: String, sourceId: String? = id) = FlashcardItem(
        id = id,
        deckId = "batch",
        subject = "Physics",
        front = "front $id",
        back = "back $id",
        sourceId = sourceId,
        sourceType = "test"
    )

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        File(context.filesDir, "revision-decks").deleteRecursively()
        RevisionDeckStore.deckWriteCount.set(0)
    }

    @After
    fun tearDown() {
        File(context.filesDir, "revision-decks").deleteRecursively()
    }

    @Test
    fun batchOfThreeCardsCostsOneDeckWrite() = runBlocking {
        val added = RevisionDeckStore.addAutoCardsBatch(
            context,
            "batch",
            listOf(card("c1"), card("c2"), card("c3"))
        )

        assertEquals(3, added)
        assertEquals(1, RevisionDeckStore.deckWriteCount.get())
        assertEquals(3, RevisionDeckStore.loadDeck(context, "batch")!!.cards.size)
    }

    @Test
    fun duplicateSourceIdsWithinBatchCollapse() = runBlocking {
        val added = RevisionDeckStore.addAutoCardsBatch(
            context,
            "batch",
            listOf(card("c1", sourceId = "src-1"), card("c2", sourceId = "src-1"), card("c3", sourceId = null))
        )

        assertEquals(2, added)
        assertEquals(1, RevisionDeckStore.deckWriteCount.get())
        val sourceIds = RevisionDeckStore.loadDeck(context, "batch")!!.cards.mapNotNull { it.sourceId }
        assertEquals(listOf("src-1"), sourceIds)
    }

    @Test
    fun sourceIdsAlreadyInDeckAreNotAddedAgain() = runBlocking {
        RevisionDeckStore.addAutoCardsBatch(context, "batch", listOf(card("c1", sourceId = "src-1")))
        RevisionDeckStore.deckWriteCount.set(0)

        val added = RevisionDeckStore.addAutoCardsBatch(
            context,
            "batch",
            listOf(card("c2", sourceId = "src-1"), card("c3", sourceId = "src-2"))
        )

        assertEquals(1, added)
        assertEquals(1, RevisionDeckStore.deckWriteCount.get())
        assertEquals(2, RevisionDeckStore.loadDeck(context, "batch")!!.cards.size)
    }

    @Test
    fun allDuplicatesStillAvoidsADeckWrite() = runBlocking {
        RevisionDeckStore.addAutoCardsBatch(context, "batch", listOf(card("c1", sourceId = "src-1")))
        RevisionDeckStore.deckWriteCount.set(0)

        val added = RevisionDeckStore.addAutoCardsBatch(
            context,
            "batch",
            listOf(card("c2", sourceId = "src-1"))
        )

        assertEquals(0, added)
        assertEquals(0, RevisionDeckStore.deckWriteCount.get())
    }

    @Test
    fun seederBatchSeedsAllWrongQuestionsOnce() = runBlocking {
        val question = PyqQuestion(
            id = "q1",
            subject = "Physics",
            chapter = "Kinematics",
            exam = "JEE Main",
            difficulty = "medium",
            q = "Velocity with constant speed?",
            opts = listOf("Zero", "9.8"),
            ans = 0,
            solution = "Direction changes, acceleration is not zero.",
            trap = "",
            tags = emptyList(),
            source = "original"
        )
        val other = question.copy(id = "q2")
        RevisionDeckStore.deckWriteCount.set(0)

        val added = PyqWrongCardSeeder.seedWrongPyqs(
            context,
            listOf(question to AttemptContext(), other to AttemptContext(), question to AttemptContext())
        )

        assertEquals(2, added)
        assertEquals(1, RevisionDeckStore.deckWriteCount.get())
        assertEquals("PYQ Wrong Answers", RevisionDeckStore.loadDeck(context, PyqWrongCardSeeder.DECK_ID)!!.title)
    }
}
