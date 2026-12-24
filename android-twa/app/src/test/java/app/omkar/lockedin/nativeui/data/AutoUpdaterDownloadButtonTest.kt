package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.nativeui.data.AutoUpdaterStateHelper.DownloadAction
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * v3.3.0.8.1.2 G2c: verifies all 3 auto-updater button states render deterministically.
 */
class AutoUpdaterDownloadButtonTest {

    @Test
    fun newerVersionWithApkUrl_returnsDownloadApk() {
        val action = AutoUpdaterStateHelper.resolveDownloadAction(
            remoteVersion = "v3.3.0.9",
            installedVersion = "3.3.0.8.1.2",
            apkUrl = "https://github.com/Omkar5144S/locked-in-study/releases/download/v3.3.0.9/locked-in-3.3.0.9.apk"
        )
        assertEquals(DownloadAction.DOWNLOAD_APK, action)
    }

    @Test
    fun newerVersionWithoutApkUrl_returnsOpenReleasePage() {
        val action = AutoUpdaterStateHelper.resolveDownloadAction(
            remoteVersion = "v3.3.0.9",
            installedVersion = "3.3.0.8.1.2",
            apkUrl = ""
        )
        assertEquals(DownloadAction.OPEN_RELEASE_PAGE, action)

        val actionNull = AutoUpdaterStateHelper.resolveDownloadAction(
            remoteVersion = "v3.3.0.9",
            installedVersion = "3.3.0.8.1.2",
            apkUrl = null
        )
        assertEquals(DownloadAction.OPEN_RELEASE_PAGE, actionNull)
    }

    @Test
    fun sameOrOlderVersion_returnsUpToDate() {
        assertEquals(
            DownloadAction.UP_TO_DATE,
            AutoUpdaterStateHelper.resolveDownloadAction(
                remoteVersion = "v3.3.0.7.3",
                installedVersion = "3.3.0.8.1.2",
                apkUrl = "https://example.com/old.apk"
            )
        )
        assertEquals(
            DownloadAction.UP_TO_DATE,
            AutoUpdaterStateHelper.resolveDownloadAction(
                remoteVersion = "3.3.0.8.1.2",
                installedVersion = "3.3.0.8.1.2",
                apkUrl = "https://example.com/same.apk"
            )
        )
    }
}
