package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.nativeui.ui.home.CONCEPT_DAY_PREFS
import app.omkar.lockedin.nativeui.ui.home.conceptDayDismissKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConceptOfTheDayWiringTest {

    @Test
    fun cacheRoundTripAndDismissPersist() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences(CONCEPT_DAY_PREFS, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val dateKey = "2026-12-21"
        val entry = ConceptOfTheDay.buildFallback(
            dateKey = dateKey,
            dayOfYear = 355,
            chapters = listOf("Physics" to "Kinematics", "Chemistry" to "Thermodynamics")
        )
        ConceptOfTheDay.saveCached(prefs, entry)

        val loaded = ConceptOfTheDay.loadCached(prefs, dateKey)
        assertNotNull(loaded)
        assertEquals(entry.chapter, loaded?.chapter)
        assertEquals(entry.subject, loaded?.subject)

        assertFalse(prefs.getBoolean(conceptDayDismissKey(dateKey), false))
        prefs.edit().putBoolean(conceptDayDismissKey(dateKey), true).commit()
        assertTrue(prefs.getBoolean(conceptDayDismissKey(dateKey), false))
    }

    @Test
    fun addAutoCardFiresOncePerDay() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val dateKey = "2026-12-21"
        val entry = ConceptOfTheDay.buildFallback(
            dateKey = dateKey,
            dayOfYear = 12,
            chapters = listOf("Biology" to "Cell Division")
        )
        val (front, back) = ConceptOfTheDay.toFlashcardPair(entry)
        val card = FlashcardItem(
            deckId = "concept_day",
            subject = entry.subject,
            front = front,
            back = back,
            sourceTag = "Concept of the Day",
            sourceId = "concept_day_$dateKey",
            sourceType = ConceptOfTheDay.SOURCE_TYPE
        )

        val firstWrite = RevisionDeckStore.addAutoCard(
            context = ctx,
            deckId = "concept_day",
            card = card,
            deckTitle = "Concept of the Day",
            deckSubject = "All"
        )
        val secondWrite = RevisionDeckStore.addAutoCard(
            context = ctx,
            deckId = "concept_day",
            card = card,
            deckTitle = "Concept of the Day",
            deckSubject = "All"
        )

        assertTrue(firstWrite)
        assertFalse(secondWrite)
    }
}
