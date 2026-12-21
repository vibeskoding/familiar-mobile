package com.vibeskoding.familiar.host.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CapabilitySetTest {
    @Test
    fun noneDeclaresNothingForEveryCapability() {
        for (capability in AgentCapability.entries) assertFalse(capability in CapabilitySet.NONE, "$capability")
        assertTrue(CapabilitySet.NONE.all.isEmpty())
    }

    @Test
    fun ofContainsExactlyTheGivenCapabilities() {
        val set = CapabilitySet.of(AgentCapability.JSON_SESSION_LIST, AgentCapability.APPROVAL_HOOKS)
        assertTrue(AgentCapability.JSON_SESSION_LIST in set)
        assertTrue(AgentCapability.APPROVAL_HOOKS in set)
        assertFalse(AgentCapability.QUEUE_MESSAGE in set)
        assertEquals(listOf(AgentCapability.JSON_SESSION_LIST, AgentCapability.APPROVAL_HOOKS), set.all)
    }

    @Test
    fun withReturnsANewSetAndLeavesTheOriginalUntouched() {
        val base = CapabilitySet.NONE
        val extended = base.with(AgentCapability.FORK_REWIND)
        assertFalse(AgentCapability.FORK_REWIND in base)
        assertTrue(AgentCapability.FORK_REWIND in extended)
        assertEquals(extended, extended.with(AgentCapability.FORK_REWIND))
    }

    @Test
    fun equalityIgnoresOrderAndDuplicates() {
        val a = CapabilitySet.of(AgentCapability.QUEUE_MESSAGE, AgentCapability.SETUP_READ)
        val b = CapabilitySet.of(AgentCapability.SETUP_READ, AgentCapability.QUEUE_MESSAGE, AgentCapability.SETUP_READ)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertNotEquals(a, CapabilitySet.NONE)
    }

    @Test
    fun theCapabilityListCoversEveryFlagOfPlanSectionFifteen() {
        val names = AgentCapability.entries.map { it.name }.toSet()
        val expected = setOf(
            "JSON_SESSION_LIST", "QUEUE_MESSAGE", "APPROVAL_HOOKS", "TRANSCRIPT_FORMAT", "CONTEXT_COUNTS", "AGENT_STOP",
            "AGENT_TRANSCRIPT", "BACKGROUND_TASKS", "WORKFLOW_RUNS", "WORKFLOW_STOP", "FORK_REWIND",
            "SETUP_READ", "SETUP_WRITE",
        )
        assertEquals(expected, names)
    }
}
