package com.vibeskoding.familiar.host.fake

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.OpenedFile
import com.vibeskoding.familiar.host.files.RemoteEntry
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.RemoteKind
import com.vibeskoding.familiar.host.files.Saved
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** A flat map of absolute paths to contents. It does not check digests: the conflict rules are tested on the host. */
public class FakeRemoteFiles(public val contents: MutableMap<String, ByteArray> = mutableMapOf()) : RemoteFiles {
    private fun entry(path: String, size: Int) =
        RemoteEntry(path, path.substringAfterLast('/'), RemoteKind.File, size.toLong(), modifiedAtMillis = 0L)

    private fun find(path: String): Outcome<ByteArray, FileError> =
        contents[path]?.let { Outcome.Success(it) } ?: Outcome.Failure(FileError.NotFound)

    override suspend fun stat(path: String): Outcome<RemoteEntry, FileError> = find(path).map { entry(path, it.size) }

    override suspend fun resolve(path: String): Outcome<String, FileError> = find(path).map { path }

    override fun list(path: String): Flow<Outcome<List<RemoteEntry>, FileError>> {
        val children = contents.filterKeys { it.substringBeforeLast('/') == path }
        return flowOf(Outcome.Success(children.map { entry(it.key, it.value.size) }))
    }

    override suspend fun read(path: String, offset: Long, length: Int): Outcome<ByteArray, FileError> =
        find(path).map { bytes ->
            val from = offset.coerceIn(0L, bytes.size.toLong()).toInt()
            bytes.copyOfRange(from, (from.toLong() + length).coerceAtMost(bytes.size.toLong()).toInt())
        }

    override suspend fun <T> withFile(
        path: String,
        use: suspend (OpenedFile) -> Outcome<T, FileError>,
    ): Outcome<T, FileError> = find(path).flatMap { bytes ->
        use(Opened(path, FakeRemoteFiles(mutableMapOf(path to bytes))))
    }

    override suspend fun delete(path: String): Outcome<Unit, FileError> =
        find(path).map { contents.remove(path) }.map { }

    override suspend fun replace(path: String, bytes: ByteArray, expectedSha256: String?): Outcome<Saved, FileError> {
        contents[path] = bytes
        return Outcome.Success(Saved())
    }

    override suspend fun createFolder(path: String): Outcome<Unit, FileError> = Outcome.Success(Unit)

    /** Keeps the content of the moment it was opened, as a file that is replaced later does. */
    private class Opened(override val realPath: String, private val held: FakeRemoteFiles) : OpenedFile {
        override suspend fun stat(): Outcome<RemoteEntry, FileError> = held.stat(realPath)

        override suspend fun read(offset: Long, length: Int): Outcome<ByteArray, FileError> =
            held.read(realPath, offset, length)
    }
}
