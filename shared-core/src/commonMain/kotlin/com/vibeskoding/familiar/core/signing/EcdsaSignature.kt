package com.vibeskoding.familiar.core.signing

/** The two numbers of an ECDSA signature, big-endian and possibly with leading zeros. */
internal class EcdsaSignature(val r: ByteArray, val s: ByteArray) {
    companion object {
        private const val SEQUENCE: Byte = 0x30
        private const val INTEGER: Byte = 0x02
        private const val HEADER_BYTES = 2

        /** The sequence and its two numbers. */
        private const val HEADERS = 3

        /** Longest number of a P-256 signature: 32 bytes and one zero in front. */
        private const val LONGEST_NUMBER = 33

        /**
         * Reads the DER form that the key store returns (`SEQUENCE { INTEGER r, INTEGER s }`), or null for anything
         * else. A P-256 signature is at most 72 bytes, so only the one-byte length form is valid.
         */
        fun fromDer(der: ByteArray): EcdsaSignature? {
            val r = if (isSequence(der)) integerAt(der, HEADER_BYTES) else null
            val s = r?.let { integerAt(der, HEADER_BYTES * 2 + it.size) }
            return if (r == null || s == null || HEADER_BYTES * HEADERS + r.size + s.size != der.size) {
                null
            } else {
                EcdsaSignature(r, s)
            }
        }

        private fun isSequence(der: ByteArray): Boolean =
            der.size >= HEADER_BYTES && der[0] == SEQUENCE && der[1].toInt() == der.size - HEADER_BYTES

        private fun integerAt(der: ByteArray, at: Int): ByteArray? {
            if (at + HEADER_BYTES > der.size || der[at] != INTEGER) return null
            val length = der[at + 1].toInt()
            val from = at + HEADER_BYTES
            return if (length in 1..LONGEST_NUMBER && from + length <= der.size) {
                der.copyOfRange(from, from + length)
            } else {
                null
            }
        }
    }
}
