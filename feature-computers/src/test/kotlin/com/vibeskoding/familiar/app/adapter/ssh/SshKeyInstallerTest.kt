package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.KeyInstallError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.apache.sshd.server.SshServer
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.security.KeyPair
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val PASSWORD = "canary-Pässword ' \" $"
private const val LINE = "restrict,pty ecdsa-sha2-nistp256 AQID+/= familiar@Pixel 2026-12-24"

/** US-005 and TE-19: the password goes to the pinned computer only, is used once, and the line is added once. */
class SshKeyInstallerTest {
    @TempDir
    lateinit var home: Path

    private val phone = ecKey()
    private val hostKey = ecKey()

    private val keys get() = home.resolve(".ssh/authorized_keys")

    private fun installer(io: CoroutineDispatcher = Dispatchers.IO) =
        SshKeyInstaller(SshjConnector({ Outcome.Success(phone) }, io))

    private fun withPassword(server: SshServer) =
        server.setPasswordAuthenticator { user, password, _ -> user == TEST_USER && password == PASSWORD }

    private fun computer(configure: (SshServer) -> Unit = ::withPassword, work: suspend (TestComputer) -> Unit) =
        TestComputer(home, listOf(hostKey), phone, configure).use { runBlocking { work(it) } }

    private suspend fun install(
        computer: TestComputer,
        password: CharArray = PASSWORD.toCharArray(),
        line: String = LINE,
        pinned: KeyPair = hostKey,
    ): KeyInstallError? {
        val error = installer().install(computer.address, pinned.asHostKey(), password, line)
        assertTrue(password.all { it == Char.MIN_VALUE }, "the password is overwritten")
        return error.errorOrNull()
    }

    private fun lines(): List<String> = Files.readAllLines(keys).filter { it.isNotEmpty() }

    @Test
    fun theLineIsAddedOnceWithPermissionsSshdAccepts() = computer { computer ->
        assertEquals(null, install(computer))
        assertEquals(null, install(computer, line = LINE.replace("2026-12-24", "2027-01-01")))
        assertEquals(listOf(LINE), lines())
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(keys)))
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(keys.parent)))
        computer.assertNothingRuns()
    }

    @Test
    fun otherLinesStayAsTheyAreAndAnotherLimitIsAnotherLine() = computer { computer ->
        Files.createDirectories(keys.parent)
        val others = "ssh-ed25519 AAAA other\n# restrict,pty ecdsa-sha2-nistp256 AQID+/= commented"
        Files.writeString(keys, others)
        assertEquals(null, install(computer))
        val limited = LINE.replace("restrict,pty", """restrict,pty,from="100.64.0.0/10"""")
        assertEquals(null, install(computer, line = limited))
        // Each line is added on a line of its own, with an empty one before it where the file ended already.
        assertEquals(listOf(others, LINE, "", limited, "").joinToString("\n"), Files.readString(keys))
    }

    @Test
    fun aWrongPasswordAddsNothing() = computer { computer ->
        assertEquals(KeyInstallError.WrongPassword, install(computer, "guess".toCharArray()))
        assertTrue(Files.notExists(keys))
    }

    @Test
    fun aComputerWithoutPasswordsSaysSo() = computer(configure = {}) { computer ->
        assertEquals(KeyInstallError.PasswordOff, install(computer))
        assertTrue(Files.notExists(keys))
    }

    @Test
    fun anotherIdentityGetsNoPassword() = computer { computer ->
        val error = install(computer, pinned = ecKey())
        assertIs<ConnectError.IdentityChanged>(assertIs<KeyInstallError.NotReached>(error).cause)
        assertEquals(0, computer.signInAttempts.get())
    }

    @Test
    fun aFolderThatCannotBeWrittenIsSaid() = computer { computer ->
        Files.writeString(home.resolve(".ssh"), "a file where the folder should be")
        assertEquals(KeyInstallError.NotWritten, install(computer))
    }
}
