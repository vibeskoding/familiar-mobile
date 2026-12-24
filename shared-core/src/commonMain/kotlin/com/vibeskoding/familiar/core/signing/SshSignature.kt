package com.vibeskoding.familiar.core.signing

import kotlin.io.encoding.Base64

/** The public half of a P-256 key: [point] is its uncompressed point, `0x04`, x and y (65 bytes). */
public class P256PublicKey private constructor(private val point: ByteArray) {
    /** The key in the binary form of SSH. */
    internal fun wire(): ByteArray = SshWire().string(KEY_TYPE).string(CURVE).string(point).bytes()

    /** The key type and the key as base64, as they stand in a line of a key file. */
    public fun keyFileFields(): String = "$KEY_TYPE ${Base64.encode(wire())}"

    /** The fingerprint that `ssh-keygen -l` shows. */
    public fun fingerprint(sha256: Sha256): String = "SHA256:" + Base64.encode(sha256.digest(wire())).trimEnd('=')

    public companion object {
        private const val CURVE = "nistp256"
        internal const val KEY_TYPE: String = "ecdsa-sha2-$CURVE"
        private const val UNCOMPRESSED: Byte = 0x04
        private const val COORDINATE_BYTES = 32

        /** The key at ([x], [y]), big-endian of any length up to 32 bytes after leading zeros; null when longer. */
        public fun of(x: ByteArray, y: ByteArray): P256PublicKey? {
            val left = coordinate(x)
            val right = coordinate(y)
            return if (left == null || right == null) null else P256PublicKey(byteArrayOf(UNCOMPRESSED) + left + right)
        }

        /** The key in the two fields that [keyFileFields] writes, or null unless they are exactly in that form. */
        public fun ofKeyFile(type: String, blob: String): P256PublicKey? {
            val wire = if (type == KEY_TYPE) decoded(blob) else null
            val point = wire?.takeIf { it.size >= POINT_BYTES }?.let { it.copyOfRange(it.size - POINT_BYTES, it.size) }
            return point?.takeIf { it.first() == UNCOMPRESSED }
                ?.let(::P256PublicKey)
                ?.takeIf { it.keyFileFields() == "$type $blob" }
        }

        private fun decoded(blob: String): ByteArray? = try {
            Base64.decode(blob)
        } catch (_: IllegalArgumentException) {
            null
        }

        private const val POINT_BYTES = 65

        private fun coordinate(number: ByteArray): ByteArray? {
            val digits = number.dropWhile { it == 0.toByte() }
            if (digits.size > COORDINATE_BYTES) return null
            return ByteArray(COORDINATE_BYTES - digits.size) + digits.toByteArray()
        }
    }
}

/**
 * The signature format of `ssh-keygen -Y` (OpenSSH, `PROTOCOL.sshsig`). The key store signs [textToSign]; [encode]
 * wraps what it returns. The namespace keeps an answer signed for one purpose from being valid for another.
 */
public object SshSignature {
    private const val MAGIC = "SSHSIG"
    private const val VERSION = 1
    private const val HASH = "sha256"
    private const val RESERVED = ""

    /** The bytes to sign with ECDSA and SHA-256 for [message] in [namespace]. */
    public fun textToSign(namespace: String, message: ByteArray, sha256: Sha256): ByteArray = SshWire()
        .raw(MAGIC.encodeToByteArray())
        .string(namespace)
        .string(RESERVED)
        .string(HASH)
        .string(sha256.digest(message))
        .bytes()

    /** The signature file as one line of base64 for the DER signature [der], or null when it is not one. */
    public fun encode(key: P256PublicKey, namespace: String, der: ByteArray): String? {
        val numbers = EcdsaSignature.fromDer(der) ?: return null
        val signature = SshWire()
            .string(P256PublicKey.KEY_TYPE)
            .string(SshWire().positiveNumber(numbers.r).positiveNumber(numbers.s).bytes())
            .bytes()
        val file = SshWire()
            .raw(MAGIC.encodeToByteArray())
            .number(VERSION)
            .string(key.wire())
            .string(namespace)
            .string(RESERVED)
            .string(HASH)
            .string(signature)
            .bytes()
        return Base64.encode(file)
    }
}
