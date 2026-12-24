package com.vibeskoding.familiar.adapter.cli.sessions

import kotlin.test.Test
import kotlin.test.assertEquals

class PromptArgumentTest {
    @Test
    fun aPromptIsCutOnlyAboveTheLimit() {
        assertEquals(SplitPrompt("", ""), splitPrompt("", limit = 0))
        assertEquals(SplitPrompt("abc", ""), splitPrompt("abc", limit = 3))
        assertEquals(SplitPrompt("abc", "d"), splitPrompt("abcd", limit = 3))
    }

    @Test
    fun everyCharacterCountsAsItIsWritten() {
        assertEquals(SplitPrompt("é", "é"), splitPrompt("éé", limit = 3))
        assertEquals(SplitPrompt("€", "€"), splitPrompt("€€", limit = 5))
        assertEquals(SplitPrompt("'", "'"), splitPrompt("''", limit = 7))
    }

    @Test
    fun aPairIsNeverCutInTheMiddle() {
        assertEquals(SplitPrompt("a", "🙂b"), splitPrompt("a🙂b", limit = 4))
        assertEquals(SplitPrompt("a🙂", "b"), splitPrompt("a🙂b", limit = 5))
        assertEquals(SplitPrompt("\uD83D", "a"), splitPrompt("\uD83Da", limit = 3))
    }
}
