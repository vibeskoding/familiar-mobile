package com.vibeskoding.familiar.core.terminal

/** A control sequence `ESC [ prefix parameters intermediates final`. Every part is untrusted. */
internal data class ControlSequence(
    /** One of `<=>?`, or null. */
    val prefix: Char?,
    /** Digits, `;` and `:` as received. */
    val parameters: String,
    val intermediates: String,
    val final: Char,
) {
    /**
     * The parameters as numbers, null where one is left out. A sub-parameter list counts as its first number, and a
     * number stops at [MAX_PARAMETER], so no repeat count costs more than a screen.
     */
    fun numbers(): List<Int?> = parameters.split(';').map { part ->
        val digits = part.substringBefore(':')
        if (digits.isEmpty()) null else digits.toIntOrNull()?.coerceAtMost(MAX_PARAMETER) ?: MAX_PARAMETER
    }

    companion object {
        const val MAX_PARAMETER: Int = 9999
    }
}

/** The kinds of string a program can send to a terminal. */
internal enum class StringKind { OperatingSystemCommand, DeviceControl, Other }

/** What [VtParser] found in the stream. */
internal interface VtHandler {
    /** A printable code point, U+0020 and above without DEL; C1 controls arrive here too. */
    fun print(codePoint: Int)

    /** A C0 control character. */
    fun control(code: Int)

    /** `ESC intermediates final`. */
    fun escape(intermediates: String, final: Char)

    fun sequence(sequence: ControlSequence)

    /** A complete string; [payload] is null when it was longer than the parser keeps. */
    fun string(kind: StringKind, payload: ByteArray?)
}

private const val ESC = 0x1B
private const val CANCEL = 0x18
private const val SUBSTITUTE = 0x1A
private const val BELL = 0x07
private const val DELETE = 0x7F
private const val SPACE = 0x20
private const val INTERMEDIATE_LAST = 0x2F
private const val PARAMETER_FIRST = 0x30
private const val PARAMETER_LAST = 0x3B
private const val PREFIX_FIRST = 0x3C
private const val PREFIX_LAST = 0x3F
private const val FINAL_LAST = 0x7E

/** Longest string that is kept, for a clipboard request. Technical safeguard, for the reason of [SequenceParts]. */
internal const val MAX_STRING_BYTES: Int = 1024 * 1024

/**
 * Splits the output of a terminal program into characters and control functions (the state machine of ECMA-48 and DEC
 * terminals, UTF-8 only). It never fails and holds at most [maxStringBytes] of an unfinished string. O(1) per byte.
 */
internal class VtParser(private val handler: VtHandler, maxStringBytes: Int = MAX_STRING_BYTES) {
    private enum class State { Ground, Escape, Sequence, Text, TextEscape }

    private var state = State.Ground
    private val decoder = Utf8Decoder { handler.print(it) }
    private val parts = SequenceParts()
    private var kind = StringKind.Other
    private val payload = ByteBuffer(maxStringBytes)

    fun feed(bytes: ByteArray) {
        for (byte in bytes) accept(byte.toInt() and BYTE_MASK)
    }

    private fun accept(byte: Int) = when (state) {
        State.Ground -> ground(byte)
        State.Escape -> escape(byte)
        State.Sequence -> sequence(byte)
        State.Text -> text(byte)
        State.TextEscape -> textEscape(byte)
    }

    private fun ground(byte: Int) {
        if (byte > DELETE || byte in SPACE until DELETE) return decoder.feed(byte)
        decoder.abort()
        when (byte) {
            ESC -> beginEscape()
            DELETE -> Unit
            else -> handler.control(byte)
        }
    }

    private fun beginEscape() {
        state = State.Escape
        parts.clear()
    }

    /** Controls inside an escape or control sequence; true when [byte] was one. */
    private fun interrupts(byte: Int): Boolean {
        if (byte >= SPACE && byte != DELETE) return false
        when (byte) {
            ESC -> beginEscape()
            CANCEL, SUBSTITUTE -> state = State.Ground
            DELETE -> Unit
            else -> handler.control(byte)
        }
        return true
    }

