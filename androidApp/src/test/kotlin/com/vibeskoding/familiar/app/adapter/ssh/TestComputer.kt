package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.host.transport.HostKey
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import org.apache.sshd.common.keyprovider.KeyPairProvider
import org.apache.sshd.server.SshServer
import org.apache.sshd.server.channel.ChannelSession
import org.apache.sshd.server.command.AbstractCommandSupport
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

internal const val TEST_USER = "tester"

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
    private val allowed: KeyPair,
    configure: (SshServer) -> Unit = {},
) : AutoCloseable {
    /** How often a client tried to sign in. */
    val signInAttempts = AtomicInteger()

    private val server: SshServer = SshServer.setUpDefaultServer().apply {
        host = "127.0.0.1"
        keyPairProvider = KeyPairProvider.wrap(hostKeys)
        setPublickeyAuthenticator { username, key, _ ->
            signInAttempts.incrementAndGet()
            username == TEST_USER && key == allowed.public
        }
        setCommandFactory { _, command -> ShellCommand(command, home) }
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

    override fun close() = server.stop(true)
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
private class ShellCommand(command: String, private val home: Path) : AbstractCommandSupport(command, null) {
    @Volatile
    private var process: Process? = null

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
        quietly { process?.outputStream?.close() }
        super.destroy(channel)
    }
}
