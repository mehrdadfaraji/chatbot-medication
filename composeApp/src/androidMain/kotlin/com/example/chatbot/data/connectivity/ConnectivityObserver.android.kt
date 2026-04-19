package com.example.chatbot.data.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import com.example.chatbot.di.ApplicationContextHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android implementation: wires a [ConnectivityManager.NetworkCallback]
 * to a [MutableStateFlow] so anything observing [isOnline] gets woken
 * up by the system the moment a network appears, disappears, or loses
 * its internet capability.
 *
 * We register **one** callback for the process and rely on Android to
 * deliver `onAvailable` / `onLost` / `onCapabilitiesChanged` on the
 * main looper. The flow's update is thread-safe so the dispatcher
 * callbacks write from doesn't matter.
 *
 * ### Why `NET_CAPABILITY_VALIDATED`, not just `NET_CAPABILITY_INTERNET`
 *
 * `INTERNET` means "the OS believes this interface can reach the
 * internet." On a captive-portal wifi that returns the login page for
 * every HTTP request the flag is still `true`, and routing Groq
 * through it would fail. `VALIDATED` means "the OS probed and actually
 * got a 204 from its captive-portal server" — i.e. real internet. We
 * require both so the router's `isOnline.value` is the question you
 * actually want to ask: "can I round-trip to api.groq.com right now?"
 */
actual class ConnectivityObserver actual constructor() {

    private val context: Context = ApplicationContextHolder.context

    private val cm: ConnectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _isOnline = MutableStateFlow(currentIsOnline())
    actual val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    // registerDefaultNetworkCallback tracks whichever network the
    // system is currently using for outbound traffic — exactly the one
    // our Ktor client will pick. It fires `onAvailable` when a usable
    // default appears, `onLost` when it disappears, and
    // `onCapabilitiesChanged` for transitions like "wifi just
    // validated" or "lost validation on a captive portal". Unlike
    // registerNetworkCallback(request), a restrictive filter can't
    // accidentally suppress `onLost` when the only matching network
    // drops off.
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            recompute(network)
        }

        override fun onLost(network: Network) {
            _isOnline.value = false
        }

        override fun onCapabilitiesChanged(
            network: Network,
            capabilities: NetworkCapabilities,
        ) {
            _isOnline.value = capabilities.isUsableInternet()
        }
    }

    init {
        cm.registerDefaultNetworkCallback(callback)
    }

    private fun recompute(network: Network) {
        val caps = cm.getNetworkCapabilities(network)
        _isOnline.value = caps?.isUsableInternet() == true
    }

    private fun currentIsOnline(): Boolean {
        val active = cm.activeNetwork ?: return false
        return cm.getNetworkCapabilities(active)?.isUsableInternet() == true
    }

    private fun NetworkCapabilities.isUsableInternet(): Boolean {
        val hasInternet = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            // NET_CAPABILITY_VALIDATED is API 23+. On older devices we
            // settle for "interface up with internet capability" and
            // accept the captive-portal false-positive.
            true
        }
        return hasInternet && validated
    }
}
