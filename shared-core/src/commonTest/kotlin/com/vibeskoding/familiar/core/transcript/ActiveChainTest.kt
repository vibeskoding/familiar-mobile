package com.vibeskoding.familiar.core.transcript

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ActiveChainTest {
    private fun message(at: Long, parent: Long?) = LineLink(at, "$at", parent?.toString(), canBranch = true)

    private fun reply(at: Long, parent: Long?) = LineLink(at, "$at", parent?.toString(), canBranch = false)

    private fun runs(vararg links: LineLink) = ActiveChain().apply { take(links.toList()) }.rewound

    @Test
    fun aConversationThatOnlyGrowsHasNothingRewound() {
        assertEquals(emptyList(), runs(message(1, null), reply(2, 1), message(3, 2), reply(4, 3)))
    }

    @Test
    fun aMessageOnAnOlderLineRewindsWhatLiesBetween() {
        val runs = runs(message(1, null), reply(2, 1), message(3, 2), reply(4, 3), message(5, 2), reply(6, 5))
        assertEquals(listOf(RewoundRun(2, 5)), runs)
        assertEquals(listOf(false, true, true, false), listOf(2L, 3L, 4L, 5L).map { it in runs.single() })
    }

    @Test
    fun parallelResultsAreNoRewind() {
        val turn = arrayOf(message(1, null), reply(2, 1), reply(3, 2), reply(4, 2), reply(5, 3))
        assertEquals(emptyList(), runs(*turn, message(6, 5)))
    }

    @Test
    fun aLaterRewindTakesInTheOnesAfterItsParent() {
        val first = arrayOf(message(1, null), reply(2, 1), message(3, 2), reply(4, 3), message(5, 2), reply(6, 5))
        assertEquals(listOf(RewoundRun(2, 5), RewoundRun(5, 7)), runs(*first, message(7, 5)))
        assertEquals(listOf(RewoundRun(1, 7)), runs(*first, message(7, 1)))
    }

    @Test
    fun aParentThatIsUnknownOrRewoundProvesNothing() {
        assertEquals(emptyList(), runs(message(1, null), reply(2, 1), message(3, 99), message(4, null)))
        val runs = runs(message(1, null), reply(2, 1), message(3, 2), message(4, 2), message(5, 3))
        assertEquals(listOf(RewoundRun(2, 4)), runs)
    }

    @Test
    fun linesInPiecesGiveTheSameAsAllAtOnce() {
        val links = listOf(message(1, null), reply(2, 1), message(3, 2), message(4, 2), reply(5, 4), message(6, 4))
        val chain = ActiveChain()
        links.forEach { chain.take(listOf(it)) }
        assertEquals(runs(*links.toTypedArray()), chain.rewound)
        assertTrue(3L in chain.rewound.first())
        assertFalse(4L in chain.rewound.first())
    }
}
