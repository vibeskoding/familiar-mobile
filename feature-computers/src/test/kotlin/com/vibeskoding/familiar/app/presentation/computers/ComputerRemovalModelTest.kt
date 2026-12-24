package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.KeyRemoval
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.PhoneKeyRemoval
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.FakeRemoteFiles
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.Saved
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
    private val model = modelOver(connections)

    /** The computer refuses the key once its line is gone, unless something else still allows it. */
    private fun modelOver(links: FakeConnections) = ComputerRemovalModel(
        ComputersModel(stored, keys),
        PhoneKeyRemoval(links, keys, { "digest" }) { false },
    )

    private suspend fun listed() = stored.computers().first().getOrNull()

    @Test
    fun withItsKeyTheComputerGoesAndTheResultIsSaid() = runTest {
        files.contents[".ssh/authorized_keys"] = "$LINE\n".encodeToByteArray()
        model.removeWithKey(desk)
        assertEquals(RemovalReport("Desk", KeyRemoval.Removed), model.report.value)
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

    private suspend fun assertKeptAfterRemoving(remote: RemoteFiles) {
        val links = FakeConnections(mutableMapOf(1L to FakeLink(remote)))
        val cautious = ComputerRemovalModel(
            ComputersModel(stored, keys),
            // Without its line in the usual file the key still gets in: something else allows it.
            PhoneKeyRemoval(links, keys, { "digest" }) { true },
        )
        cautious.removeWithKey(desk)
        assertEquals(listOf(desk), listed(), "the computer stays while its key may still sign in")
    }

    @Test
    fun aKeyThatStaysUnderAnotherCommentKeepsTheComputer() = runTest {
        files.contents[".ssh/authorized_keys"] = "ssh-ed25519 AAAA added by hand\n".encodeToByteArray()
        assertKeptAfterRemoving(files)
    }

    @Test
    fun aFileWithoutTheKeyThatSignsInKeepsTheComputer() = runTest {
        files.contents[".ssh/authorized_keys"] = "ssh-rsa BBBB other\n".encodeToByteArray()
        assertKeptAfterRemoving(files)
    }

    @Test
    fun aSaveThatMetAnotherChangeKeepsTheComputer() = runTest {
        files.contents[".ssh/authorized_keys"] = "$LINE\n".encodeToByteArray()
        assertKeptAfterRemoving(
            object : RemoteFiles by files {
                override suspend fun replace(path: String, bytes: ByteArray, expectedSha256: String?) =
                    Outcome.Success(Saved(otherVersion = "$path.familiar-1"))
            },
        )
    }
}
