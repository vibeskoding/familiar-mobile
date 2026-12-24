package com.vibeskoding.familiar.app.presentation.sessions

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.session.BoardSection
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey

/** Why the app is trying again. */
enum class RetryReason { UnknownName, Refused, TimedOut, NoRoute, NotSsh, Interrupted }

/** The connection in one glance. */
sealed interface ConnectionUi {
    data object Connecting : ConnectionUi

    data object Online : ConnectionUi

    data class Retrying(val reason: RetryReason, val failures: Int) : ConnectionUi

    /** Nothing happens until the user acts; see [SessionsUi.blocker]. */
    data object Stopped : ConnectionUi
}

/** What the user has to do before the app can connect. */
sealed interface Blocker {
    /** First contact: compare [fingerprint] with what [checkCommand] prints on the computer. */
    data class VerifyIdentity(val fingerprint: String, val checkCommand: String) : Blocker

    /** Another key than the pinned one: a hard stop. */
    data class IdentityChanged(val pinnedFingerprint: String, val offeredFingerprint: String) : Blocker

    /** The computer does not know this phone's key; it said so [refusals] times in a row. */
    data class AllowPhone(val refusals: Int) : Blocker

    /** The server offers only unsafe algorithms. */
    data class OutdatedServer(val offered: String) : Blocker

    data object NoPhoneKey : Blocker
}

/** Why the newest list is missing although the computer is connected. */
sealed interface ListProblem {
    data object NoCommand : ListProblem

    data class CommandFailed(val exitCode: Int, val message: String) : ListProblem

    data object NotAList : ListProblem

    data object TooSlow : ListProblem
}

/** Everything the sessions screen shows of one computer. [sections] is `null` until the first list arrived. */
@Immutable
data class SessionsUi(
    val computer: Computer,
    val connection: ConnectionUi,
    val blocker: Blocker?,
    val sections: List<BoardSection>?,
    val readAtMillis: Long?,
    val problem: ListProblem?,
)

/** The screen state for [state]; [fingerprintOf] is the SHA-256 fingerprint as `ssh-keygen -lf` prints it. */
fun sessionsUiOf(state: SessionsState, fingerprintOf: (HostKey) -> String): SessionsUi = SessionsUi(
    computer = state.computer,
    connection = connectionOf(state.link),
    blocker = (state.link as? LinkState.NeedsUser)?.let { blockerOf(it, fingerprintOf) },
    sections = state.listed.sections,
    readAtMillis = state.listed.readAtMillis,
    problem = state.listed.problem?.let(::problemOf),
)

private fun connectionOf(link: LinkState): ConnectionUi = when (link) {
    is LinkState.Connecting -> ConnectionUi.Connecting
    LinkState.Online -> ConnectionUi.Online
    is LinkState.NeedsUser -> ConnectionUi.Stopped
    is LinkState.Retrying -> ConnectionUi.Retrying(reasonOf(link.cause), link.failures)
}

private fun reasonOf(cause: ConnectError): RetryReason = when (cause) {
    ConnectError.UnknownName -> RetryReason.UnknownName

    ConnectError.Refused -> RetryReason.Refused

    ConnectError.TimedOut -> RetryReason.TimedOut

    ConnectError.NoRoute -> RetryReason.NoRoute

    ConnectError.NotSsh -> RetryReason.NotSsh

    ConnectError.Interrupted, ConnectError.PhoneKeyUnavailable, ConnectError.SignInRefused,
    is ConnectError.IdentityChanged, is ConnectError.NoSafeAlgorithm, is ConnectError.UnverifiedIdentity,
    -> RetryReason.Interrupted
}

private fun blockerOf(link: LinkState.NeedsUser, fingerprintOf: (HostKey) -> String): Blocker? =
    when (val cause = link.cause) {
        is ConnectError.UnverifiedIdentity ->
            Blocker.VerifyIdentity(fingerprintOf(cause.offered), checkCommandFor(cause.offered))

        is ConnectError.IdentityChanged ->
            Blocker.IdentityChanged(fingerprintOf(cause.pinned), fingerprintOf(cause.offered))

        ConnectError.SignInRefused -> Blocker.AllowPhone(link.refusals)

        is ConnectError.NoSafeAlgorithm -> Blocker.OutdatedServer(cause.detail)

        ConnectError.PhoneKeyUnavailable -> Blocker.NoPhoneKey

        ConnectError.Interrupted, ConnectError.NoRoute, ConnectError.NotSsh, ConnectError.Refused,
        ConnectError.TimedOut, ConnectError.UnknownName,
        -> null
    }

/** The command that prints the fingerprint of the same key on the computer; the file is named after the key type. */
private fun checkCommandFor(key: HostKey): String {
    val file = when {
        key.type.startsWith("ecdsa") -> "ecdsa"
        key.type == "ssh-rsa" -> "rsa"
        else -> "ed25519"
    }
    return "ssh-keygen -lf /etc/ssh/ssh_host_${file}_key.pub"
}

internal fun problemOf(error: SessionListError): ListProblem = when (error) {
    SessionListError.CommandNotFound -> ListProblem.NoCommand

    is SessionListError.CommandFailed -> ListProblem.CommandFailed(error.exitCode, error.message)

    SessionListError.UnexpectedOutput -> ListProblem.NotAList

    is SessionListError.Transport -> when (error.cause) {
        HostError.TimedOut -> ListProblem.TooSlow

        HostError.NotConnected, is HostError.Failed, is HostError.NotFound, is HostError.Rejected,
        is HostError.Unsupported,
        -> ListProblem.NotAList
    }
}
