package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.map
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteFiles
import com.vibeskoding.familiar.host.transcript.ConversationLines
import com.vibeskoding.familiar.host.transcript.ConversationPage
import com.vibeskoding.familiar.host.transcript.ConversationUpdate
import com.vibeskoding.familiar.host.transcript.PageCursor
import com.vibeskoding.familiar.host.transcript.TailMark
import kotlinx.coroutines.flow.FlowCollector

private const val KIB = 1024L

/** How much of its start identifies a transcript (plan section 6.3). */
internal const val FINGERPRINT_BYTES: Long = 4L * KIB

/**
 * After a gap larger than this (the phone was away for long) the newest page is opened again instead: the person pays
 * for the mobile data, and what lies between is read when they scroll there.
 */
internal const val LONGEST_CATCH_UP_BYTES: Long = 4L * KIB * KIB

private val NO_LINES = ConversationLines(emptyList(), emptyMap())

private typealias Updates = FlowCollector<Outcome<ConversationUpdate, HostError>>

/** How the lines of a transcript are seen: [TranscriptSource.view]. */
internal typealias LinesView = (List<TranscriptLine>) -> ConversationLines

/**
 * Turns sightings of a transcript into updates, its lines seen as [view] does. It belongs to one collector; [mark] is
 * how far that one is.
 */
internal class TranscriptTail(mark: TailMark?, private val view: LinesView) {
    var mark: TailMark? = mark
        private set

    /** Whether the file was compared with [mark] over this connection; it may have been replaced before. */
    private var isChecked = false

    /** The connection is new: the next sighting is compared with [mark] and answered even when nothing was written. */
    fun reconnected() {
        isChecked = false
    }

    /** Emits to [updates] what [seen] adds to [mark]; returns why not all of it was read, or `null`. O(new bytes). */
    suspend fun advance(files: RemoteFiles, seen: TranscriptSighting, updates: Updates): FileError? {
        val lines = TranscriptLines(files, seen.path)
        return when (val known = knownIn(lines, seen)) {
            is Outcome.Failure -> known.error

            is Outcome.Success -> {
                val from = known.value
                val isFar = from != null && seen.size - from.end > LONGEST_CATCH_UP_BYTES
                if (from == null || isFar) open(lines, seen, isFar, updates) else grow(lines, from, seen.size, updates)
            }
        }
    }

    /** [mark] in the file of [seen], or `null` when that is another conversation than the one read so far. */
    private suspend fun knownIn(lines: TranscriptLines, seen: TranscriptSighting): Outcome<TailMark?, FileError> {
        val known = mark
        val isSameFile = isChecked && known?.path == seen.path && known.file == seen.file
        return when {
            known == null || seen.size < known.end -> Outcome.Success(null)

            isSameFile -> Outcome.Success(known)

            else -> lines.fingerprint(known.end).map { head ->
                known.copy(path = seen.path, file = seen.file).takeIf { head == known.head }
            }
        }
    }

    private suspend fun open(
        lines: TranscriptLines,
        seen: TranscriptSighting,
        continues: Boolean,
        updates: Updates,
    ): FileError? {
        val opened = lines.endWithin(seen.size).flatMap { end ->
            lines.fingerprint(end).flatMap { head ->
                lines.conversationPage(PageCursor(seen.path, end), view).map { page ->
                    ConversationUpdate.Opened(page, continues, TailMark(seen.path, seen.file, end, head))
                }
            }
        }
        return tell(opened, updates)
    }

    private suspend fun grow(lines: TranscriptLines, from: TailMark, size: Long, updates: Updates): FileError? {
        var at = from
        var isTold = isChecked
        while (at.end < size) {
            val grown = when (val next = after(lines, at, size)) {
                is Outcome.Failure -> return next.error
                is Outcome.Success -> next.value
            }
            // What is left is the start of a line that is still being written.
            if (grown.mark.end == at.end) break
            tell(Outcome.Success(grown), updates)
            at = grown.mark
            isTold = grown.isCurrent
        }
        return if (isTold) null else tell(Outcome.Success(ConversationUpdate.Grown(NO_LINES, true, at)), updates)
    }

    private suspend fun after(
        lines: TranscriptLines,
        at: TailMark,
        size: Long,
    ): Outcome<ConversationUpdate.Grown, FileError> = lines.linesFrom(at.end, size).flatMap { ahead ->
        // The fingerprint grows with the file until it has its full length.
        val isWhole = at.end >= FINGERPRINT_BYTES || ahead.end == at.end
        val head = if (isWhole) Outcome.Success(at.head) else lines.fingerprint(ahead.end)
        head.map {
            val mark = at.copy(end = ahead.end, head = it)
            ConversationUpdate.Grown(view(ahead.lines), isCurrent = ahead.end == size, mark)
        }
    }

    private suspend fun tell(update: Outcome<ConversationUpdate, FileError>, updates: Updates): FileError? =
        when (update) {
            is Outcome.Failure -> update.error

            is Outcome.Success -> {
                isChecked = true
                mark = update.value.mark
                updates.emit(update)
                null
            }
        }
}

private suspend fun TranscriptLines.fingerprint(end: Long): Outcome<String, FileError> =
    head(minOf(end, FINGERPRINT_BYTES).toInt())

/** The page that ends at [cursor], as the conversation it holds. */
internal suspend fun TranscriptLines.conversationPage(
    cursor: PageCursor,
    view: LinesView,
): Outcome<ConversationPage, FileError> = pageBefore(cursor.end).map { page ->
    ConversationPage(view(page.lines), if (page.start > 0L) cursor.copy(end = page.start) else null)
}
