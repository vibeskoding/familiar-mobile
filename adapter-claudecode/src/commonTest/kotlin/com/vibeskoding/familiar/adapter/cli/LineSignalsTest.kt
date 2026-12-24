package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.transcript.ConversationSignal
import com.vibeskoding.familiar.core.transcript.ToolKind
import kotlin.test.Test
import kotlin.test.assertEquals

private const val AT = 1_798_113_600_500L
private const val TIME = """"timestamp":"2026-12-24T12:00:00.500Z""""

class LineSignalsTest {
    private fun signals(line: String): List<ConversationSignal> =
        conversationView(listOf(TranscriptLine.Whole(0L, line))).signals

    private fun user(content: String, extra: String = "") =
        """{"type":"user",$TIME$extra,"message":{"content":$content}}"""

    private fun assistant(message: String, extra: String = "") =
        """{"type":"assistant",$TIME$extra,"message":{"content":[{"type":"text","text":"x"}]$message}}"""

    private fun use(input: String, model: String = "m") =
        signals(assistant(""","stop_reason":"end_turn","model":"$model","usage":{"input_tokens":$input}""")).drop(1)

    @Test
    fun aMessageStartsATurnAndTheProgramsOwnLinesDoNot() {
        val newTurn = listOf(ConversationSignal.Ended(AT), ConversationSignal.Prompted(AT))
        assertEquals(newTurn, signals(user("\"go\"")))
        assertEquals(emptyList(), signals(user("\"go\"", ""","isMeta":true""")))
        assertEquals(emptyList(), signals(user("\"go\"", ""","isSidechain":true""")))
        assertEquals(emptyList(), signals(user("\"<command-name>/model</command-name>\"")))
        val task = signals(user("\"<task-notification>x</task-notification>\""))
        assertEquals(listOf<ConversationSignal>(ConversationSignal.Prompted(AT)), task)
    }

    @Test
    fun aCallWaitsForItsResult() {
        val call = """{"type":"assistant",$TIME,"message":{"stop_reason":"tool_use","content":[""" +
            """{"type":"tool_use","id":"a","name":"Bash"},{"type":"tool_use","id":"b","name":"Bash"}]}}"""
        val called = listOf("a", "b").map { ConversationSignal.Called(AT, it, ToolKind.Run) }
        assertEquals<List<ConversationSignal>>(called, signals(call))
        val result = signals(user("""[{"type":"tool_result","tool_use_id":"a"}]"""))
        assertEquals(listOf<ConversationSignal>(ConversationSignal.Answered(AT, "a")), result)
    }

    @Test
    fun onlyAReasonThatEndsTheTurnEndsIt() {
        val ended = listOf<ConversationSignal>(ConversationSignal.Ended(AT))
        val wrote = listOf<ConversationSignal>(ConversationSignal.Wrote(AT))
        for (reason in listOf("end_turn", "stop_sequence", "max_tokens", "refusal", "newer")) {
            assertEquals(ended, signals(assistant(""","stop_reason":"$reason"""")))
        }
        for (reason in listOf(""","stop_reason":null""", ""","stop_reason":"tool_use"""", ""","stop_reason":5""", "")) {
            assertEquals(wrote, signals(assistant(reason)))
        }
        assertEquals(ended, signals(assistant("", ""","isApiErrorMessage":true""")))
        assertEquals(ended, signals("""{"type":"system",$TIME,"subtype":"turn_duration"}"""))
        assertEquals(ended, signals(user("""[{"type":"text","text":"[Request interrupted by user]"}]""")))
    }

    @Test
    fun theContextIsWhatTheRequestSentAndKept() {
        val all = """1,"cache_read_input_tokens":20,"cache_creation_input_tokens":300,"output_tokens":4000"""
        assertEquals(listOf<ConversationSignal>(ConversationSignal.Filled(AT, ContextUse(321L, 200_000L))), use(all))
    }

    @Test
    fun aContextOverTheUsualSizeOrANamedLargeOneIsLarge() {
        fun limit(tokens: String, model: String = "m") =
            (use(tokens, model).single() as ConversationSignal.Filled).use?.limitTokens
        assertEquals(200_000L, limit("200000"))
        assertEquals(1_000_000L, limit("200001"))
        assertEquals(1_000_000L, limit("5", "m[1m]"))
    }

    @Test
    fun aContextThatCannotBeReadIsNotSaid() {
        assertEquals(emptyList(), use("0"))
        assertEquals(emptyList(), use("-5"))
        assertEquals(emptyList(), use("\"5\""))
        assertEquals(emptyList(), use("99999999999999999999"))
        assertEquals(emptyList(), use("5", "<synthetic>"))
        val compacted = signals("""{"type":"system",$TIME,"subtype":"compact_boundary"}""")
        assertEquals(listOf<ConversationSignal>(ConversationSignal.Filled(AT, use = null)), compacted)
    }

    @Test
    fun whatTheAgentWroteIsCountedOnlyWithTheIdOfItsMessage() {
        fun first(message: String) = signals(assistant(message)).first()
        assertEquals(ConversationSignal.Spent(AT, "m", 7), first(""","id":"m","usage":{"output_tokens":7}"""))
        for (message in listOf(
            ""","usage":{"output_tokens":7}""",
            ""","id":"m","usage":{"output_tokens":"7"}""",
            ""","id":"m","usage":{"output_tokens":-7}""",
            ""","id":"m"""",
        )) {
            assertEquals(ConversationSignal.Wrote(AT), first(message), message)
        }
    }
}
