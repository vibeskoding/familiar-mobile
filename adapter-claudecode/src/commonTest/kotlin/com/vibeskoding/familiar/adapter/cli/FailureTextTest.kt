package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** The text of a failed turn: another feature decides by it, so it is the message as written and never a guess. */
class FailureTextTest {
    private fun failure(message: String): TranscriptItem = transcriptView(
        listOf(Json.parseToJsonElement("""{"type":"assistant","isApiErrorMessage":true,"message":$message}""")),
    ).single()

    @Test
    fun theTextOfTheMessageIsKeptAsWritten() {
        val spaced = " Prompt is too long "
        assertEquals(
            TranscriptItem.Failure(0, spaced),
            failure("""{"content":[{"type":"text","text":"$spaced"}]}"""),
        )
        assertEquals(TranscriptItem.Failure(0, "Prompt is too long"), failure("""{"content":"Prompt is too long"}"""))
    }

    @Test
    fun severalTextBlocksAreJoinedAndOtherBlocksAreSkipped() {
        val content = """{"content":[{"type":"text","text":"a"},{"type":"image"},{"type":"text","text":"b"}]}"""
        assertEquals(TranscriptItem.Failure(0, "a\n\nb"), failure(content))
    }

    @Test
    fun aMessageWithoutTextIsAFailureWithEmptyText() {
        for (message in listOf("null", "{}", """{"content":null}""", """{"content":7}""", """{"content":[]}""")) {
            assertEquals(TranscriptItem.Failure(0, ""), failure(message))
        }
    }
}
