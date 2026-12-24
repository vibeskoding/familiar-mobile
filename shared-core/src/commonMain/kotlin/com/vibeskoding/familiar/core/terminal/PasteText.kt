package com.vibeskoding.familiar.core.terminal

private const val ESC = "\u001B"
private const val PASTE_START = "$ESC[200~"
private const val PASTE_END = "$ESC[201~"
private const val C1_FIRST = '\u0080'
private const val C1_LAST = '\u009F'
private const val DELETE = '\u007F'

/** A long text is written in pieces of about this many characters, so progress is visible and a cancel is quick. */
private const val CHUNK_CHARS = 32_768

/**
 * The program keeps its file completion open for an `@path` at the end of a message, and the submit key then picks a
 * file instead of sending. A space closes the completion. The last part is the very end of the text: `$` would also
 * match before a final line feed.
 */
private val ENDS_IN_MENTION = Regex("""(?:^|\s)@(?:"[^"\n]*"|\S+)(?![\s\S])""")

/**
 * [text] without the characters a terminal could take for a key or a command: every C0 control but tab and line feed,
 * DEL and every C1 control. Line ends become line feeds. Everything else, bidirectional marks included, is the
 * person's text and stays. O(n).
 */
public fun terminalSafe(text: String): String {
    val lines = if ('\r' in text) text.replace("\r\n", "\n").replace('\r', '\n') else text
    return if (lines.all(::isSafe)) lines else lines.filter(::isSafe)
}

/** [text] without any control character, tab and line ends included: what is left can press no key. O(n). */
public fun withoutControls(text: CharSequence): String = text.filterNot(::isControl).toString()

private fun isSafe(char: Char): Boolean = char == '\n' || char == '\t' || !isControl(char)

private fun isControl(char: Char): Boolean = char < ' ' || char == DELETE || char in C1_FIRST..C1_LAST

/**
 * One bracketed paste of a message as the pieces to write in order: a start, the text without control characters, and
 * an end. The submit key is not part of it.
 */
public class PasteText private constructor(private val body: String) {
    /** The pieces; a surrogate pair is never split. O(n) in total. */
    public fun pieces(): Sequence<String> = sequence {
        yield(PASTE_START)
        var at = 0
        while (at < body.length) {
            var end = minOf(body.length, at + CHUNK_CHARS)
            if (end < body.length && body[end - 1].isHighSurrogate()) end += 1
            yield(body.substring(at, end))
            at = end
        }
        yield(PASTE_END)
    }

    /** Characters of text in the paste. */
    public val length: Int get() = body.length

    public companion object {
        /** Ends a paste that is given up, so that the program does not wait for the rest. */
        public const val END: String = PASTE_END

        /** The paste of [text], or null when nothing but blanks is left of it. O(n). */
        public fun of(text: String): PasteText? {
            val clean = terminalSafe(text)
            if (clean.isBlank()) return null
            return PasteText(if (ENDS_IN_MENTION.containsMatchIn(clean)) "$clean " else clean)
        }
    }
}
