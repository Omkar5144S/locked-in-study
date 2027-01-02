package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.StreamingApkUpdater
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Milestone U1: persisted state for the silent GitHub Releases auto-update check.
 * SharedPreferences only, throttled to once per 12h via `last_update_check_ms`.
 */
object UpdateAvailabilityStore {
    const val PREFS_NAME = "update_check_prefs"
    const val KEY_LAST_CHECK_MS = "last_update_check_ms"
    const val KEY_LATEST_VERSION = "latest_version"
    const val KEY_LATEST_URL = "latest_release_url"
    const val KEY_LATEST_APK_URL = "latest_apk_url"
    const val KEY_LAST_RESULT_MS = "last_update_result_ms"
    const val DISMISS_PREFIX = "update_banner_dismissed_"
    const val LATER_UNTIL_PREFIX = "update_later_until_"
    const val KEY_UNKNOWN_SOURCES_GRANTED = "unknown_sources_granted"
    const val KEY_UNKNOWN_SOURCES_DECLINED_SESSION = "unknown_sources_declined_session"
    const val KEY_PENDING_APK_URL = "pending_install_apk_url"

    @Volatile
    private var unknownSourcesDeclinedThisProcess: Boolean = false

    fun recordUnknownSourcesResult(context: Context, granted: Boolean) {
        unknownSourcesDeclinedThisProcess = !granted
        prefs(context).edit {
            putBoolean(KEY_UNKNOWN_SOURCES_GRANTED, granted)
            putBoolean(KEY_UNKNOWN_SOURCES_DECLINED_SESSION, !granted)
        }
    }

    fun wasUnknownSourcesGranted(context: Context): Boolean =
        prefs(context).getBoolean(KEY_UNKNOWN_SOURCES_GRANTED, false)

    fun isUnknownSourcesDeclinedInSession(context: Context): Boolean =
        unknownSourcesDeclinedThisProcess

    fun clearUnknownSourcesDeclinedForRetry(context: Context) {
        unknownSourcesDeclinedThisProcess = false
        prefs(context).edit { putBoolean(KEY_UNKNOWN_SOURCES_DECLINED_SESSION, false) }
    }

    fun setPendingApkUrl(context: Context, apkUrl: String?) {
        prefs(context).edit {
            if (apkUrl.isNullOrBlank()) remove(KEY_PENDING_APK_URL) else putString(KEY_PENDING_APK_URL, apkUrl.trim())
        }
    }

    fun getPendingApkUrl(context: Context): String? =
        prefs(context).getString(KEY_PENDING_APK_URL, null)?.takeIf { it.isNotBlank() }

    data class State(
        val latestVersion: String? = null,
        val releaseUrl: String? = null,
        val apkUrl: String? = null,
        val lastCheckMs: Long = 0L,
        val lastResultMs: Long = 0L
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(context: Context): State {
        val p = prefs(context)
        return State(
            latestVersion = p.getString(KEY_LATEST_VERSION, null),
            releaseUrl = p.getString(KEY_LATEST_URL, null),
            apkUrl = p.getString(KEY_LATEST_APK_URL, null),
            lastCheckMs = p.getLong(KEY_LAST_CHECK_MS, 0L),
            lastResultMs = p.getLong(KEY_LAST_RESULT_MS, 0L)
        )
    }

    /** Marks an attempt started so the 12h throttle holds even if the network call fails. */
    fun markAttempt(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit { putLong(KEY_LAST_CHECK_MS, nowMs) }
    }

    /** Stores a successful release lookup. */
    fun recordResult(
        context: Context,
        version: String,
        releaseUrl: String?,
        apkUrl: String?,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val normalized = UpdateAvailabilityLogic.normalizeVersion(version)
        if (normalized.isBlank()) return
        prefs(context).edit {
            putString(KEY_LATEST_VERSION, normalized)
            putString(KEY_LATEST_URL, releaseUrl)
            putString(KEY_LATEST_APK_URL, apkUrl)
            putLong(KEY_LAST_RESULT_MS, nowMs)
        }
    }

    fun isDismissed(context: Context, version: String): Boolean =
        prefs(context).getBoolean(DISMISS_PREFIX + UpdateAvailabilityLogic.normalizeVersion(version), false)

    fun dismissBanner(context: Context, version: String) {
        prefs(context).edit {
            putBoolean(DISMISS_PREFIX + UpdateAvailabilityLogic.normalizeVersion(version), true)
        }
    }

    fun snoozeFor24h(context: Context, version: String, nowMs: Long = System.currentTimeMillis()) {
        val normalized = UpdateAvailabilityLogic.normalizeVersion(version)
        if (normalized.isBlank()) return
        prefs(context).edit {
            putLong(LATER_UNTIL_PREFIX + normalized, nowMs + UpdateAvailabilityLogic.LATER_SUPPRESS_MS)
        }
    }

    fun snoozedUntilMs(context: Context, version: String): Long =
        prefs(context).getLong(LATER_UNTIL_PREFIX + UpdateAvailabilityLogic.normalizeVersion(version), 0L)

    fun isSnoozed(context: Context, version: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        UpdateAvailabilityLogic.isSuppressedByLater(nowMs, snoozedUntilMs(context, version))

    /** Version for the dismissible top banner, or null when up to date / dismissed / snoozed. */
    fun bannerVersion(context: Context, installedVersion: String, nowMs: Long = System.currentTimeMillis()): String? {
        val st = read(context)
        val latest = st.latestVersion ?: return null
        val dismissed = isDismissed(context, latest)
        return UpdateAvailabilityLogic.bannerVersion(
            latestVersion = latest,
            installedVersion = installedVersion,
            dismissed = dismissed,
            nowMs = nowMs,
            snoozedUntilMs = snoozedUntilMs(context, latest)
        )
    }

    fun releasePageUrl(state: State): String =
        state.releaseUrl?.takeIf { it.isNotBlank() }
            ?: StreamingApkUpdater.RELEASES_WEB_LATEST_URL

    /**
     * U1: silent throttled GitHub Releases check (12h). Suspends until the lookup callback
     * returns (or fails); failures are swallowed (never throws, never toasts). Call from IO.
     */
    suspend fun checkAndAwait(context: Context, force: Boolean = false): State =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val current = read(context)
            if (!force && !UpdateAvailabilityLogic.shouldCheck(now, current.lastCheckMs)) return@withContext current
            markAttempt(context, now)
            val info = runCatching {
                suspendCancellableCoroutine<StreamingApkUpdater.ReleaseInfo?> { cont ->
                    StreamingApkUpdater.checkLatestRelease(
                        context,
                        object : StreamingApkUpdater.ReleaseCheckCallback {
                            override fun onResult(info: StreamingApkUpdater.ReleaseInfo) {
                                if (cont.isActive) cont.resume(info)
                            }

                            override fun onError(message: String) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                }
            }.getOrNull()
            if (info != null && info.version.isNotBlank()) {
                recordResult(
                    context,
                    version = info.version,
                    releaseUrl = StreamingApkUpdater.RELEASES_WEB_LATEST_URL,
                    apkUrl = info.apkUrl
                )
            }
            read(context)
        }
}
