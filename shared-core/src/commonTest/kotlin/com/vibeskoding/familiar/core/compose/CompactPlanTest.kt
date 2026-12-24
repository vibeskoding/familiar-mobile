package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.TurnState
import kotlin.test.Test
import kotlin.test.assertEquals

class CompactPlanTest {
    private val OutboxRig.plan get() = compactPlanOf(state)

    @Test
    fun saysWhenItRuns() {
        assertEquals(CompactPlan.Now, OutboxRig().plan)
        assertEquals(CompactPlan.AfterTurn, OutboxRig(TurnState.Working).plan)
        assertEquals(CompactPlan.AfterTurn, OutboxRig(TurnState.WaitingForPerson).plan)
        assertEquals(CompactPlan.Running, OutboxRig(TurnState.Compacting).plan)
        assertEquals(CompactPlan.Reading, OutboxRig(TurnState.Unknown).plan)
        assertEquals(CompactPlan.Unreachable, OutboxRig(connected = false).plan)
    }

    @Test
    fun aSessionWithoutAProcessIsStartedForIt() {
        val rig = OutboxRig(TurnState.Unknown).apply { on(OutboxEvent.Asleep(true)) }
        assertEquals(CompactPlan.Now, rig.plan)
    }

    @Test
    fun aRequestWhileTheStateIsReadIsKeptAndRunsOnce() {
        val rig = OutboxRig(TurnState.Unknown)
        rig.send("c", "/compact")
        assertEquals(CompactPlan.Waiting, rig.plan)
        rig.turn(TurnState.Idle)
        rig.pass(PromptLimits.SETTLE_MILLIS)
        assertEquals(listOf("/compact"), rig.typedTexts)
    }

    @Test
    fun queuedMessagesGoFirstAndTheRequestWaitsOnce() {
        val rig = OutboxRig(TurnState.Working)
        rig.hold("a")
        assertEquals(CompactPlan.AfterQueue, rig.plan)
        rig.send("c", "/compact")
        assertEquals(CompactPlan.Waiting, rig.plan)
    }

    @Test
    fun aRequestThatIsTypedRunsAndOneThatFailedCanBeRepeated() {
        val rig = OutboxRig()
        rig.send("c", "/compact")
        assertEquals(CompactPlan.Running, rig.plan)
        rig.arrives()
        assertEquals(CompactPlan.Running, rig.plan)
        val asleep = OutboxRig().apply { on(OutboxEvent.Asleep(true)) }
        asleep.send("c", "/compact")
        asleep.on(OutboxEvent.NotWoken)
        assertEquals(CompactPlan.Now, asleep.plan)
    }
}
