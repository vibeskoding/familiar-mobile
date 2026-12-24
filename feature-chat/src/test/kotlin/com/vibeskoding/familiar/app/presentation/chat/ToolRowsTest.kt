package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.DiffHunk
import com.vibeskoding.familiar.core.render.DiffLineKind
import com.vibeskoding.familiar.core.render.DiffStat
import com.vibeskoding.familiar.core.render.TextEdit
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentTally
import com.vibeskoding.familiar.core.transcript.CompactionFacts
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ToolField
import com.vibeskoding.familiar.core.transcript.ToolKind
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.core.transcript.ToolStep
import com.vibeskoding.familiar.core.transcript.ToolTally
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.ui.system.render.NativeMarkdown
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val PATCH = listOf(DiffHunk(1, 1, listOf(" a", "-b", "+c", "+d")))

class ToolRowsTest {
    private fun outcomeOf(name: String, facts: CallFacts) = facts.outcomeOf(ToolStep("t", name, emptyList()))

    @Test
    fun aCallRunsOnlyWhileTheTurnIsProvenToWork() {
        val facts = CallFacts(open = setOf("t"), turn = TurnState.Working)
        assertEquals(StepOutcome.Running, outcomeOf("Bash", facts))
        for (turn in TurnState.entries - TurnState.Working - TurnState.WaitingForPerson) {
            assertEquals(StepOutcome.NoResult, outcomeOf("Bash", facts.copy(turn = turn)), turn.name)
        }
        assertEquals(StepOutcome.NoResult, outcomeOf("Bash", facts.copy(open = emptySet())))
    }

    @Test
    fun aCallWaitsForThePersonExceptAnAgentAndACallThatIsOver() {
        val facts = CallFacts(open = setOf("t"), turn = TurnState.WaitingForPerson)
        assertEquals(StepOutcome.WaitingForPermission, outcomeOf("Bash", facts))
        assertEquals(StepOutcome.WaitingForAnswer, outcomeOf("AskUserQuestion", facts))
        assertEquals(StepOutcome.WaitingForAnswer, outcomeOf("ExitPlanMode", facts))
        assertEquals(StepOutcome.Running, outcomeOf("Task", facts))
        assertEquals(StepOutcome.NoResult, outcomeOf("Bash", facts.copy(open = emptySet())))
        val refused = facts.copy(results = mapOf("t" to ToolResult("no", failed = true)))
        assertEquals(StepOutcome.Failed, outcomeOf("Bash", refused))
        val inBackground = facts.copy(results = mapOf("t" to ToolResult("started")))
        assertEquals(StepOutcome.Done, outcomeOf("Bash", inBackground))
    }

    @Test
    fun withSeveralOpenCallsNoneIsSaidToBeTheOneThatAsks() {
        val facts = CallFacts(open = setOf("t", "u"), turn = TurnState.WaitingForPerson)

        assertEquals(StepOutcome.MayWaitForPermission, outcomeOf("Bash", facts))
        val answered = facts.copy(results = mapOf("u" to ToolResult("", failed = false)))
        assertEquals(StepOutcome.WaitingForPermission, outcomeOf("Bash", answered))
        assertEquals(StepOutcome.WaitingForPermission, outcomeOf("Bash", facts.copy(askers = setOf("t"))))
    }

    @Test
    fun whatAResultHeldForTheModelIsOneLineThatOpens() {
        val step = ToolStep("t", "Bash", emptyList())
        val result = ToolResult("out", note = "<system-reminder>be kind</system-reminder>")

        val closed = rowsOf(step, result, setOf("7/tool0"))
        val note = closed.filterIsInstance<ChatRow.Step>().single { it.kind == StepKind.SystemNote }
        assertEquals(Expansion.Closed, note.expansion)

        val opened = rowsOf(step, result, setOf("7/tool0", note.key))
        assertEquals(result.note, assertIs<ChatRow.Detail>(opened.last()).text)
        assertTrue(rowsOf(step, ToolResult("out"), setOf("7/tool0")).none { it.key == note.key })
    }

