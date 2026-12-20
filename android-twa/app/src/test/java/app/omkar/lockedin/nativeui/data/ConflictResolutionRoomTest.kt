package app.omkar.lockedin.nativeui.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictResolutionRoomTest {

    @Test
    fun mergeUsesLastWriteWinsPerEntityAndMaxStreak() {
        val local = SyncPayload(
            updatedAtMs = 2000L,
            data = mapOf(
                "sessions" to listOf(
                    SyncEntityRecord("s1", 1000L, JSONObject().put("id", "s1").put("minutes", 20).toString()),
                    SyncEntityRecord("s2", 3000L, JSONObject().put("id", "s2").put("minutes", 50).toString())
                )
            ),
            prefs = mapOf("streakDays" to 12, "streak_freezes_available" to 1)
        )
        val cloud = SyncPayload(
            updatedAtMs = 2500L,
            data = mapOf(
                "sessions" to listOf(
                    SyncEntityRecord("s1", 2500L, JSONObject().put("id", "s1").put("minutes", 45).toString()),
                    SyncEntityRecord("s3", 1500L, JSONObject().put("id", "s3").put("minutes", 30).toString())
                )
            ),
            prefs = mapOf("streakDays" to 8, "streak_freezes_available" to 3)
        )

        val merged = SyncConflictResolver.merge(local, cloud)
        val sessionsById = merged.data["sessions"].orEmpty().associateBy { it.id }

        assertEquals(3, sessionsById.size)
        assertEquals(45, JSONObject(sessionsById["s1"]!!.payloadJson).getInt("minutes"))
        assertEquals(50, JSONObject(sessionsById["s2"]!!.payloadJson).getInt("minutes"))
        assertEquals(30, JSONObject(sessionsById["s3"]!!.payloadJson).getInt("minutes"))
        assertEquals(12, merged.prefs["streakDays"])
        assertEquals(3, merged.prefs["streak_freezes_available"])
    }

    @Test
    fun conflictDetectionRequiresBothSidesModifiedAfterLastSync() {
        assertTrue(SyncConflictResolver.hasConflict(localModifiedAtMs = 200L, cloudUpdatedAtMs = 250L, lastSyncAtMs = 100L))
    }

    @Test
    fun cloudNewerOnSameTimestampTie() {
        val local = SyncPayload(
            updatedAtMs = 1000L,
            data = mapOf("sessions" to listOf(SyncEntityRecord("s1", 1000L, """{"id":"s1","minutes":10}""")))
        )
        val cloud = SyncPayload(
            updatedAtMs = 1000L,
            data = mapOf("sessions" to listOf(SyncEntityRecord("s1", 1000L, """{"id":"s1","minutes":25}""")))
        )
        val merged = SyncConflictResolver.merge(local, cloud)
        assertEquals(25, JSONObject(merged.data["sessions"]!!.first().payloadJson).getInt("minutes"))
    }

    @Test
    fun localNewerWinsPerEntity() {
        val local = SyncPayload(
            updatedAtMs = 1000L,
            data = mapOf("sessions" to listOf(SyncEntityRecord("s1", 5000L, """{"id":"s1","minutes":90}""")))
        )
        val cloud = SyncPayload(
            updatedAtMs = 2000L,
            data = mapOf("sessions" to listOf(SyncEntityRecord("s1", 3000L, """{"id":"s1","minutes":40}""")))
        )
        val merged = SyncConflictResolver.merge(local, cloud)
        assertEquals(90, JSONObject(merged.data["sessions"]!!.first().payloadJson).getInt("minutes"))
    }

    @Test
    fun syntheticZeroTimestampUsesContentHash() {
        val local = SyncPayload(
            updatedAtMs = 1000L,
            data = mapOf("chapter_aliases" to listOf(SyncEntityRecord("a1", 0L, """{"id":"a1","v":"old"}""")))
        )
        val cloudSame = SyncPayload(
            updatedAtMs = 2000L,
            data = mapOf("chapter_aliases" to listOf(SyncEntityRecord("a1", 0L, """{"id":"a1","v":"old"}""")))
        )
        val cloudDiff = SyncPayload(
            updatedAtMs = 2000L,
            data = mapOf("chapter_aliases" to listOf(SyncEntityRecord("a1", 0L, """{"id":"a1","v":"new"}""")))
        )
        val sameMerged = SyncConflictResolver.merge(local, cloudSame)
        assertEquals("old", JSONObject(sameMerged.data["chapter_aliases"]!!.first().payloadJson).getString("v"))
        val diffMerged = SyncConflictResolver.merge(local, cloudDiff)
        assertEquals("new", JSONObject(diffMerged.data["chapter_aliases"]!!.first().payloadJson).getString("v"))
    }

    @Test
    fun streakMaxInvariantAcrossMerge() {
        val local = SyncPayload(updatedAtMs = 1000L, prefs = mapOf("streakDays" to 5))
        val cloud = SyncPayload(updatedAtMs = 500L, prefs = mapOf("streakDays" to 21))
        val merged = SyncConflictResolver.merge(local, cloud)
        assertEquals(21, merged.prefs["streakDays"])
    }
}
