package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SourceLinkagePersistenceTest {

    private fun context(): Context = RuntimeEnvironment.getApplication()

    @Test
    fun `source linkage fields round-trip through saveDeck and loadDeck`() {
        val ctx = context()
        val deckId = "test_source_linkage_round_trip"
        val card = FlashcardItem(
            id = "card_src_1",
            deckId = deckId,
            subject = "Physics",
            front = "tau = ?",
            back = "I * alpha",
            sourceId = "lasso_0123456789abcdef",
            sourceType = LassoCardLogic.SOURCE_TYPE_NOTE_LASSO,
            sourceNoteId = "deck-42",
            sourcePageId = "page-uuid-99",
            sourceBlockId = "block-uuid-7",
            sourceStrokeIds = listOf("s1", "s2")
        )

        RevisionDeckStore.saveDeck(
            ctx,
            RevisionDeck(
                deckId = deckId,
                title = "Source Linkage",
                subject = "Physics",
                cards = listOf(card)
            )
        )

        val loaded = RevisionDeckStore.loadDeck(ctx, deckId)
        assertNotNull(loaded)
        val reloaded = loaded!!.cards.first { it.id == "card_src_1" }
        assertEquals("lasso_0123456789abcdef", reloaded.sourceId)
        assertEquals("deck-42", reloaded.sourceNoteId)
        assertEquals("page-uuid-99", reloaded.sourcePageId)
        assertEquals("block-uuid-7", reloaded.sourceBlockId)
        assertEquals(listOf("s1", "s2"), reloaded.sourceStrokeIds)
    }

    @Test
    fun `source linkage fields survive gradeCard`() {
        val ctx = context()
        val deckId = "test_source_linkage_grade"
        val card = LassoCardLogic.buildDraftCard(
            noteId = "deck1_p0",
            subject = "Maths",
            extractedText = "sin^2 x + cos^2 x = 1",
            backText = "Pythagorean identity",
            strokeIds = listOf("st-a", "st-b"),
            noteTitle = "Trig",
            deckId = deckId,
            sourceNoteId = "deck-1",
            sourcePageId = "page-uuid-1"
        )

        RevisionDeckStore.saveDeck(
            ctx,
            RevisionDeck(deckId = deckId, title = "Trig", subject = "Maths", cards = listOf(card))
        )

        RevisionDeckStore.gradeCard(
            context = ctx,
            deckId = deckId,
            cardId = card.id,
            grade = ReviewGrade.GOOD,
            nowMs = 1_700_000_000_000L
        )

        val reloaded = RevisionDeckStore.loadDeck(ctx, deckId)!!.cards.first()
        assertEquals("deck-1", reloaded.sourceNoteId)
        assertEquals("page-uuid-1", reloaded.sourcePageId)
        assertNull(reloaded.sourceBlockId)
        assertEquals(listOf("st-a", "st-b"), reloaded.sourceStrokeIds)
    }

    @Test
    fun `legacy card without source linkage JSON fields deserializes as null`() {
        val ctx = context()
        val deckId = "test_legacy_source_linkage"
        val dir = File(ctx.filesDir, "revision-decks").apply { mkdirs() }
        val file = File(dir, "$deckId.json.gz")
        val legacyJson = """
            {
              "deckId": "$deckId",
              "title": "Legacy Deck",
              "subject": "Chemistry",
              "updatedAtMs": 1234,
              "cards": [
                {
                  "id": "legacy_card_1",
                  "front": "H2O",
                  "back": "Water",
                  "subject": "Chemistry",
                  "sourceId": "lasso_deadbeefdeadbeef",
                  "sourceType": "NOTE_LASSO"
                }
              ]
            }
        """.trimIndent()
        GZIPOutputStream(FileOutputStream(file)).use { it.write(legacyJson.toByteArray(Charsets.UTF_8)) }

        val loaded = RevisionDeckStore.loadDeck(ctx, deckId)
        assertNotNull(loaded)
        val card = loaded!!.cards.first()
        assertEquals("lasso_deadbeefdeadbeef", card.sourceId)
        assertNull(card.sourceNoteId)
        assertNull(card.sourcePageId)
        assertNull(card.sourceBlockId)
        assertNull(card.sourceStrokeIds)
    }

    @Test
    fun `createFlashcardsFromNotebookElements populates source linkage metadata`() {
        val ctx = context()
        val stroke = SharedStroke(
            id = "stroke-cloze-1",
            colorArgb = 0xFFFFFFFFL,
            thickness = 2f,
            points = emptyList(),
            shape = "cloze",
            text = "Capital of France is || Paris"
        )

        val deck = RevisionDeckStore.createFlashcardsFromNotebookElements(
            context = ctx,
            subject = "LinkageTest",
            elements = listOf(stroke),
            sourceNoteId = "note-deck-7",
            sourcePageId = "stable-page-uuid-42",
            sourceBlockId = "text-block-uuid-3"
        )

        val card = deck.cards.first { it.id == "nb_stroke-cloze-1" }
        assertNull(card.sourceId)
        assertNull(card.sourceType)
        assertEquals("note-deck-7", card.sourceNoteId)
        assertEquals("stable-page-uuid-42", card.sourcePageId)
        assertEquals("text-block-uuid-3", card.sourceBlockId)
        assertEquals(listOf("stroke-cloze-1"), card.sourceStrokeIds)

        val reloaded = RevisionDeckStore.loadDeck(ctx, deck.deckId)!!.cards.first { it.id == "nb_stroke-cloze-1" }
        assertEquals("note-deck-7", reloaded.sourceNoteId)
        assertEquals("stable-page-uuid-42", reloaded.sourcePageId)
        assertEquals("text-block-uuid-3", reloaded.sourceBlockId)
        assertEquals(listOf("stroke-cloze-1"), reloaded.sourceStrokeIds)
    }
}
