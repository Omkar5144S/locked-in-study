package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Milestone G13: Full Offline Mode state tracker.
 * Exposes isOffline StateFlow<Boolean> backed by the single NetworkCallback owned by AutoSyncTrigger.
 */
object OfflineStateManager {

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    fun setOfflineForTest(offline: Boolean) {
        _isOffline.value = offline
    }

    internal fun setOfflineInternal(offline: Boolean) {
        _isOffline.value = offline
    }

    fun start(context: Context) {
        checkNow(context)
        AutoSyncTrigger.start(context)
    }

    fun checkNow(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return _isOffline.value
        val offline = !hasActiveInternet(cm)
        _isOffline.value = offline
        return offline
    }

    private fun hasActiveInternet(cm: ConnectivityManager): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