    private fun escape(byte: Int) {
        if (interrupts(byte)) return
        val char = byte.toChar()
        if (byte in SPACE..INTERMEDIATE_LAST) return parts.intermediate(char)
        val opens = if (parts.hasIntermediates) null else STRING_OPENERS[char]
        when {
            opens != null -> beginText(opens)

            char == '[' && !parts.hasIntermediates -> state = State.Sequence

            else -> {
                state = State.Ground
                if (byte <= FINAL_LAST) parts.finish(char)?.let { handler.escape(it.intermediates, char) }
            }
        }
    }

    private fun sequence(byte: Int) {
        if (interrupts(byte)) return
        val char = byte.toChar()
        when (byte) {
            in SPACE..INTERMEDIATE_LAST -> parts.intermediate(char)

            in PARAMETER_FIRST..PARAMETER_LAST -> parts.parameter(char)

            in PREFIX_FIRST..PREFIX_LAST -> parts.prefix(char)

            else -> {
                state = State.Ground
                if (byte <= FINAL_LAST) parts.finish(char)?.let(handler::sequence)
            }
        }
    }

    private fun beginText(textKind: StringKind) {
        kind = textKind
        payload.clear()
        state = State.Text
    }

    private fun text(byte: Int) {
        when (byte) {
            ESC -> state = State.TextEscape
            BELL -> finishText()
            CANCEL, SUBSTITUTE -> state = State.Ground
            else -> payload.add(byte)
        }
    }

    /** `ESC \` ends a string; any other escape ends it too and starts anew, as terminals do. */
    private fun textEscape(byte: Int) {
        if (byte.toChar() == '\\') return finishText()
        beginEscape()
        escape(byte)
    }

    private fun finishText() {
        state = State.Ground
        handler.string(kind, payload.take())
    }

    private companion object {
        const val BYTE_MASK = 0xFF

        val STRING_OPENERS = mapOf(
            ']' to StringKind.OperatingSystemCommand,
            'P' to StringKind.DeviceControl,
            'X' to StringKind.Other,
            '^' to StringKind.Other,
            '_' to StringKind.Other,
        )
    }
}

/**
 * The parts of the sequence that is being read. It keeps [MAX_CHARS] of each: a technical safeguard on untrusted
 * output, because a sequence that never ends must not grow in memory, and the longest real one (colours) is shorter.
 */
private class SequenceParts {
    private val parameters = StringBuilder()
    private val intermediates = StringBuilder()
    private var prefix: Char? = null
    private var malformed = false

    val hasIntermediates: Boolean get() = intermediates.isNotEmpty()

    fun clear() {
        parameters.clear()
        intermediates.clear()
        prefix = null
        malformed = false
    }

    fun intermediate(char: Char) = keep(intermediates, char)

    fun parameter(char: Char) {
        malformed = malformed || hasIntermediates
        keep(parameters, char)
    }

    fun prefix(char: Char) {
        malformed = malformed || prefix != null || parameters.isNotEmpty() || hasIntermediates
        prefix = char
    }

    /** The complete sequence, or null when it was malformed or too long. */
    fun finish(final: Char): ControlSequence? =
        if (malformed) null else ControlSequence(prefix, parameters.toString(), intermediates.toString(), final)

    private fun keep(target: StringBuilder, char: Char) {
        if (target.length < MAX_CHARS) target.append(char) else malformed = true
    }

    private companion object {
        const val MAX_CHARS = 256
    }
}

/** A growing array of at most [limit] bytes; [take] gives null when more were added. Amortised O(1) per byte. */
private class ByteBuffer(private val limit: Int) {
    private var bytes = ByteArray(FIRST_CAPACITY)
    private var size = 0
    private var overflow = false

    fun clear() {
        size = 0
        overflow = false
    }

    fun add(byte: Int) {
        if (size == limit) overflow = true
        if (overflow) return
        if (size == bytes.size) bytes = bytes.copyOf(size * 2)
        bytes[size] = byte.toByte()
        size += 1
    }

    fun take(): ByteArray? {
        val result = if (overflow) null else bytes.copyOf(size)
        bytes = ByteArray(FIRST_CAPACITY)
        clear()
        return result
    }

    private companion object {
        const val FIRST_CAPACITY = 64
    }
}
