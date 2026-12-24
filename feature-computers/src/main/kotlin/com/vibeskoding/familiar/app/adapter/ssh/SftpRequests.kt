package com.vibeskoding.familiar.app.adapter.ssh

import net.schmizz.sshj.sftp.FileAttributes
import net.schmizz.sshj.sftp.OpenMode
import net.schmizz.sshj.sftp.RemoteFile
import net.schmizz.sshj.sftp.Response
import net.schmizz.sshj.sftp.Response.StatusCode
import net.schmizz.sshj.sftp.SFTPEngine
import net.schmizz.sshj.sftp.SFTPException
import java.io.IOException
import java.security.MessageDigest
import java.util.EnumSet
import java.util.concurrent.TimeUnit

/** What one SFTP packet carries with every server. */
internal const val CHUNK_BYTES = 32 * 1024

private const val OPENSSH = "openssh.com"
private const val OWNER_ONLY_FILE = 384 // rw-------

/** Fields of a statvfs answer before the free blocks (`f_bavail`). */
private const val FIELDS_BEFORE_FREE = 4

/** Facts about [path] following a link, or `null` when it does not exist. */
@Suppress("SwallowedException") // reason: a missing file is the answer here, every other failure is thrown on
internal fun SFTPEngine.statOrNull(path: String): FileAttributes? = try {
    stat(path)
} catch (failure: SFTPException) {
    if (failure.statusCode == StatusCode.NO_SUCH_FILE) null else throw failure
}

/** Up to [length] bytes from [offset]; shorter at the end of the file. The buffer is never larger than the file. */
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

/** O(n) time in the size of the file, O(chunk) space. */
internal fun SFTPEngine.sha256Of(path: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    forEachChunk(path) { _, buffer, count -> digest.update(buffer, 0, count) }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Keeps the file [path] under the second name [backup]: as a hard link, so the two are one file and every later write
 * to it is kept too. Where the server or the file system has no hard links it is a copy, and a write in the moment
 * between the copy and the switch goes unnoticed.
 */
internal fun SFTPEngine.keepAs(path: String, backup: String) {
    if (!linkAs(path, backup)) copyTo(path, backup)
}

@Suppress("SwallowedException") // reason: a file system without hard links is an expected answer; the copy reports
private fun SFTPEngine.linkAs(path: String, name: String): Boolean = try {
    if (supportsServerExtension("hardlink", OPENSSH)) extended("hardlink", path, name).ensureStatusPacketIsOK()
    supportsServerExtension("hardlink", OPENSSH)
} catch (failure: SFTPException) {
    if (failure.statusCode != StatusCode.FAILURE && failure.statusCode != StatusCode.OP_UNSUPPORTED) throw failure
    false
}

private fun SFTPEngine.copyTo(path: String, copy: String) {
    val ownerOnly = FileAttributes.Builder().withPermissions(OWNER_ONLY_FILE).build()
    open(copy, EnumSet.of(OpenMode.WRITE, OpenMode.CREAT, OpenMode.EXCL), ownerOnly).use { target ->
        forEachChunk(path) { at, buffer, count -> target.write(at, buffer, 0, count) }
    }
}

/** OpenSSH reports a full disk as a plain failure, so the free blocks tell. */
internal fun SFTPEngine.isFullAt(path: String): Boolean {
    if (!supportsServerExtension("statvfs", OPENSSH)) return false
    val answer = extended("statvfs", path.substringBeforeLast('/').ifEmpty { "/" })
    repeat(FIELDS_BEFORE_FREE) { answer.readUInt64() }
    return answer.readUInt64() == 0L
}

@Suppress("SwallowedException") // reason: the result that led here is the one to report, not the tidying after it
internal fun SFTPEngine.removeQuietly(path: String) {
    try {
        remove(path)
    } catch (_: IOException) {
        return
    }
}

@Suppress("SwallowedException") // reason: everything was read before; a lost connection has closed the file already
internal fun RemoteFile.closeQuietly() {
    try {
        close()
    } catch (_: IOException) {
        return
    }
}

private fun SFTPEngine.extended(name: String, vararg arguments: String): Response {
    val request = newExtendedRequest("$name@$OPENSSH")
    arguments.forEach { request.putString(it) }
    return request(request).retrieve(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
}

private fun SFTPEngine.forEachChunk(path: String, use: (at: Long, buffer: ByteArray, count: Int) -> Unit) {
    open(path).use { file ->
        val buffer = ByteArray(CHUNK_BYTES)
        var at = 0L
        var count = file.read(at, buffer, 0, buffer.size)
        while (count >= 0) {
            use(at, buffer, count)
            at += count
            count = file.read(at, buffer, 0, buffer.size)
        }
    }
}
