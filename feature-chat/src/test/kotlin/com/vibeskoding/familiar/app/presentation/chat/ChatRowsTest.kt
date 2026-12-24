package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.MarkdownBlock
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.plainText
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.NoticeVariant
import com.vibeskoding.familiar.core.transcript.ToolField
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.ui.system.render.NativeMarkdown
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val HOSTILE = "ls \u202e# fr- mr"

class ChatRowsTest {
    private fun said(offset: Long, item: TranscriptItem, body: String? = null) =
        ConversationEntry.Said(offset, item, body)

    private fun call(vararg fields: ToolField, name: String = "Bash") = ConversationEntry.Said(
        offset = 7L,
        item = TranscriptItem.ToolCall(0),
        steps = listOf(ToolStep("t", name, fields.toList())),
    )

    private fun rowsOf(
        entry: ConversationEntry,
        results: Map<String, ToolResult> = emptyMap(),
        open: Set<String> = emptySet(),
    ): List<ChatRow> = ChatRowBuilder(NativeMarkdown).rows(listOf(entry), results, mapOf(entry.offset to open))

    private fun stepOf(entry: ConversationEntry, results: Map<String, ToolResult> = emptyMap()): ChatRow.Step =
        assertIs<ChatRow.Step>(rowsOf(entry, results).single())

    @Test
    fun messagesKeepTheirTextAsWrittenAndTheirOrder() {
        val entries = listOf(
            said(0L, TranscriptItem.Prompt(0, HOSTILE, 1, imagePaths = emptyList(), files = listOf("a\u200b"))),
            said(9L, TranscriptItem.Reply(1, "hi")),
        )
        assertEquals(
            listOf(
                ChatRow.Message("0", HOSTILE),
                ChatRow.Attached("0/attached", 1, listOf("a\\u200B")),
                ChatRow.Reply("9", MarkdownBlock.Paragraph(RichLine("hi"))),
            ),
            ChatRowBuilder(NativeMarkdown).rows(entries, emptyMap(), emptyMap()),
        )
    }

    @Test
    fun aLongReplyIsSeveralRowsThatHoldAllOfItUnderTheirOwnKeys() {
        val text = List(1_000) { "word$it" }.joinToString(" ")
        val rows = rowsOf(said(0L, TranscriptItem.Reply(0, "# T\n$text"))).map { assertIs<ChatRow.Reply>(it) }
        assertTrue(rows.size > 2)
        assertEquals("T$text", rows.joinToString("") { plainText(it.block) })
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
    }

    @Test
    fun aCallSaysWhatItDidAndHowItEnded() {
        val entry = call(ToolField("description", "List"), ToolField("command", "ls\nrm x"))
        assertEquals("ls …", stepOf(entry).headline)
        assertEquals(StepOutcome.NoResult, stepOf(entry).outcome)
        assertEquals(StepOutcome.Done, stepOf(entry, mapOf("t" to ToolResult(""))).outcome)
        assertEquals(StepOutcome.Failed, stepOf(entry, mapOf("t" to ToolResult("", failed = true))).outcome)
        assertEquals(StepOutcome.NoResult, stepOf(entry, mapOf("other" to ToolResult(""))).outcome)
    }

    @Test
    fun aHeadlineShowsHiddenCharactersAndNeverHidesThatThereIsMore() {
        fun headline(value: String) = stepOf(call(ToolField("command", value))).headline
        assertEquals("ls \\u202E# fr- mr", headline(HOSTILE))
        assertEquals("a\\u000D …", headline("a\r\nb"))
        assertEquals("ls", headline("\n  ls\n"))
        assertEquals("", headline("  \n "))
        assertEquals("x".repeat(200), headline("x".repeat(200)))
        assertEquals("x".repeat(200) + " …", headline("x".repeat(201)))
        assertEquals("x".repeat(199) + " …", headline("x".repeat(199) + "\ud83d\ude00"))
    }

