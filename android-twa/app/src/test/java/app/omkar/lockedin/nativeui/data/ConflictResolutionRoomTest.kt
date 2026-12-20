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
}
