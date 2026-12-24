package com.vibeskoding.familiar.app.adapter.update

import com.vibeskoding.familiar.core.update.ReleaseFile
import java.io.File
import java.security.DigestInputStream
import java.security.MessageDigest

private const val COPY_BUFFER_BYTES = 64 * 1024

/**
 * The files of one update in a folder of their own: the part that is being downloaded, the tag of the server for it,
 * and the finished file. The names are the hash of the release, which is 64 hex digits and so always a safe name.
 *
 * @property freeBytes how many bytes the phone can give to this folder now.
 */
class ReleaseFolder(private val folder: File, val freeBytes: () -> Long) {
    fun part(file: ReleaseFile): File = File(folder, file.sha256 + ".part")

    fun tag(file: ReleaseFile): File = File(folder, file.sha256 + ".etag")

    fun finished(file: ReleaseFile): File = File(folder, file.sha256 + ".apk")

    /** Creates the folder and deletes what another release left there. */
    fun prepareFor(file: ReleaseFile) {
        folder.mkdirs()
        folder.listFiles().orEmpty().filterNot { it.name.startsWith(file.sha256) }.forEach { it.delete() }
    }

    fun clear() {
        folder.deleteRecursively()
    }
}

/** The SHA-256 of a file as lower-case hex; reads it in pieces. */
internal fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    DigestInputStream(inputStream(), digest).use { input ->
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        while (input.read(buffer) >= 0) {
            // The stream feeds the digest.
        }
    }
    return digest.digest().toHexString()
}
