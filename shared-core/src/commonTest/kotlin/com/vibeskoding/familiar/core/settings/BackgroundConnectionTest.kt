package com.vibeskoding.familiar.core.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

class BackgroundConnectionTest {
    @Test
    fun everyChoiceIsReadBackFromItsStoredValue() {
        BackgroundConnection.entries.forEach { assertEquals(it, BackgroundConnection.of(it.key)) }
        assertEquals(BackgroundConnection.entries.size, BackgroundConnection.entries.map { it.key }.toSet().size)
    }

    @Test
    fun aFreshInstallKeepsTheConnectionWhileSessionsWork() {
        assertEquals(BackgroundConnection.WhileWorking, BackgroundConnection.of(Settings.keepConnected.default))
        assertEquals(10.minutes, BackgroundConnection.LINGER)
    }

    @Test
    fun anUnknownStoredValueIsTheDefault() {
        listOf("", "true", "false", "ALWAYS", "always ").forEach {
            assertEquals(BackgroundConnection.WhileWorking, BackgroundConnection.of(it), "\"$it\"")
        }
    }
}
