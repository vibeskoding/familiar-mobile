package com.vibeskoding.familiar.core.document

private const val HEX_RADIX = 16
private const val BYTE_MASK = 0xFF
private const val BYTE_DIGITS = 2
private const val OFFSET_DIGITS = 8
private val PRINTABLE = 0x20..0x7E

/** One row of a hex view: the bytes as [hex] pairs, filled up to the width of the row, and as [text]. */
public data class HexRow(val hex: String, val text: String) {
    public companion object {
        /** The row of [width] bytes from [start]; shorter at the end of [bytes]. A byte that is no letter is a dot. */
        public fun of(bytes: ByteArray, start: Int, width: Int): HexRow {
            val values = (start until minOf(start + width, bytes.size)).map { bytes[it].toInt() and BYTE_MASK }
            val hex = values.joinToString(" ") { it.toString(HEX_RADIX).padStart(BYTE_DIGITS, '0') }
            val text = values.joinToString("") { if (it in PRINTABLE) it.toChar().toString() else "." }
            return HexRow(hex.padEnd(width * (BYTE_DIGITS + 1) - 1), text)
        }

        /** [offset] in at least eight hex digits. */
        public fun offsetText(offset: Long): String = offset.toString(HEX_RADIX).padStart(OFFSET_DIGITS, '0')
    }
}
