package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteEntry
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.files.RemoteKind
import com.vibeskoding.familiar.host.files.Saved
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

internal const val TRANSCRIPT: String = "/w/t.jsonl"

/** The one file [TRANSCRIPT] on a computer: it counts the bytes that were read and can only be read. */
internal class TranscriptFile(var content: ByteArray) : RemoteFiles {
    constructor(content: String) : this(content.encodeToByteArray())

    var bytesRead: Long = 0L
    var refusal: FileError? = null

    override suspend fun stat(path: String): Outcome<RemoteEntry, FileError> = refusal?.let { Outcome.Failure(it) }
        ?: Outcome.Success(RemoteEntry(path, "t.jsonl", RemoteKind.File, content.size.toLong(), 0L))

    override suspend fun resolve(path: String): Outcome<String, FileError> = Outcome.Success(path)

    override suspend fun read(path: String, offset: Long, length: Int): Outcome<ByteArray, FileError> {
        refusal?.let { return Outcome.Failure(it) }
        val from = offset.toInt().coerceAtMost(content.size)
        val part = content.copyOfRange(from, (from + length).coerceAtMost(content.size))
        bytesRead += part.size
        return Outcome.Success(part)
    }

    override fun list(path: String): Flow<Outcome<List<RemoteEntry>, FileError>> = emptyFlow()

    override suspend fun replace(path: String, bytes: ByteArray, expectedSha256: String?): Outcome<Saved, FileError> =
        Outcome.Failure(FileError.NotAllowed)

    override suspend fun createFolder(path: String): Outcome<Unit, FileError> = Outcome.Failure(FileError.NotAllowed)
}
