package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.connection.ConnectionEvent
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.ConnectError
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * One connection for each saved computer (TE-95). A connection opens when something first asks for its link and is
 * restored by itself from then on. It works while [run] runs.
 */
public class ConnectionPool(
    private val connector: LinkConnector,
    private val computers: ComputerRepository,
    private val networks: NetworkWatch,
    private val runtime: ConnectionRuntime,
) : HostConnections {
    private val registry = ConnectionRegistry(::connectionTo)
    private val network = MutableStateFlow<String?>(null)

    /** The only computers that may be connected now; null while the app is on screen and all may. */
    private val allowed = MutableStateFlow<Set<Long>?>(null)

    /** Follows the saved computers and the network until it is cancelled. */
    public suspend fun run(): Unit = coroutineScope {
        network.value = networks.defaultNetwork().first()
        launch { networks.defaultNetwork().distinctUntilChanged().collect(::onNetwork) }
        computers.computers().collect { read -> read.getOrNull()?.let { registry.update(it) } }
    }

    override fun states(): Flow<Map<Long, ConnectionState>> = registry.perComputer { it.state }

    /** Why the last attempt of each computer failed; a computer without a problem has no entry. */
    public fun problems(): Flow<Map<Long, ConnectError>> = registry.perComputer { it.problem }
        .map { all -> all.mapNotNull { (id, problem) -> problem?.let { id to it } }.toMap() }
        .distinctUntilChanged()

    /** A computer that [keepOnly] let go gets no link before [wake]: a reader that retries must not bring it back. */
    override suspend fun link(computerId: Long): Outcome<HostLink, HostError> {
        val mayConnect = allowed.value?.contains(computerId) ?: true
        val connection = if (mayConnect) registry.find(computerId) else null
        return connection?.link() ?: Outcome.Failure(HostError.NotConnected)
    }

    override suspend fun retry(computerId: Long) {
        registry.find(computerId)?.dialNow()
    }

    override suspend fun disconnect(computerId: Long) {
        registry.find(computerId)?.stop(ConnectionEvent.Closed)
    }

    /** Lets every connection go except those of [computerIds]: nothing on screen needs them (NFR-R4). */
    public suspend fun keepOnly(computerIds: Set<Long>) {
        allowed.value = computerIds
        registry.current().filterKeys { it !in computerIds }.values.forEach { it.stop(ConnectionEvent.Released) }
    }

    /** The app is on screen again: brings back what [keepOnly] let go and what was out of reach. */
    public suspend fun wake() {
        allowed.value = null
        registry.current().values
            .filter { it.state.value == ConnectionState.Suspended || it.state.value.isWanted() }
            .forEach { it.dialNow() }
    }

    private suspend fun onNetwork(id: String?) {
        if (network.value == id) return
        network.value = id
        // Each in its own coroutine: a probe of one computer must not hold up the others.
        coroutineScope {
            registry.current().values.forEach {
                launch { if (id == null) it.onNetworkLost() else it.onNetworkChanged() }
            }
        }
    }

    private fun connectionTo(computer: Computer): ComputerConnection =
        ComputerConnection(runtime, hasNetwork = { network.value != null }) { dial(computer) }

    private suspend fun dial(computer: Computer): Outcome<OwnedLink, ConnectError> =
        when (val pinned = computers.pinnedKey(computer.id)) {
            is Outcome.Success -> connector.connect(computer.address, pinned.value)

            is Outcome.Failure -> when (pinned.error) {
                // A key that cannot be read is no key: the person verifies the computer again (US-006.6).
                is RepositoryError.Corrupt -> connector.connect(computer.address, pinned = null)

                is RepositoryError.NotFound, is RepositoryError.Unavailable -> Outcome.Failure(ConnectError.Interrupted)
            }
        }
}
