package com.vibeskoding.familiar.app.presentation.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.computer.KeyReplacement
import com.vibeskoding.familiar.host.computer.KeyReplacements
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.time.WallClock
import com.vibeskoding.familiar.host.transport.ConnectError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow

/** All computers with the state of each connection, and this phone's key. */
@Immutable
data class ComputersUi(
    val computers: ComputersState,
    val states: Map<Long, ConnectionState>,
    val phoneKey: PhoneKeyState,
)

/** One computer. [failure] is why the last attempt failed; [blocker] is set while only the person can go on. */
@Immutable
data class ComputerDetailsUi(
    val computer: Computer,
    val state: ConnectionState,
    val failure: FailedAttempt?,
    val blocker: ConnectionBlocker?,
    val phoneKey: PhoneKeyState,
    val identity: IdentityUi = IdentityUi(),
    val password: PasswordInstall = PasswordInstall.Idle,
    /** The networks the phone is in now, for the limit of the key line (US-003.3). */
    val networks: List<String> = emptyList(),
)

/** The saved identity of a computer: its [fingerprint], and every time the person replaced it, the newest first. */
@Immutable
data class IdentityUi(val fingerprint: String? = null, val replaced: List<KeyReplacement> = emptyList())

/** Shows the computers and leads one of them to its first connection (pattern: MVVM). */
class ConnectionsModel(
    computers: ComputersModel,
    private val repository: ComputerRepository,
    private val connections: HostConnections,
    private val problems: Flow<Map<Long, ConnectError>>,
    private val trustRecord: TrustRecord,
) {
    /** Made at the first use, so nothing waits for the key store. */
    private val phoneKey: Flow<PhoneKeyState> = flow {
        emit(PhoneKeyState.Creating)
        emit(computers.phoneKey())
    }

    val overview: Flow<ComputersUi> = combine(computers.state, connections.states(), phoneKey, ::ComputersUi)

    /** The computer [id], or `null` when this phone does not know it (any more). */
    fun details(id: Long): Flow<ComputerDetailsUi?> = combine(
        overview,
        problems,
        trustRecord.replacements.of(id),
    ) { all, problems, replaced ->
        val computer = (all.computers as? ComputersState.Loaded)?.computers?.find { it.id == id }
        val state = all.states[id] ?: ConnectionState.Idle
        val problem = problems[id]
        // While it dials again the last problem is history, so a screen that asks for something must not come back.
        val blocker = if (state is ConnectionState.Offline) blockerOf(problem) else null
        computer?.let {
            val pinned = repository.pinnedKey(id).getOrNull()
            val identity = IdentityUi(pinned?.let(::fingerprintOf), replaced)
            ComputerDetailsUi(it, state, failedAttemptOf(problem), blocker, all.phoneKey, identity)
        }
    }

    /** Connects unless something stopped the tries; the state says what came of it. */
    suspend fun connect(id: Long) {
        connections.link(id)
    }

    suspend fun retry(id: Long): Unit = connections.retry(id)

    /**
     * Pins the key the person just compared and connects. The key shown is the key pinned, never a later one. `false`
     * when it could not be stored; then nothing connects.
     */
    suspend fun trust(id: Long, shown: ConnectionBlocker.VerifyIdentity): Boolean {
        val pinned = repository.pin(id, shown.offered) is Outcome.Success
        if (pinned) connections.retry(id)
        return pinned
    }

    /**
     * Pins the offered key in the place of the saved one, after the person confirmed it twice, records that and
     * connects (US-006.5). `false` when another key is saved by now or it could not be stored; then nothing changes.
     */
    suspend fun replaceKey(id: Long, changed: ConnectionBlocker.IdentityChanged): Boolean {
        val replaced = repository.replacePin(id, changed.pinned, changed.offered) is Outcome.Success
        if (replaced) {
            val at = trustRecord.clock.nowMillis()
            val replacement = KeyReplacement(at, changed.pinnedFingerprint, changed.offeredFingerprint)
            trustRecord.replacements.record(id, replacement)
            connections.retry(id)
        }
        return replaced
    }
}

/** Where a replaced identity is written down, and the time it is written down with. */
class TrustRecord(val replacements: KeyReplacements, val clock: WallClock)
