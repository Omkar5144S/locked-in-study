package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MicroRetroSkipNoWriteTest {

    @Test
    fun skipDoesNotWriteAndSuppressesFuturePromptsForSameSession() {
        var writeCount = 0
        val controller = MicroRetroController(writer = { _, _ -> writeCount++ })

        assertTrue(controller.shouldShowFor("sess-skip-1"))
        controller.skip("sess-skip-1")

        assertEquals(0, writeCount)
        assertFalse(controller.shouldShowFor("sess-skip-1"))
        assertTrue(controller.shouldShowFor("sess-next-2"))
    }
}
