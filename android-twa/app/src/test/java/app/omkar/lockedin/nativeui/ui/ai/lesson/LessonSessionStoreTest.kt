package app.omkar.lockedin.nativeui.ui.ai.lesson

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class LessonSessionStoreTest {

    private fun session(): LessonSession {
        val s = LessonStateMachine.start("lesson_rt", LessonMode.EXAM_DRILL, "why?", "Maths")
        val planned = LessonStateMachine.applyPlan(
            s,
            """{"schemaVersion":1,"mode":"exam_drill","subject":"Maths","topic":"Algebra","worked_solution":["x=2"],"steps":[{"id":"s1","title":"One","visual_id":"v1"}],"visuals":[{"id":"v1","title":"Fig","ops":[{"op":"axes","xMin":0,"xMax":4,"yMin":0,"yMax":4},{"op":"plot","expr":"x^2","xMin":0,"xMax":2}]}]}"""
        )
        return planned.copy(messages = listOf(LessonMessage("tutor", "hi", "s1")))
    }

    @Test fun encodeDecodeRoundTrip() {
        val original = session()
        val decoded = LessonSessionStore.decode(LessonSessionStore.encode(original))
        assertNotNull(decoded)
        assertEquals(original.sessionId, decoded!!.sessionId)
        assertEquals(original.mode, decoded.mode)
        assertEquals(original.steps, decoded.steps)
        assertEquals(original.visuals, decoded.visuals)
        assertEquals(original.messages, decoded.messages)
        assertEquals(original.activeStepId, decoded.activeStepId)
        assertEquals(original.phase, decoded.phase)
    }

    @Test fun decodeGarbageReturnsNull() {
        assertNull(LessonSessionStore.decode("not json"))
        assertNull(LessonSessionStore.decode("{}"))
    }

    @Test fun safeIdRules() {
        assertTrue(LessonSessionStore.safeId("abc_123-XY"))
        assertFalse(LessonSessionStore.safeId("../evil"))
        assertFalse(LessonSessionStore.safeId(""))
        assertFalse(LessonSessionStore.safeId("a".repeat(65)))
        assertFalse(LessonSessionStore.safeId("a b"))
    }

    @Test fun saveLoadListRoundTripInTempDir() {
        val dir = Files.createTempDirectory("lesson-store-test").toFile()
        try {
            val original = session()
            assertTrue(LessonSessionStore.save(dir, original))
            val file = dir.listFiles()?.firstOrNull { it.name == "lesson_rt.json.gz" }
            assertNotNull(file)
            val loaded = LessonSessionStore.load(dir, "lesson_rt")
            assertNotNull(loaded)
            assertEquals(original.steps, loaded!!.steps)
            assertEquals(listOf("lesson_rt"), LessonSessionStore.listIds(dir))
            assertNull(LessonSessionStore.load(dir, "missing_id"))
            // overwrite keeps working
            val updated = original.copy(error = "later")
            assertTrue(LessonSessionStore.save(dir, updated))
            assertEquals("later", LessonSessionStore.load(dir, "lesson_rt")!!.error)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun unsafeIdSaveRejected() {
        val dir = Files.createTempDirectory("lesson-store-test2").toFile()
        try {
            val bad = session().copy(sessionId = "../evil")
            assertFalse(LessonSessionStore.save(dir, bad))
        } finally {
            dir.deleteRecursively()
        }
    }
}
