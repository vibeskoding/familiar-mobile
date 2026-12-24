package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.host.transport.ConnectError
import net.schmizz.sshj.transport.TransportException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.GeneralSecurityException
import java.util.concurrent.TimeoutException

/** Texts of the pinned library version that tell its transport failures apart; `SshjConnectorTest` guards them. */
private const val NO_COMMON_ALGORITHM = "Unable to reach a settlement"
private const val NO_IDENTIFICATION = "identification"
private const val REFUSED = "refused"

/** Maps the exceptions of the socket and the SSH library to typed errors (US-007.5). */
internal object SshFailures {
    private fun chain(failure: Throwable): Sequence<Throwable> = generateSequence(failure) { it.cause }

    /** Why the connection could not be opened; the host key check and the sign-in are not failures of this kind. */
    fun ofConnecting(failure: Throwable): ConnectError =
        chain(failure).firstNotNullOfOrNull(::connectErrorOf) ?: ConnectError.Interrupted

    /**
     * Why the sign-in failed: a late answer, a broken link and a broken phone key are not a refusal by the computer.
     * sshj reports a late answer as a failed authentication whose cause is the timeout.
     */
    fun ofSigningIn(failure: Throwable): ConnectError = when {
        chain(failure).any { it is TimeoutException || it is InterruptedException } -> ConnectError.TimedOut
        chain(failure).any { it is TransportException || it is SocketException } -> ConnectError.Interrupted
        chain(failure).any { it is GeneralSecurityException } -> ConnectError.PhoneKeyUnavailable
        else -> ConnectError.SignInRefused
    }

    private fun connectErrorOf(failure: Throwable): ConnectError? {
        val text = failure.message.orEmpty()
        return when (failure) {
            is UnknownHostException -> ConnectError.UnknownName
            is SocketTimeoutException, is TimeoutException -> ConnectError.TimedOut
            is ConnectException -> if (REFUSED in text) ConnectError.Refused else ConnectError.NoRoute
            is TransportException -> transportErrorOf(text)
            is SocketException -> ConnectError.NoRoute
            else -> null
        }
    }

    private fun transportErrorOf(text: String): ConnectError? = when {
        NO_COMMON_ALGORITHM in text -> ConnectError.NoSafeAlgorithm(text.substringAfterLast(" and ").trim('[', ']'))
        NO_IDENTIFICATION in text -> ConnectError.NotSsh
        else -> null
    }
}
