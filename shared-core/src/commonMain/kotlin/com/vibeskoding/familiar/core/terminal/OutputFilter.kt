package com.vibeskoding.familiar.core.terminal

import kotlin.io.encoding.Base64

/** The program on the computer asked to put [text] on the phone's clipboard. Only the person may allow it. */
public data class ClipboardRequest(val text: String)

/**
 * The part of a terminal's output that may reach the terminal view (TE-38, SR-26). It lets through only what it knows:
 * characters, cursor and colour functions and a short list of modes, written again from their parsed parts. Queries
 * are dropped, so the terminal can never answer one, and so are titles, colours of the palette, images, notifications,
 * mouse and focus reports and every string but two: a link to an `https` address stays a link, and a clipboard write
 * becomes a [ClipboardRequest] for the person to answer. Reading the clipboard is not possible.
 *
 * One instance filters one channel, in order. O(1) per byte; memory is bounded by the parser.
 */
public class OutputFilter(onClipboardRequest: (ClipboardRequest) -> Unit) {
    private val safe = StringBuilder()
    private val line = PromptLine()
    private val parser = VtParser(Rewriter(safe, line) { onClipboardRequest(ClipboardRequest(it)) })

    /**
     * A number for the question for a password that the output so far ends with, or null when it ends with something
     * else ([asksForPassword]). A question that is asked again has another number.
     */
    public val passwordPrompt: Long? get() = line.passwordPrompt

    /** What of [bytes] is safe to draw, as UTF-8; a sequence that is cut at the end comes with a later call. */
    public fun filter(bytes: ByteArray): ByteArray {
        safe.clear()
        parser.feed(bytes)
        return safe.toString().encodeToByteArray()
    }
}

private const val ESC = '\u001B'
private const val STRING_END = "$ESC\\"
private const val LINK_START = "$ESC]8;;"
private const val LINK_PREFIX = "8;"
private const val CLIPBOARD_PREFIX = "52;"
private const val CLIPBOARD_QUERY = "?"
private const val HTTPS = "https://"

/** Longest link that is kept: the length common browsers take. A longer one is shown as plain text. */
private const val MAX_LINK_CHARS = 2083
private const val C1_FIRST = 0x80
private const val C1_LAST = 0x9F
private const val SUPPLEMENTARY_FIRST = 0x10000
private const val HIGH_SURROGATE_BASE = 0xD800
private const val LOW_SURROGATE_BASE = 0xDC00
private const val SURROGATE_BITS = 10
private const val SURROGATE_MASK = 0x3FF

/** Backspace, tab, line feed, vertical tab, form feed, carriage return, shift out and shift in. */
private val CONTROLS = 0x08..0x0F

/** Marks that change the direction of the text around them: they could make a line read other than it is. */
private val DIRECTION_MARKS = setOf(0x061C, 0x200E, 0x200F) + (0x202A..0x202E) + (0x2066..0x2069)

/** Finals of `CSI`, without a prefix, that only move, erase, colour or scroll. */
private const val PLAIN_FINALS = "@ABCDEFGHIJKLMPSTXZ`abdefgmrsu"

/** Set and reset of modes, the only finals with the prefix `?` besides the two erase functions. */
private const val MODE_FINALS = "hl"
private const val PRIVATE_ERASE_FINALS = "JK"

/** Insert mode. */
private val ANSI_MODES = setOf(4)

/** Cursor keys, reverse screen, origin, wrap, cursor blink and visibility, alternate screens, paste, whole frames. */
private val PRIVATE_MODES = setOf(1, 5, 6, 7, 12, 25, 47, 1047, 1048, 1049, 2004, 2026)

/** Functions that leave the cursor where it is: colours, modes, the cursor's shape, and clearing to the end. */
private const val STILL_FINALS = "mhlqJK"
private const val STILL_ESCAPES = "=>"

/** Line feed, vertical tab, form feed and carriage return. */
private val LINE_ENDS = 0x0A..0x0D

private const val PLAIN_ESCAPES = "78DEHMc=>"
private const val CHARACTER_SETS = "()*+"
private const val CHARACTER_SET_FINALS = "0AB"

