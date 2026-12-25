package app.omkar.lockedin.nativeui.ui.theme

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockedInIconAdoptionTest {

    @Test
    fun allIconKeysResolveToVectors() {
        assertTrue(IconKey.entries.size >= 30)
        IconKey.entries.forEach { key ->
            assertNotNull("IconKey.$key must map to an ImageVector", key.toImageVector())
        }
    }

    @Test
    fun profileSheetKeysPresent() {
        val required = listOf(
            IconKey.FOCUS_TIMER,
            IconKey.STREAK,
            IconKey.CALENDAR,
            IconKey.PALETTE,
            IconKey.EXPAND_LESS,
            IconKey.EXPAND_MORE,
            IconKey.PROFILE,
            IconKey.LOGOUT,
            IconKey.COPY,
            IconKey.SHARE
        )
        required.forEach { assertNotNull(it.toImageVector()) }
    }
}
