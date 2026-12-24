package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.host.terminal.GuardedAction
import kotlin.test.Test
import kotlin.test.assertEquals

class VersionGatesTest {
    @Test
    fun aVersionWithEveryRecordedFlowTurnsNothingOff() {
        assertEquals(emptySet(), actionsOff("2.1.348"))
    }

    @Test
    fun aVersionWithSomeTurnsTheOthersOff() {
        assertEquals(setOf(GuardedAction.SwitchMode), actionsOff("2.1.357"))
    }

    @Test
    fun aVersionNobodyRecordedTurnsAllOfThemOff() {
        assertEquals(setOf(GuardedAction.SwitchMode, GuardedAction.Rewind), actionsOff("2.1.358"))
    }
}
