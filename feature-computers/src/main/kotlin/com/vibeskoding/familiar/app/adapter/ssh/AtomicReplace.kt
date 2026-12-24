package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.Saved
import net.schmizz.sshj.sftp.FileAttributes
import net.schmizz.sshj.sftp.FileMode
import net.schmizz.sshj.sftp.OpenMode
import net.schmizz.sshj.sftp.RenameFlags
import net.schmizz.sshj.sftp.Response.StatusCode
import net.schmizz.sshj.sftp.SFTPEngine
import net.schmizz.sshj.sftp.SFTPException
import java.util.EnumSet
import java.util.UUID

private const val OWNER_ONLY_FILE = 384 // rw-------

/**
 * Replaces one file so that a reader sees the old or the new content, never a part, and so that nobody's version is
 * lost (US-085.4; pattern: write aside, then rename). The new file keeps the permissions of the old one, and a link
 * keeps pointing to the file that is replaced. [now] names the backup; [beforeRename] lets a test write inside the
 * window.
 */
internal class AtomicReplace(
    private val sftp: SFTPEngine,
    private val now: () -> Long = System::currentTimeMillis,
    private val beforeRename: () -> Unit = {},
) {
    /** O(old + new content) time, O(chunk) space beyond [bytes]. */
    fun replace(path: String, bytes: ByteArray, expectedSha256: String?): Outcome<Saved, FileError> {
        val before = sftp.statOrNull(path)
        return when {
            before == null && expectedSha256 == null -> create(path, bytes)

            before?.type != FileMode.Type.REGULAR || sftp.sha256Of(path) != expectedSha256 ->
                Outcome.Failure(FileError.Changed)

            else -> overwrite(sftp.canonicalize(path), bytes, before.mode.permissionsMask, expectedSha256)
        }
    }

    /** The server is not allowed to overwrite, so a file that appeared meanwhile is kept. */
    private fun create(path: String, bytes: ByteArray): Outcome<Saved, FileError> =
        withAside(path, bytes, OWNER_ONLY_FILE) { aside ->
            try {
                sftp.rename(aside, path, EnumSet.noneOf(RenameFlags::class.java))
                Outcome.Success(Saved())
            } catch (failure: SFTPException) {
                if (sftp.statOrNull(path) == null) throw failure
                Outcome.Failure(FileError.Changed)
            }
        }

    private fun overwrite(
        target: String,
        bytes: ByteArray,
        permissions: Int,
        expectedSha256: String,
    ): Outcome<Saved, FileError> = withAside(target, bytes, permissions) { aside ->
        val backup = "$target.familiar-${now()}"
        sftp.keepAs(target, backup)
        var switched = false
        try {
            // Sending the content took time; a change until here is an ordinary conflict and nothing is written.
            if (sftp.sha256Of(target) == expectedSha256) {
                beforeRename()
                sftp.rename(aside, target, EnumSet.of(RenameFlags.OVERWRITE))
                switched = true
            }
        } finally {
            if (!switched) sftp.removeQuietly(backup)
        }
        if (switched) Outcome.Success(savedWith(backup, expectedSha256)) else Outcome.Failure(FileError.Changed)
    }

    /** The backup is the very file that was replaced, so what was written to it in the window shows in its digest. */
    private fun savedWith(backup: String, expectedSha256: String): Saved =
        if (sftp.sha256Of(backup) == expectedSha256) {
            sftp.removeQuietly(backup)
            Saved()
        } else {
            Saved(otherVersion = backup)
        }

    /** Runs [switch] with the new content in a file beside [target], which is gone afterwards in any case. */
    private fun withAside(
        target: String,
        bytes: ByteArray,
        permissions: Int,
        switch: (String) -> Outcome<Saved, FileError>,
    ): Outcome<Saved, FileError> {
        val aside = "${target.substringBeforeLast('/')}/.familiar-${UUID.randomUUID()}.tmp"
        var done = false
        try {
            write(aside, bytes, permissions)
            return switch(aside).also { done = it is Outcome.Success }
        } catch (failure: SFTPException) {
            if (failure.statusCode != StatusCode.FAILURE || !sftp.isFullAt(target)) throw failure
            return Outcome.Failure(FileError.NoSpace)
        } finally {
            if (!done) sftp.removeQuietly(aside)
        }
    }

    /** Created for the owner only and opened up at the end, so nobody else reads a private file half-way. */
    private fun write(path: String, bytes: ByteArray, permissions: Int) {
        val ownerOnly = FileAttributes.Builder().withPermissions(OWNER_ONLY_FILE).build()
        sftp.open(path, EnumSet.of(OpenMode.WRITE, OpenMode.CREAT, OpenMode.EXCL), ownerOnly).use { file ->
            for (at in bytes.indices step CHUNK_BYTES) {
                file.write(at.toLong(), bytes, at, minOf(CHUNK_BYTES, bytes.size - at))
            }
            file.setAttributes(FileAttributes.Builder().withPermissions(permissions).build())
        }
    }
}
