package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MANY = 10_000

class DiffTest {
    private fun signs(lines: List<DiffLine>): String = lines.joinToString("") {
        when (it.kind) {
            DiffLineKind.Context -> " "
            DiffLineKind.Added -> "+"
            DiffLineKind.Removed -> "-"
            DiffLineKind.Note -> "@"
        }
    }

    private fun texts(lines: List<DiffLine>): List<String> = lines.map { it.text.text }

    private fun changed(line: DiffLine): String? = line.changed?.let { line.text.text.substring(it.start, it.end) }

    @Test
    fun theLinesOfAPatchCarryTheNumbersOfTheirOwnFile() {
        val lines = diffLines(
            listOf(DiffHunk(9, 9, listOf(" a", "-b", "+c", "+d", " e")), DiffHunk(40, 41, listOf("+f"))),
        )
        assertEquals(" -++ @+", signs(lines))
        assertEquals(listOf(9, 10, 10, 11, 12, null, 41), lines.map { it.number })
        assertEquals(listOf("a", "b", "c", "d", "e", "", "f"), texts(lines))
    }

    @Test
    fun aPatchWithoutAPlaceHasNoNumbers() {
        assertEquals(listOf(null, null), diffLines(listOf(DiffHunk(null, null, listOf("-a", "+b")))).map { it.number })
        assertEquals(emptyList(), diffLines(emptyList<DiffHunk>()))
    }

    @Test
    fun onlyTheWordsThatChangedAreMarked() {
        val (old, new) = diffLines(listOf(DiffHunk(1, 1, listOf("-val size = 12", "+val sizes = 120"))))
        assertEquals("size = 12", changed(old))
        assertEquals("sizes = 120", changed(new))
        val (short, long) = diffLines(listOf(DiffHunk(1, 1, listOf("-call(a)", "+call(a, b)"))))
        assertNull(changed(short))
        assertEquals(", b", changed(long))
    }

    @Test
    fun linesWithNothingInCommonHaveNoMarkAndAPairIsNeverSplit() {
        assertEquals(listOf(null, null), diffLines(listOf(DiffHunk(1, 1, listOf("-  a", "+  b")))).map(::changed))
        val (old, new) = diffLines(listOf(DiffHunk(1, 1, listOf("-x \ud83d\ude00", "+x \ud83d\ude01"))))
        assertEquals("\ud83d\ude00", changed(old))
        assertEquals("\ud83d\ude01", changed(new))
    }

    @Test
    fun theNthRemovedLineIsComparedWithTheNthAddedOne() {
        val lines = diffLines(listOf(DiffHunk(1, 1, listOf("-a 1", "-b 1", "+a 2", " c", "+d 1"))))
        assertEquals(listOf("1", null, "2", null, null), lines.map(::changed))
    }

    @Test
    fun hiddenCharactersAreSeenAndTheMarkFollowsThem() {
        val (old, new) = diffLines(listOf(DiffHunk(1, 1, listOf("-\u202ea 1", "+\u202ea 2"))))
        assertEquals("""\u202Ea 1""", old.text.text)
        assertEquals("1", changed(old))
        assertEquals("2", changed(new))
    }

    @Test
    fun aCarriageReturnIsSeenOnlyWhereItIsNotTheLineEndingOfTheFile() {
        assertEquals(listOf("a", "b"), texts(diffLines(listOf(DiffHunk(1, 1, listOf("-a\r", "+b\r"))))))
        assertEquals(listOf("""a\u000D""", "a"), texts(diffLines(listOf(DiffHunk(1, 1, listOf("-a\r", "+a"))))))
    }

    @Test
    fun anEditKeepsThreeUnchangedLinesOnEachSide() {
        val hunk = TextEdit(
            before = listOf("1", "2", "3", "4", "old", "5", "6", "7", "8").joinToString("\n"),
            after = listOf("1", "2", "3", "4", "new", "more", "5", "6", "7", "8").joinToString("\n"),
            start = 1,
        ).toHunk()
        assertEquals(DiffHunk(2, 2, listOf(" 2", " 3", " 4", "-old", "+new", "+more", " 5", " 6", " 7")), hunk)
        assertEquals(DiffStat(2, 1), diffStat(listOf(hunk)))
    }

    @Test
    fun anEditCanCreateDeleteRepeatOrDoNothing() {
        assertEquals(DiffHunk(1, 1, listOf("+a", "+")), TextEdit("", "a\n\n", start = 1).toHunk())
        assertEquals(DiffHunk(null, null, listOf("-a")), TextEdit("a", "").toHunk())
        assertEquals(listOf(" a", "+a"), TextEdit("a", "a\na").toHunk().lines)
        assertEquals(DiffStat(0, 0), diffStat(listOf(TextEdit("a", "a").toHunk())))
        assertEquals(emptyList(), TextEdit("", "").toHunk().lines)
    }

    @Test
    fun aUnifiedDiffIsReadByTheCountsOfItsHunks() {
        val diff = listOf(
            "diff --git a/f b/f", "--- a/f", "+++ b/f",
            "@@ -3,2 +3,2 @@ fun x()", " a", "--- b", "+++ c", """\ No newline at end of file""",
            "@@ -9 +9 @@", "-d", "+e", "diff --git a/g b/g",
        ).joinToString("\n")
        val lines = diffLines(diff)
        assertEquals("@@@@ -+@@-+@", signs(lines))
        assertEquals(listOf(3, 4, 4), lines.subList(4, 7).map { it.number })
        assertEquals(listOf("-- b", "++ c"), texts(lines).subList(5, 7))
        assertEquals(listOf(9, 9), lines.subList(9, 11).map { it.number })
    }

    @Test
    fun aTextWithoutAHunkHeaderIsReadByItsSigns() {
        assertEquals("@@-+ ", signs(diffLines(listOf("--- a", "+++ b", "-x", "+y", " z", "").joinToString("\n"))))
        assertEquals(" ", signs(diffLines("plain")))
        assertEquals(emptyList(), diffLines(""))
    }

    @Test
    fun aHunkThatLiesAboutItsSizeStillShowsEveryLine() {
        assertEquals("@+@", signs(diffLines("@@ -0,0 +1 @@\n+a\n+b")))
        assertEquals("@+ ", signs(diffLines("@@ -1,99999999999 +1,99999999999 @@\n+a\ndiff --git")))
    }

    @Test
    fun aLongDiffIsReadWhole() {
        val lines = diffLines(listOf(DiffHunk(1, 1, List(MANY) { "-a $it" } + List(MANY) { "+b $it" })))
        assertEquals(2 * MANY, lines.size)
        assertTrue(lines.all { it.number != null })
    }
}
