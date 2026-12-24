package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateDialogVerifyTest {

    @Test
    fun resolvesAllThreeDownloadActionCases() {
        assertEquals(
            UpdateAvailabilityLogic.UpdateDownloadAction.DIRECT_DOWNLOAD,
            UpdateAvailabilityLogic.resolveDownloadAction(
                apkUrl = "https://github.com/example/app.apk",
                canRequestPackageInstalls = true
            )
        )
        assertEquals(
            UpdateAvailabilityLogic.UpdateDownloadAction.PERMISSION_GATED,
            UpdateAvailabilityLogic.resolveDownloadAction(
                apkUrl = "https://github.com/example/app.apk",
                canRequestPackageInstalls = false
            )
        )
        assertEquals(
            UpdateAvailabilityLogic.UpdateDownloadAction.OPEN_RELEASE_PAGE,
            UpdateAvailabilityLogic.resolveDownloadAction(
                apkUrl = null,
                canRequestPackageInstalls = true
            )
        )
        assertEquals(
            UpdateAvailabilityLogic.UpdateDownloadAction.OPEN_RELEASE_PAGE,
            UpdateAvailabilityLogic.resolveDownloadAction(
                apkUrl = "   ",
                canRequestPackageInstalls = false
            )
        )
    }

    @Test
    fun isNewerSupportsMultiSegmentPatchVersions() {
        assertTrue(UpdateAvailabilityLogic.isNewer("3.3.0.7.3", "3.3.0.7.2"))
        assertFalse(UpdateAvailabilityLogic.isNewer("3.3.0.7.2", "3.3.0.7.2"))
        assertFalse(UpdateAvailabilityLogic.isNewer("3.3.0.7.1", "3.3.0.7.2"))
    }

    @Test
    fun laterSuppressionHidesBannerFor24HoursOnly() {
        val now = 1_700_000_000_000L
        val snoozedUntil = now + UpdateAvailabilityLogic.LATER_SUPPRESS_MS
        assertTrue(UpdateAvailabilityLogic.isSuppressedByLater(now + 1_000L, snoozedUntil))
        assertNull(
            UpdateAvailabilityLogic.bannerVersion(
                latestVersion = "3.3.0.7.3",
                installedVersion = "3.3.0.7.2",
                dismissed = false,
                nowMs = now + 60_000L,
                snoozedUntilMs = snoozedUntil
            )
        )
        assertNotNull(
            UpdateAvailabilityLogic.bannerVersion(
                latestVersion = "3.3.0.7.3",
                installedVersion = "3.3.0.7.2",
                dismissed = false,
                nowMs = snoozedUntil,
                snoozedUntilMs = snoozedUntil
            )
        )
    }
}
