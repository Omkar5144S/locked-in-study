package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

/**
 * Pure, testable debounced sync trigger helper.
 * Collapses bursts of events within [delayMs] into a single [onFire] invocation.
 */
class DebouncedSyncScheduler(
    private val scope: CoroutineScope,
    private val onFire: () -> Unit
) {
    private var pendingJob: Job? = null

    @Synchronized
    fun schedule(delayMs: Long) {
        pendingJob?.cancel()
        pendingJob = scope.launch {
            delay(delayMs)
            onFire()
        }
    }

    @Synchronized
    fun cancel() {
        pendingJob?.cancel()
        pendingJob = null
    }
}

/**
 * Lifecycle-aware auto-sync trigger (H1).
 * - Cold start: after auth ready + UID present -> debounced sync (5s).
 * - ConnectivityManager.NetworkCallback: onAvailable -> debounced sync (2s).
 * - Unregisters callback on [stop].
 */
object AutoSyncTrigger {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val coldStartFiredUid = AtomicReference<String?>(null)

    @Volatile
    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    private var registeredCm: ConnectivityManager? = null

    @Synchronized
    fun start(context: Context) {
        if (connectivityCallback != null) return
        val appCtx = context.applicationContext
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                FirestoreSyncManager.onConnectivityRestored(appCtx)
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            connectivityCallback = callback
            registeredCm = cm
        }
    }

    @Synchronized
    fun stop() {
        val cb = connectivityCallback
        val cm = registeredCm
        connectivityCallback = null
        registeredCm = null
        if (cb != null && cm != null) {
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
    }

    /**
     * Fires a single debounced cold-start sync (5s) once per UID per process start.
     * Returns true if scheduled, false if skipped (blank UID, already fired, or auto-sync off).
     */
    fun onColdStartAuthReady(context: Context, uid: String?): Boolean {
        val cleanUid = uid?.trim().orEmpty()
        if (cleanUid.isEmpty()) return false
        if (!coldStartFiredUid.compareAndSet(null, cleanUid)) return false
        val appCtx = context.applicationContext
        if (!FirestoreSyncManager.isAutoSyncEnabled(appCtx) || !FirestoreSyncManager.canSync(appCtx)) {
            coldStartFiredUid.compareAndSet(cleanUid, null)
            return false
        }
        FirestoreSyncManager.scheduleDebouncedSync(appCtx, SyncDiagnostics.LOCAL_WRITE_DEBOUNCE_MS)
        return true
    }

    internal fun resetColdStartForTest() {
        coldStartFiredUid.set(null)
    }
}
