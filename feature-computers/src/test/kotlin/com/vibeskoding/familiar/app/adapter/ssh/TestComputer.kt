package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.connection.OwnedLink
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import org.apache.sshd.common.keyprovider.KeyPairProvider
import org.apache.sshd.server.Environment
import org.apache.sshd.server.Signal
import org.apache.sshd.server.SshServer
import org.apache.sshd.server.channel.ChannelSession
import org.apache.sshd.server.command.AbstractCommandSupport
import org.apache.sshd.server.command.Command
import org.apache.sshd.server.subsystem.SubsystemFactory
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal const val TEST_USER = "tester"
private const val WAIT_SECONDS = 20L
private const val LOOK_AGAIN_MILLIS = 100L

internal fun ecKey(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()

internal fun rsaKey(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

internal fun KeyPair.asHostKey(): HostKey =
    HostKey(KeyType.fromKey(public).toString(), Buffer.PlainBuffer().putPublicKey(public).compactData)

/**
 * A computer of the tests: an SSH server in this process on 127.0.0.1 whose commands run with the real `/bin/sh`. The
 * commands see only [home] and a bare `PATH`, never the environment or the home folder of whoever runs the tests.
 */
internal class TestComputer(
    val home: Path,
    hostKeys: List<KeyPair>,
    allowed: KeyPair,
    configure: (SshServer) -> Unit = {},
    sftpOptions: String = "",
) : AutoCloseable {
    /** How often a client tried to sign in. */
    val signInAttempts = AtomicInteger()

    /** Every size a terminal of this computer was given, as `80x24`. */
    private val windows = LinkedBlockingQueue<String>()
    private val seenWindows = mutableListOf<String>()

    private val server: SshServer = SshServer.setUpDefaultServer().apply {
        host = "127.0.0.1"
        keyPairProvider = KeyPairProvider.wrap(hostKeys)
        setPublickeyAuthenticator { username, key, _ ->
            signInAttempts.incrementAndGet()
            username == TEST_USER && key == allowed.public
        }
        setCommandFactory { _, command -> ShellCommand(command, home, windows::add) }
        subsystemFactories = listOf(SftpOfThisMachine(home, sftpOptions))
        configure(this)
        start()
    }

    val address: SshAddress get() = SshAddress("127.0.0.1", server.port, TEST_USER)

    /** Puts an executable [script] called [name] into [folder] of the home folder. */
    fun install(folder: String, script: String, name: String = "claude") {
        val target = Files.createDirectories(home.resolve(folder)).resolve(name)
        Files.writeString(target, "#!/bin/sh\n$script\n")
        Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rwx------"))
    }

    /** The [count]th terminal size, waiting for it. */
    fun awaitWindow(count: Int): String {
        while (seenWindows.size < count) {
            seenWindows += checkNotNull(windows.poll(WAIT_SECONDS, TimeUnit.SECONDS)) { "no terminal size arrived" }
        }
        return seenWindows[count - 1]
    }

    /**
     * Waits until no process this computer started is left. Every one carries [home] in its environment, so a watcher
     * in a session or a group of its own is found too, not only the children of a script.
     */
    fun assertNothingRuns() {
        val latest = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS)
        var left = processesOf(home)
        while (left.isNotEmpty() && System.nanoTime() < latest) {
            left.first().onExit().completeOnTimeout(null, LOOK_AGAIN_MILLIS, TimeUnit.MILLISECONDS).join()
            left = processesOf(home)
        }
        val commands = left.map { "${it.pid()} ${it.info().commandLine().orElse("?")}" }
        left.forEach(ProcessHandle::destroyForcibly)
        assertEquals(emptyList(), commands, "still running on the computer")
    }

    /** Ends every connection as a lost network does; nothing a test started may outlive it. */
    override fun close() {
        server.stop(true)
        assertNothingRuns()
    }
}

/** Every living process whose `HOME` is [home]. Reads `/proc`, so these tests need Linux. O(processes). */
private fun processesOf(home: Path): List<ProcessHandle> {
    check(Files.isReadable(Path.of("/proc/self/environ"))) { "these tests look for leftovers in /proc" }
    return ProcessHandle.allProcesses().filter { it.isAlive && "HOME=$home" in environmentOf(it) }.toList()
}

/** Empty for a process of another user and for one that has just ended. */
@Suppress("SwallowedException") // reason: neither can be a process of a test that still runs
private fun environmentOf(process: ProcessHandle): List<String> = try {
    Files.readAllBytes(Path.of("/proc/${process.pid()}/environ")).decodeToString().split('\u0000')
} catch (_: IOException) {
    emptyList()
}

/** Runs [work] with a computer whose home folder is [home] and one link to it; closes both. */
internal fun onLink(
    home: Path,
    io: CoroutineDispatcher = Dispatchers.IO,
    work: suspend (TestComputer, OwnedLink) -> Unit,
) {
    val phone = ecKey()
    val hostKey = ecKey()
    TestComputer(home, listOf(hostKey), phone).use { computer ->
        runBlocking {
            val connector = SshjConnector({ Outcome.Success(phone) }, io)
            val opened = connector.connect(computer.address, hostKey.asHostKey())
            val link = assertIs<Outcome.Success<OwnedLink>>(opened).value
            try {
                work(computer, link)
            } finally {
                link.close()
            }
        }
    }
}

/** The SFTP server of OpenSSH, the one real computers run, so its extensions and error codes are the real ones. */
private class SftpOfThisMachine(private val home: Path, private val options: String) : SubsystemFactory {
    override fun getName() = "sftp"

    override fun createSubsystem(channel: ChannelSession?): Command {
        val places = listOf("/usr/lib/openssh", "/usr/libexec/openssh", "/usr/lib/ssh", "/usr/libexec")
        val server = places.map { "$it/sftp-server" }.firstOrNull { Files.isExecutable(Path.of(it)) }
        checkNotNull(server) { "these tests need the sftp-server of OpenSSH" }
        return ShellCommand("$server $options", home) { }
    }
}

/** A pipe breaks when either side goes away; that is part of what these tests do. */
private fun quietly(work: () -> Unit) {
    try {
        work()
    } catch (broken: IOException) {
        System.err.println("pipe closed: ${broken.message}")
    }
}

/** Runs one command as sshd does: with a shell, and with nothing but closed pipes when the client goes away. */
private class ShellCommand(command: String, private val home: Path, private val onWindow: (String) -> Unit) :
    AbstractCommandSupport(command, null) {
    @Volatile
    private var process: Process? = null

    override fun start(channel: ChannelSession?, env: Environment) {
        fun report() = env.env["COLUMNS"]?.let { onWindow("${it}x${env.env["LINES"]}") }
        report()
        env.addSignalListener({ _, _ -> report() }, Signal.WINCH)
        super.start(channel, env)
    }

    override fun run() {
        val started = ProcessBuilder("/bin/sh", "-c", command).directory(home.toFile()).apply {
            environment().clear()
            environment() += mapOf("HOME" to "$home", "SHELL" to "/bin/sh", "PATH" to "/usr/bin:/bin")
        }.start()
        process = started
        thread(isDaemon = true) { quietly { feed(started) } }
        val errors = thread(isDaemon = true) { quietly { drain(started.errorStream, errorStream) } }
        quietly { drain(started.inputStream, outputStream) }
        errors.join()
        onExit(started.waitFor())
    }

    private fun feed(started: Process) = started.outputStream.use { drain(inputStream, it) }

    private fun drain(from: InputStream, to: OutputStream) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var count = from.read(buffer)
        while (count >= 0) {
            to.write(buffer, 0, count)
            to.flush()
            count = from.read(buffer)
        }
    }

    override fun destroy(channel: ChannelSession?) {
        process?.run { listOf(outputStream, inputStream, errorStream) }?.forEach { quietly(it::close) }
        super.destroy(channel)
    }
}
