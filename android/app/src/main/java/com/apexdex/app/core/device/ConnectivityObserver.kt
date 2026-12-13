package com.apexdex.app.core.device

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ConnectionType {
    WIFI,
    CELLULAR,
    OTHER,
    NONE
}

data class NetworkStatus(
    val isConnected: Boolean = true,
    val isMetered: Boolean = false,
    val connectionType: ConnectionType = ConnectionType.WIFI
)

interface NetworkStatusProvider {
    val networkStatus: StateFlow<NetworkStatus>
}

class ConnectivityObserver(context: Context) : NetworkStatusProvider {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _networkStatus = MutableStateFlow(readCurrentStatus())
    override val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _networkStatus.value = readCurrentStatus()
        }

        override fun onLost(network: Network) {
            _networkStatus.value = readCurrentStatus()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            _networkStatus.value = readCurrentStatus()
        }
    }

    init {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { connectivityManager.registerNetworkCallback(request, callback) }
    }

    private fun readCurrentStatus(): NetworkStatus {
        val activeNetwork = connectivityManager.activeNetwork
            ?: return NetworkStatus(isConnected = false, isMetered = false, connectionType = ConnectionType.NONE)
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: return NetworkStatus(isConnected = false, isMetered = false, connectionType = ConnectionType.NONE)

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionType.CELLULAR
            hasInternet -> ConnectionType.OTHER
            else -> ConnectionType.NONE
        }
        val isMetered = connectivityManager.isActiveNetworkMetered
        return NetworkStatus(
            isConnected = hasInternet,
            isMetered = isMetered,
            connectionType = type
        )
    }

    fun unregister() {
        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
    }
}
