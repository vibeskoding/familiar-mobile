package com.vibeskoding.familiar.host.connection

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChannelBudgetTest {
    private val budget = ChannelBudget()

    @Test
    fun theNinthChannelTakesThePlaceOfTheOldestTailNeverOfTheTerminal() = runTest {
        val terminal = budget.acquire(ChannelUse.Terminal)
        val tails = List(7) { budget.acquire(ChannelUse.Tail) }
        assertFalse(tails.any { it.evicted.isCompleted })

        budget.acquire(ChannelUse.Tail)

        assertFalse(terminal.evicted.isCompleted)
        assertEquals(listOf(true) + List(6) { false }, tails.map { it.evicted.isCompleted })
    }

    @Test
    fun aBurstOfScriptsWaitsInsteadOfEvictingEveryTail() = runTest {
        val tails = List(7) { budget.acquire(ChannelUse.Tail) }
        val first = budget.acquire(ChannelUse.Script)
        val second = async { budget.acquire(ChannelUse.Script) }
        runCurrent()
        assertFalse(second.isCompleted)

        budget.release(first)
        runCurrent()

        assertTrue(second.isCompleted)
        assertFalse(tails.any { it.evicted.isCompleted })
    }

    @Test
    fun aScriptGetsAPlaceWhenOnlyTailsHoldThemAll() = runTest {
        val tails = List(8) { budget.acquire(ChannelUse.Tail) }
        budget.acquire(ChannelUse.Script)
        assertEquals(1, tails.count { it.evicted.isCompleted })
    }

    @Test
    fun theEventFeedKeepsItsPlace() = runTest {
        val events = budget.acquire(ChannelUse.Events)
        repeat(20) { budget.acquire(ChannelUse.Tail) }
        assertFalse(events.evicted.isCompleted)
    }

    @Test
    fun theTerminalIsServedBeforeAScriptThatWaitedLonger() = runTest {
        val held = List(8) { budget.acquire(ChannelUse.Terminal) }
        val served = mutableListOf<ChannelUse>()
        launch { served += budget.acquire(ChannelUse.Script).use }
        runCurrent()
        launch { served += budget.acquire(ChannelUse.Terminal).use }
        runCurrent()

        budget.release(held[0])
        runCurrent()
        assertEquals(listOf(ChannelUse.Terminal), served)

        budget.release(held[1])
        runCurrent()
        assertEquals(listOf(ChannelUse.Terminal, ChannelUse.Script), served)
    }

    @Test
    fun aCancelledRequestLosesNoPlace() = runTest {
        val held = List(8) { budget.acquire(ChannelUse.Terminal) }
        val given = launch { budget.acquire(ChannelUse.Script) }
        val waiting = async { budget.acquire(ChannelUse.Files) }
        runCurrent()
        given.cancel()
        runCurrent()

        budget.release(held[0])
        runCurrent()

        assertTrue(waiting.isCompleted)
    }

    @Test
    fun releasingTwiceFreesOnePlaceOnly() = runTest {
        val held = List(8) { budget.acquire(ChannelUse.Terminal) }
        budget.release(held[0])
        budget.release(held[0])
        budget.acquire(ChannelUse.Files)
        val ninth = async { budget.acquire(ChannelUse.Files) }
        runCurrent()
        assertFalse(ninth.isCompleted)
        ninth.cancel()
    }

    @Test
    fun aFailingBlockGivesItsPlaceBack() = runTest {
        val small = ChannelBudget(places = 1)
        val stop = CompletableDeferred<Unit>()
        val holder = launch { small.use(ChannelUse.Terminal) { stop.await() } }
        runCurrent()
        holder.cancel()
        runCurrent()
        assertEquals("ok", small.use(ChannelUse.Script) { "ok" })
    }
}
