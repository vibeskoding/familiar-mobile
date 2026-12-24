package com.vibeskoding.familiar.core.render

/**
 * Longest piece, in characters and in lines. A text view lays out its whole text at once, so one view for a whole text
 * would freeze the screen on a long one; a lazy list draws only the pieces that are on the screen.
 */
private const val PIECE_CHARS = 4_000
private const val PIECE_LINES = 80

/**
 * [text] cut into pieces that a list draws one below the other; nothing is left out. A piece ends at a line feed, which
 * the break stands for, or inside a line that is longer than a piece, never inside a surrogate pair. An empty text is
 * one empty piece. Time and space O(n): each character is looked at a constant number of times.
 */
public fun textPieces(text: String): List<String> = pieceRanges(text).map { text.substring(it.start, it.end) }

/** The characters [start] until [end] of a text are one piece of it. */
internal data class PieceRange(val start: Int, val end: Int)

/** Where the pieces of [text] lie. */
internal fun pieceRanges(text: String): List<PieceRange> {
    val pieces = mutableListOf<PieceRange>()
    var start = 0
    while (start >= 0) {
        val feed = lastFeedOfPiece(text, start)
        val cut = if (feed >= 0) feed else longLineCut(text, start)
        pieces += PieceRange(start, cut)
        start = when {
            cut == text.length -> -1
            feed >= 0 -> cut + 1
            else -> cut
        }
    }
    return pieces
}

/** The line feed that ends the piece from [start], or the end of the text, or -1 when its first line is too long. */
private fun lastFeedOfPiece(text: String, start: Int): Int {
    val limit = minOf(text.length, start + PIECE_CHARS)
    var end = -1
    var lines = 0
    var index = start
    while (index < limit && lines < PIECE_LINES) {
        if (text[index] == '\n') {
            end = index
            lines++
        }
        index++
    }
    return if (index == text.length && lines < PIECE_LINES) text.length else end
}

private fun longLineCut(text: String, start: Int): Int {
    val cut = start + PIECE_CHARS
    return if (text[cut - 1].isHighSurrogate() && text[cut].isLowSurrogate()) cut - 1 else cut
}
