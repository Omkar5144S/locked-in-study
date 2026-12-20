package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictResolutionTest {

    @Test
    fun hasConflict_onlyWhenBothModifiedAfterLastSync() {
        assertTrue(SyncConflictResolver.hasConflict(localModifiedAtMs = 200L, cloudUpdatedAtMs = 250L, lastSyncAtMs = 100L))
        assertFalse(SyncConflictResolver.hasConflict(localModifiedAtMs = 90L, cloudUpdatedAtMs = 250L, lastSyncAtMs = 100L))
        assertFalse(SyncConflictResolver.hasConflict(localModifiedAtMs = 200L, cloudUpdatedAtMs = 100L, lastSyncAtMs = 100L))
    }

    @Test
    fun merge_usesLastWriteWinsPerEntityAndMaxStreak() {
        val local = SyncPayload(
            updatedAtMs = 300L,
            data = mapOf(
                "sessions" to listOf(
                    SyncEntityRecord("s1", updatedAtMs = 300L, payloadJson = """{"id":"s1","min":45}"""),
                    SyncEntityRecord("s2", updatedAtMs = 150L, payloadJson = """{"id":"s2","min":25}"""),
                    SyncEntityRecord("sLocal", updatedAtMs = 200L, payloadJson = """{"id":"sLocal","min":10}""")
                )
            ),
            prefs = mapOf(
                "streakDays" to 14,
                "streak_freezes_available" to 1,
                "exam_label" to "JEE Main"
            )
        )
        val cloud = SyncPayload(
            updatedAtMs = 280L,
            data = mapOf(
                "sessions" to listOf(
                    SyncEntityRecord("s1", updatedAtMs = 220L, payloadJson = """{"id":"s1","min":30}"""),
                    SyncEntityRecord("s2", updatedAtMs = 290L, payloadJson = """{"id":"s2","min":50}"""),
                    SyncEntityRecord("sCloud", updatedAtMs = 260L, payloadJson = """{"id":"sCloud","min":60}""")
                )
            ),
            prefs = mapOf(
                "streakDays" to 19,
                "streak_freezes_available" to 2,
                "exam_label" to "JEE Advanced"
            )
        )

        val merged = SyncConflictResolver.merge(local, cloud)
        val sessions = merged.data["sessions"].orEmpty().associateBy { it.id }

        assertEquals(4, sessions.size)
        // s1 local newer (300 > 220)
        assertTrue(sessions["s1"]!!.payloadJson.contains("45"))
        // s2 cloud newer (290 > 150)
        assertTrue(sessions["s2"]!!.payloadJson.contains("50"))
        assertTrue(sessions.containsKey("sLocal"))
        assertTrue(sessions.containsKey("sCloud"))

        // streak = max(local, cloud)
        assertEquals(19, merged.prefs["streakDays"])
        assertEquals(2, merged.prefs["streak_freezes_available"])
        // local payload timestamp (300) > cloud (280), so local pref wins on tie
        assertEquals("JEE Main", merged.prefs["exam_label"])
    }
}
