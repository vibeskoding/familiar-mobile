package com.vibeskoding.familiar.host.files

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import kotlinx.coroutines.flow.Flow

/** What an entry of a folder is. */
public enum class RemoteKind { File, Folder, Link, Other }

/** One entry on the computer. [path] is absolute and [name] is its last part; both are untrusted text. */
public data class RemoteEntry(
    val path: String,
    val name: String,
    val kind: RemoteKind,
    val size: Long,
    val modifiedAtMillis: Long,
)

/** Why a file operation failed. */
public sealed interface FileError {
    public data object NotFound : FileError

    public data object NotAllowed : FileError

    /** The file changed on the computer since it was read; nothing was written. */
    public data object Changed : FileError

    public data object NoSpace : FileError

    public data class Host(val cause: HostError) : FileError
}

/**
 * A finished save. [otherVersion] is the path of the backup that holds what somebody else wrote while the save ran, or
 * null when nobody did (US-085.4); the backup of an undisturbed save is already removed.
 */
public data class Saved(val otherVersion: String? = null)

/** One file held open: every read is of the file that was opened, wherever its path leads later. */
public interface OpenedFile {
    /** The real path of the file, after every link and `..`. Check the access rules on it before the first read. */
    public val realPath: String

    /** Facts about the open file now; another size or time than before means that its content changed. */
    public suspend fun stat(): Outcome<RemoteEntry, FileError>

    /** Up to [length] bytes from [offset]; shorter at the end of the file. */
    public suspend fun read(offset: Long, length: Int): Outcome<ByteArray, FileError>
}

/** The computer's files. A whole file is never loaded by accident: every read names its range. */
public interface RemoteFiles {
    /** Facts about [path], following a link. */
    public suspend fun stat(path: String): Outcome<RemoteEntry, FileError>

    /**
     * The real absolute path of [path] on the computer, after every link and `..`; every access rule checks this one.
     */
    public suspend fun resolve(path: String): Outcome<String, FileError>

    /** The entries of the folder [path] in pages, in the order the computer gives them. */
    public fun list(path: String): Flow<Outcome<List<RemoteEntry>, FileError>>

    /** Up to [length] bytes of [path] from [offset]; shorter at the end of the file. */
    public suspend fun read(path: String, offset: Long, length: Int): Outcome<ByteArray, FileError>

    /**
     * Opens [path] once for [use], in the caller's context, and closes it after. [FileError.Changed] when the path led
     * elsewhere while it was opened, and [FileError.NotAllowed] for anything but a plain file.
     *
     * SFTP does not name the file behind a handle, so the kind, size, time, owner and mode of the open file are
     * compared with those at [OpenedFile.realPath]. Another file that agrees in all of them is not told apart.
     *
     * An implementation that cannot hold a file open refuses.
     */
    public suspend fun <T> withFile(
        path: String,
        use: suspend (OpenedFile) -> Outcome<T, FileError>,
    ): Outcome<T, FileError> = Outcome.Failure(FileError.NotAllowed)

    /** Removes the file [path]. A link goes itself, never the file it leads to; a folder stays and is a failure. */
    public suspend fun delete(path: String): Outcome<Unit, FileError> = Outcome.Failure(FileError.NotAllowed)

    /**
     * Replaces [path] through a temporary file and a rename, and keeps its mode. [expectedSha256] is the digest
     * (lower-case hex) of the content the person edited, or null for a file that must not exist yet; a mismatch is
     * [FileError.Changed]. A write that lands between the check and the rename survives as [Saved.otherVersion].
     */
    public suspend fun replace(path: String, bytes: ByteArray, expectedSha256: String?): Outcome<Saved, FileError>

    /** Creates [path] and its missing parents, readable by the owner only. */
    public suspend fun createFolder(path: String): Outcome<Unit, FileError>
}
