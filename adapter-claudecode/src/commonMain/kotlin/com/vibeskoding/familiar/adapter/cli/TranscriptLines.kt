package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteFiles

private const val KIB = 1024
private const val LINE_FEED: Byte = 0x0a

/** What one read asks for (plan section 6.3). */
internal const val READ_BYTES: Int = 256 * KIB

/**
 * Longest line that is read into memory. One line is one JSON document that must be parsed whole, so a larger one (a
 * pasted picture, a huge tool result) could exhaust the memory of a phone; it is reported as [TranscriptLine.Large].
 */
internal const val LONGEST_LINE_BYTES: Int = 1024 * KIB

/** How much of a [TranscriptLine.Large] is read, to tell what it is. */
internal const val HEAD_BYTES: Int = 2 * KIB

/** A complete line of the file, from the byte [offset]. */
internal sealed interface TranscriptLine {
    val offset: Long

    data class Whole(override val offset: Long, val text: String) : TranscriptLine

    data class Large(override val offset: Long, val bytes: Long, val head: String) : TranscriptLine
}

/** The lines from the byte [start] to where the page was asked to end. */
internal data class LinePage(val start: Long, val lines: List<TranscriptLine>)

/** The lines that end before the byte [end], which lies just after the last of them. */
internal data class LinesAhead(val lines: List<TranscriptLine>, val end: Long)

/**
 * Reads the append-only file [path] backwards by whole lines. The end of a page and its [LinePage.start] always lie
 * just after a line feed, so pages join without a gap or an overlap. A last line without a line feed may still be in
 * the writer's hands and is left out. Time O(bytes of the page); memory O([READ_BYTES] + [LONGEST_LINE_BYTES]).
 */
internal class TranscriptLines(private val files: RemoteFiles, private val path: String) {
    /** Where the newest page of the first [size] bytes ends: just after their last line feed. */
    suspend fun endWithin(size: Long): Outcome<Long, FileError> = lineStart(size)

    /** The first [length] bytes as text, which tells one file from another. */
    suspend fun head(length: Int): Outcome<String, FileError> = range(0L, length.toLong()).map { it.decodeToString() }

    /**
     * The next lines from [start], the start of a line, within the first [until] bytes: as many as one read completes,
     * so call again while the end moves. Nothing when the rest is the start of a line that is still being written.
     */
    suspend fun linesFrom(start: Long, until: Long): Outcome<LinesAhead, FileError> {
        val held = ArrayDeque<ByteArray>()
        var from = start
        var ahead: Outcome<LinesAhead, FileError>? = null
        while (ahead == null) {
            val to = (from + READ_BYTES).coerceAtMost(until)
            ahead = when (val read = range(from, to)) {
                is Outcome.Failure -> read

                is Outcome.Success -> {
                    held.addLast(read.value)
                    completed(held, start, to) ?: when {
                        to == until -> Outcome.Success(LinesAhead(emptyList(), start))
                        to - start > LONGEST_LINE_BYTES -> largeLineAhead(start, to, until)
                        else -> null
                    }
                }
            }
            from = to
        }
        return ahead
    }

    /** The lines in [held], the bytes from [start] to [to], when the newest piece completes one. */
    private fun completed(held: ArrayDeque<ByteArray>, start: Long, to: Long): Outcome<LinesAhead, FileError>? {
        val feed = held.last().lastIndexOf(LINE_FEED)
        return if (feed < 0) {
            null
        } else {
            val end = to - held.last().size + feed + 1
            Outcome.Success(LinesAhead(pageOf(joined(held, skip = 0), start).lines, end))
        }
    }

    /** The line from [start] that goes on after [from]; its bytes are passed over, not kept. */
    private suspend fun largeLineAhead(start: Long, from: Long, until: Long): Outcome<LinesAhead, FileError> {
        var next = from
        while (next < until) {
            val to = (next + READ_BYTES).coerceAtMost(until)
            val bytes = when (val read = range(next, to)) {
                is Outcome.Failure -> return read
                is Outcome.Success -> read.value
            }
            val feed = bytes.indexOf(LINE_FEED)
            if (feed >= 0) return largeLine(start, next + feed + 1).map { LinesAhead(it.lines, next + feed + 1) }
            next = to
        }
        return Outcome.Success(LinesAhead(emptyList(), start))
    }

