package com.vibeskoding.familiar.app.adapter.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import com.vibeskoding.familiar.host.connection.NetworkWatch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/** The default network of the phone. [context] is asked for only when the watch starts. */
internal class AndroidNetworkWatch(private val context: () -> Context) : NetworkWatch {
    override fun defaultNetwork(): Flow<String?> = callbackFlow {
        val manager = context().getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(network.toString())
            }

            /** Comes only when no other network took over. */
            override fun onLost(network: Network) {
                trySend(null)
            }
        }
        // The callback stays silent as long as there is no network, so the first value is asked for.
        trySend(manager.activeNetwork?.toString())
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.buffer(Channel.CONFLATED)
}
