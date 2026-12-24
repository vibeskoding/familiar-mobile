package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.files.FileError
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val SEED = 20_261_224

class TranscriptLinesTest {
    /** Every line of [file], read page by page from the end, oldest first, and the start of each page. */
    private suspend fun readAll(file: TranscriptFile): Pair<List<TranscriptLine>, List<Long>> {
        val reader = TranscriptLines(file, TRANSCRIPT)
        val lines = ArrayDeque<TranscriptLine>()
        val starts = mutableListOf<Long>()
        var end = checkNotNull(reader.endWithin(file.content.size.toLong()).getOrNull())
        while (end > 0L) {
            val page = checkNotNull(reader.pageBefore(end).getOrNull())
            assertTrue(page.start < end, "a page moves towards the start")
            lines.addAll(0, page.lines)
            starts += page.start
            end = page.start
        }
        assertEquals(lines.toList(), readForwards(file), "both directions give the same lines")
        return lines to starts
    }

    private suspend fun readForwards(file: TranscriptFile): List<TranscriptLine> {
        val reader = TranscriptLines(file, TRANSCRIPT)
        val size = file.content.size.toLong()
        val lines = mutableListOf<TranscriptLine>()
        var at = 0L
        while (at < size) {
            val ahead = checkNotNull(reader.linesFrom(at, size).getOrNull())
            if (ahead.end == at) return lines
            lines += ahead.lines
            at = ahead.end
        }
        return lines
    }

    private suspend fun textsOf(content: String): List<String> =
        readAll(TranscriptFile(content)).first.map { assertIs<TranscriptLine.Whole>(it).text }

    private fun fileOf(vararg lines: String): String = lines.joinToString("") { "$it\n" }

    @Test
    fun wholeLinesAreReadAndAnUnfinishedLastLineIsLeftOut() = runTest {
        assertEquals(emptyList(), textsOf(""))
        assertEquals(emptyList(), textsOf("unfinished"))
        assertEquals(listOf("a"), textsOf("a\n"))
        assertEquals(listOf("a", "b"), textsOf(fileOf("a", "", "b") + "unfinished"))
        assertEquals(emptyList(), textsOf(fileOf("", "", "")))
    }

    @Test
    fun pagesJoinWithoutAGapOrARepeatForLinesOfAnyLength() = runTest {
        val random = Random(SEED)
        repeat(20) { round ->
            val lines = List(60) { "$round-$it-" + "\u00e9".repeat(random.nextInt(READ_BYTES / 10)) }
            val file = TranscriptFile(lines.joinToString("") { "$it\n" })
            val (read, starts) = readAll(file)
            assertEquals(lines, read.map { assertIs<TranscriptLine.Whole>(it).text })
            val offsets = lines.runningFold(0L) { at, line -> at + line.encodeToByteArray().size + 1 }
            assertEquals(offsets.dropLast(1), read.map { it.offset })
            assertTrue(starts.size > 1, "the content spans several pages")
        }
    }

    @Test
    fun aLineFeedAtTheEdgeOfAReadIsFound() = runTest {
        for (length in READ_BYTES - 2..READ_BYTES + 1) {
            assertEquals(listOf("first", "x".repeat(length)), textsOf("first\n" + "x".repeat(length) + "\n"))
        }
    }

    @Test
    fun aLineOfTheLimitIsWholeAndOneByteMoreIsLarge() = runTest {
        val limit = "x".repeat(LONGEST_LINE_BYTES)
        assertEquals(listOf("a", limit, "b"), textsOf(fileOf("a", limit, "b")))
        val (lines) = readAll(TranscriptFile(fileOf("a", limit + "x", "b")))
        assertEquals(
            TranscriptLine.Large(2L, LONGEST_LINE_BYTES + 1L, "x".repeat(HEAD_BYTES)),
            lines[1],
        )
        assertEquals(3, lines.size)
    }

    @Test
    fun aVeryLargeLineIsNamedAndTheLinesAroundItAreRead() = runTest {
        for (first in listOf("", "a\n")) {
            val (lines) = readAll(TranscriptFile(first + "y".repeat(LONGEST_LINE_BYTES * 3) + "\nb\n"))
            val large = lines.filterIsInstance<TranscriptLine.Large>().single()
            assertEquals(first.length.toLong(), large.offset)
            assertEquals(LONGEST_LINE_BYTES * 3L, large.bytes)
            assertEquals(TranscriptLine.Whole(large.offset + large.bytes + 1, "b"), lines.last())
        }
    }

    @Test
    fun aFileSmallerThanOneReadIsOnePage() = runTest {
        val (lines, starts) = readAll(TranscriptFile(fileOf("a", "b", "c")))
        assertEquals(3, lines.size)
        assertEquals(listOf(0L), starts)
    }

    @Test
    fun theNewestPageOfALargeFileReadsOnlyItsEnd() = runTest {
        val file = TranscriptFile("0123456789\n".repeat(READ_BYTES))
        val reader = TranscriptLines(file, TRANSCRIPT)
        reader.pageBefore(checkNotNull(reader.endWithin(file.content.size.toLong()).getOrNull()))
        assertTrue(file.bytesRead <= 2L * READ_BYTES)
    }

    @Test
    fun aFileThatShrankOrCannotBeReadIsATypedError() = runTest {
        val shrunk = TranscriptFile("a\n")
        assertEquals(Outcome.Failure(FileError.Changed), TranscriptLines(shrunk, TRANSCRIPT).endWithin(100L))
        assertEquals(Outcome.Failure(FileError.Changed), TranscriptLines(shrunk, TRANSCRIPT).pageBefore(50L))
        val refused = TranscriptFile("a\n").apply { refusal = FileError.NotAllowed }
        assertEquals(Outcome.Failure(FileError.NotAllowed), TranscriptLines(refused, TRANSCRIPT).endWithin(100L))
    }

    @Test
    fun bytesThatAreNotTextNeverFail() = runTest {
        val file = TranscriptFile(byteArrayOf(-1, -2, 0, 10))
        assertEquals(1, readAll(file).first.size)
    }
}
