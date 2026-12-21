package com.vibeskoding.familiar.adapter.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AttachIdTest {
    @Test
    fun readsTheIdOfTypicalOutput() {
        assertEquals("99ee0aa8", attachIdFrom("note: woke session\n  claude attach 99ee0aa8    open in this terminal"))
    }

    @Test
    fun noTextAndNoIdGiveNull() {
        assertNull(attachIdFrom(null))
        assertNull(attachIdFrom(""))
        assertNull(attachIdFrom("claude attach"))
        assertNull(attachIdFrom("claude attach "))
    }

    @Test
    fun theLengthLimitsAreSixAndSixtyFour() {
        assertNull(attachIdFrom("claude attach " + "a".repeat(5)))
        assertEquals("a".repeat(6), attachIdFrom("claude attach " + "a".repeat(6)))
        assertEquals("a".repeat(64), attachIdFrom("claude attach " + "a".repeat(64)))
        assertNull(attachIdFrom("claude attach " + "a".repeat(65)))
    }

    @Test
    fun onlyLowerCaseHexDigitsCount() {
        assertNull(attachIdFrom("claude attach ABCDEF12"))
        assertNull(attachIdFrom("claude attach ghijklmn"))
    }

    @Test
    fun theIdMustEndAtAWordBoundaryInTheAsciiSense() {
        assertEquals("99ee0aa8", attachIdFrom("claude attach 99ee0aa8."))
        assertEquals("99ee0aa8", attachIdFrom("claude attach 99ee0aa8\u00e9"))
        assertEquals("99ee0aa8", attachIdFrom("claude attach 99ee0aa8\u65e5"))
        assertNull(attachIdFrom("claude attach 99ee0aa8zzz"))
        assertNull(attachIdFrom("claude attach 99ee0aa8_"))
        assertNull(attachIdFrom("claude attach 99ee0aa8Z"))
    }

    @Test
    fun theFirstValidIdWins() {
        assertEquals("aaaaaaaa", attachIdFrom("claude attach aaaaaaaa then claude attach bbbbbbbb"))
        assertEquals("123456", attachIdFrom("claude attach abc then claude attach 123456"))
    }

    @Test
    fun theSeparatorMustBeOneSpace() {
        assertNull(attachIdFrom("claude  attach 99ee0aa8"))
        assertNull(attachIdFrom("Claude attach 99ee0aa8"))
    }
}
