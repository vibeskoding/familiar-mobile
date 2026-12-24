package com.vibeskoding.familiar.host.fake

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.settings.Settings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InMemoryPhoneStateTest {
    @Test
    fun namespacesDoNotSeeEachOtherAndNullRemoves() = runTest {
        val state = InMemoryPhoneState()
        state.write("queue", mapOf("a" to "1", "b" to "2"))
        state.write("archive", mapOf("a" to "9"))
        state.write("queue", mapOf("a" to null))

        assertEquals(Outcome.Success(mapOf("b" to "2")), state.entries("queue").first())
        assertEquals(Outcome.Success(mapOf("a" to "9")), state.entries("archive").first())
    }

    @Test
    fun autoCompactStartsOnAndKeepsTheChoice() = runTest {
        val settings = InMemorySettings()
        assertTrue(settings.observe(Settings.autoCompact).first())

        settings.set(Settings.autoCompact, false)
        assertEquals(false, settings.observe(Settings.autoCompact).first())

        settings.reset(Settings.autoCompact)
        assertTrue(settings.observe(Settings.autoCompact).first())
    }

    @Test
    fun theStandInNeverConfirmsAPerson() = runTest {
        assertTrue(FakePersonCheck().confirm("anything") is Outcome.Failure)
    }
}
