package com.example.darkerlite

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

object VpnMonitor {
    /** elapsedRealtime when we first saw the VPN, 0 if none. */
    @Volatile
    var since: Long = 0L

    @Suppress("DEPRECATION")
    fun isActive(ctx: Context): Boolean = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        cm.allNetworks.any {
            cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
    } catch (e: Exception) {
        false
    }

    fun register(ctx: Context, onChange: (Boolean) -> Unit): ConnectivityManager.NetworkCallback? = try {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (since == 0L) since = SystemClock.elapsedRealtime()
                onChange(true)
            }

            override fun onLost(network: Network) {
                val a = isActive(ctx)
                if (!a) since = 0L
                onChange(a)
            }
        }
        cm.registerNetworkCallback(req, cb, Handler(Looper.getMainLooper()))
        cb
    } catch (e: Exception) {
        null
    }

    fun unregister(ctx: Context, cb: ConnectivityManager.NetworkCallback?) {
        try {
            if (cb != null) ctx.getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(cb)
        } catch (_: Exception) {
        }
    }
}
