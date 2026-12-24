package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.host.transport.ConnectError
import net.schmizz.sshj.common.SSHRuntimeException
import net.schmizz.sshj.transport.TransportException
import net.schmizz.sshj.userauth.UserAuthException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.InvalidKeyException
import java.util.concurrent.TimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals

class SshFailuresTest {
    @Test
    fun everyNetworkFailureHasItsOwnReason() {
        val reasons = mapOf(
            UnknownHostException("studio") to ConnectError.UnknownName,
            SocketTimeoutException("connect timed out") to ConnectError.TimedOut,
            ConnectException("failed to connect: ECONNREFUSED (Connection refused)") to ConnectError.Refused,
            ConnectException("connect failed: ENETUNREACH (Network is unreachable)") to ConnectError.NoRoute,
            NoRouteToHostException("No route to host") to ConnectError.NoRoute,
            SocketException("Connection reset") to ConnectError.NoRoute,
            IOException("anything else") to ConnectError.Interrupted,
            TransportException("Broken transport; encountered EOF") to ConnectError.Interrupted,
        )
        for ((failure, reason) in reasons) assertEquals(reason, SshFailures.ofConnecting(failure), "$failure")
        assertEquals(ConnectError.UnknownName, SshFailures.ofConnecting(IOException(UnknownHostException("studio"))))
    }

    @Test
    fun onlyAnAnswerOfTheComputerIsARefusal() {
        val refused = UserAuthException("Exhausted available authentication methods")
        assertEquals(ConnectError.SignInRefused, SshFailures.ofSigningIn(refused))
        // As sshj 0.50.0 reports an answer that did not come in time: nothing was refused.
        val late = UserAuthException("x", UserAuthException("x", TimeoutException("Timeout expired")))
        assertEquals(ConnectError.TimedOut, SshFailures.ofSigningIn(late))
        val stopped = UserAuthException("x", TransportException("x", InterruptedException()))
        assertEquals(ConnectError.TimedOut, SshFailures.ofSigningIn(stopped))
        val lost = UserAuthException("x", TransportException("Broken transport"))
        assertEquals(ConnectError.Interrupted, SshFailures.ofSigningIn(lost))
        val badKey = SSHRuntimeException(InvalidKeyException("Keystore operation failed"))
        assertEquals(ConnectError.PhoneKeyUnavailable, SshFailures.ofSigningIn(badKey))
    }
}
