package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.PhoneKeyError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.apache.sshd.common.cipher.BuiltinCiphers
import org.apache.sshd.common.kex.BuiltinDHFactories
import org.apache.sshd.common.signature.BuiltinSignatures
import org.apache.sshd.server.ServerBuilder
import org.apache.sshd.server.SshServer
import org.junit.jupiter.api.io.TempDir
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Path
import java.security.KeyPair
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class SshjConnectorTest {
    @TempDir
    lateinit var home: Path

    private val phone = ecKey()

    private fun connector(
        key: Outcome<KeyPair, PhoneKeyError> = Outcome.Success(phone),
        limits: ConnectLimits = ConnectLimits(),
        io: CoroutineDispatcher = Dispatchers.IO,
    ) = SshjConnector({ key }, io, limits)

    /** The error of a connection attempt; a transport that opened against the expectation is closed. */
    private fun errorOf(address: SshAddress, pinned: HostKey?, connector: SshjConnector = connector()): ConnectError? =
        runBlocking {
            val result = connector.connect(address, pinned)
            if (result is Outcome.Success) result.value.close()
            result.errorOrNull()
        }

    @Test
    fun aNewComputerIsNeverSignedInTo() {
        val hostKey = ecKey()
        TestComputer(home, listOf(hostKey), phone).use { computer ->
            assertEquals(ConnectError.UnverifiedIdentity(hostKey.asHostKey()), errorOf(computer.address, null))
            assertEquals(0, computer.signInAttempts.get())
        }
    }

    @Test
    fun aVerifiedComputerAcceptsThisPhone() {
        val hostKey = ecKey()
        TestComputer(home, listOf(hostKey), phone).use { computer ->
            assertEquals(null, errorOf(computer.address, hostKey.asHostKey()))
            assertTrue(computer.signInAttempts.get() > 0)
        }
    }

    @Test
    fun aChangedIdentityIsRefusedBeforeAnySignIn() {
        val pinned = ecKey().asHostKey()
        val offered = ecKey()
        TestComputer(home, listOf(offered), phone).use { computer ->
            val expected = ConnectError.IdentityChanged(pinned, offered.asHostKey())
            assertEquals(expected, errorOf(computer.address, pinned))
            assertEquals(0, computer.signInAttempts.get())
        }
    }

    @Test
    fun anIdentityThatDiffersInOneByteIsRefused() {
        val hostKey = ecKey()
        val blob = hostKey.asHostKey().blob
        blob[blob.lastIndex] = (blob.last() + 1).toByte()
        TestComputer(home, listOf(hostKey), phone).use { computer ->
            val almost = HostKey(hostKey.asHostKey().type, blob)
            assertIs<ConnectError.IdentityChanged>(errorOf(computer.address, almost))
        }
    }

    @Test
    fun aSecondKeyTypeOfTheSameServerIsNoAlarm() {
        val pinned = rsaKey()
        TestComputer(home, listOf(ecKey(), pinned), phone).use { computer ->
            assertEquals(null, errorOf(computer.address, pinned.asHostKey()))
        }
    }

    @Test
    fun aRemovedKeyTypeIsAChangedIdentity() {
        val left = ecKey()
        TestComputer(home, listOf(left), phone).use { computer ->
            val error = assertIs<ConnectError.IdentityChanged>(errorOf(computer.address, rsaKey().asHostKey()))
            assertEquals(left.asHostKey(), error.offered)
        }
    }

    @Test
    fun aKeyOrUserTheComputerDoesNotKnowIsRefused() {
        val hostKey = ecKey()
        TestComputer(home, listOf(hostKey), phone).use { computer ->
            val pinned = hostKey.asHostKey()
            val stranger = connector(Outcome.Success(ecKey()))
            assertEquals(ConnectError.SignInRefused, errorOf(computer.address, pinned, stranger))
            assertEquals(ConnectError.SignInRefused, errorOf(computer.address.copy(username = "other"), pinned))
        }
    }

    @Test
    fun aPhoneWithoutAKeySaysSo() {
        val hostKey = ecKey()
        TestComputer(home, listOf(hostKey), phone).use { computer ->
            val broken = connector(Outcome.Failure(PhoneKeyError.KeyStoreFailed("x")))
            val error = errorOf(computer.address, hostKey.asHostKey(), broken)
            assertEquals(ConnectError.PhoneKeyUnavailable, error)
            assertEquals(0, computer.signInAttempts.get())
        }
    }

    @Test
    fun aPortNobodyListensOnIsRefused() {
        val port = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }
        assertEquals(ConnectError.Refused, errorOf(SshAddress("127.0.0.1", port, TEST_USER), null))
    }

    @Test
    fun aServerThatStaysSilentTimesOut() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { silent ->
            val impatient = connector(limits = ConnectLimits(total = 300.milliseconds))
            val address = SshAddress("127.0.0.1", silent.localPort, TEST_USER)
            assertEquals(ConnectError.TimedOut, errorOf(address, null, impatient))
        }
    }

    @Test
    fun aServerThatIsNotSshIsNamed() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { web ->
            thread(isDaemon = true) {
                web.accept().use { it.getOutputStream().write("HTTP/1.1 400 Bad Request\r\n\r\n".toByteArray()) }
            }
            assertEquals(ConnectError.NotSsh, errorOf(SshAddress("127.0.0.1", web.localPort, TEST_USER), null))
        }
    }

    private fun refusalOf(configure: (SshServer) -> Unit): String {
        val hostKey = rsaKey()
        return TestComputer(home, listOf(hostKey), phone, configure).use { computer ->
            val error = errorOf(computer.address, hostKey.asHostKey())
            assertEquals(0, computer.signInAttempts.get())
            assertIs<ConnectError.NoSafeAlgorithm>(error).detail
        }
    }

    @Test
    fun outdatedServersAreRefusedByName() {
        assertEquals("aes128-cbc", refusalOf { it.cipherFactories = listOf(BuiltinCiphers.aes128cbc) })
        assertEquals("ssh-rsa", refusalOf { it.signatureFactories = listOf(BuiltinSignatures.rsa) })
        val oldGroup = BuiltinDHFactories.entries.single { it.name == "dhg14" }
        val exchange = refusalOf { it.keyExchangeFactories = listOf(ServerBuilder.DH2KEX.apply(oldGroup)) }
        assertTrue("diffie-hellman-group14-sha1" in exchange, exchange)
    }
}