    private fun rowsOf(step: ToolStep, result: ToolResult?, open: Set<String> = emptySet()): List<ChatRow> =
        toolRows("7/tool0", step, CallFacts(listOfNotNull(result?.let { "t" to it }).toMap()), open)

    private fun rowOf(step: ToolStep, result: ToolResult?) = assertIs<ChatRow.Step>(rowsOf(step, result).single())

    private val edit = ToolStep(
        id = "t",
        name = "Edit",
        input = listOf(ToolField("file_path", "/a"), ToolField("old_string", "b"), ToolField("new_string", "c")),
        edits = listOf(TextEdit("b", "c")),
        editFields = setOf("old_string", "new_string"),
    )

    @Test
    fun aRowSaysHowLongTheResultIs() {
        val step = ToolStep("t", "Bash", emptyList())
        val sizes = listOf("" to null, "a" to 1, "a\n" to 1, "a\nb" to 2, "\n\n" to 2)
        for ((text, lines) in sizes) assertEquals(lines, rowOf(step, ToolResult(text)).lines, text)
        assertNull(rowOf(step, null).lines)
    }

    @Test
    fun aRowSaysWhatChangedOnlyWhenThatIsProven() {
        assertEquals(DiffStat(2, 1), rowOf(edit, ToolResult("ok", patch = PATCH)).stat)
        assertNull(rowOf(edit, ToolResult("ok")).stat)
        assertNull(rowOf(edit, null).stat)
        val write = ToolStep("t", "Write", emptyList(), listOf(TextEdit("", "a\nb", 1)))
        assertEquals(DiffStat(2, 0), rowOf(write, ToolResult("ok")).stat)
        assertNull(rowOf(write, ToolResult("no", failed = true)).stat)
        assertNull(rowOf(ToolStep("t", "Bash", emptyList()), ToolResult("ok")).stat)
    }

    @Test
    fun anOpenEditShowsTheChangeInPlaceOfItsFields() {
        val rows = rowsOf(edit, ToolResult("ok", patch = PATCH), setOf("7/tool0"))
        assertEquals("file_path", assertIs<ChatRow.Detail>(rows[1]).name)
        assertEquals(ChatRow.DiffHead("7/tool0/diff", DiffStat(2, 1), "7/tool0/diff/wrap", false), rows[2])
        val diff = assertIs<ChatRow.Diff>(rows[3])
        assertEquals(listOf(1, 2, 2, 3), diff.lines.map { it.number })
        assertEquals("ok", assertIs<ChatRow.Output>(rows[4]).output.text)
        val asked = rowsOf(edit, null, setOf("7/tool0", "7/tool0/diff/wrap"))
        val change = assertIs<ChatRow.Diff>(asked.last())
        assertEquals(true, change.isWrapped)
        assertEquals(listOf(DiffLineKind.Removed, DiffLineKind.Added), change.lines.map { it.kind })
    }

    @Test
    fun aChangeOfTwelveLinesIsWholeAndOneMoreIsAskedFor() {
        fun rowsOfChange(lines: Int, vararg open: String): List<ChatRow> {
            val patch = listOf(DiffHunk(1, 1, List(lines) { "+$it" }))
            return rowsOf(ToolStep("t", "Edit", emptyList()), ToolResult("", patch = patch), setOf("7/tool0", *open))
        }
        assertEquals(12, rowsOfChange(12).filterIsInstance<ChatRow.Diff>().single().lines.size)
        assertEquals(0, rowsOfChange(12).filterIsInstance<ChatRow.ShowAll>().size)
        val cut = rowsOfChange(13)
        assertEquals(12, cut.filterIsInstance<ChatRow.Diff>().single().lines.size)
        assertEquals(ChatRow.ShowAll("7/tool0/diff/all", 13), cut.filterIsInstance<ChatRow.ShowAll>().single())
        val whole = rowsOfChange(100, "7/tool0/diff/all").filterIsInstance<ChatRow.Diff>()
        assertEquals(100, whole.sumOf { it.lines.size })
        assertEquals(whole.size, whole.map { it.key }.toSet().size)
    }

