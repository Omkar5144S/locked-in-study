package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatchDeckReadTest {

    @Test
    fun singleBatchQueryMapsBaseDeckPartCountsOnly() {
        val docs = listOf(
            "deck_a" to mapOf<String, Any?>(
                FirestoreDocCodec.FIELD_SPLIT to true,
                FirestoreDocCodec.FIELD_PART_COUNT to 3
            ),
            "deck_a__p0" to mapOf<String, Any?>(
                FirestoreDocCodec.FIELD_SPLIT to true,
                FirestoreDocCodec.FIELD_PART_INDEX to 0,
                FirestoreDocCodec.FIELD_PART_COUNT to 3
            ),
            "deck_b" to mapOf<String, Any?>(
                "title" to "Single doc deck"
            ),
            "deck_c" to mapOf<String, Any?>(
                FirestoreDocCodec.FIELD_SPLIT to true,
                FirestoreDocCodec.FIELD_PART_COUNT to 5L
            )
        )
        val map = FirestoreDeltaFilter.buildDeckPartCountMap(docs)
        assertEquals(2, map.size)
        assertEquals(3, map["deck_a"])
        assertEquals(5, map["deck_c"])
        assertNull(map["deck_a__p0"])
        assertNull(map["deck_b"])
    }
}
