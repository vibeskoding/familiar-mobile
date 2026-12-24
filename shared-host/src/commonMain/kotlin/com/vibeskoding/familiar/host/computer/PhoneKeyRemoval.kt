package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.withoutPhoneKey
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.transport.PhoneKeys

/** Where OpenSSH looks by default, from the home folder of the person. */
private const val KEY_FILE = ".ssh/authorized_keys"

/** A file of keys is a few kilobytes. A larger one is host input that is not read into the memory of the phone. */
private const val LARGEST_KEY_FILE_BYTES = 4L * 1024 * 1024

/** What came of taking this phone's key off a computer. */
public sealed interface KeyRemoval {
    /** The line is gone. [otherStays]: the key is still there under another comment and still signs in. */
    public data class Removed(public val otherStays: Boolean) : KeyRemoval

    /** The file holds no line of this phone; it may be kept somewhere else. */
    public data object NotFound : KeyRemoval

    /** The computer could not be read or written; nothing changed. */
    public data object Failed : KeyRemoval
}

/** Takes this phone's line out of the keys of a computer over the connection that is there (US-009.2). */
public class PhoneKeyRemoval(
    private val connections: HostConnections,
    private val keys: PhoneKeys,
    /** The SHA-256 of bytes as lower-case hex, which the save compares before it replaces the file. */
    private val sha256: (ByteArray) -> String,
) {
    public suspend fun remove(computerId: Long): KeyRemoval {
        val line = keys.publicKey().getOrNull()?.authorizedKeysLine
        val files = connections.link(computerId).getOrNull()?.files
        return if (line == null || files == null) KeyRemoval.Failed else removeFrom(files, line)
    }

    private suspend fun removeFrom(files: RemoteFiles, line: String): KeyRemoval {
        val content = read(files) ?: return KeyRemoval.Failed
        val without = withoutPhoneKey(content, line)
        if (without.removed == 0) return KeyRemoval.NotFound
        return when (files.replace(KEY_FILE, without.remaining, sha256(content))) {
            is Outcome.Success -> KeyRemoval.Removed(without.otherStays)
            is Outcome.Failure -> KeyRemoval.Failed
        }
    }

    /** The whole file, or `null` when it cannot be read or is too large to be one. */
    private suspend fun read(files: RemoteFiles): ByteArray? {
        val size = files.stat(KEY_FILE).getOrNull()?.size?.takeIf { it <= LARGEST_KEY_FILE_BYTES } ?: return null
        return files.read(KEY_FILE, 0, size.toInt()).getOrNull()
    }
}
