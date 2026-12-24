package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import kotlin.test.Test
import kotlin.test.assertEquals

/** The reader over a connection is tested with the shared fakes in the chat feature; here only its script. */
class CliConversationReaderTest {
    @Test
    fun theScriptNamesOneFileInEveryProjectFolder() {
        val id = checkNotNull(SessionId.parse("0b1c-x_9").getOrNull())
        val script = findTranscriptScript(id)
        assertEquals(1, Regex("/projects/\\*/'0b1c-x_9\\.jsonl' ").findAll(script).count())
        assertEquals(true, script.endsWith("| head -n 1"))
    }
}
