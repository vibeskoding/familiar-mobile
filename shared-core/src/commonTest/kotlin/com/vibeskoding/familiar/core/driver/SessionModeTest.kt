package com.vibeskoding.familiar.core.driver

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionModeTest {
    @Test
    fun everyKeyFindsItsModeAndNothingElseDoes() {
        SessionMode.entries.forEach { assertEquals(it, SessionMode.ofKey(it.key)) }
        listOf("", "Default", "DEFAULT", "plan ", "dontAsk").forEach { assertNull(SessionMode.ofKey(it), it) }
    }

    @Test
    fun aSwitchNamesTheLooserModeItPasses() {
        assertEquals(SessionMode.Auto, looserModeOnTheWay(SessionMode.PlanOnly, SessionMode.AskFirst))
        assertEquals(SessionMode.Bypass, looserModeOnTheWay(SessionMode.Auto, SessionMode.AskFirst))
        assertEquals(SessionMode.EditFreely, looserModeOnTheWay(SessionMode.AskFirst, SessionMode.PlanOnly))
    }

    @Test
    fun aSwitchThatPassesNothingLooserNamesNothing() {
        assertNull(looserModeOnTheWay(SessionMode.AskFirst, SessionMode.EditFreely))
        assertNull(looserModeOnTheWay(SessionMode.AskFirst, SessionMode.Auto))
        assertNull(looserModeOnTheWay(SessionMode.Bypass, SessionMode.PlanOnly))
        SessionMode.entries.forEach { assertNull(looserModeOnTheWay(it, SessionMode.Bypass), it.key) }
    }
}
