package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.connection.OfflineReason
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.computer.KeyReplacement
import com.vibeskoding.familiar.host.computer.KeyReplacements
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val DESK = 1L
private const val NOW = 42L

class ConnectionsModelTest {
    private val desk = Computer(DESK, "Desk", SshAddress("desk", 22, "user"))
    private val offered = HostKey("ssh-ed25519", byteArrayOf(1, 2, 3))
    private val fake = FakeConnections()
    private val problems = MutableStateFlow<Map<Long, ConnectError>>(emptyMap())
    private val stored = FakeComputers(desk)
    private val retried = mutableListOf<Long>()
    private val replacements = KeyReplacements(InMemoryPhoneState())
    private val connections = object : HostConnections by fake {
        override suspend fun retry(computerId: Long) {
            retried += computerId
        }
    }

    private fun model(repository: ComputerRepository = stored): ConnectionsModel {
        val computers = ComputersModel(repository, keys = { Outcome.Success(PhonePublicKey("key line")) })
        return ConnectionsModel(computers, repository, connections, problems, TrustRecord(replacements) { NOW })
    }

    private suspend fun shown(state: ConnectionState, problem: ConnectError?): ComputerDetailsUi {
        fake.current.value = mapOf(DESK to state)
        problems.value = listOfNotNull(problem).associateBy { DESK }
        return assertNotNull(model().details(DESK).first())
    }

    @Test
    fun aStoppedConnectionAsksForWhatOnlyThePersonCanDo() = runTest {
        val asks = mapOf(
            ConnectError.SignInRefused to ConnectionBlocker.AllowPhone,
            ConnectError.PhoneKeyUnavailable to ConnectionBlocker.NoPhoneKey,
            ConnectError.NoSafeAlgorithm("ssh-rsa") to ConnectionBlocker.OutdatedServer("ssh-rsa"),
        )
        asks.forEach { (problem, blocker) ->
            assertEquals(blocker, shown(ConnectionState.Offline(OfflineReason.SignInRefused), problem).blocker)
        }
    }

    @Test
    fun aNewAttemptTakesTheQuestionAway() = runTest {
        assertNull(shown(ConnectionState.Connecting, ConnectError.SignInRefused).blocker)
        assertNull(shown(ConnectionState.Online(0), null).blocker)
    }

    @Test
    fun whatHealsByItselfAsksNothing() = runTest {
        val retrying = ConnectionState.Reconnecting(attempt = 1, retryAtMillis = 0)
        val shown = shown(retrying, ConnectError.TimedOut)
        assertNull(shown.blocker)
        assertEquals(FailedAttempt.TimedOut, shown.failure)
    }

    @Test
    fun theFingerprintIsTheOneOfSshKeygen() {
        // An ed25519 key whose fingerprint `ssh-keygen -lf` printed; one other byte gives another fingerprint.
        val blob = Base64.getDecoder().decode(KNOWN_KEY)
        assertEquals(KNOWN_FINGERPRINT, fingerprintOf(HostKey("ssh-ed25519", blob)))
        blob[blob.lastIndex] = (blob.last() + 1).toByte()
        assertFalse(fingerprintOf(HostKey("ssh-ed25519", blob)) == KNOWN_FINGERPRINT)
    }

    @Test
    fun theCommandNamesTheFileOfTheOfferedKey() {
        val files = mapOf("ssh-ed25519" to "ed25519", "ecdsa-sha2-nistp256" to "ecdsa", "ssh-rsa" to "rsa")
        files.forEach { (type, file) ->
            val ask = blockerOf(ConnectError.UnverifiedIdentity(HostKey(type, byteArrayOf(1))))
            val verify = assertIs<ConnectionBlocker.VerifyIdentity>(ask)
            assertEquals("ssh-keygen -lf /etc/ssh/ssh_host_${file}_key.pub", verify.checkCommand)
        }
    }

    @Test
    fun trustingPinsTheKeyThatWasShownAndConnects() = runTest {
        val stopped = ConnectionState.Offline(OfflineReason.IdentityNotTrusted)
        val asked = shown(stopped, ConnectError.UnverifiedIdentity(offered)).blocker
        problems.value = mapOf(DESK to ConnectError.UnverifiedIdentity(HostKey("ssh-ed25519", byteArrayOf(9))))
        assertTrue(model().trust(DESK, assertIs<ConnectionBlocker.VerifyIdentity>(asked)))
        assertEquals(offered, stored.pinned[DESK])
        assertEquals(listOf(DESK), retried)
    }

    @Test
    fun aTrustThatCouldNotBeStoredConnectsNothing() = runTest {
        val broken = object : ComputerRepository by stored {
            override suspend fun pin(id: Long, key: HostKey) = Outcome.Failure(RepositoryError.Unavailable("full"))
        }
        val asked = ConnectionBlocker.VerifyIdentity(offered, "f", "c")
        assertFalse(model(broken).trust(DESK, asked))
        assertTrue(retried.isEmpty())
    }

    @Test
    fun replacingTheSavedKeyPinsTheOfferedOneAndWritesItDown() = runTest {
        val saved = HostKey("ssh-ed25519", byteArrayOf(9))
        stored.pinned[DESK] = saved
        val model = model(EditableComputers(stored))
        val changed = ConnectionBlocker.IdentityChanged(saved, offered)
        assertTrue(model.replaceKey(DESK, changed))
        assertEquals(offered, stored.pinned[DESK])
        assertEquals(listOf(DESK), retried)
        val written = KeyReplacement(NOW, changed.pinnedFingerprint, changed.offeredFingerprint)
        assertEquals(listOf(written), replacements.of(DESK).first())
        val identity = assertNotNull(model.details(DESK).first()).identity
        assertEquals(IdentityUi(changed.offeredFingerprint, listOf(written)), identity)
    }

    @Test
    fun aStaleScreenReplacesNothing() = runTest {
        val saved = HostKey("ssh-ed25519", byteArrayOf(9))
        stored.pinned[DESK] = HostKey("ssh-ed25519", byteArrayOf(8))
        val changed = ConnectionBlocker.IdentityChanged(saved, offered)
        assertFalse(model(EditableComputers(stored)).replaceKey(DESK, changed))
        assertEquals(HostKey("ssh-ed25519", byteArrayOf(8)), stored.pinned[DESK])
        assertTrue(retried.isEmpty())
        assertTrue(replacements.of(DESK).first().isEmpty())
    }

    @Test
    fun anUnknownComputerHasNoDetails() = runTest {
        assertNull(model().details(99).first())
        assertNull(model(FakeComputers()).details(DESK).first())
    }

    private companion object {
        const val KNOWN_KEY = "AAAAC3NzaC1lZDI1NTE5AAAAIONm/ffC+7FMvSe+xppHEEODfn/OpOD4T8Tvn1qkuHW9"
        const val KNOWN_FINGERPRINT = "SHA256:UeaQGqxsrLClgftJFmIJEatnqfYM7Wh16Jm0VsRvRgA"
    }
}
