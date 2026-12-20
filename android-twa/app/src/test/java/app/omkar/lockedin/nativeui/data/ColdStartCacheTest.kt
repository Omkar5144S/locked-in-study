package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ColdStartCacheTest {

    @Test
    fun cacheHitExpiryAndInvalidation() {
        ColdStartCache.invalidate()
        assertNull(ColdStartCache.getIfFresh(nowMs = 1_000L))

        ColdStartCache.put(
            chapterAccuracies = listOf(PyqChapterAccuracy("Physics", "Optics", 4, 5, 80)),
            dueCardsCount = 12,
            nowMs = 1_000L
        )
        val hit = ColdStartCache.getIfFresh(maxAgeMs = 10_000L, nowMs = 5_000L)
        assertNotNull(hit)
        assertEquals(12, hit?.dueCardsCount)

        // Expired
        assertNull(ColdStartCache.getIfFresh(maxAgeMs = 10_000L, nowMs = 20_000L))

        // Invalidated
        ColdStartCache.invalidate()
        assertNull(ColdStartCache.getIfFresh(maxAgeMs = 10_000L, nowMs = 1_000L))
    }
}
