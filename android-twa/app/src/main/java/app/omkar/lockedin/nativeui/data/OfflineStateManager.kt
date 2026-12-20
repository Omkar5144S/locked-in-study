package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Milestone G13: Full Offline Mode state tracker.
 * Exposes isOffline StateFlow<Boolean> backed by ConnectivityManager.
 */
object OfflineStateManager {

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    @Volatile
    private var registered = false

    fun setOfflineForTest(offline: Boolean) {
        _isOffline.value = offline
    }

    fun start(context: Context) {
        if (registered) return
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        _isOffline.value = !hasActiveInternet(cm)
        runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isOffline.value = false
                    SyncRepository.onConnectivityRestored(context)
                }
                override fun onLost(network: Network) {
                    _isOffline.value = !hasActiveInternet(cm)
                }
            })
            registered = true
        }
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
