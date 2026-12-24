package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.mapError
import com.vibeskoding.familiar.host.connection.LinkConnector
import com.vibeskoding.familiar.host.connection.OwnedLink
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostConnector
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.HostTimings
import com.vibeskoding.familiar.host.transport.PhoneKeyError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import net.schmizz.keepalive.KeepAliveRunner
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.SSHRuntimeException
import net.schmizz.sshj.userauth.keyprovider.KeyPairWrapper
import java.io.IOException
import java.security.KeyPair
import kotlin.time.Duration

/** The key pair that signs in. The private key may be a handle to a key that never leaves the secure hardware. */
internal fun interface DeviceIdentity {
    suspend fun keyPair(): Outcome<KeyPair, PhoneKeyError>
}

/** How long opening a connection may take: the TCP handshake alone, and everything up to the finished sign-in. */
internal data class ConnectLimits(val tcp: Duration = HostTimings.tcpConnect, val total: Duration = HostTimings.signIn)

/** Opens SSH connections with sshj (adapter behind [HostConnector]). No forwarding of any kind is ever requested. */
internal class SshjConnector(
    private val identity: DeviceIdentity,
    private val io: CoroutineDispatcher,
    private val limits: ConnectLimits = ConnectLimits(),
    private val linkOf: (SSHClient, CoroutineDispatcher) -> OwnedLink = ::SshjLink,
) : HostConnector,
    LinkConnector {
    override suspend fun connect(address: SshAddress, pinned: HostKey?): Outcome<OwnedLink, ConnectError> {
        val client = withContext(io) { newClient() }
        var kept = false
        try {
            val opened = withTimeoutOrNull(limits.total) {
                abortable(io, abort = client::closeQuietly) { open(client, address, pinned) }
            } ?: Outcome.Failure(ConnectError.TimedOut)
            kept = opened is Outcome.Success
            return opened
        } finally {
            if (!kept) withContext(NonCancellable + io) { client.closeQuietly() }
        }
    }

    private fun newClient(): SSHClient {
        SshCrypto.installProvider()
        return SSHClient(SshCrypto.config()).apply {
            connectTimeout = limits.tcp.inWholeMilliseconds.toInt()
            transport.timeoutMs = HostTimings.answer.inWholeMilliseconds.toInt()
            connection.timeoutMs = HostTimings.answer.inWholeMilliseconds.toInt()
            (connection.keepAlive as? KeepAliveRunner)?.apply {
                keepAliveInterval = HostTimings.keepAlive.inWholeSeconds.toInt()
                maxAliveCount = HostTimings.MAX_MISSED_KEEP_ALIVES
            }
        }
    }

    private suspend fun open(
        client: SSHClient,
        address: SshAddress,
        pinned: HostKey?,
    ): Outcome<OwnedLink, ConnectError> = reach(client, address, pinned)
        .flatMap { identity.keyPair().mapError { ConnectError.PhoneKeyUnavailable } }
        .flatMap { signIn(client, address.username, it) }

    /** Connects and checks the host key. It fails before any sign-in unless the server proved the [pinned] key. */
    private fun reach(client: SSHClient, address: SshAddress, pinned: HostKey?): Outcome<Unit, ConnectError> {
        val verifier = PinnedHostKeyVerifier(pinned)
        client.addHostKeyVerifier(verifier)
        val failure = failureOf { client.connect(address.host, address.port) } ?: return Outcome.Success(Unit)
        val offered = verifier.offered
        return Outcome.Failure(
            when {
                offered == null || offered == pinned -> SshFailures.ofConnecting(failure)
                pinned == null -> ConnectError.UnverifiedIdentity(offered)
                else -> ConnectError.IdentityChanged(pinned, offered)
            },
        )
    }

    private fun signIn(client: SSHClient, username: String, key: KeyPair): Outcome<OwnedLink, ConnectError> =
        when (val failure = failureOf { client.authPublickey(username, KeyPairWrapper(key)) }) {
            null -> Outcome.Success(linkOf(client, io))
            else -> Outcome.Failure(SshFailures.ofSigningIn(failure))
        }

    /** The library reports failures as [IOException], and a failing key or cipher as [SSHRuntimeException]. */
    private fun failureOf(step: () -> Unit): Exception? = try {
        step()
        null
    } catch (expected: IOException) {
        expected
    } catch (expected: SSHRuntimeException) {
        expected
    }
}

/** Ends the connection; a failure while closing leaves nothing open, because the socket is closed in any case. */
@Suppress("SwallowedException") // reason: the connection is being given up, so there is nothing to report or retry
internal fun SSHClient.closeQuietly() {
    try {
        close()
    } catch (_: IOException) {
        socket?.close()
    }
}
