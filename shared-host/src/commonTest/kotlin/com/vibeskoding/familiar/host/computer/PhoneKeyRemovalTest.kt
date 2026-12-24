package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.KeyRemoval
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.FakeRemoteFiles
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.Saved
import com.vibeskoding.familiar.host.transport.PhoneKeyError
import com.vibeskoding.familiar.host.transport.PhoneKeys
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val LINE = "restrict,pty ssh-ed25519 AAAA familiar@Pixel 2026-12-24"
private const val FILE = ".ssh/authorized_keys"

class PhoneKeyRemovalTest {
    private val files = FakeRemoteFiles()
    private val keys = PhoneKeys { Outcome.Success(PhonePublicKey(LINE)) }
    private val expected = mutableListOf<String?>()
    private var signsIn: Boolean? = false

    private fun removal(remote: RemoteFiles = files, phone: PhoneKeys = keys) = PhoneKeyRemoval(
        FakeConnections(mutableMapOf(1L to FakeLink(remote))),
        phone,
        { "digest of ${it.size} bytes" },
    ) { signsIn }

    @Test
    fun theLineGoesAndTheSaveNamesWhatWasRead() = runTest {
        val before = "ssh-rsa BBBB other\n$LINE\n"
        files.contents[FILE] = before.encodeToByteArray()
        val watched = object : RemoteFiles by files {
            override suspend fun replace(path: String, bytes: ByteArray, expectedSha256: String?) =
                files.replace(path, bytes, expectedSha256).also { expected += expectedSha256 }
        }
        assertEquals(KeyRemoval.Removed, removal(watched).remove(1))
        assertEquals("ssh-rsa BBBB other\n", files.contents.getValue(FILE).decodeToString())
        assertEquals(listOf<String?>("digest of ${before.length} bytes"), expected)
    }

    @Test
    fun withoutALineOfThisPhoneOnlyTheComputerCanSayThatTheKeyIsGone() = runTest {
        files.contents[FILE] = "ssh-rsa BBBB other\n".encodeToByteArray()
        assertEquals(KeyRemoval.Removed, removal().remove(1))
        signsIn = true
        assertEquals(KeyRemoval.StillSignsIn, removal().remove(1), "allowed from another place")
        signsIn = null
        assertEquals(KeyRemoval.Unchecked, removal().remove(1))
    }

    @Test
    fun aKeyThatStaysUnderAnotherCommentIsNeverCalledRemoved() = runTest {
        val byHand = "ssh-ed25519 AAAA by hand\n"
        files.contents[FILE] = byHand.encodeToByteArray()
        assertEquals(KeyRemoval.StillSignsIn, removal().remove(1))
        files.contents[FILE] = (byHand + LINE + "\n").encodeToByteArray()
        assertEquals(KeyRemoval.StillSignsIn, removal().remove(1))
        assertEquals(byHand, files.contents.getValue(FILE).decodeToString(), "the own line is still taken out")
    }

    @Test
    fun aSaveThatMetAnotherChangeNamesWhereThatVersionIs() = runTest {
        files.contents[FILE] = "$LINE\n".encodeToByteArray()
        val raced = object : RemoteFiles by files {
            override suspend fun replace(path: String, bytes: ByteArray, expectedSha256: String?) =
                Outcome.Success(Saved(otherVersion = "$path.familiar-1"))
        }
        assertEquals(KeyRemoval.Conflict("$FILE.familiar-1"), removal(raced).remove(1))
    }

    @Test
    fun aComputerThatCannotBeReadOrWrittenIsAFailure() = runTest {
        assertEquals(KeyRemoval.Failed, removal().remove(1), "no file")
        assertEquals(KeyRemoval.Failed, removal().remove(2), "no connection")
        files.contents[FILE] = "$LINE\n".encodeToByteArray()
        val changed = object : RemoteFiles by files {
            override suspend fun replace(
                path: String,
                bytes: ByteArray,
                expectedSha256: String?,
            ): Outcome<Saved, FileError> = Outcome.Failure(FileError.Changed)
        }
        assertEquals(KeyRemoval.Failed, removal(changed).remove(1))
        val noKey = PhoneKeys { Outcome.Failure(PhoneKeyError.KeyStoreFailed("locked")) }
        assertEquals(KeyRemoval.Failed, removal(phone = noKey).remove(1))
    }
}
