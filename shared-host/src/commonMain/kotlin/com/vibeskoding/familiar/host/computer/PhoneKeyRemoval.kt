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

/** What came of taking this phone's key off a computer. Only [Removed] means that the key no longer signs in. */
public sealed interface KeyRemoval {
    /** The computer refuses the key now. */
    public data object Removed : KeyRemoval

    /** The key still signs in: under another comment, or from another key file than the usual one. */
    public data object StillSignsIn : KeyRemoval

    /** The lines of this phone are gone, but the computer could not be asked whether the key still signs in. */
    public data object Unchecked : KeyRemoval

    /** Somebody else wrote the file while it was saved; [backup] is where that version is kept on the computer. */
    public data class Conflict(public val backup: String) : KeyRemoval

    /** The computer could not be read or written; nothing changed. */
    public data object Failed : KeyRemoval
}

/**
 * Takes this phone's line out of the keys of a computer over the connection that is there, and then asks the computer
 * whether the key is really refused (US-009.2).
 */
public class PhoneKeyRemoval(
    private val connections: HostConnections,
    private val keys: PhoneKeys,
    /** The SHA-256 of bytes as lower-case hex, which the save compares before it replaces the file. */
    private val sha256: (ByteArray) -> String,
    /** Whether the key still signs in to a computer, or `null` when it could not be asked ([KeySignInProbe]). */
    private val stillSignsIn: suspend (computerId: Long) -> Boolean?,
) {
    public suspend fun remove(computerId: Long): KeyRemoval {
        val line = keys.publicKey().getOrNull()?.authorizedKeysLine
        val files = connections.link(computerId).getOrNull()?.files
        if (line == null || files == null) return KeyRemoval.Failed
        return removeFrom(files, line) ?: verdict(stillSignsIn(computerId))
    }

    /** What the file already tells, or `null` when only a sign-in can tell whether the key is gone. */
    private suspend fun removeFrom(files: RemoteFiles, line: String): KeyRemoval? {
        val content = read(files) ?: return KeyRemoval.Failed
        val without = withoutPhoneKey(content, line)
        val unsaved = if (without.removed == 0) null else save(files, without.remaining, sha256(content))
        return unsaved ?: KeyRemoval.StillSignsIn.takeIf { without.otherStays }
    }

    /** `null` when the file was saved and nobody else's version was lost on the way. */
    private suspend fun save(files: RemoteFiles, bytes: ByteArray, expected: String): KeyRemoval? =
        when (val saved = files.replace(KEY_FILE, bytes, expected)) {
            is Outcome.Success -> saved.value.otherVersion?.let(KeyRemoval::Conflict)
            is Outcome.Failure -> KeyRemoval.Failed
        }

    private fun verdict(signsIn: Boolean?): KeyRemoval = when (signsIn) {
        true -> KeyRemoval.StillSignsIn
        false -> KeyRemoval.Removed
        null -> KeyRemoval.Unchecked
    }

    /** The whole file, or `null` when it cannot be read or is too large to be one. */
    private suspend fun read(files: RemoteFiles): ByteArray? {
        val size = files.stat(KEY_FILE).getOrNull()?.size?.takeIf { it <= LARGEST_KEY_FILE_BYTES } ?: return null
        return files.read(KEY_FILE, 0, size.toInt()).getOrNull()
    }
}