/** Writes the allowed functions into [out]. */
private class Rewriter(
    private val out: StringBuilder,
    private val line: PromptLine,
    private val onClipboard: (String) -> Unit,
) : VtHandler {
    override fun print(codePoint: Int) {
        if (codePoint in C1_FIRST..C1_LAST || codePoint in DIRECTION_MARKS) return
        out.appendCodePointOf(codePoint)
        line.print(codePoint)
    }

    override fun control(code: Int) {
        if (code in CONTROLS) out.append(code.toChar())
        if (code in LINE_ENDS) line.restart()
    }

    override fun escape(intermediates: String, final: Char) {
        val plain = intermediates.isEmpty() && final in PLAIN_ESCAPES
        val characterSet = intermediates.length == 1 && intermediates[0] in CHARACTER_SETS &&
            final in CHARACTER_SET_FINALS
        if (plain || characterSet) out.append(ESC).append(intermediates).append(final)
        if (plain && final !in STILL_ESCAPES) line.restart()
    }

    override fun sequence(sequence: ControlSequence) {
        val final = sequence.final
        if (final !in STILL_FINALS) line.restart()
        when {
            sequence.intermediates.isNotEmpty() -> if (sequence.isCursorShape()) write(sequence)
            final in MODE_FINALS -> modes(sequence)
            sequence.prefix == null -> if (final in PLAIN_FINALS) write(sequence)
            sequence.prefix == '?' -> if (final in PRIVATE_ERASE_FINALS) write(sequence)
        }
    }

    private fun ControlSequence.isCursorShape() = prefix == null && intermediates == " " && final == 'q'

    private fun write(sequence: ControlSequence) {
        // Colours may hold sub-parameters; every other function takes numbers no larger than a screen can use.
        val parameters = if (sequence.final == 'm') {
            sequence.parameters
        } else {
            sequence.numbers().joinToString(";") { it?.toString().orEmpty() }
        }
        write(sequence, parameters)
    }

    private fun write(sequence: ControlSequence, parameters: String) {
        out.append(ESC).append('[')
        sequence.prefix?.let(out::append)
        out.append(parameters).append(sequence.intermediates).append(sequence.final)
    }

    private fun modes(sequence: ControlSequence) {
        val allowed = when (sequence.prefix) {
            null -> ANSI_MODES
            '?' -> PRIVATE_MODES
            else -> return
        }
        val kept = sequence.numbers().filter { it in allowed }
        if (kept.isNotEmpty()) write(sequence, kept.joinToString(";"))
    }

    override fun string(kind: StringKind, payload: ByteArray?) {
        if (kind != StringKind.OperatingSystemCommand || payload == null) return
        val text = payload.decodeToString()
        when {
            text.startsWith(LINK_PREFIX) -> link(text.removePrefix(LINK_PREFIX).substringAfter(';', ""))
            text.startsWith(CLIPBOARD_PREFIX) -> clipboard(text.removePrefix(CLIPBOARD_PREFIX).substringAfter(';', ""))
        }
    }

    /** A link that is not allowed still ends the one before it, so its text is not drawn as a part of that. */
    private fun link(address: String) {
        out.append(LINK_START).append(if (isSafeLink(address)) address else "").append(STRING_END)
    }

    private fun clipboard(encoded: String) {
        if (encoded == CLIPBOARD_QUERY) return
        val bytes = runCatching { LENIENT_BASE64.decode(encoded) }.getOrNull() ?: return
        val text = bytes.decodeToString()
        if (text.isNotEmpty()) onClipboard(text)
    }

    private companion object {
        val LENIENT_BASE64 = Base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)
    }
}

/**
 * True for an address a tap may open: `https`, printable ASCII only, and a host without a user name in front, so that
 * what is shown is where it goes. O(n), at most [MAX_LINK_CHARS].
 */
public fun isSafeLink(address: String): Boolean {
    if (address.length > MAX_LINK_CHARS || !address.startsWith(HTTPS, ignoreCase = true)) return false
    val host = address.drop(HTTPS.length).takeWhile { it !in "/?#" }
    return host.isNotEmpty() && '@' !in host && address.all { it in '!'..'~' && it != '\\' }
}

internal fun StringBuilder.appendCodePointOf(codePoint: Int): StringBuilder = if (codePoint < SUPPLEMENTARY_FIRST) {
    append(codePoint.toChar())
} else {
    val offset = codePoint - SUPPLEMENTARY_FIRST
    append((HIGH_SURROGATE_BASE + (offset shr SURROGATE_BITS)).toChar())
    append((LOW_SURROGATE_BASE + (offset and SURROGATE_MASK)).toChar())
}
