package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareInRouterTest {

    @Test
    fun routesPlainTextToAiDoubtExplain() {
        assertEquals(
            ShareInTarget.AI_DOUBT_EXPLAIN,
            ShareInRouter.route(ShareInRouter.ACTION_SEND, "text/plain", "Explain Lenz law in simple terms")
        )
    }

    @Test
    fun routesQuestionLikeTextToPyqImport() {
        val mcq = "A body starts from rest with acceleration 2 m/s^2. Find velocity at t=5s? (a) 5 (b) 10 (c) 15 (d) 20"
        assertEquals(
            ShareInTarget.PYQ_IMPORT,
            ShareInRouter.route(ShareInRouter.ACTION_SEND, "text/plain", mcq)
        )
    }

    @Test
    fun routesImageSingleAndMultipleToPhotoQuestion() {
        assertEquals(
            ShareInTarget.PHOTO_QUESTION,
            ShareInRouter.route(ShareInRouter.ACTION_SEND, "image/jpeg", null)
        )
        assertEquals(
            ShareInTarget.PHOTO_QUESTION,
            ShareInRouter.route(ShareInRouter.ACTION_SEND_MULTIPLE, "image/*", null)
        )
    }

    @Test
    fun routesPdfToDocumentImportSheet() {
        assertEquals(
            ShareInTarget.DOCUMENT_IMPORT_PDF,
            ShareInRouter.route(ShareInRouter.ACTION_SEND, "application/pdf", null)
        )
    }

    @Test
    fun ignoresBlankTextOrUnknownMime() {
        assertEquals(
            ShareInTarget.IGNORE,
            ShareInRouter.route(ShareInRouter.ACTION_SEND, "text/plain", "   ")
        )
        assertEquals(
            ShareInTarget.IGNORE,
            ShareInRouter.route(ShareInRouter.ACTION_SEND, "application/octet-stream", "x")
        )
        assertEquals(
            ShareInTarget.IGNORE,
            ShareInRouter.route("android.intent.action.VIEW", "text/plain", "hello")
        )
    }

    @Test
    fun shareTemplatesContainExpectedFieldsAndNoSensitiveData() {
        val concept = ShareInRouter.conceptOfTheDayShareText("Gauss Law", "Electrostatics", "Flux = q/e0")
        assertTrue(concept.contains("Gauss Law"))
        assertTrue(concept.contains("Electrostatics"))

        val streak = ShareInRouter.streakShareText(14)
        assertTrue(streak.contains("14-day"))
        assertTrue(streak.contains("LockedIn"))
        assertFalse(streak.contains("@"))

        val mock = ShareInRouter.mockResultShareText("180/300", 72)
        assertTrue(mock.contains("180/300"))
        assertTrue(mock.contains("72%"))
        assertTrue(mock.contains("via LockedIn"))
    }
}
