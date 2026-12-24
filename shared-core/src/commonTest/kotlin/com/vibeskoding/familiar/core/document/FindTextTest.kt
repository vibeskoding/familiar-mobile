package com.vibeskoding.familiar.core.document

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FindTextTest {
    @Test
    fun theNextMatchStartsAtThePlaceOrAfterIt() {
        assertEquals(0..1, nextMatch("ab ab", "ab", 0))
        assertEquals(3..4, nextMatch("ab ab", "ab", 1))
    }

    @Test
    fun theSearchGoesOnAtTheStart() {
        assertEquals(0..1, nextMatch("ab cd", "ab", 4))
        assertEquals(0..1, nextMatch("ab", "ab", 2))
    }

    @Test
    fun caseDoesNotMatter() {
        assertEquals(1..3, nextMatch("xABc", "abC", 0))
    }

    @Test
    fun nothingToFindGivesNothing() {
        assertNull(nextMatch("abc", "", 0))
        assertNull(nextMatch("abc", "d", 0))
        assertNull(nextMatch("", "a", 0))
    }
}
