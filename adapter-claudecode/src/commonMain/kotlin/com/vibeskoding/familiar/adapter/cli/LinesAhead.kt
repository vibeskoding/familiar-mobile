package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.files.FileError

/** The lines that end before the byte [end], which lies just after the last of them. */
internal data class LinesAhead(val lines: List<TranscriptLine>, val end: Long)

/**
 * The next lines from [start], the start of a line, within the first [until] bytes: as many as one read completes, so
 * call again while the end moves. Nothing when the rest is the start of a line that is still being written.
 */
internal suspend fun TranscriptLines.linesFrom(start: Long, until: Long): Outcome<LinesAhead, FileError> {
    val held = ArrayDeque<ByteArray>()
    var from = start
    var ahead: Outcome<LinesAhead, FileError>? = null
    while (ahead == null) {
        val to = (from + READ_BYTES).coerceAtMost(until)
        ahead = when (val read = range(from, to)) {
            is Outcome.Failure -> read

            is Outcome.Success -> {
                held.addLast(read.value)
                completed(held, start, to)?.let { Outcome.Success(it) } ?: when {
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
private fun completed(held: ArrayDeque<ByteArray>, start: Long, to: Long): LinesAhead? {
    val feed = held.last().lastIndexOf(LINE_FEED)
    val end = to - held.last().size + feed + 1
    return if (feed < 0) null else LinesAhead(pageOf(joined(held, skip = 0), start).lines, end)
}

/** The line from [start] that goes on after [from]; its bytes are passed over, not kept. */
private suspend fun TranscriptLines.largeLineAhead(
    start: Long,
    from: Long,
    until: Long,
): Outcome<LinesAhead, FileError> = nextFeed(from, until).flatMap { feed ->
    if (feed == null) {
        Outcome.Success(LinesAhead(emptyList(), start))
    } else {
        largeLine(start, feed + 1).map { LinesAhead(it.lines, feed + 1) }
    }
}

/** The first line feed from the byte [from] on, or `null` when there is none before [until]. */
private suspend fun TranscriptLines.nextFeed(from: Long, until: Long): Outcome<Long?, FileError> {
    var next = from
    var found: Outcome<Long?, FileError>? = null
    while (found == null && next < until) {
        val at = next
        next = (at + READ_BYTES).coerceAtMost(until)
        found = when (val read = range(at, next)) {
            is Outcome.Failure -> read
            is Outcome.Success -> read.value.indexOf(LINE_FEED).takeIf { it >= 0 }?.let { Outcome.Success(at + it) }
        }
    }
    return found ?: Outcome.Success(null)
}
