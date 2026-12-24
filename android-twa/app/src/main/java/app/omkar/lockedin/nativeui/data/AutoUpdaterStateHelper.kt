package app.omkar.lockedin.nativeui.data

/**
 * Pure JVM state resolver for the in-app auto-updater button (v3.3.0.8.1.2 G2).
 *
 * Ensures the UI renders all 3 states clearly:
 * - [DownloadAction.DOWNLOAD_APK]: newer version detected AND direct .apk URL is available.
 * - [DownloadAction.OPEN_RELEASE_PAGE]: newer version detected BUT .apk URL is missing/blank.
 * - [DownloadAction.UP_TO_DATE]: no newer version detected.
 */
object AutoUpdaterStateHelper {
    enum class DownloadAction {
        DOWNLOAD_APK,
        OPEN_RELEASE_PAGE,
        UP_TO_DATE
    }

    fun resolveDownloadAction(
        remoteVersion: String?,
        installedVersion: String?,
        apkUrl: String?,
        compareNewer: (remote: String, local: String) -> Boolean = ::isVersionNewer
    ): DownloadAction {
        val remote = remoteVersion?.trim().orEmpty()
        val local = installedVersion?.trim().orEmpty()
        if (remote.isEmpty() || !compareNewer(remote, local)) {
            return DownloadAction.UP_TO_DATE
        }
        return if (!apkUrl.isNullOrBlank()) {
            DownloadAction.DOWNLOAD_APK
        } else {
            DownloadAction.OPEN_RELEASE_PAGE
        }
    }

    fun isVersionNewer(remote: String, local: String): Boolean {
        if (remote.isBlank()) return false
        if (local.isBlank()) return true
        val rParts = remote.removePrefix("v").removePrefix("V").split(".")
        val lParts = local.removePrefix("v").removePrefix("V").split(".")
        val len = maxOf(rParts.size, lParts.size)
        for (i in 0 until len) {
            val r = rParts.getOrNull(i)?.filter(Char::isDigit)?.toIntOrNull() ?: 0
            val l = lParts.getOrNull(i)?.filter(Char::isDigit)?.toIntOrNull() ?: 0
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    /** Tracks cold-start check execution deterministically for unit tests. */
    fun shouldRunColdStartCheck(alreadyCheckedInSession: Boolean): Boolean = !alreadyCheckedInSession
}
