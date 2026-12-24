package com.vibeskoding.familiar.app.computers

import android.os.Build
import com.vibeskoding.familiar.app.adapter.network.AndroidNetworkWatch
import com.vibeskoding.familiar.app.adapter.ssh.KeystoreIdentity
import com.vibeskoding.familiar.app.adapter.ssh.SshjConnector
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.host.connection.ConnectionPool
import com.vibeskoding.familiar.host.connection.ConnectionRuntime
import com.vibeskoding.familiar.host.connection.HostConnections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Computers, connections, notifications and the background service.
 *
 * Package P2 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComputersWiring(val services: AppServices) {
    private val pool by lazy(::startPool)

    /** The connection manager of the process; it starts at the first use. */
    val connections: HostConnections get() = pool

    /** The screens of this feature. */
    val feature: Feature = PendingFeature(
        setOf(
            Destination.Computers::class,
            Destination.AddComputer::class,
            Destination.ComputerDetails::class,
        ),
    )

    private fun startPool(): ConnectionPool {
        val platform = services.platform
        val connector = SshjConnector(KeystoreIdentity(Dispatchers.IO, device = { Build.MODEL }), Dispatchers.IO)
        val runtime = ConnectionRuntime(platform.scope, platform.clock::nowMillis, Random.Default)
        val networks = AndroidNetworkWatch { platform.context }
        return ConnectionPool(connector, platform.computers, networks, runtime)
            .also { started -> platform.scope.launch { started.run() } }
    }
}
