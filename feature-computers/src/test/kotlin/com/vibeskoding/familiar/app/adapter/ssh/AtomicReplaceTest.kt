package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.files.Saved
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.sftp.SFTPEngine
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

private const val RUNS = 20

/** The moment between the last check and the switch (US-085.4). */
class AtomicReplaceTest {
    @TempDir
    lateinit var home: Path

    private val file: Path get() = home.resolve("plan.md")

    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray())
        .joinToString("") { "%02x".format(it) }

    private fun names(): Set<String> = Files.list(home).use { all -> all.map { "${it.fileName}" }.toList() }.toSet()

    private fun withSftp(
        sftpOptions: String = "",
        io: CoroutineDispatcher = Dispatchers.IO,
        work: (SFTPEngine) -> Unit,
    ) {
        val phone = ecKey()
        val hostKey = ecKey()
        TestComputer(home, listOf(hostKey), phone, sftpOptions = sftpOptions).use { computer ->
            var client: SSHClient? = null
            val connector = SshjConnector(
                identity = { Outcome.Success(phone) },
                io = io,
                linkOf = { opened, dispatcher -> SshjLink(opened, dispatcher).also { client = opened } },
            )
            runBlocking {
                val link = assertNotNull(connector.connect(computer.address, hostKey.asHostKey()).getOrNull())
                try {
                    SFTPEngine(client).init().use(work)
                } finally {
                    link.close()
                }
            }
        }
    }

    private fun SFTPEngine.save(now: Long, inWindow: () -> Unit = {}) =
        AtomicReplace(this, { now }, inWindow).replace("$file", "mine".encodeToByteArray(), sha256("base"))

    @Test
    fun aWriteInsideTheWindowIsKeptBesideTheSavedFile() = withSftp { sftp ->
        repeat(RUNS) { run ->
            Files.writeString(file, "base")
            val saved = sftp.save(now = run.toLong()) { Files.writeString(file, "theirs $run") }
            assertEquals(Outcome.Success(Saved("$file.familiar-$run")), saved)
            assertEquals("mine", Files.readString(file))
            assertEquals("theirs $run", Files.readString(home.resolve("plan.md.familiar-$run")))
        }
        assertEquals(RUNS + 1, names().size)
    }

    @Test
    fun anUndisturbedSaveLeavesNothingBehind() = withSftp { sftp ->
        Files.writeString(file, "base")
        assertEquals(Outcome.Success(Saved()), sftp.save(now = 1))
        assertEquals("mine", Files.readString(file))
        assertEquals(setOf("plan.md"), names())
    }

    @Test
    fun aSaveThatFailsBeforeTheSwitchLeavesTheFileAlone() = withSftp { sftp ->
        Files.writeString(file, "base")
        assertFailsWith<IOException> { sftp.save(now = 1) { throw IOException("cut") } }
        assertEquals("base", Files.readString(file))
        assertEquals(setOf("plan.md"), names())
    }

    @Test
    fun withoutHardLinksACopyIsTheBackup() = withSftp(sftpOptions = "-P hardlink") { sftp ->
        assertEquals(false, sftp.supportsServerExtension("hardlink", "openssh.com"))
        Files.writeString(file, "base")
        val saved = sftp.save(now = 1) { assertEquals("base", Files.readString(home.resolve("plan.md.familiar-1"))) }
        assertEquals(Outcome.Success(Saved()), saved)
        assertEquals("mine", Files.readString(file))
        assertEquals(setOf("plan.md"), names())
    }
}
