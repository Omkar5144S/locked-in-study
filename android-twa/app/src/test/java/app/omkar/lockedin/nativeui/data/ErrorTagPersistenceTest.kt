package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
class ErrorTagPersistenceTest {

    private fun context(): Context = RuntimeEnvironment.getApplication()

    @Test
    fun `errorTag and errorRetryStage survive gradeCard and loadDeck`() {
        val ctx = context()
        val deckId = "test_error_tag_persist"
        val cardId = "card_1"
        val nowMs = 1_700_000_000_000L

        RevisionDeckStore.saveDeck(
            ctx,
            RevisionDeck(
                deckId = deckId,
                title = "Error Tag Persist",
                subject = "Physics",
                cards = listOf(
                    FlashcardItem(
                        id = cardId,
                        deckId = deckId,
                        front = "F = ?",
                        back = "ma",
                        subject = "Physics"
                    )
                )
            )
        )

        val updated = RevisionDeckStore.gradeCard(
            context = ctx,
            deckId = deckId,
            cardId = cardId,
            grade = ReviewGrade.AGAIN,
            nowMs = nowMs,
            errorTag = ErrorReasonTag.CONCEPT_GAP
        )
        assertNotNull(updated)

        val reloaded = RevisionDeckStore.loadDeck(ctx, deckId)
        assertNotNull(reloaded)
        val card = reloaded!!.cards.first { it.id == cardId }
        assertEquals(ErrorReasonTag.CONCEPT_GAP.wire, card.errorTag)
        assertTrue("Expected errorRetryStage > 0", card.errorRetryStage > 0)
    }

    @Test
    fun `legacy card without errorTag fields loads safely`() {
        val ctx = context()
        val deckId = "test_legacy_error_tag"
        val dir = File(ctx.filesDir, "revision-decks").apply { mkdirs() }
        val file = File(dir, "$deckId.json.gz")
        val legacyJson = """
            {
              "deckId": "$deckId",
              "title": "Legacy",
              "subject": "Maths",
              "updatedAtMs": 1000,
              "cards": [
                {
                  "id": "legacy_1",
                  "front": "2+2",
                  "back": "4",
                  "subject": "Maths"
                }
              ]
            }
        """.trimIndent()
        GZIPOutputStream(FileOutputStream(file)).use { it.write(legacyJson.toByteArray(Charsets.UTF_8)) }

        val loaded = RevisionDeckStore.loadDeck(ctx, deckId)
        assertNotNull(loaded)
        val card = loaded!!.cards.first()
        assertNull(card.errorTag)
        assertEquals(0, card.errorRetryStage)
    }
}
