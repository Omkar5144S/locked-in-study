package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.3.0.8.1.2 G2c: verifies cold-start update check gate and version compare semantics.
 */
class AutoUpdaterCheckOnColdStartTest {

    @Test
    fun coldStartCheck_firesOncePerSession() {
        assertTrue(AutoUpdaterStateHelper.shouldRunColdStartCheck(alreadyCheckedInSession = false))
        assertFalse(AutoUpdaterStateHelper.shouldRunColdStartCheck(alreadyCheckedInSession = true))
    }

    @Test
    fun versionCompare_handlesMultiSegmentVersions() {
        assertTrue(AutoUpdaterStateHelper.isVersionNewer("3.3.0.8.1.2", "3.3.0.8.1.1"))
        assertTrue(AutoUpdaterStateHelper.isVersionNewer("v3.3.0.9", "3.3.0.8.1.2"))
        assertFalse(AutoUpdaterStateHelper.isVersionNewer("v3.3.0.7.3", "3.3.0.8.1.2"))
        assertFalse(AutoUpdaterStateHelper.isVersionNewer("3.3.0.8.1.2", "3.3.0.8.1.2"))
        assertFalse(AutoUpdaterStateHelper.isVersionNewer("", "3.3.0.8.1.2"))
    }
}
