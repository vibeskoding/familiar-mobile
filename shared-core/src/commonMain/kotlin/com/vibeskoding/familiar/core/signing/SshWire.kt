package com.vibeskoding.familiar.core.signing

private const val LENGTH_SHIFTS_FROM = 24
private const val BITS_PER_BYTE = 8

/** Writes the binary form of the SSH protocol (RFC 4251, section 5): every string is preceded by its length. */
internal class SshWire {
    private val parts = mutableListOf<ByteArray>()

    fun raw(bytes: ByteArray): SshWire = apply { parts += bytes }

    fun number(value: Int): SshWire =
        raw(ByteArray(Int.SIZE_BYTES) { (value shr (LENGTH_SHIFTS_FROM - it * BITS_PER_BYTE)).toByte() })

    fun string(bytes: ByteArray): SshWire = number(bytes.size).raw(bytes)

    fun string(text: String): SshWire = string(text.encodeToByteArray())

    /** A positive number: no leading zero, except the one that keeps the highest bit free. */
    fun positiveNumber(bigEndian: ByteArray): SshWire {
        val first = bigEndian.indexOfFirst { it != 0.toByte() }
        val digits = if (first < 0) ByteArray(0) else bigEndian.copyOfRange(first, bigEndian.size)
        val needsZero = digits.isNotEmpty() && digits.first() < 0
        return string(if (needsZero) byteArrayOf(0) + digits else digits)
    }

    fun bytes(): ByteArray {
        val all = ByteArray(parts.sumOf { it.size })
        var at = 0
        parts.forEach { part ->
            part.copyInto(all, at)
            at += part.size
        }
        return all
    }
}