    @Test
    fun anOpenCallShowsEveryFieldAndTheResultVerbatim() {
        val entry = call(ToolField("command", HOSTILE), ToolField("n\u200b", "1"))
        val result = ToolResult("out", pictures = 2, omittedBytes = 5L)
        val rows = rowsOf(entry, mapOf("t" to result), open = setOf("7/tool0"))
        assertEquals(Expansion.Open, assertIs<ChatRow.Step>(rows.first()).expansion)
        assertEquals(
            listOf(
                ChatRow.Detail("7/tool0/in0", DetailHeading.Field, "command", HOSTILE),
                ChatRow.Detail("7/tool0/in1", DetailHeading.Field, "n\\u200B", "1"),
                ChatRow.Detail("7/tool0/out", DetailHeading.Result, "", "out"),
                ChatRow.ResultNote("7/tool0/out/note", 2, 5L),
            ),
            rows.drop(1),
        )
    }

    @Test
    fun onlyTheFirstPieceOfALongFieldHasAHeading() {
        val entry = call(ToolField("command", "x".repeat(10_000)))
        val details = rowsOf(entry, open = setOf("7/tool0")).filterIsInstance<ChatRow.Detail>()
        assertEquals(listOf(DetailHeading.Field, DetailHeading.None, DetailHeading.None), details.map { it.heading })
        assertEquals(10_000, details.sumOf { it.text.length })
    }

    @Test
    fun aStepWithNothingInItCannotBeOpened() {
        assertEquals(Expansion.Nothing, stepOf(call()).expansion)
        assertEquals(Expansion.Closed, stepOf(call(), mapOf("t" to ToolResult("a"))).expansion)
        assertEquals(Expansion.Nothing, stepOf(said(0L, TranscriptItem.Thinking(0))).expansion)
        assertEquals(Expansion.Closed, stepOf(said(0L, TranscriptItem.Thinking(0), "why")).expansion)
    }

    @Test
    fun theOtherItemsHaveTheirOwnRow() {
        val entries = listOf(
            said(1L, TranscriptItem.Compaction(0)),
            said(2L, TranscriptItem.Interrupted(0)),
            said(3L, TranscriptItem.Prompt(0, "a", 0, emptyList(), emptyList())),
            said(3L, TranscriptItem.Unsupported(0)),
            said(4L, TranscriptItem.Failure(0, "")),
            said(5L, TranscriptItem.Notice(0, NoticeVariant.Task), "done"),
            ConversationEntry.Large(6L, 9L),
        )
        val rows = ChatRowBuilder(NativeMarkdown).rows(entries, emptyMap(), emptyMap())
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
        assertEquals(ChatRow.Point("1", PointKind.Compacted), rows.first())
        assertEquals(StepKind.Task, rows.filterIsInstance<ChatRow.Step>().single().kind)
        assertEquals(ChatRow.Large("6", 9L), rows.last())
    }

    @Test
    fun onlyTheLinesThatChangedAreBuiltAgain() {
        val builder = ChatRowBuilder(NativeMarkdown)
        val call = ToolStep("t", "Bash", emptyList())
        val step = ConversationEntry.Said(0L, TranscriptItem.ToolCall(0), steps = listOf(call))
        val reply = ConversationEntry.Said(9L, TranscriptItem.Reply(1, "hi"))
        val before = builder.rows(listOf(step, reply), emptyMap(), emptyMap())
        val after = builder.rows(listOf(step, reply), mapOf("t" to ToolResult("ok")), emptyMap())
        assertNotEquals(before.first(), after.first())
        assertSame(before.last(), after.last())
        val open = emptyMap<Long, Set<String>>().toggled("0/tool0")
        val opened = builder.rows(listOf(step, reply), mapOf("t" to ToolResult("ok")), open)
        assertEquals(after.size + 1, opened.size)
        assertSame(after.last(), opened.last())
    }

    @Test
    fun aStepIsOpenAfterOneToggleAndClosedAfterTwo() {
        val once = emptyMap<Long, Set<String>>().toggled("12/tool0")
        assertEquals(setOf("12/tool0"), once[12L])
        assertEquals(emptySet(), once.toggled("12/tool0")[12L])
    }
}
