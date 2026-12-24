package com.vibeskoding.familiar.app.computers

import android.os.Build
import com.vibeskoding.familiar.app.adapter.network.AndroidNetworkWatch
import com.vibeskoding.familiar.app.adapter.ssh.KeystoreIdentity
import com.vibeskoding.familiar.app.adapter.ssh.SshjConnector
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.presentation.computers.ComputersModel
import com.vibeskoding.familiar.app.presentation.computers.ConnectionsModel
import com.vibeskoding.familiar.host.connection.ConnectionPool
import com.vibeskoding.familiar.host.connection.ConnectionRuntime
import com.vibeskoding.familiar.host.connection.HostConnections
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Computers, connections, notifications and the background service.
 *
 * Package P2 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ComputersWiring(val services: AppServices, private val io: CoroutineDispatcher = Dispatchers.IO) {
    /** This phone's one key: it signs in, and its public half is shown. */
    private val identity = KeystoreIdentity(io, device = { Build.MODEL })
    private val pool by lazy(::startPool)

    /** The connection manager of the process; it starts at the first use. */
    val connections: HostConnections get() = pool

    /** The screens of this feature. */
    val feature: Feature = ComputersFeature(::ports)

    private fun ports(): ComputersPorts {
        val repository = services.platform.computers
        val computers = ComputersModel(repository, identity)
        val connections = ConnectionsModel(computers, repository, pool, pool.problems())
        return ComputersPorts(computers, connections, services.platform.scope)
    }

    private fun startPool(): ConnectionPool {
        val platform = services.platform
        val connector = SshjConnector(identity, io)
        val runtime = ConnectionRuntime(platform.scope, platform.clock::nowMillis, Random.Default)
        val networks = AndroidNetworkWatch { platform.context }
        return ConnectionPool(connector, platform.computers, networks, runtime)
            .also { started -> platform.scope.launch { started.run() } }
    }
}
