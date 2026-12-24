package com.vibeskoding.familiar.core.document

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AlignLinesTest {
    private fun align(old: String, new: String) = alignLines(old.toLines(), new.toLines()).toList()

    /** One character is one line. */
    private fun String.toLines() = map(Char::toString)

    @Test
    fun equalTextsMatchLineByLine() {
        assertEquals(listOf(0, 1, 2), align("abc", "abc"))
        assertEquals(emptyList(), align("", ""))
        assertEquals(emptyList(), align("abc", ""))
        assertEquals(listOf(-1, -1), align("", "ab"))
    }

    @Test
    fun oneChangedLineIsTheOnlyNewOne() {
        assertEquals(listOf(0, -1, 2), align("abc", "axc"))
        assertEquals(listOf(0, 1, -1, 2), align("abc", "abxc"))
        assertEquals(listOf(0, 2), align("abc", "ac"))
    }

    @Test
    fun changesInTwoPlacesKeepWhatIsBetweenThem() {
        assertEquals(listOf(-1, 1, 2, 3, -1), align("abcde", "xbcdy"))
        assertEquals(listOf(0, -1, 1, 2, 4), align("abcde", "axbce"))
    }

    @Test
    fun repeatedLinesMatchAroundAnUniqueOne() {
        assertEquals(listOf(0, 1, 2, 3, 4), align("..a..", "..a.."))
        assertEquals(listOf(-1, 0, 1, 2, 3, 4), align("..a..", "x..a.."))
    }

    @Test
    fun aMovedLineNeverRunsBackwards() {
        val matches = align("abcdef", "fabcde").filter { it >= 0 }
        assertEquals(matches.sorted(), matches)
        assertEquals(listOf(0, 1, 2, 3, 4), matches)
    }

    @Test
    fun everyMatchIsAnEqualLineAndOnlyRises() {
        val random = Random(7)
        repeat(300) {
            val old = List(random.nextInt(30)) { "abcdefgh"[random.nextInt(8)].toString() }
            val new = List(random.nextInt(30)) { "abcdefgh"[random.nextInt(8)].toString() }
            val matches = alignLines(old, new)
            matches.forEachIndexed { index, origin -> if (origin >= 0) assertEquals(old[origin], new[index]) }
            val used = matches.filter { origin -> origin >= 0 }
            assertTrue(used.zipWithNext().all { (a, b) -> a < b })
        }
    }

    @Test
    fun aLargeTextWithoutAnyEqualLineEnds() {
        val old = List(100_000) { "old $it" }
        val new = List(100_000) { "new $it" }
        assertTrue(alignLines(old, new).all { it == -1 })
    }
}
