package com.vibeskoding.familiar.app.adapter.ssh

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.files.FileError
import net.schmizz.sshj.sftp.FileAttributes
import net.schmizz.sshj.sftp.OpenMode
import net.schmizz.sshj.sftp.RemoteFile
import net.schmizz.sshj.sftp.RenameFlags
import net.schmizz.sshj.sftp.Response.StatusCode
import net.schmizz.sshj.sftp.SFTPEngine
import net.schmizz.sshj.sftp.SFTPException
import java.io.IOException
import java.security.MessageDigest
import java.util.EnumSet
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val CHUNK_BYTES = 32 * 1024
private const val OWNER_ONLY_FILE = 384 // rw-------
private const val STATVFS = "statvfs@openssh.com"
private const val FREE_FIELD = 4

/**
 * Replaces one file so that a reader sees the old or the new content, never a part (pattern: write aside, then rename).
 * The new file keeps the permissions of the old one, and a link keeps pointing to the file that is replaced.
 */
internal class AtomicReplace(private val sftp: SFTPEngine) {
    /** O(old + new content) time, O(chunk) space beyond [bytes]. */
    fun replace(path: String, bytes: ByteArray, expectedSha256: String?): Outcome<Unit, FileError> {
        val before = sftp.statOrNull(path)
        val untouched = if (before == null) expectedSha256 == null else sftp.sha256Of(path) == expectedSha256
        if (!untouched) return Outcome.Failure(FileError.Changed)
        val target = if (before == null) path else sftp.canonicalize(path)
        val aside = "${target.substringBeforeLast('/')}/.familiar-${UUID.randomUUID()}.tmp"
        return try {
            write(aside, bytes, before?.mode?.permissionsMask ?: OWNER_ONLY_FILE)
            moveInto(target, aside, expectedSha256)
        } catch (failure: SFTPException) {
            sftp.removeQuietly(aside)
            if (failure.statusCode != StatusCode.FAILURE || !isFull(target)) throw failure
            Outcome.Failure(FileError.NoSpace)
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

    /**
     * Asks once more right before the switch, because the content may have changed while the new one was sent. For a
     * new file the server is not allowed to overwrite, so a file that appeared meanwhile is kept.
     */
    private fun moveInto(target: String, aside: String, expectedSha256: String?): Outcome<Unit, FileError> {
        val unchanged = expectedSha256 == null || sftp.sha256Of(target) == expectedSha256
        if (unchanged) {
            val flags = EnumSet.noneOf(RenameFlags::class.java)
            if (expectedSha256 != null) flags += RenameFlags.OVERWRITE
            sftp.rename(aside, target, flags)
            return Outcome.Success(Unit)
        }
        sftp.removeQuietly(aside)
        return Outcome.Failure(FileError.Changed)
    }

    /** OpenSSH reports a full disk as a plain failure, so the free blocks tell (statvfs, field 5: `f_bavail`). */
    private fun isFull(path: String): Boolean {
        if (!sftp.supportsServerExtension("statvfs", "openssh.com")) return false
        val request = sftp.newExtendedRequest(STATVFS).putString(path.substringBeforeLast('/').ifEmpty { "/" })
        val answer = sftp.request(request).retrieve(sftp.timeoutMs.toLong(), TimeUnit.MILLISECONDS)
        repeat(FREE_FIELD) { answer.readUInt64() }
        return answer.readUInt64() == 0L
    }
}

/** Facts about [path] following a link, or `null` when it does not exist. */
@Suppress("SwallowedException") // reason: a missing file is the answer here, every other failure is thrown on
internal fun SFTPEngine.statOrNull(path: String): FileAttributes? = try {
    stat(path)
} catch (failure: SFTPException) {
    if (failure.statusCode == StatusCode.NO_SUCH_FILE) null else throw failure
}

/** Up to [length] bytes from [offset]; shorter at the end of the file. The buffer grows with what really arrives. */
internal fun RemoteFile.readRange(offset: Long, length: Int): ByteArray {
    val wanted = minOf(length.toLong(), (length() - offset).coerceAtLeast(0)).toInt()
    val bytes = ByteArray(wanted)
    var filled = 0
    while (filled < wanted) {
        val count = read(offset + filled, bytes, filled, minOf(CHUNK_BYTES, wanted - filled))
        if (count < 0) return bytes.copyOf(filled)
        filled += count
    }
    return bytes
}

private fun SFTPEngine.sha256Of(path: String): String = open(path).use { file ->
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(CHUNK_BYTES)
    var at = 0L
    var count = file.read(at, buffer, 0, buffer.size)
    while (count >= 0) {
        digest.update(buffer, 0, count)
        at += count
        count = file.read(at, buffer, 0, buffer.size)
    }
    digest.digest().joinToString("") { "%02x".format(it) }
}

@Suppress("SwallowedException") // reason: the failure that led here is the one to report, not the tidying after it
private fun SFTPEngine.removeQuietly(path: String) {
    try {
        remove(path)
    } catch (_: IOException) {
        return
    }
}
