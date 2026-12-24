package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.computer.AddComputerError
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlin.time.Duration

/** Saved computers that all pin [key] unless [pinned] says otherwise. */
internal class SavedComputers(initial: List<Computer>, key: HostKey) : ComputerRepository {
    val saved = MutableStateFlow(initial)
    var pinned: Outcome<HostKey?, RepositoryError> = Outcome.Success(key)

    override fun computers(): Flow<Outcome<List<Computer>, RepositoryError>> = saved.map { Outcome.Success(it) }

    override suspend fun add(computer: NewComputer): Outcome<Computer, AddComputerError> =
        Outcome.Failure(AddComputerError.LabelTaken)

    override suspend fun remove(id: Long): Outcome<Unit, RepositoryError> = Outcome.Success(Unit)

    override suspend fun pinnedKey(id: Long): Outcome<HostKey?, RepositoryError> = pinned

    override suspend fun pin(id: Long, key: HostKey): Outcome<Unit, RepositoryError> = Outcome.Success(Unit)
}

internal class FakeNetwork(initial: String?) : NetworkWatch {
    val id = MutableStateFlow(initial)

    override fun defaultNetwork(): Flow<String?> = id
}

/** Signs in at once unless [answer] says otherwise, and remembers every attempt. */
internal class FakeConnector : LinkConnector {
    val dialled = mutableListOf<Pair<SshAddress, HostKey?>>()
    var answer: (() -> Outcome<OwnedLink, ConnectError>)? = null

    override suspend fun connect(address: SshAddress, pinned: HostKey?): Outcome<OwnedLink, ConnectError> {
        dialled += address to pinned
        return answer?.invoke() ?: Outcome.Success(BreakableLink())
    }

    suspend fun linkOf(pool: ConnectionPool, id: Long): BreakableLink =
        checkNotNull(pool.link(id).getOrNull() as? BreakableLink)
}

/** A link that ends when the test says so. */
internal class BreakableLink : OwnedLink {
    private val ended = CompletableDeferred<Unit>()
    var answering = true
    var closed = false
        private set

    fun breakOff() {
        ended.complete(Unit)
    }

    override suspend fun awaitEnd() = ended.await()

    override suspend fun answers(within: Duration): Boolean = answering

    override suspend fun close() {
        closed = true
        ended.complete(Unit)
    }

    override val files: RemoteFiles get() = error("not used")

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = emptyFlow()

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        Outcome.Failure(HostError.NotConnected)

    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> =
        Outcome.Failure(HostError.NotConnected)
}
