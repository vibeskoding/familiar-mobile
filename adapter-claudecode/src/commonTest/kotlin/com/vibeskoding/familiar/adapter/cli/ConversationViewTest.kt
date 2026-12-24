package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ToolField
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.host.transcript.ConversationLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ConversationViewTest {
    private fun viewOf(vararg lines: String): ConversationLines =
        conversationView(lines.mapIndexed { index, line -> TranscriptLine.Whole(index * 100L, line) })

    private fun assistant(blocks: String): String = """{"type":"assistant","message":{"content":[$blocks]}}"""

    private fun user(content: String): String = """{"type":"user","message":{"content":$content}}"""

    private fun said(view: ConversationLines): ConversationEntry.Said =
        assertIs<ConversationEntry.Said>(view.entries.single())

    @Test
    fun aPromptAReplyAndACallAreReadInOrderWithTheirOffsets() {
        val view = viewOf(
            user("\"hello\""),
            assistant("""{"type":"text","text":"hi"}"""),
            assistant("""{"type":"tool_use","id":"t1","name":"Bash","input":{"command":"ls"}}"""),
            user("""[{"type":"tool_result","tool_use_id":"t1","content":"a.txt"}]"""),
        )
        assertEquals(listOf(0L, 100L, 200L), view.entries.map { it.offset })
        val prompt = assertIs<ConversationEntry.Said>(view.entries.first()).item
        assertEquals("hello", assertIs<TranscriptItem.Prompt>(prompt).text)
        assertEquals(mapOf("t1" to ToolResult("a.txt")), view.results)
    }

    @Test
    fun everyFieldOfAnInputIsKeptAsWritten() {
        val input = """{"command":"rm \u202e\r\n-rf","timeout":1e3,"deep":{"a":["\u001b"]},"none":null}"""
        val call = """{"type":"tool_use","id":"t","name":"Bash","input":$input}"""
        val step = said(viewOf(assistant(call))).steps.single()
        assertEquals(
            ToolStep(
                "t",
                "Bash",
                listOf(
                    ToolField("command", "rm \u202e" + "\r\n-rf"),
                    ToolField("timeout", "1e3"),
                    ToolField("deep", """{"a":["\u001b"]}"""),
                    ToolField("none", "null"),
                ),
            ),
            step,
        )
    }

    @Test
    fun aCallIsNeverHiddenByTheTextBeforeIt() {
        val call = """{"type":"tool_use","id":"t","name":"Bash","input":"raw"}"""
        for (text in listOf("", "say")) {
            val entry = said(viewOf(assistant("""{"type":"text","text":"$text"},$call,$call""")))
            assertEquals(2, entry.steps.size)
            assertEquals(listOf(ToolField("", "raw")), entry.steps.first().input)
        }
    }

    @Test
    fun aCallWithFieldsOfTheWrongTypeIsStillShown() {
        val step = said(viewOf(assistant("""{"type":"tool_use","id":7,"name":null}"""))).steps.single()
        assertEquals(ToolStep("", "", emptyList()), step)
    }

    @Test
    fun aResultKeepsItsTextPicturesFailureAndUnknownBlocks() {
        val unknown = """{"type":"new","x":1}"""
        val content = """[{"type":"text","text":"a"},{"type":"image"},$unknown]"""
        val view = viewOf(
            user("""[{"type":"tool_result","tool_use_id":"t","is_error":true,"content":$content}]"""),
            user("""[{"type":"tool_result","tool_use_id":"u"}]"""),
            user("""[{"type":"tool_result","content":"no call"}]"""),
        )
        assertEquals(emptyList(), view.entries)
        assertEquals(
            mapOf("t" to ToolResult("a\n$unknown", pictures = 1, failed = true), "u" to ToolResult("")),
            view.results,
        )
    }

    @Test
    fun theTextBehindANoticeAShellLineAndAThoughtIsKept() {
        assertEquals("ls -a", said(viewOf(user("\"<bash-input>ls -a</bash-input>\""))).body)
        assertEquals(
            "out\nerr",
            said(viewOf(user("\"<bash-stdout>out</bash-stdout><bash-stderr>err</bash-stderr>\""))).body,
        )
        assertEquals("<command-name>/x</command-name>", said(viewOf(user("\"<command-name>/x</command-name>\""))).body)
        assertEquals("why", said(viewOf(assistant("""{"type":"thinking","thinking":"why"}"""))).body)
        assertEquals(null, said(viewOf(assistant("""{"type":"thinking","thinking":""}"""))).body)
    }

    @Test
    fun bookkeepingSidechainsAndBrokenLinesDrawNothing() {
        val sidechain = """{"type":"assistant","isSidechain":true,"message":{"content":"x"}}"""
        val view = viewOf("{", "", "null", "[]", "[".repeat(MAX_JSON_DEPTH + 1), """{"type":"mode"}""", sidechain)
        assertEquals(ConversationLines(emptyList(), emptyMap()), view)
    }

    @Test
    fun aLargeLineIsToldByItsHead() {
        fun large(head: String): ConversationLines = conversationView(listOf(TranscriptLine.Large(5L, 9L, head)))
        val message = ConversationLines(listOf(ConversationEntry.Large(5L, 9L)), emptyMap())
        assertEquals(message, large("""{"type":"user","message":{"content":[{"type":"image"""))
        val reply = """{"message":{"type":"message","content":[{"type":"text"}]},"type":"assistant"}"""
        assertEquals(message, large(reply))
        assertEquals(
            ConversationLines(emptyList(), mapOf("t" to ToolResult("", omittedBytes = 9L))),
            large("""{"type":"user","message":{"content":[{"tool_use_id":"t","type":"tool_result"""),
        )
        for (head in listOf("", """{"type":"snapshot"""", """{"isSidechain":true,"type":"user"""")) {
            assertEquals(ConversationLines(emptyList(), emptyMap()), large(head))
        }
    }

    @Test
    fun onlyAMessageOfItsOwnOrACompactionCanBranch() {
        val attachment = """{"type":"queued_command","commandMode":"prompt","prompt":"later"}"""
        val view = viewOf(
            """{"type":"user","uuid":"a","parentUuid":null,"message":{"content":"hi"}}""",
            """{"type":"assistant","uuid":"b","parentUuid":"a","message":{"content":[]}}""",
            """{"type":"user","uuid":"c","parentUuid":"b","message":{"content":[{"type":"tool_result"}]}}""",
            """{"type":"attachment","uuid":"d","parentUuid":"c","attachment":$attachment}""",
            """{"type":"system","subtype":"compact_boundary","uuid":"e","parentUuid":7}""",
            """{"type":"user","uuid":"side","isSidechain":true,"message":{"content":"x"}}""",
            """{"type":"mode"}""",
        )
        assertEquals(listOf("a", "b", "c", "d", "e"), view.links.map { it.id })
        assertEquals(listOf(null, "a", "b", "c", null), view.links.map { it.parentId })
        assertEquals(listOf(true, false, false, false, true), view.links.map { it.canBranch })
    }
}
