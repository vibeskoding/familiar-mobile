package com.vibeskoding.familiar.core.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatLineHeightTest {
    @Test
    fun theChoicesGoFromTheSmallestToTheLargestInTenths() {
        assertEquals(listOf("1.2", "1.3", "1.4", "1.5", "1.6", "1.7", "1.8"), ChatLineHeight.keys)
        assertEquals(1.2f, ChatLineHeight.of("1.2"))
        assertEquals(1.8f, ChatLineHeight.of("1.8"))
        assertTrue(ChatLineHeight.keys.any { ChatLineHeight.of(it) == ChatLineHeight.FOLLOWED })
    }

    @Test
    fun aFreshInstallFollowsTheDensity() = assertNull(ChatLineHeight.of(Settings.chatLineHeight.default))

    @Test
    fun aDamagedOrOutOfRangeTextFollowsTheDensity() {
        listOf("", " ", "1.1", "1.9", "1.45", "1.50", "15", "NaN", "Infinity", "1,5", "-1.5", "١.٥").forEach {
            assertNull(ChatLineHeight.of(it), "'$it'")
        }
    }
}
