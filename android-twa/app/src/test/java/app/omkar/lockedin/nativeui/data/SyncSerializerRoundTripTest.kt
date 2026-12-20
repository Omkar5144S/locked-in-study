package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncSerializerRoundTripTest {

    @Test
    fun serializeAndDeserialize_roundTripPreservesDataAndFiltersPrefs() {
        val sample = SyncPayload(
            version = 1,
            exportedAtMs = 1_700_000_000_000L,
            updatedAtMs = 1_700_000_005_000L,
            data = mapOf(
                "sessions" to listOf(
                    SyncEntityRecord(
                        id = "s1",
                        updatedAtMs = 1_700_000_001_000L,
                        payloadJson = """{"id":"s1","durationMin":25,"subject":"Physics"}"""
                    )
                ),
                "pyq_attempts" to listOf(
                    SyncEntityRecord(
                        id = "a1",
                        updatedAtMs = 1_700_000_002_000L,
                        payloadJson = """{"id":"a1","chapter":"Electrostatics","correct":true}"""
                    )
                )
            ),
            prefs = mapOf(
                "streakDays" to 12,
                "streak_freezes_available" to 2,
                "exam_date_key" to "2027-01-24",
                "exam_label" to "JEE Main",
                "syllabus_imported_jee_main" to true,
                // Must be excluded:
                "migration_v3_done" to true,
                "theme" to "obsidian",
                "locale" to "hi",
                "haptics" to false,
                "sound_effects" to true,
                "zen_landscape_enabled" to true,
                "ai_key_gemini" to "secret-key",
                "ai_provider_selected" to "gemini",
                "ai_mentor_dismissed_2026-12-20" to true,
                "last_session_chip_dismissed_123" to true
            )
        )

        val json = SyncSerializer.serialize(sample)
        val restored = SyncSerializer.deserialize(json)

        assertEquals(sample.version, restored.version)
        assertEquals(sample.exportedAtMs, restored.exportedAtMs)
        assertEquals(sample.updatedAtMs, restored.updatedAtMs)
        assertEquals(1, restored.data["sessions"]?.size)
        assertEquals("s1", restored.data["sessions"]?.first()?.id)
        assertEquals(1_700_000_001_000L, restored.data["sessions"]?.first()?.updatedAtMs)
        assertEquals("a1", restored.data["pyq_attempts"]?.first()?.id)

        // Included prefs preserved
        assertEquals(12, restored.prefs["streakDays"])
        assertEquals(2, restored.prefs["streak_freezes_available"])
        assertEquals("2027-01-24", restored.prefs["exam_date_key"])
        assertEquals("JEE Main", restored.prefs["exam_label"])
        assertEquals(true, restored.prefs["syllabus_imported_jee_main"])

        // Excluded prefs stripped
        assertFalse(restored.prefs.containsKey("migration_v3_done"))
        assertFalse(restored.prefs.containsKey("theme"))
        assertFalse(restored.prefs.containsKey("locale"))
        assertFalse(restored.prefs.containsKey("haptics"))
        assertFalse(restored.prefs.containsKey("sound_effects"))
        assertFalse(restored.prefs.containsKey("zen_landscape_enabled"))
        assertFalse(restored.prefs.containsKey("ai_key_gemini"))
        assertFalse(restored.prefs.containsKey("ai_provider_selected"))
        assertFalse(restored.prefs.containsKey("ai_mentor_dismissed_2026-12-20"))
        assertFalse(restored.prefs.containsKey("last_session_chip_dismissed_123"))
        assertTrue(json.contains("\"version\":1"))
    }
}
