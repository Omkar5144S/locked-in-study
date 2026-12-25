package app.omkar.lockedin.nativeui.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MicroRetroWriteGuardTest {

    @Test
    fun whenCurrentUserIsNull_noFirestoreWriteAndLocalRecorded() {
        val writtenPaths = mutableListOf<String>()
        val recorded = mutableListOf<MicroRetroRecord>()
        var localOnlyCount = 0
        val controller = MicroRetroController(
            writer = { path, _ -> writtenPaths.add(path) },
            nowMs = { 1000L },
            onRecorded = { recorded.add(it) },
            onLocalOnly = { localOnlyCount++ }
        )

        val result = controller.submit(null, "sess-unauth-1", MicroRetroRating.SOLID, "good run")

        assertNotNull(result)
        assertTrue("Expected zero Firestore writes when uid is null", writtenPaths.isEmpty())
        assertEquals(1, recorded.size)
        assertEquals(1, localOnlyCount)
        assertFalse(controller.shouldShowFor("sess-unauth-1"))
    }

    @Test
    fun whenUidIsBlankOrLocal_noFirestoreWriteAndNeverUsesLocalPath() {
        val writtenPaths = mutableListOf<String>()
        val recorded = mutableListOf<MicroRetroRecord>()
        var localOnlyCount = 0
        val controller = MicroRetroController(
            writer = { path, _ -> writtenPaths.add(path) },
            nowMs = { 2000L },
            onRecorded = { recorded.add(it) },
            onLocalOnly = { localOnlyCount++ }
        )

        controller.submit("", "sess-blank", MicroRetroRating.PARTIAL, "note 1")
        controller.submit("   ", "sess-space", MicroRetroRating.STUCK, "note 2")
        controller.submit("local", "sess-local", MicroRetroRating.SOLID, "note 3")

        assertTrue("Expected zero Firestore writes for blank/local uid", writtenPaths.isEmpty())
        assertEquals(3, recorded.size)
        assertEquals(3, localOnlyCount)
        assertTrue(writtenPaths.none { it.contains("/local/", ignoreCase = true) })
    }

    @Test
    fun whenCurrentUserPresent_writesExpectedUserScopedPath() {
        val writtenPaths = mutableListOf<String>()
        val recorded = mutableListOf<MicroRetroRecord>()
        var localOnlyCount = 0
        val controller = MicroRetroController(
            writer = { path, _ -> writtenPaths.add(path) },
            nowMs = { 3000L },
            onRecorded = { recorded.add(it) },
            onLocalOnly = { localOnlyCount++ }
        )

        controller.submit("abc-uid-42", "sess-auth-9", MicroRetroRating.SOLID, "crushed it")

        assertEquals(listOf("users/abc-uid-42/session_retros/sess-auth-9"), writtenPaths)
        assertFalse(writtenPaths.single().contains("/local/", ignoreCase = true))
        assertEquals(1, recorded.size)
        assertEquals(0, localOnlyCount)
    }
}
