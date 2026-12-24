package com.vibeskoding.familiar.host.transport

/**
 * The public key a computer proves its identity with: the SSH key [type] (`ssh-ed25519`) and the key in SSH wire
 * format. Two host keys are equal only when every byte is.
 */
public class HostKey(public val type: String, blob: ByteArray) {
    private val bytes: ByteArray = blob.copyOf()

    /** A copy of the wire-format key. */
    public val blob: ByteArray get() = bytes.copyOf()

    override fun equals(other: Any?): Boolean =
        other is HostKey && other.type == type && other.bytes.contentEquals(bytes)

    override fun hashCode(): Int = type.hashCode() * HASH_FACTOR + bytes.contentHashCode()

    override fun toString(): String = "HostKey($type, ${bytes.size} bytes)"

    private companion object {
        const val HASH_FACTOR = 31
    }
}
