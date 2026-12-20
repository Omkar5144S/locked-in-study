package app.omkar.lockedin.nativeui.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceTransferLogicTest {
    @Test
    fun roundTripPreservesTableCountsAndPrefs() {
        val sessions = JSONArray().put(JSONObject().put("id", "s1").put("minutes", 25))
        val defs = JSONArray().put(JSONObject().put("term", "Force").put("definition", "ma"))
        val json = DeviceTransferLogic.buildJson(
            tables = mapOf("sessions" to sessions, "definition_bank" to defs),
            prefs = mapOf("exam_label" to "JEE Main"),
            exportedAtMs = 123456L
        )
        val parsed = DeviceTransferLogic.parseJson(json)
        assertTrue(parsed.isSuccess)
        val env = parsed.getOrThrow()
        assertEquals(1, env.tables["sessions"]?.length())
        assertEquals(1, env.tables["definition_bank"]?.length())
        assertEquals("JEE Main", env.prefs["exam_label"])
        assertTrue(DeviceTransferLogic.parseJson("""{"schemaVersion":99}""").isFailure)
    }
}
