package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

private const val MANY = 100_000
private const val PICTURE = "/w/attachments/paste-0123456789abcdef.png"

/**
 * What the corpus cannot hold: very large inputs, which must stay linear and uncut. The rules themselves are the
 * `transcriptView` cases.
 */
class TranscriptViewTest {
    private fun user(content: String): JsonElement = JsonObject(
        mapOf(
            "type" to JsonPrimitive("user"),
            "message" to JsonObject(mapOf("content" to JsonPrimitive(content))),
        ),
    )

    private fun textOf(content: String): String =
        (transcriptView(listOf(user(content))).single() as TranscriptItem.Prompt).text

    @Test
    fun manyRecordsGiveOneItemEachInOrder() {
        val items = transcriptView(List(MANY) { user("p$it") })
        assertEquals(MANY, items.size)
        assertEquals(MANY - 1, items.last().record)
    }

    @Test
    fun longRunsOfBlankLinesAreReadOnce() {
        val blanks = "\n".repeat(MANY * 4)
        assertEquals("a${blanks}b", textOf("a${blanks}b"))
        assertEquals("a", textOf("$blanks a".trimStart(' ', '\n') + blanks))
    }

    @Test
    fun longRunsOfHostileMarksAreReadOnce() {
        for (text in listOf("<system-reminder>".repeat(MANY), "[Image #".repeat(MANY), "#1-".repeat(MANY))) {
            assertEquals(text, textOf(text))
        }
    }

    @Test
    fun aTokenNumberAtTheEndOfTheExactRangeIsCountedAndOneBeyondItIsLeft() {
        val tokens = "[Image #9007199254740990] [Image #9007199254740991] [Image #9223372036854775807]"
        assertEquals(
            "a\n[Image #9007199254740991] [Image #9007199254740991] [Image #9223372036854775807]",
            textOf("a\n@$PICTURE\n$tokens"),
        )
    }
}
