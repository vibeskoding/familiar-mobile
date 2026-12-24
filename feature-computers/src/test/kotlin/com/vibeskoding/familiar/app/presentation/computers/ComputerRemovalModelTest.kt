package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.KeyRemoval
import com.vibeskoding.familiar.host.computer.PhoneKeyRemoval
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.FakeRemoteFiles
import com.vibeskoding.familiar.host.transport.PhoneKeys
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

private const val LINE = "restrict,pty ssh-ed25519 AAAA familiar@Pixel 2026-12-24"

/** US-009: the computer stays in the list while its key could not be taken off. */
class ComputerRemovalModelTest {
    private val desk = Computer(1, "Desk", SshAddress("desk", 22, "user"))
    private val stored = FakeComputers(desk)
    private val files = FakeRemoteFiles()
    private val keys = PhoneKeys { Outcome.Success(PhonePublicKey(LINE)) }
    private val connections = FakeConnections(mutableMapOf(1L to FakeLink(files)))
    private val model =
        ComputerRemovalModel(ComputersModel(stored, keys), PhoneKeyRemoval(connections, keys) { "digest" })

    private suspend fun listed() = stored.computers().first().getOrNull()

    @Test
    fun withItsKeyTheComputerGoesAndTheResultIsSaid() = runTest {
        files.contents[".ssh/authorized_keys"] = "$LINE\n".encodeToByteArray()
        model.removeWithKey(desk)
        assertEquals(RemovalReport("Desk", KeyRemoval.Removed(otherStays = false)), model.report.value)
        assertEquals(emptyList(), listed())
        model.putAway()
        assertEquals(null, model.report.value)
    }

    @Test
    fun aKeyThatCannotBeRemovedKeepsTheComputer() = runTest {
        model.removeWithKey(desk)
        assertEquals(RemovalReport("Desk", KeyRemoval.Failed), model.report.value)
        assertEquals(listOf(desk), listed())
    }

    @Test
    fun withoutTheKeyNothingOnTheComputerIsTouched() = runTest {
        files.contents[".ssh/authorized_keys"] = "$LINE\n".encodeToByteArray()
        model.remove(desk)
        assertEquals(emptyList(), listed())
        assertEquals(null, model.report.value)
        assertEquals("$LINE\n", files.contents.getValue(".ssh/authorized_keys").decodeToString())
    }
}
