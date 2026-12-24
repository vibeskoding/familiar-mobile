package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.transport.HostKey
import com.vibeskoding.familiar.host.transport.KeyInstallError
import com.vibeskoding.familiar.host.transport.KeyInstaller
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ID = 4L

/** US-005: no password without a pinned identity, tries are counted, and success connects with the key. */
class KeyInstallModelTest {
    private val stored = FakeComputers(Computer(ID, "Desk", SshAddress("desk", 22, "user")))
    private val retried = mutableListOf<Long>()
    private val sent = mutableListOf<String>()
    private var answer: Outcome<Unit, KeyInstallError> = Outcome.Success(Unit)

    private val connections = object : HostConnections by FakeConnections() {
        override suspend fun retry(computerId: Long) {
            retried += computerId
        }
    }
    private val installer = KeyInstaller { _, _, password, line ->
        sent += "${password.concatToString()} $line"
        answer
    }
    private val model = KeyInstallModel(stored, installer, connections)

    private suspend fun install(): CharArray = "secret".toCharArray().also { model.install(ID, it, "line") }

    private suspend fun state() = model.state(ID).first()

    @Test
    fun withoutAConfirmedIdentityThePasswordGoesNowhere() = runTest {
        val password = install()
        assertTrue(sent.isEmpty())
        assertTrue(password.all { it == Char.MIN_VALUE })
        assertEquals(PasswordInstall.NotWritten, state())
    }

    @Test
    fun successConnectsAndOverwritesThePassword() = runTest {
        stored.pinned[ID] = HostKey("ssh-ed25519", byteArrayOf(1))
        val password = install()
        assertEquals(listOf("secret line"), sent)
        assertTrue(password.all { it == Char.MIN_VALUE })
        assertEquals(PasswordInstall.Idle, state())
        assertEquals(listOf(ID), retried)
    }

    @Test
    fun refusedPasswordsAreCounted() = runTest {
        stored.pinned[ID] = HostKey("ssh-ed25519", byteArrayOf(1))
        answer = Outcome.Failure(KeyInstallError.WrongPassword)
        install()
        assertEquals(PasswordInstall.Refused(1), state())
        install()
        install()
        assertEquals(PasswordInstall.Refused(3), state())
        answer = Outcome.Failure(KeyInstallError.PasswordOff)
        install()
        assertEquals(PasswordInstall.Off, state())
        assertTrue(retried.isEmpty())
    }
}
