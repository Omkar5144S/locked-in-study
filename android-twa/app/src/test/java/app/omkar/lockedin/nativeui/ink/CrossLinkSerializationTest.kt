package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossLinkSerializationTest {

    @Test
    fun roundTrip_allFourCrossLinkBlockTypes() {
        val original: List<ExtraBlock> = listOf(
            ExtraBlock.CheckpointBlock(
                id = "cp-1",
                x = 0.1f,
                y = 0.2f,
                width = 0.5f,
                height = 0.09f,
                checkpointId = "chk_42",
                label = "1:12:40 — Angular momentum conservation",
                timestampSec = 4360
            ),
            ExtraBlock.PyqBlock(
                id = "pyq-1",
                x = 0.15f,
                y = 0.35f,
                width = 0.55f,
                height = 0.09f,
                pyqId = "q_1234",
                label = "PYQ #1234 — Rotational motion",
                questionExcerpt = "A solid sphere rolls down..."
            ),
            ExtraBlock.ErrorTagBlock(
                id = "err-1",
                x = 0.2f,
                y = 0.5f,
                width = 0.58f,
                height = 0.09f,
                errorTagId = "card_99",
                label = "Concept gap — Rotational motion",
                reason = "Forgot parallel axis theorem"
            ),
            ExtraBlock.RetroBlock(
                id = "ret-1",
                x = 0.25f,
                y = 0.65f,
                width = 0.52f,
                height = 0.09f,
                retroId = "sess_77",
                label = "Stuck — Rotational Motion session",
                rating = "STUCK"
            )
        )

        val json = ExtraBlock.listToJson(original)
        val decoded = ExtraBlock.listFromJson(json)
        assertEquals(original, decoded)
    }

    @Test
    fun formatCheckpointTimestamp_formatsHoursAndMinutes() {
        assertEquals("1:12:40", ExtraBlock.formatCheckpointTimestamp(4360))
        assertEquals("0:45", ExtraBlock.formatCheckpointTimestamp(45))
        assertEquals("12:05", ExtraBlock.formatCheckpointTimestamp(725))
    }

    @Test
    fun invalidCrossLinkMissingId_returnsNull() {
        val arr = org.json.JSONArray()
            .put(org.json.JSONObject().put("type", "checkpoint"))
            .put(org.json.JSONObject().put("type", "pyq"))
            .put(org.json.JSONObject().put("type", "error_tag"))
            .put(org.json.JSONObject().put("type", "retro"))
        assertTrue(ExtraBlock.listFromJson(arr).isEmpty())
    }
}
