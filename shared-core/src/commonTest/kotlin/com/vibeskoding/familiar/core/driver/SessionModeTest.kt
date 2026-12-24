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
}