    /** At least one line that ends at [end], unless [end] is the start of the file. */
    suspend fun pageBefore(end: Long): Outcome<LinePage, FileError> {
        val held = ArrayDeque<ByteArray>()
        var from = end
        var page: Outcome<LinePage, FileError>? = null
        while (page == null) {
            val until = from
            from = (until - READ_BYTES).coerceAtLeast(0L)
            page = when (val read = range(from, until)) {
                is Outcome.Failure -> read

                is Outcome.Success -> {
                    held.addFirst(read.value)
                    finished(held, from, end)
                }
            }
        }
        return page
    }

    /** The page when the bytes [held], from [from] to [end], reach the start of a line; `null` to read on. */
    private suspend fun finished(held: ArrayDeque<ByteArray>, from: Long, end: Long): Outcome<LinePage, FileError>? {
        val oldest = held.first()
        // The last byte of the page is the line feed of its last line, not the start of a line.
        val searched = if (held.size == 1) oldest.size - 1 else oldest.size
        val feed = (0 until searched).firstOrNull { oldest[it] == LINE_FEED } ?: -1
        return when {
            from == 0L -> Outcome.Success(pageOf(joined(held, skip = 0), start = 0L))
            feed >= 0 -> Outcome.Success(pageOf(joined(held, feed + 1), from + feed + 1))
            end - from > LONGEST_LINE_BYTES -> lineStart(from).flatMap { largeLine(it, end) }
            else -> null
        }
    }

    private fun pageOf(bytes: ByteArray, start: Long): LinePage {
        val lines = mutableListOf<TranscriptLine>()
        var lineStart = 0
        for (index in bytes.indices) {
            if (bytes[index] == LINE_FEED) {
                if (index > lineStart) lines += lineOf(bytes, lineStart, index, start + lineStart)
                lineStart = index + 1
            }
        }
        return LinePage(start, lines)
    }

    private fun lineOf(bytes: ByteArray, from: Int, until: Int, offset: Long): TranscriptLine {
        val length = until - from
        return if (length > LONGEST_LINE_BYTES) {
            TranscriptLine.Large(offset, length.toLong(), bytes.decodeToString(from, from + HEAD_BYTES))
        } else {
            TranscriptLine.Whole(offset, bytes.decodeToString(from, until))
        }
    }

    /** The page of the one line from [start] to its line feed, just before [end]. Only its head is read. */
    private suspend fun largeLine(start: Long, end: Long): Outcome<LinePage, FileError> =
        range(start, start + HEAD_BYTES).map { head ->
            LinePage(start, listOf(TranscriptLine.Large(start, end - start - 1, head.decodeToString())))
        }

    /** The position just after the last line feed before [position], 0 when there is none. */
    private suspend fun lineStart(position: Long): Outcome<Long, FileError> {
        var from = position
        var start: Outcome<Long, FileError>? = if (position == 0L) Outcome.Success(0L) else null
        while (start == null) {
            val until = from
            from = (until - READ_BYTES).coerceAtLeast(0L)
            start = when (val read = range(from, until)) {
                is Outcome.Failure -> read
                is Outcome.Success -> afterLastFeed(read.value, from)
            }
        }
        return start
    }

    private fun afterLastFeed(bytes: ByteArray, from: Long): Outcome<Long, FileError>? {
        val feed = bytes.lastIndexOf(LINE_FEED)
        return if (feed >= 0 || from == 0L) Outcome.Success(from + feed + 1) else null
    }

    /** Exactly the bytes from [from] until [until]; fewer means that the file was replaced by a shorter one. */
    private suspend fun range(from: Long, until: Long): Outcome<ByteArray, FileError> {
        val length = (until - from).toInt()
        return files.read(path, from, length).flatMap {
            if (it.size == length) Outcome.Success(it) else Outcome.Failure(FileError.Changed)
        }
    }

    private fun joined(pieces: ArrayDeque<ByteArray>, skip: Int): ByteArray {
        val all = ByteArray(pieces.sumOf { it.size } - skip)
        var at = 0
        pieces.forEachIndexed { index, piece ->
            val first = if (index == 0) skip else 0
            piece.copyInto(all, at, first)
            at += piece.size - first
        }
        return all
    }
}
