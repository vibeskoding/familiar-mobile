package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.core.transcript.CompactionFacts
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val AT = 1_798_113_600_500L
private const val TIME = """"timestamp":"2026-12-24T12:00:00.500Z""""

class RecordFactsTest {
    private fun viewOf(line: String) = conversationView(listOf(TranscriptLine.Whole(0L, line)))

    private fun compactionOf(extra: String): CompactionFacts? {
        val view = viewOf("""{"type":"system","subtype":"compact_boundary"$extra}""")
        return assertIs<ConversationEntry.Said>(view.entries.single()).compaction
    }

    @Test
    fun aCompactionSaysWhatItsRecordHas() {
        val whole = """,$TIME,"compactMetadata":{"trigger":"auto","preTokens":170000,"postTokens":12000}"""
        assertEquals(CompactionFacts(true, 170_000L, 12_000L, AT), compactionOf(whole))
        val nothing = CompactionFacts(isAuto = false, before = null, after = null, atMillis = null)
        assertEquals(nothing, compactionOf(""))
        assertEquals(nothing, compactionOf(""","compactMetadata":"auto""""))
        assertEquals(nothing, compactionOf(""","compactMetadata":{"trigger":1,"preTokens":"9","postTokens":-1}"""))
    }

    private fun summariesOf(extra: String, content: String) =
        viewOf("""{"type":"user"$extra,"message":{"content":$content}}""").entries

    @Test
    fun theSummaryIsItsOwnEntryAndNoMessage() {
        val flag = ""","isCompactSummary":true"""
        assertEquals(listOf<ConversationEntry>(ConversationEntry.Summary(0L, "S")), summariesOf(flag, "\"S\""))
        val blocks = """[{"type":"text","text":"S"}]"""
        assertEquals(listOf<ConversationEntry>(ConversationEntry.Summary(0L, "S")), summariesOf(flag, blocks))
        assertEquals(emptyList(), summariesOf(flag, "\" \""))
        assertIs<ConversationEntry.Said>(summariesOf(""","isCompactSummary":"true"""", "\"S\"").single())
    }

    @Test
    fun onlyTheRecordOfAPersonCanBeASummary() {
        val content = """"isCompactSummary":true,"message":{"content":[{"type":"text","text":"S"}]}"""
        for (type in listOf(""""assistant"""", """"system","subtype":"compact_boundary"""", """"attachment"""", "7")) {
            val entries = viewOf("""{"type":$type,$content}""").entries
            assertEquals(emptyList(), entries.filterIsInstance<ConversationEntry.Summary>(), type)
        }
    }

    @Test
    fun aResultSaysWhatItsAgentUsed() {
        fun tallyOf(facts: String): AgentTally? {
            val block = """{"type":"tool_result","tool_use_id":"t","content":"ok"}"""
            return viewOf("""{"type":"user","message":{"content":[$block]},"toolUseResult":$facts}""")
                .results.getValue("t").agent
        }
        val all = """{"totalToolUseCount":3,"totalTokens":9,"totalDurationMs":5}"""
        assertEquals(AgentTally(3L, 9L, 5L), tallyOf(all))
        assertEquals(AgentTally(null, 9L, null), tallyOf("""{"totalToolUseCount":"3","totalTokens":9}"""))
        assertEquals(null, tallyOf("""{"stdout":"x"}"""))
        assertEquals(null, tallyOf(""""x""""))
    }

    @Test
    fun aCallThatOnlyStartedAnAgentIsToldApart() {
        fun isLaunch(facts: String): Boolean {
            val block = """{"type":"tool_result","tool_use_id":"t","content":"ok"}"""
            return viewOf("""{"type":"user","message":{"content":[$block]},"toolUseResult":$facts}""")
                .results.getValue("t").isLaunch
        }
        assertEquals(true, isLaunch("""{"isAsync":true,"agentId":"a"}"""))
        for (facts in listOf("""{"isAsync":"true"}""", """{"isAsync":false}""", "{}", "\"isAsync\"", "null")) {
            assertEquals(false, isLaunch(facts), facts)
        }
    }

    @Test
    fun theConversationOfAnAgentIsSeenLikeAnyOther() {
        val prompt = """{"isSidechain":true,"type":"user","message":{"content":"Find it"}}"""
        val large = """{"isSidechain":true,"type":"assistant","message":{"""
        val lines = listOf(TranscriptLine.Whole(0L, prompt), TranscriptLine.Large(9L, 2_000_000L, large))
        assertEquals(emptyList(), MainTranscript.view(lines).entries)
        val agent = AgentTranscript(checkNotNull(AgentId.parse("a1")))
        val (said, big) = agent.view(lines).entries
        assertEquals("Find it", assertIs<TranscriptItem.Prompt>(assertIs<ConversationEntry.Said>(said).item).text)
        assertEquals(ConversationEntry.Large(9L, 2_000_000L), big)
        val session = checkNotNull(SessionId.parse("s1").getOrNull())
        assertEquals("'s1/subagents/agent-a1.jsonl'", agent.pathOf(session))
        assertEquals("'s1.jsonl'", MainTranscript.pathOf(session))
    }
}
