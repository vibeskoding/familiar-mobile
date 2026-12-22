package com.vibeskoding.familiar.adapter.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProjectDirsTest {
    @Test
    fun everyCharacterOutsideAsciiAlphanumericsBecomesADash() {
        assertEquals("-w-repo--cache-x-y", encodeProjectDir("/w/repo/.cache/x_y"))
        assertEquals("C--Users-x-p", encodeProjectDir("""C:\Users\x\p"""))
        assertEquals("abc123XYZ", encodeProjectDir("abc123XYZ"))
        assertEquals("a-b", encodeProjectDir("a b"))
    }

    @Test
    fun emptyAndRootAreHandled() {
        assertEquals("", encodeProjectDir(""))
        assertEquals("-", encodeProjectDir("/"))
    }

    @Test
    fun theBoundariesOfTheAlphabetAreExact() {
        assertEquals("-0-9-A-Z-a-z-", encodeProjectDir("/0:9@A[Z`a{z\u007f"))
    }

    @Test
    fun aCharacterOutsideTheBasicMultilingualPlaneGivesTwoDashes() {
        assertEquals("-w---", encodeProjectDir("/w/\uD83D\uDE00"))
        assertEquals("-w------", encodeProjectDir("/w/\u00fc-\u65e5\u672c\u8a9e"))
    }

    @Test
    fun theFirstCwdWithTheEncodingWins() {
        val cwds = listOf("/w/repo", "/w/repo/.cache/x_y", "C:\\Users\\x")
        assertEquals("/w/repo/.cache/x_y", cwdForProjectDir("-w-repo--cache-x-y", cwds))
        assertEquals("/w/a.b", cwdForProjectDir("-w-a-b", listOf("/w/a.b", "/w/a-b")))
        assertEquals("/w/a-b", cwdForProjectDir("-w-a-b", listOf("/w/a-b", "/w/a.b")))
    }

    @Test
    fun noMatchAndEmptyListGiveNull() {
        assertNull(cwdForProjectDir("-w-other", listOf("/w/repo")))
        assertNull(cwdForProjectDir("-w-repo", emptyList()))
        assertNull(cwdForProjectDir("", listOf("/w/repo")))
    }

    @Test
    fun anEmptyNameMatchesAnEmptyCwd() {
        assertEquals("", cwdForProjectDir("", listOf("/w", "")))
    }

    @Test
    fun caseMattersUnlessFolded() {
        val windows = listOf("""C:\Users\x\p""")
        assertNull(cwdForProjectDir("c--Users-x-p", windows))
        assertEquals(windows[0], cwdForProjectDir("c--Users-x-p", windows, CaseSensitivity.Insensitive))
        assertEquals("/W/Repo", cwdForProjectDir("-w-repo", listOf("/w/other", "/W/Repo"), CaseSensitivity.Insensitive))
        assertNull(cwdForProjectDir("-w-repo", listOf("/W/Repo"), CaseSensitivity.Sensitive))
    }

    @Test
    fun foldingDoesNotMatchADifferentName() {
        assertNull(cwdForProjectDir("C--Users-x-p", listOf("""C:\Users\x\p2"""), CaseSensitivity.Insensitive))
    }
}
