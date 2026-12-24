package com.vibeskoding.familiar.core.document

import com.vibeskoding.familiar.core.files.TextEncoding

/** Largest file the editor opens (US-083.1). */
public const val MAX_EDIT_BYTES: Long = 256L * 1024

/** How a line ends in a file. */
public enum class LineEnd(public val characters: String) {
    Lf("\n"),
    CrLf("\r\n"),
    Cr("\r"),
}

private const val RETURN = '\r'
private const val FEED = '\n'

/** This text with every line end as a line feed. */
public fun String.withLineFeeds(): String =
    if (RETURN in this) replace(LineEnd.CrLf.characters, LineEnd.Lf.characters).replace(RETURN, FEED) else this

/**
 * A text that is open for editing. The editor shows [text], in which every line ends with a line feed; [toFile] puts
 * the line ends of the file back.
 */
public class EditableText internal constructor(
    public val encoding: TextEncoding,
    public val text: String,
    private val ends: List<LineEnd>,
) {
    /** The line ends in use, the most frequent one first; empty for a file with a single line. */
    public val lineEnds: List<LineEnd> =
        ends.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

    /**
     * The characters to save for [edited]. A line that was in the file keeps its line end; a new line gets the one of
     * the line before it. O(n) for a file with one kind of line end, and the cost of [alignLines] for a mixed one.
     */
    public fun toFile(edited: String): String {
        val shown = edited.withLineFeeds()
        return when {
            lineEnds.size > 1 -> joinedMixed(shown)
            lineEnds.isEmpty() || lineEnds.first() == LineEnd.Lf -> shown
            else -> shown.replace(LineEnd.Lf.characters, lineEnds.first().characters)
        }
    }

    private fun joinedMixed(edited: String): String {
        val old = text.split(FEED)
        val new = edited.split(FEED)
        val origins = alignLines(old, new)
        val matched = origins.toHashSet()
        var last = -1
        return buildString(edited.length + new.size) {
            new.forEachIndexed { index, line ->
                append(line)
                val changed = (last + 1).takeIf { it < old.size && it !in matched }
                last = origins[index].takeIf { it >= 0 } ?: changed ?: last
                if (index < new.lastIndex) append(ends[last.coerceIn(ends.indices)].characters)
            }
        }
    }

    public companion object {
        /**
         * Opens the content [bytes] of a file, or returns null when saving it again would not give the same bytes
         * back (US-086.1). O(n) time and space.
         */
        public fun open(bytes: ByteArray, encoding: TextEncoding, codec: TextCodec): EditableText? {
            val decoder = codec.decoder(encoding)
            val raw = decoder.decode(bytes) + decoder.finish()
            val same = !decoder.lossy && codec.encode(raw, encoding)?.contentEquals(bytes) == true
            return if (same) EditableText(encoding, raw.withLineFeeds(), lineEndsOf(raw)) else null
        }

        private fun lineEndsOf(raw: String): List<LineEnd> = buildList {
            raw.forEachIndexed { index, char ->
                when {
                    char == FEED && raw.getOrNull(index - 1) != RETURN -> add(LineEnd.Lf)
                    char == RETURN && raw.getOrNull(index + 1) == FEED -> add(LineEnd.CrLf)
                    char == RETURN -> add(LineEnd.Cr)
                }
            }
        }
    }
}
