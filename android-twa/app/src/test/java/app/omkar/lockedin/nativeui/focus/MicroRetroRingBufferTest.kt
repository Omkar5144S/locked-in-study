package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MicroRetroRingBufferTest {

    @Test
    fun appendEvictsOldestAndKeepsLatestThree() {
        var buf = emptyList<MicroRetroRecord>()
        buf = MicroRetroRingBuffer.append(buf, MicroRetroRecord("s1", MicroRetroRating.SOLID, "one", 1000L))
        buf = MicroRetroRingBuffer.append(buf, MicroRetroRecord("s2", MicroRetroRating.PARTIAL, "two", 2000L))
        buf = MicroRetroRingBuffer.append(buf, MicroRetroRecord("s3", MicroRetroRating.STUCK, "three", 3000L))
        buf = MicroRetroRingBuffer.append(buf, MicroRetroRecord("s4", MicroRetroRating.SOLID, "four", 4000L))

        assertEquals(3, buf.size)
        assertEquals(listOf("s4", "s3", "s2"), buf.map { it.sessionId })
    }

    @Test
    fun serializeAndDeserializeSurviveReloadAndDropInvalidEntries() {
        val input = listOf(
            MicroRetroRecord("s1", MicroRetroRating.SOLID, "oldest", 1000L),
            MicroRetroRecord("s2", MicroRetroRating.STUCK, "Torque signs", 3000L),
            MicroRetroRecord("s3", MicroRetroRating.PARTIAL, "  slow integrals  ", 2000L),
            MicroRetroRecord("s4", MicroRetroRating.SOLID, "latest", 4000L)
        )

        val serialized = MicroRetroRingBuffer.serialize(input)
        val decoded = MicroRetroRingBuffer.deserialize(serialized)

        assertEquals(3, decoded.size)
        assertEquals(listOf("s4", "s2", "s3"), decoded.map { it.sessionId })
        assertEquals("Torque signs", decoded[1].note)
        assertEquals("slow integrals", decoded[2].note)

        assertTrue(MicroRetroRingBuffer.deserialize(null).isEmpty())
        assertTrue(MicroRetroRingBuffer.deserialize("").isEmpty())
        assertTrue(MicroRetroRingBuffer.deserialize("not-json").isEmpty())
        val withBad = MicroRetroRingBuffer.deserialize(
            """[{"sessionId":"","rating":"SOLID","note":"x","timestamp":1},{"sessionId":"ok","rating":"UNKNOWN","note":"x","timestamp":2},{"sessionId":"valid","rating":"STUCK","note":"keep","timestamp":3}]"""
        )
        assertEquals(1, withBad.size)
        assertEquals("valid", withBad.single().sessionId)
    }

    @Test
    fun controllerSubmitInvokesOnRecordedCallback() {
        val recorded = mutableListOf<MicroRetroRecord>()
        val written = mutableListOf<String>()
        val controller = MicroRetroController(
            writer = { path, _ -> written.add(path) },
            nowMs = { 5000L },
            onRecorded = { recorded.add(it) }
        )

        val rec = controller.submit("uid-1", "sess-1", MicroRetroRating.PARTIAL, "  missed sign  ")
        assertEquals(1, written.size)
        assertEquals(1, recorded.size)
        assertEquals(rec, recorded.single())
        assertEquals("missed sign", recorded.single().note)
        assertEquals(5000L, recorded.single().timestampMs)
    }
}