    private fun groupOf(turn: TurnState, over: Int, vararg names: String): ChatRow.Group {
        val entries = names.mapIndexed { index, name ->
            val step = ToolStep("t$index", name, emptyList())
            ConversationEntry.Said(index.toLong(), TranscriptItem.ToolCall(index), steps = listOf(step))
        }
        val results = List(over) { "t$it" to ToolResult("", patch = PATCH) }.toMap()
        val facts = CallFacts(results, names.indices.map { "t$it" }.toSet(), turn)
        return assertIs<ChatRow.Group>(ChatRowBuilder(NativeMarkdown).rows(entries, facts, emptyMap()).first())
    }

    @Test
    fun aGroupThatRunsIsOpenAndNamesItsLastCall() {
        val group = groupOf(TurnState.Working, 1, "Read", "Task", "Bash")
        assertEquals(GroupNow.Running(ToolKind.Run, agents = 1), group.now)
        assertEquals(Expansion.Open, group.expansion)
        assertEquals(listOf(ToolTally(ToolKind.Read, 1)), group.tally)
    }

    @Test
    fun aGroupThatWaitsNeverReadsAsRunning() {
        val group = groupOf(TurnState.WaitingForPerson, 0, "Task", "Bash", "Bash")
        assertEquals(GroupNow.Waiting(2), group.now)
        assertEquals(Expansion.Open, group.expansion)
        assertEquals(emptyList(), group.tally)
    }

    @Test
    fun aGroupThatIsOverIsClosedAndSumsItsChanges() {
        val group = groupOf(TurnState.Working, 3, "Edit", "Edit", "Bash")
        assertEquals(GroupNow.Over, group.now)
        assertEquals(DiffStat(6, 3), group.stat)
        assertEquals(Expansion.Closed, group.expansion)
        val stopped = groupOf(TurnState.Idle, 2, "Bash", "Bash", "Bash")
        assertEquals(listOf(GroupNow.Over, 1), listOf(stopped.now, stopped.open))
        assertEquals(Expansion.Closed, stopped.expansion)
    }

    @Test
    fun anAgentGoesByWhatItIsAndSaysWhatItUsed() {
        val input = listOf(ToolField("description", "Find it"), ToolField("subagent_type", "Explore"))
        val tally = AgentTally(tools = 3, tokens = 1_000, millis = 5_000)
        val row = rowOf(ToolStep("t", "Task", input), ToolResult("ok", agent = tally))
        assertEquals(listOf("Explore", "Find it", tally), listOf(row.name, row.headline, row.agent))
        assertEquals("Task", rowOf(ToolStep("t", "Task", emptyList()), null).name)
        assertNull(rowOf(ToolStep("t", "Bash", emptyList()), ToolResult("ok", agent = tally)).agent)
    }

    @Test
    fun noOtherToolCanGoByTheNameOfAnAgent() {
        val input = listOf(ToolField("command", "reboot"), ToolField("subagent_type", "Read"))
        for (name in listOf("Bash", "mcp__x__Task", "task")) {
            assertEquals(name, rowOf(ToolStep("t", name, input), null).name)
        }
    }

    @Test
    fun aSummaryNeverSharesAKeyWithAnotherRowOfItsLine() {
        val entries = listOf(
            ConversationEntry.Summary(3L, "S"),
            ConversationEntry.Said(3L, TranscriptItem.Reply(0, "hi")),
        )
        val open = emptyMap<Long, Set<String>>().toggled("3/summary")
        val rows = ChatRowBuilder(NativeMarkdown).rows(entries, CallFacts(), open)
        assertEquals(3, rows.size)
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
    }

    @Test
    fun aCompactionOpensOnlyWhenItSaysMore() {
        fun rowOf(facts: CompactionFacts?) = ChatRowBuilder(NativeMarkdown).rows(
            listOf(ConversationEntry.Said(1L, TranscriptItem.Compaction(0), compaction = facts)),
            CallFacts(),
            emptyMap(),
        ).single()
        val facts = CompactionFacts(isAuto = true, before = 9, after = null, atMillis = null)
        assertEquals(ChatRow.Compacted("1", facts, Expansion.Closed), rowOf(facts))
        assertEquals(Expansion.Nothing, assertIs<ChatRow.Compacted>(rowOf(null)).expansion)
    }
}
