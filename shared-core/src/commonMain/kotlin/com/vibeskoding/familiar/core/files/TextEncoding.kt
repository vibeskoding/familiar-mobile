package com.vibeskoding.familiar.core.files

private const val UTF16_UNIT_BYTES = 2

/** An encoding the viewer offers. [charset] is its IANA name, [mark] its byte order mark, one character for a byte. */
public enum class TextEncoding(public val charset: String, private val mark: String = "") {
    Utf8("UTF-8"),
    Utf8WithMark("UTF-8", "\u00ef\u00bb\u00bf"),
    Utf16Le("UTF-16LE"),
    Utf16LeWithMark("UTF-16LE", "\u00ff\u00fe"),
    Utf16Be("UTF-16BE"),
    Utf16BeWithMark("UTF-16BE", "\u00fe\u00ff"),
    Latin1("ISO-8859-1"),
    Windows1252("windows-1252"),
    ShiftJis("Shift_JIS"),
    Gbk("GBK"),
    ;

    /** The byte order mark that a saved file must start with; empty when it has none. */
    public val markBytes: ByteArray get() = ByteArray(mark.length) { mark[it].code.toByte() }

    /** Bytes of one code unit: a cut between two reads falls on a multiple of it. */
    public val unitBytes: Int get() = if (charset.startsWith("UTF-16")) UTF16_UNIT_BYTES else 1
}

private const val BYTE_MASK = 0xFF
private const val ZERO: Byte = 0

/** Controls a text may hold: backspace, tab, line feed, form feed, carriage return, escape (terminal colours). */
private val TEXT_CONTROLS: Set<Int> = "\b\t\n\u000c\r\u001b".map { it.code }.toSet()
private const val FIRST_PRINTABLE = 0x20
private const val DELETE = 0x7F

/** A text has at most one other control character in this many bytes. */
private const val BYTES_PER_CONTROL = 20

/** UTF-16 without a mark: at least one unit in this many is a plain Latin character. */
private const val UNITS_PER_LATIN = 4

/** Bytes that are characters in windows-1252 and controls in ISO-8859-1. */
private val WINDOWS_ONLY = 0x80..0x9F

private val MARKED = listOf(TextEncoding.Utf8WithMark, TextEncoding.Utf16LeWithMark, TextEncoding.Utf16BeWithMark)

private fun ByteArray.at(index: Int): Int = this[index].toInt() and BYTE_MASK

private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
    size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

private fun isControl(byte: Int): Boolean = (byte < FIRST_PRINTABLE && byte !in TEXT_CONTROLS) || byte == DELETE

/** Counts the units that are plain Latin characters when the byte at [high] of each pair is the upper one. */
private fun latinUnits(head: ByteArray, high: Int): Int = (0 until head.size - 1 step UTF16_UNIT_BYTES).count { at ->
    head[at + high] == ZERO && !isControl(head.at(at + 1 - high))
}

/** A text holds no zero character; numbers of a binary often do. */
private fun hasZeroUnit(head: ByteArray): Boolean =
    (0 until head.size - 1 step UTF16_UNIT_BYTES).any { head[it] == ZERO && head[it + 1] == ZERO }

private fun unmarkedUtf16(head: ByteArray): TextEncoding? {
    val units = head.size / UTF16_UNIT_BYTES
    val little = latinUnits(head, high = 1)
    val big = latinUnits(head, high = 0)
    return when {
        maxOf(little, big) * UNITS_PER_LATIN < maxOf(units, 1) || minOf(little, big) > 0 || hasZeroUnit(head) -> null
        little > big -> TextEncoding.Utf16Le
        else -> TextEncoding.Utf16Be
    }
}

/**
 * The encoding of a text that starts with [head], or null when it is not text. A byte order mark decides; then UTF-16
 * by its zero bytes; then UTF-8 when the bytes are valid; else a single-byte encoding, in which every byte is a
 * character, so nothing is lost. A person can choose another one. A [head] shorter than [DETECTION_BYTES] is the whole
 * file, so a character cut at its end is not one of UTF-8. O(n) time for n = the size of [head].
 */
public fun encodingOf(head: ByteArray): TextEncoding? {
    val marked = MARKED.firstOrNull { head.startsWith(it.markBytes) }
    val controls = head.indices.count { isControl(head.at(it)) }
    return when {
        marked != null -> marked
        head.contains(ZERO) -> unmarkedUtf16(head)
        controls * BYTES_PER_CONTROL > head.size -> null
        isUtf8(head) -> TextEncoding.Utf8
        head.indices.any { head.at(it) in WINDOWS_ONLY } -> TextEncoding.Windows1252
        else -> TextEncoding.Latin1
    }
}

private fun isUtf8(head: ByteArray): Boolean {
    val certain = if (head.size < DETECTION_BYTES) head else head.copyOf(wholeUtf8(head))
    val text = try {
        certain.decodeToString(throwOnInvalidSequence = true)
    } catch (_: CharacterCodingException) {
        null
    }
    return text != null
}

private const val CONTINUATION_MASK = 0xC0
private const val CONTINUATION = 0x80
private const val TWO_BYTES = 2
private const val THREE_BYTES = 3
private const val FOUR_BYTES = 4
private val LEADS_OF_TWO = 0xC2..0xDF
private val LEADS_OF_THREE = 0xE0..0xEF
private val LEADS_OF_FOUR = 0xF0..0xF4

private fun characterBytes(lead: Int): Int = when (lead) {
    in LEADS_OF_TWO -> TWO_BYTES
    in LEADS_OF_THREE -> THREE_BYTES
    in LEADS_OF_FOUR -> FOUR_BYTES
    else -> 1
}

/** How many leading bytes of [bytes] end on a whole UTF-8 character. O(1): only the last three bytes are read. */
public fun wholeUtf8(bytes: ByteArray): Int {
    val lead = (bytes.lastIndex downTo maxOf(0, bytes.size - THREE_BYTES)).firstOrNull { at ->
        bytes.at(at) and CONTINUATION_MASK != CONTINUATION
    }
    return if (lead != null && lead + characterBytes(bytes.at(lead)) > bytes.size) lead else bytes.size
}
