package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostConnector
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class KeySignInProbeTest {
    private val computers = FakeComputers(Computer(1, "Desk", SshAddress("desk", 22, "user")))

    private suspend fun ask(answer: ConnectError?): Boolean? {
        val connector = HostConnector { _, _ -> answer?.let { Outcome.Failure(it) } ?: Outcome.Success(FakeLink()) }
        return KeySignInProbe(computers, connector).stillSignsIn(1)
    }

    @Test
    fun onlyARefusalByTheComputerIsANo() = runTest {
        computers.pinned[1] = HostKey("ssh-ed25519", byteArrayOf(1))
        assertEquals(true, ask(null))
        assertEquals(false, ask(ConnectError.SignInRefused))
        assertEquals(null, ask(ConnectError.TimedOut))
        assertEquals(null, ask(ConnectError.PhoneKeyUnavailable))
    }

    @Test
    fun aComputerWithoutAConfirmedIdentityIsNotDialled() = runTest {
        assertEquals(null, ask(ConnectError.SignInRefused))
    }
}
