package com.vibeskoding.familiar.core.signing

/** Computes SHA-256; the platform provides it, so no hash function is written here. */
public fun interface Sha256 {
    /** The 32 bytes of the digest of [bytes]. */
    public fun digest(bytes: ByteArray): ByteArray
}

private const val HEX_DIGITS = "0123456789abcdef"
private const val BITS_PER_DIGIT = 4
private const val LOW_DIGIT = 0x0F

/** The digest of [bytes] in lower-case hex, as the computer writes it. */
public fun Sha256.hex(bytes: ByteArray): String = hexOf(digest(bytes))

/** [bytes] in lower-case hex. */
public fun hexOf(bytes: ByteArray): String = buildString {
    bytes.forEach { byte ->
        append(HEX_DIGITS[byte.toInt() shr BITS_PER_DIGIT and LOW_DIGIT])
        append(HEX_DIGITS[byte.toInt() and LOW_DIGIT])
    }
}

/** The digest of the UTF-8 bytes of [text] in lower-case hex. */
public fun Sha256.hex(text: String): String = hex(text.encodeToByteArray())
