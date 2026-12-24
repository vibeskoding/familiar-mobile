package com.vibeskoding.familiar.core.approval

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TapGuardTest {
    private val opened = 10_000L
    private val guard = TapGuard(opened)

    @Test
    fun aPressCountsOnlyAfterTheScreenStoodStill() {
        assertFalse(guard.accepts(opened))
        assertFalse(TapGuard(opened).accepts(opened + 499))
        assertTrue(TapGuard(opened).accepts(opened + 500))
    }

    @Test
    fun aCardThatMovesStartsTheWaitAgain() {
        guard.cardsMoved(opened + 5_000)
        assertFalse(TapGuard(opened).apply { cardsMoved(opened + 5_000) }.accepts(opened + 5_499))
        assertTrue(guard.accepts(opened + 5_500))
    }

    @Test
    fun theSecondTapOfADoubleTapAnswersNothing() {
        assertTrue(guard.accepts(opened + 1_000))
        assertFalse(guard.accepts(opened + 1_299))
        assertTrue(TapGuard(opened).apply { accepts(opened + 1_000) }.accepts(opened + 1_300))
    }

    @Test
    fun aDroppedPressStartsTheWaitAgain() {
        assertFalse(guard.accepts(opened + 400))
        assertFalse(guard.accepts(opened + 899))
        assertFalse(guard.accepts(opened + 1_398))
        assertTrue(guard.accepts(opened + 1_898))
    }

    @Test
    fun anOlderChangeDoesNotShortenTheWait() {
        guard.cardsMoved(opened + 2_000)
        guard.cardsMoved(opened + 100)
        assertFalse(guard.accepts(opened + 2_100))
    }
}
