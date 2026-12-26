package app.omkar.lockedin.nativeui.habits

import app.omkar.lockedin.nativeui.ui.navigation.CrossLinkDetailResolver
import app.omkar.lockedin.nativeui.ui.navigation.CrossLinkEntityKind
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinkDetailSheetTest {
    @Test
    fun classifiesAllThreeDetailSheetKinds() {
        assertEquals(
            CrossLinkEntityKind.CHECKPOINT,
            CrossLinkDetailResolver.classify(LockedInDestination.Insights.route, "Checkpoint 1", "cp_1")
        )
        assertEquals(
            CrossLinkEntityKind.ERROR_TAG,
            CrossLinkDetailResolver.classify(LockedInDestination.Study.route, "error tag: Concept gap", "card_1")
        )
        assertEquals(
            CrossLinkEntityKind.RETRO,
            CrossLinkDetailResolver.classify(LockedInDestination.Focus.route, "retro: Focused", "sess_1")
        )
    }

    @Test
    fun ignoresPyqAndBlankEntityIds() {
        assertNull(CrossLinkDetailResolver.classify(LockedInDestination.Study.route, "PYQ #123", "pyq_123"))
        assertNull(CrossLinkDetailResolver.classify(LockedInDestination.Insights.route, "Checkpoint", ""))
        assertNull(CrossLinkDetailResolver.classify(LockedInDestination.Notes.route, "Note", "n_1"))
    }
}
