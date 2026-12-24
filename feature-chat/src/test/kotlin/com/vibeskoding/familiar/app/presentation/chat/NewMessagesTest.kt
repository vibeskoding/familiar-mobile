package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.RichLine
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class NewMessagesTest {
    private fun message(key: String) = ChatRow.Reply(key, MarkdownBlock.Paragraph(RichLine(key)))

    private val rows = listOf(
        message("5"),
        ChatRow.Point("20", PointKind.Interrupted),
        message("30"),
        message("30/1"),
        message("41"),
    )

    @Test
    fun onlyMessagesOfLaterLinesAreNewAndALongOneCountsOnce() {
        assertEquals(listOf("41", "30"), rows.messagesAfter(5L).map { it.key })
        assertEquals(listOf("41"), rows.messagesAfter(30L).map { it.key })
        assertEquals(emptyList(), rows.messagesAfter(41L))
        assertEquals(emptyList(), rows.messagesAfter(null))
    }

    @Test
    fun theNewestLineIsTheOneOfTheLastRow() {
        assertEquals(41L, rows.newestLine())
        assertEquals(30L, rows.dropLast(1).newestLine())
        assertEquals(null, emptyList<ChatRow>().newestLine())
    }

    @Test
    fun onlyARunningSessionWithoutATranscriptIsEmpty() {
        val missing = ChatState.Failed(ChatProblem.NotFound)
        assertEquals(ChatState.Empty, missing.ofSession(isRunning = true))
        assertEquals(missing, missing.ofSession(isRunning = false))
        val offline = ChatState.Failed(ChatProblem.NotConnected)
        assertEquals(offline, offline.ofSession(isRunning = true))
    }
}
