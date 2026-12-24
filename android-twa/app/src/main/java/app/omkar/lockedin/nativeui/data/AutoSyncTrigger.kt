package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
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
 * Single lifecycle-aware connectivity observer & auto-sync trigger (H1 + G0b).
 * Owns the ONE NetworkCallback for the process:
 * - updates OfflineStateManager.isOffline
 * - triggers FirestoreSyncManager.onConnectivityRestored (2s debounce)
 * - cold-start hook fires once per UID (5s debounce)
 */
object AutoSyncTrigger {

    private val coldStartFiredUid = AtomicReference<String?>(null)
    private val lastFriendsFlushUid = AtomicReference<String?>(null)
    private val friendsFlushedForUid = AtomicBoolean(false)
    private val lastGuildFlushUid = AtomicReference<String?>(null)
    private val guildFlushedForUid = AtomicBoolean(false)
    internal val activeRegistrationCount = AtomicInteger(0)
    private val friendsFlushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
        OfflineStateManager.checkNow(appCtx)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onNetworkAvailable(appCtx)
            }

            override fun onLost(network: Network) {
                OfflineStateManager.checkNow(appCtx)
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            connectivityCallback = callback
            registeredCm = cm
            activeRegistrationCount.incrementAndGet()
        }
    }

    /**
     * Handles network availability: clears offline flag, triggers debounced auto-sync,
     * and flushes any pending friends queue regardless of the Auto-Sync toggle.
     */
    @VisibleForTesting
    internal fun onNetworkAvailable(appCtx: Context) {
        OfflineStateManager.setOfflineInternal(false)
        FirestoreSyncManager.onConnectivityRestored(appCtx)
        if (!FriendsRepository.isFriendsQueueEmpty(appCtx)) {
            friendsFlushScope.launch {
                runCatching { FriendsRepository.flushOfflineQueue(appCtx) }
            }
        }
        if (!GuildRepository.isGuildQueueEmpty(appCtx)) {
            friendsFlushScope.launch {
                runCatching { GuildRepository.flushOfflineQueue(appCtx) }
            }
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
            activeRegistrationCount.updateAndGet { (it - 1).coerceAtLeast(0) }
        }
    }

    internal fun ensureSingleRegistration(registerBlock: () -> Boolean): Boolean {
        synchronized(this) {
            if (activeRegistrationCount.get() > 0) return false
            val ok = registerBlock()
            if (ok) activeRegistrationCount.incrementAndGet()
            return ok
        }
    }

    /**
     * Fires a single debounced cold-start sync (5s) once per UID per process start.
     * Returns true if scheduled, false if skipped (blank UID, already fired, or auto-sync off).
     */
    fun onColdStartAuthReady(context: Context, uid: String?): Boolean {
        val cleanUid = uid?.trim().orEmpty()
        if (cleanUid.isEmpty()) return false
        val appCtx = context.applicationContext
        val prevFlushUid = lastFriendsFlushUid.getAndSet(cleanUid)
        if (prevFlushUid != cleanUid) {
            friendsFlushedForUid.set(false)
        }
        if (!FriendsRepository.isFriendsQueueEmpty(appCtx) && friendsFlushedForUid.compareAndSet(false, true)) {
            friendsFlushScope.launch {
                runCatching { FriendsRepository.flushOfflineQueue(appCtx) }
            }
        }
        val prevGuildFlushUid = lastGuildFlushUid.getAndSet(cleanUid)
        if (prevGuildFlushUid != cleanUid) {
            guildFlushedForUid.set(false)
        }
        if (!GuildRepository.isGuildQueueEmpty(appCtx) && guildFlushedForUid.compareAndSet(false, true)) {
            friendsFlushScope.launch {
                runCatching { GuildRepository.flushOfflineQueue(appCtx) }
            }
        }
        if (!coldStartFiredUid.compareAndSet(null, cleanUid)) return false
        if (!FirestoreSyncManager.isAutoSyncEnabled(appCtx) || !FirestoreSyncManager.canSync(appCtx)) {
            coldStartFiredUid.compareAndSet(cleanUid, null)
            return false
        }
        FirestoreSyncManager.startMetaListener(appCtx)
        FirestoreSyncManager.scheduleDebouncedSync(appCtx, SyncDiagnostics.LOCAL_WRITE_DEBOUNCE_MS)
        return true
    }

    internal fun resetForTest() {
        coldStartFiredUid.set(null)
        lastFriendsFlushUid.set(null)
        friendsFlushedForUid.set(false)
        lastGuildFlushUid.set(null)
        guildFlushedForUid.set(false)
        activeRegistrationCount.set(0)
        connectivityCallback = null
        registeredCm = null
    }
}
