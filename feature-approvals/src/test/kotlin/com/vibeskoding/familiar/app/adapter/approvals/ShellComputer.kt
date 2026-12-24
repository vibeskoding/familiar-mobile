package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.signing.hex
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteEntry
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.RemoteKind
import com.vibeskoding.familiar.host.files.Saved
import com.vibeskoding.familiar.host.terminal.TerminalChannel
import com.vibeskoding.familiar.host.terminal.TerminalSize
import com.vibeskoding.familiar.host.transport.ScriptOutput
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import kotlin.io.path.absolute
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.fileSize
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.time.Duration

/**
 * A computer in a scratch folder below `build/`: the scripts of the app run in the real `/bin/sh` with a home of their
 * own and an otherwise empty environment, so no file outside the scratch folder is read or written.
 */
internal class ShellComputer(settings: String?, private val io: CoroutineDispatcher = Dispatchers.IO) : HostLink {
    val root: Path =
        Files.createTempDirectory(Path.of("build").absolute().createDirectories(), "computer-").toRealPath()
    val userHome: Path = folder("home")
    val config: Path = folder("home/.claude")
    val settingsFile: Path = config.resolve("settings.json")
    private val runtime = folder("run")
    private val processes = ConcurrentLinkedQueue<Process>()

    /** Added to the environment of the scripts. */
    val environment = mutableMapOf<String, String>()

    /** When set, what every script claims to have printed, without running it: a computer that lies. */
    var scripted: String? = null

    /** Runs before the next write of a file, to change something in between. */
    var beforeReplace: (String) -> Unit = {}

    init {
        settings?.let { settingsFile.writeBytes(it.encodeToByteArray()) }
    }

    fun folder(path: String): Path = root.resolve(path).also {
        Files.createDirectories(it)
        Files.setPosixFilePermissions(it, PosixFilePermissions.fromString("rwx------"))
    }

    private fun shell(vararg command: String): Process {
        val builder = ProcessBuilder(*command)
        builder.environment().clear()
        builder.environment().putAll(
            mapOf(
                "HOME" to "$userHome",
                "PATH" to "/usr/bin:/bin",
                "SHELL" to "/bin/sh",
                "XDG_RUNTIME_DIR" to "$runtime",
            ),
        )
        builder.environment().putAll(environment)
        return builder.directory(root.toFile()).start().also(processes::add)
    }

    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
        scripted?.let { return Outcome.Success(ScriptOutput(0, it, "")) }
        val process = shell("/bin/sh", "-s")
        process.outputStream.use { it.write(script.encodeToByteArray()) }
        val output = process.inputStream.readAllBytes().decodeToString()
        val errors = process.errorStream.readAllBytes().decodeToString()
        check(process.waitFor(timeout.inWholeSeconds, TimeUnit.SECONDS)) { "the script did not end" }
        return Outcome.Success(ScriptOutput(process.exitValue(), output, errors))
    }

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = flow {
        val process = shell("/bin/sh", "-c", script)
        try {
            val reader = process.inputStream.bufferedReader()
            // A blocking read would not notice that the reader went away.
            while (process.isAlive || reader.ready()) {
                if (reader.ready()) emit(Outcome.Success(reader.readLine())) else delay(POLL_MS)
            }
        } finally {
            process.destroyForcibly().waitFor()
        }
    }.flowOn(io)

    /** Starts the hook the way the settings file says and gives it [stdin]. */
    fun ask(arguments: List<String>, stdin: String): Process {
        val process = shell(*arguments.toTypedArray())
        process.outputStream.use { it.write(stdin.encodeToByteArray()) }
        return process
    }

    override val files: RemoteFiles = object : RemoteFiles {
        override suspend fun resolve(path: String) = Outcome.Success(path)

        override suspend fun stat(path: String): Outcome<RemoteEntry, FileError> = present(path) {
            RemoteEntry(path, it.name, RemoteKind.File, it.fileSize(), modifiedAtMillis = 0L)
        }

        override fun list(path: String) = flowOf(Outcome.Failure(FileError.NotAllowed))

        override suspend fun read(path: String, offset: Long, length: Int): Outcome<ByteArray, FileError> =
            present(path) { it.readBytes().drop(offset.toInt()).take(length).toByteArray() }

        override suspend fun replace(
            path: String,
            bytes: ByteArray,
            expectedSha256: String?,
        ): Outcome<Saved, FileError> {
            beforeReplace(path)
            val file = Path.of(path)
            val present = if (file.isRegularFile()) JvmSha256.hex(file.readBytes()) else null
            if (present != expectedSha256) return Outcome.Failure(FileError.Changed)
            val next = file.resolveSibling("${file.name}.next")
            next.writeBytes(bytes)
            Files.move(next, file, StandardCopyOption.ATOMIC_MOVE)
            return Outcome.Success(Saved())
        }

        override suspend fun createFolder(path: String) = Outcome.Success(Unit)

        private fun <T> present(path: String, read: (Path) -> T): Outcome<T, FileError> =
            Path.of(path).takeIf { it.exists() }
                ?.let { Outcome.Success(read(it)) }
                ?: Outcome.Failure(FileError.NotFound)
    }

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        Outcome.Failure(HostError.NotConnected)

    /** Every regular file below the scratch folder with its content, for canaries and comparisons. */
    fun contents(): Map<String, String> = Files.walk(root).use { all ->
        val files = all.filter { Files.isRegularFile(it) }.toList()
        files.associate { file -> "${root.relativize(file)}" to file.readBytes().decodeToString() }
    }

    /** Processes that were started and still run a moment later: one that just printed its last line may be ending. */
    fun running(): Int = processes.count { !it.waitFor(ENDING_S, TimeUnit.SECONDS) }

    override suspend fun close() = Unit

    @OptIn(kotlin.io.path.ExperimentalPathApi::class)
    fun delete() {
        processes.forEach { it.destroyForcibly() }
        root.deleteRecursively()
    }

    private companion object {
        const val POLL_MS = 20L
        const val ENDING_S = 5L
    }
}
