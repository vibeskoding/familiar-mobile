package com.vibeskoding.familiar.app.adapter.ssh

import com.hierynomus.sshj.sftp.RemoteResourceSelector
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.connection.ChannelBudget
import com.vibeskoding.familiar.host.connection.ChannelLease
import com.vibeskoding.familiar.host.connection.ChannelUse
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.OpenedFile
import com.vibeskoding.familiar.host.files.RemoteEntry
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.Saved
import com.vibeskoding.familiar.host.transport.HostTimings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.connection.channel.direct.SessionFactory
import net.schmizz.sshj.sftp.FileAttributes
import net.schmizz.sshj.sftp.FileMode
import net.schmizz.sshj.sftp.RemoteFile
import net.schmizz.sshj.sftp.SFTPEngine
import java.io.IOException

private const val PAGE_SIZE = 200
private const val OWNER_ONLY_FOLDER = 448 // rwx------

/**
 * The computer's files over one SFTP channel that opens at the first request and ends with the connection. Requests run
 * in parallel on it; each has its own time limit, so none of them waits for ever.
 */
internal class SshjFiles(
    private val client: SSHClient,
    private val budget: ChannelBudget,
    private val io: CoroutineDispatcher,
) : RemoteFiles {
    private val opening = Mutex()
    private var engine: SFTPEngine? = null
    private var lease: ChannelLease? = null

    override suspend fun stat(path: String): Outcome<RemoteEntry, FileError> = ask(path) { sftp ->
        Outcome.Success(entryOf(path, nameOf(path), sftp.stat(path)))
    }

    /** The server resolves a path whose last part is missing too, so the result has to exist as well. */
    override suspend fun resolve(path: String): Outcome<String, FileError> = ask(path) { sftp ->
        val real = sftp.canonicalize(path)
        if (sftp.statOrNull(real) == null) Outcome.Failure(FileError.NotFound) else Outcome.Success(real)
    }

    /** O(n) time for n entries and O(page) space: the computer sends the next page only when this one was taken. */
    override fun list(path: String): Flow<Outcome<List<RemoteEntry>, FileError>> = channelFlow {
        val finished = ask(path) { sftp ->
            val page = mutableListOf<RemoteEntry>()
            sftp.openDir(path).use { folder ->
                folder.scan(
                    RemoteResourceSelector { found ->
                        page += entryOf(found.path, found.name, found.attributes)
                        val taken = page.size < PAGE_SIZE || trySendBlocking(Outcome.Success(page.toList())).isSuccess
                        if (page.size >= PAGE_SIZE) page.clear()
                        if (taken) RemoteResourceSelector.Result.CONTINUE else RemoteResourceSelector.Result.BREAK
                    },
                )
            }
            Outcome.Success(page.toList())
        }
        send(finished)
    }.buffer(Channel.RENDEZVOUS)

    override suspend fun read(path: String, offset: Long, length: Int): Outcome<ByteArray, FileError> =
        ask(path) { sftp -> sftp.open(path).use { Outcome.Success(it.readRange(offset, length)) } }

    /** The handle is closed also when the caller is cancelled between the opening and the first read. */
    override suspend fun <T> withFile(
        path: String,
        use: suspend (OpenedFile) -> Outcome<T, FileError>,
    ): Outcome<T, FileError> {
        var held: RemoteFile? = null
        try {
            val opened = ask(path) { sftp ->
                sftp.openPlain(path) { held = it }.map { (file, real) -> Opened(file, real) }
            }
            return opened.flatMap { use(it) }
        } finally {
            held?.let { file -> withContext(NonCancellable + io) { file.closeQuietly() } }
        }
    }

    override suspend fun delete(path: String): Outcome<Unit, FileError> = ask(path) { sftp ->
        sftp.remove(path)
        Outcome.Success(Unit)
    }

    override suspend fun replace(path: String, bytes: ByteArray, expectedSha256: String?): Outcome<Saved, FileError> =
        ask(path) { sftp -> AtomicReplace(sftp).replace(path, bytes, expectedSha256) }

    override suspend fun createFolder(path: String): Outcome<Unit, FileError> = ask(path) { sftp ->
        val missing = generateSequence(path.trimEnd('/')) { it.substringBeforeLast('/', "") }
            .takeWhile { it.isNotEmpty() && sftp.statOrNull(it)?.type != FileMode.Type.DIRECTORY }
            .toList()
        val ownerOnly = FileAttributes.Builder().withPermissions(OWNER_ONLY_FOLDER).build()
        missing.asReversed().forEach { sftp.makeDir(it, ownerOnly) }
        Outcome.Success(Unit)
    }

    /** Runs [work] on the SFTP channel. A path with NUL would name another file on the computer, so it names none. */
    private suspend fun <T> ask(path: String, work: (SFTPEngine) -> Outcome<T, FileError>): Outcome<T, FileError> {
        if ('\u0000' in path) return Outcome.Failure(FileError.NotFound)
        return withContext(io) {
            try {
                work(openEngine())
            } catch (failure: IOException) {
                Outcome.Failure(SftpFailures.of(failure, client.isConnected))
            }
        }
    }

    private suspend fun openEngine(): SFTPEngine = opening.withLock {
        val open = engine
        if (open != null && open.subsystem.isOpen) return open
        val place = lease ?: budget.acquire(ChannelUse.Files).also { lease = it }
        try {
            startEngine().also { engine = it }
        } catch (failure: IOException) {
            budget.release(place)
            lease = null
            throw failure
        }
    }

    private fun startEngine(): SFTPEngine {
        val channels = object : SessionFactory by client {
            override fun startSession(): Session = client.newSession()
        }
        val started = SFTPEngine(channels)
        started.timeoutMs = HostTimings.answer.inWholeMilliseconds.toInt()
        try {
            return started.init()
        } catch (failure: IOException) {
            started.close()
            throw failure
        }
    }

    private inner class Opened(private val handle: RemoteFile, override val realPath: String) : OpenedFile {
        override suspend fun stat(): Outcome<RemoteEntry, FileError> =
            ask(realPath) { Outcome.Success(entryOf(realPath, nameOf(realPath), handle.fetchAttributes())) }

        override suspend fun read(offset: Long, length: Int): Outcome<ByteArray, FileError> =
            ask(realPath) { Outcome.Success(handle.readRange(offset, length)) }
    }
}
