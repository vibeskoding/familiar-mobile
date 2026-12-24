package com.vibeskoding.familiar.app.files

import com.vibeskoding.familiar.app.adapter.files.sha256Of
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.time.Duration

private const val PAGE = 2

/** The files of a folder on this machine through the port of a computer: real links, real scripts, no network. */
class LocalFiles : RemoteFiles {
    /** Every path whose content was read, in order. */
    val reads = mutableListOf<String>()

    /** Runs before each read, as somebody on the computer might. */
    var beforeRead: () -> Unit = {}

    /** False when the connection is gone: every call fails. */
    var online = true

    private fun <T> attempt(action: () -> T): Outcome<T, FileError> = try {
        if (online) Outcome.Success(action()) else Outcome.Failure(FileError.Host(HostError.NotConnected))
    } catch (_: NoSuchFileException) {
        Outcome.Failure(FileError.NotFound)
    } catch (_: FileNotFoundException) {
        Outcome.Failure(FileError.NotFound)
    } catch (_: AccessDeniedException) {
        Outcome.Failure(FileError.NotAllowed)
    } catch (e: IOException) {
        Outcome.Failure(FileError.Host(HostError.Failed(e.javaClass.simpleName)))
    }

    private fun entryOf(path: Path, vararg options: LinkOption): RemoteEntry {
        val kind = when {
            Files.isSymbolicLink(path) && options.isNotEmpty() -> RemoteKind.Link
            Files.isDirectory(path) -> RemoteKind.Folder
            Files.isRegularFile(path) -> RemoteKind.File
            else -> RemoteKind.Other
        }
        val modified = Files.getLastModifiedTime(path, *options).toMillis()
        return RemoteEntry(path.toString(), path.fileName.toString(), kind, Files.size(path), modified)
    }

    override suspend fun resolve(path: String) = attempt { Path.of(path).toRealPath().toString() }

    override suspend fun stat(path: String) = attempt { entryOf(Path.of(path)) }

    override fun list(path: String): Flow<Outcome<List<RemoteEntry>, FileError>> = flow {
        when (val all = attempt { Files.list(Path.of(path)).use { it.toList() } }) {
            is Outcome.Success -> all.value.chunked(PAGE).forEach { page ->
                emit(attempt { page.map { entryOf(it, LinkOption.NOFOLLOW_LINKS) } })
            }

            is Outcome.Failure -> emit(all)
        }
    }

    override suspend fun read(path: String, offset: Long, length: Int): Outcome<ByteArray, FileError> {
        beforeRead()
        reads += path
        return attempt {
            RandomAccessFile(path, "r").use { file ->
                file.seek(offset)
                val buffer = ByteArray(length)
                buffer.copyOf(maxOf(0, file.read(buffer)))
            }
        }
    }

    override suspend fun replace(path: String, bytes: ByteArray, expectedSha256: String?): Outcome<Saved, FileError> =
        attempt {
            val file = Path.of(path)
            val current = if (Files.isRegularFile(file)) sha256Of(Files.readAllBytes(file)) else null
            if (current == expectedSha256) Files.write(file, bytes) else null
        }.flatMap { if (it == null) Outcome.Failure(FileError.Changed) else Outcome.Success(Saved()) }

    override suspend fun createFolder(path: String) = attempt {
        Files.createDirectories(Path.of(path))
        Unit
    }
}

/** A connection to this machine. Scripts run with [environment] only, so nothing of the developer's setup leaks in. */
class LocalHost(private val environment: Map<String, String>) : HostLink {
    override val files = LocalFiles()
    var online by files::online

    override suspend fun run(script: String, timeout: Duration): Outcome<ScriptOutput, HostError> {
        if (!online) return Outcome.Failure(HostError.NotConnected)
        val output = Files.createTempFile("script", ".out")
        val builder = ProcessBuilder("/bin/sh", "-c", script).redirectOutput(output.toFile())
        builder.environment().apply {
            clear()
            put("PATH", System.getenv("PATH").orEmpty())
            putAll(environment)
        }
        val process = builder.redirectError(File("/dev/null")).start()
        return try {
            if (process.waitFor(timeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)) {
                Outcome.Success(ScriptOutput(process.exitValue(), Files.readString(output), stderr = ""))
            } else {
                Outcome.Failure(HostError.TimedOut)
            }
        } finally {
            process.destroyForcibly()
            Files.delete(output)
        }
    }

    override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> = emptyFlow()

    override suspend fun openTerminal(command: String, size: TerminalSize): Outcome<TerminalChannel, HostError> =
        Outcome.Failure(HostError.NotConnected)

    override suspend fun close() = Unit
}
