package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Milestone U1: pure auto-update rules. */
class UpdateAvailabilityLogicTest {

    @Test
    fun firstCheckAlwaysAllowed() {
        assertTrue(UpdateAvailabilityLogic.shouldCheck(nowMs = 1_000L, lastCheckMs = 0L))
    }

    @Test
    fun throttleBlocksWithin12h() {
        val last = 1_000_000L
        assertFalse(UpdateAvailabilityLogic.shouldCheck(last + 11 * 60 * 60 * 1000L, last))
        assertTrue(UpdateAvailabilityLogic.shouldCheck(last + 12 * 60 * 60 * 1000L, last))
    }

    @Test
    fun newerVersionComparisonHandlesPrefix() {
        assertTrue(UpdateAvailabilityLogic.isNewer("v3.3.0", "3.2.11"))
        assertTrue(UpdateAvailabilityLogic.isNewer("3.2.11", "v3.2.10"))
        assertFalse(UpdateAvailabilityLogic.isNewer("v3.2.11", "3.2.11"))
        assertFalse(UpdateAvailabilityLogic.isNewer("3.2.10", "3.2.11"))
    }

    @Test
    fun relativeAgeLabels() {
        val now = 100_000_000_000L
        assertEquals("never", UpdateAvailabilityLogic.relativeAge(0L, now))
        assertEquals("just now", UpdateAvailabilityLogic.relativeAge(now - 20_000L, now))
        assertEquals("2 min ago", UpdateAvailabilityLogic.relativeAge(now - 2 * 60_000L, now))
        assertEquals("3 h ago", UpdateAvailabilityLogic.relativeAge(now - 3 * 3_600_000L, now))
        assertEquals("2 d ago", UpdateAvailabilityLogic.relativeAge(now - 2 * 86_400_000L, now))
    }

    @Test
    fun bannerOnlyForNewerAndNotDismissed() {
        assertEquals("3.3.0", UpdateAvailabilityLogic.bannerVersion("v3.3.0", "3.2.11", dismissed = false))
        assertNull(UpdateAvailabilityLogic.bannerVersion("v3.3.0", "3.2.11", dismissed = true))
        assertNull(UpdateAvailabilityLogic.bannerVersion("v3.2.11", "3.2.11", dismissed = false))
        assertNull(UpdateAvailabilityLogic.bannerVersion(null, "3.2.11", dismissed = false))
    }

    @Test
    fun versionLabelPrefixesV() {
        assertEquals("v3.3.0", UpdateAvailabilityLogic.versionLabel("v3.3.0"))
        assertEquals("v3.3.0", UpdateAvailabilityLogic.versionLabel("3.3.0"))
    }
}
