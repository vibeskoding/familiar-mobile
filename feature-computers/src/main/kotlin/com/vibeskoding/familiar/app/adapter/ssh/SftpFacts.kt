package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteEntry
import com.vibeskoding.familiar.host.files.RemoteKind
import net.schmizz.sshj.sftp.FileAttributes
import net.schmizz.sshj.sftp.FileMode
import net.schmizz.sshj.sftp.RemoteFile
import net.schmizz.sshj.sftp.SFTPEngine

private const val MILLIS_PER_SECOND = 1000L

/** The last part of [path]. */
internal fun nameOf(path: String): String = path.trimEnd('/').substringAfterLast('/')

internal fun entryOf(path: String, name: String, facts: FileAttributes) = RemoteEntry(
    path = path,
    name = name,
    kind = kindOf(facts.type),
    size = facts.size,
    modifiedAtMillis = facts.mtime * MILLIS_PER_SECOND,
)

private fun kindOf(type: FileMode.Type): RemoteKind = when (type) {
    FileMode.Type.REGULAR -> RemoteKind.File

    FileMode.Type.DIRECTORY -> RemoteKind.Folder

    FileMode.Type.SYMLINK -> RemoteKind.Link

    FileMode.Type.BLOCK_SPECIAL, FileMode.Type.CHAR_SPECIAL, FileMode.Type.FIFO_SPECIAL,
    FileMode.Type.SOCKET_SPECIAL, FileMode.Type.UNKNOWN,
    -> RemoteKind.Other
}

/**
 * Opens the plain file [path] and gives it with its real path. [hold] gets the handle first, so that it can be closed
 * whatever comes of the checks. A pipe or a device is not opened: that could block the whole channel.
 */
internal fun SFTPEngine.openPlain(
    path: String,
    hold: (RemoteFile) -> Unit,
): Outcome<Pair<RemoteFile, String>, FileError> {
    if (stat(path).type != FileMode.Type.REGULAR) return Outcome.Failure(FileError.NotAllowed)
    val file = open(path).also(hold)
    val real = canonicalize(path)
    return if (isAt(file, real)) Outcome.Success(file to real) else Outcome.Failure(FileError.Changed)
}

/**
 * Whether [real] itself, not a link there, is the open [file], as far as SFTP can tell. A file that grows meanwhile has
 * one of the two sizes around the question.
 */
internal fun SFTPEngine.isAt(file: RemoteFile, real: String): Boolean {
    val before = marksOf(file.fetchAttributes())
    val named = marksOf(lstat(real))
    return named == before || named == marksOf(file.fetchAttributes())
}

private fun marksOf(facts: FileAttributes): List<Any> =
    listOf(facts.type, facts.mode.mask, facts.size, facts.mtime, facts.uid, facts.gid)
