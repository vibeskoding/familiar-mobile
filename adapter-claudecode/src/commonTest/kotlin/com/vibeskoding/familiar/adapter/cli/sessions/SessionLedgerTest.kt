package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.session.SessionListError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionLedgerTest {
    private val ledger = SessionLedger(emptyList())

    private fun fact(
        id: String,
        time: Long = 100,
        folders: String = "/w/app",
        own: String = "",
        given: String = "",
        prompt: String = "",
        source: String = "",
        end: String = "done",
    ) = listOf("S", time, "./-w-app/$id.jsonl", folders, own, given, prompt, source, end).joinToString("\t")

    private fun SessionLedger.rowsAfter(vararg lines: String): List<SessionRow> {
        lines.forEach { take(it) }
        return assertNotNull(take("E")?.getOrNull()).rows
    }

    @Test
    fun aSavedConversationIsARowWithItsFacts() {
        val row = ledger.rowsAfter("A\t0\t[]", "N\ts-1", fact("s-1", own = """Fix \"it\"""", given = "Other")).single()
        assertEquals("s-1", row.sessionId)
        assertEquals("Fix \"it\"", row.title)
        assertEquals("/w/app", row.cwd)
        assertEquals(100_000, row.lastActivity)
        assertEquals("done", row.endState)
        assertNull(row.kind)
    }

    @Test
    fun theTitleFallsBackToTheAgentsAndThenToThePrompt() {
        val rows = ledger.rowsAfter(fact("a", given = "Given", prompt = "P"), fact("b", prompt = "P"), fact("c"))
        val titles = rows.associate { it.sessionId.orEmpty() to it.title }
        assertEquals(mapOf("a" to "Given", "b" to "P", "c" to null), titles)
    }

    @Test
    fun aComputerWithoutBackgroundSessionsStillListsTheSavedOnes() {
        val setting = "'claude agents --json' is disabled by the 'disableAgentView' setting."
        val expected = mapOf(
            setting to BackgroundOff.Setting,
            "'claude agents --json' is disabled by CLAUDE_CODE_DISABLE_AGENT_VIEW." to BackgroundOff.Environment,
            "error: unknown option '--json'" to BackgroundOff.TooOld,
            "'--bg' is not enabled. If this is unexpected, retry in a moment." to BackgroundOff.NotEnabled,
        )
        expected.forEach { (words, reason) ->
            ledger.take("A\t1\t$words")
            ledger.take(fact("s-1", given = "T"))
            val reading = assertNotNull(ledger.take("E")?.getOrNull(), words)
            assertEquals(reason to listOf("s-1"), reading.backgroundOff to reading.rows.map { it.sessionId })
        }
        assertNull(ledger.take("A\t0\t[]")?.getOrNull()?.backgroundOff)
        listOf("error: unknown option '--model'", "disableAgentView", "'x' is not enabled").forEach { words ->
            val failure = assertIs<Outcome.Failure<SessionListError>>(ledger.take("A\t1\t$words"), words)
            assertEquals(SessionListError.CommandFailed(1, words), failure.error)
        }
    }

    @Test
    fun aListedJobTakesTheFactsAndIsNotRepeated() {
        val row = ledger.rowsAfter(
            "A\t0\t" + """[{"id":"j1","sessionId":"s-1","kind":"background","state":"working","cwd":"/w/x"}]""",
            fact("s-1", given = "T"),
        ).single()
        assertEquals("j1" to "T", row.id to row.title)
        assertEquals("/w/x", row.cwd)
    }

    @Test
    fun severalJobsOfOneConversationAreOneRowThatCountsTheOthers() {
        val row = ledger.rowsAfter(
            "A\t0\t" + """[{"id":"j1","sessionId":"s","startedAt":1},{"id":"j3","sessionId":"s","startedAt":3},
                {"id":"j2","sessionId":"s","startedAt":2,"pid":7}]""".replace("\n", " "),
        ).single()
        assertEquals("j2" to 2, row.id to row.olderJobs)
    }

    @Test
    fun aPanelOfAnEditorIsMarkedAndOneWithoutAConversationIsLeftOut() {
        val rows = ledger.rowsAfter(
            "P\t 7 8",
            "A\t0\t" + """[{"sessionId":"s","pid":7},{"sessionId":"empty","pid":8},{"sessionId":"tty","pid":9}]""",
            fact("s"),
        )
        assertEquals(mapOf("s" to true, "tty" to false), rows.associate { it.sessionId.orEmpty() to it.inOtherWindow })
    }

    @Test
    fun theOriginalOfANewerForkIsRewoundButNotOneUsedAgain() {
        val rows = ledger.rowsAfter(
            fact("old", time = 1),
            fact("fork", time = 2, source = "old"),
            fact("used", time = 9),
            fact("early", time = 5, source = "used"),
            fact("self", time = 5, source = "self"),
        ).associateBy { it.sessionId }
        assertEquals("fork", rows["old"]?.rewoundTo)
        assertNull(rows["used"]?.rewoundTo)
        assertNull(rows["self"]?.rewoundTo)
        assertEquals("old", rows["fork"]?.forkedFrom)
    }

    @Test
    fun aDeletedConversationLeavesAndAShorterReadKeepsTheOlderTitle() {
        ledger.rowsAfter("N\ta b", fact("a", own = "Mine"), fact("b"))
        val row = ledger.rowsAfter("N\ta", fact("a", time = 200, end = "")).single()
        assertEquals(Triple("Mine", "done", 200_000L), Triple(row.title, row.endState, row.lastActivity))
    }

    @Test
    fun knownRowsAreTheStartOfTheNextReading() {
        val known = listOf(SessionRow(sessionId = "k", title = "Known", lastActivity = 5), SessionRow(sessionId = "x"))
        val rows = SessionLedger(known).rowsAfter("N\tk", "A\t0\t[]")
        assertEquals(listOf("Known"), rows.map { it.title })
    }

    @Test
    fun aListBeforeTheFilesIsNotCompleteAndEveryOtherLineIsNoReading() {
        assertFalse(assertNotNull(ledger.take("A\t0\t[]")?.getOrNull()).isComplete)
        assertTrue(assertNotNull(ledger.take("E")?.getOrNull()).isComplete)
        listOf("", "Z", "N", "N\t", "S", "S\tx\ty", "P").forEach { assertNull(ledger.take(it), it) }
    }

    @Test
    fun anAnswerThatIsNoListIsAProblemUntilTheNextOne() {
        assertEquals(SessionListError.CommandNotFound, ledger.take("A\t127\t")?.errorOrNull())
        assertEquals(
            SessionListError.CommandFailed(2, "no such option"),
            ledger.take("A\t2\tno such option")?.errorOrNull(),
        )
        assertEquals(SessionListError.UnexpectedOutput, ledger.take("A\t0\tupdating")?.errorOrNull())
        assertEquals(SessionListError.UnexpectedOutput, ledger.take("A")?.errorOrNull())
        assertEquals(SessionListError.UnexpectedOutput, ledger.take("E")?.errorOrNull())
        assertEquals(true, ledger.take("A\t0\t[]") is Outcome.Success)
    }

    @Test
    fun aFactOfAnUnsafePathOrTimeIsIgnored() {
        val rows = ledger.rowsAfter(
            fact("..%2f"),
            fact("a b"),
            fact("ok").replace("\t100\t", "\t-1\t"),
            fact("ok").replace("\t100\t", "\t99999999999999999999\t"),
            fact("ok").replace(".jsonl", ".json"),
        )
        assertEquals(emptyList(), rows)
    }

    @Test
    fun theFolderIsTheOneTheProjectFolderIsNamedAfter() {
        val rows = ledger.rowsAfter(
            fact("a", folders = "/w/old\u001f/w/app"),
            fact("b", folders = "/other"),
            fact("c", folders = ""),
        )
        assertEquals(listOf("/w/app", "/other", null), rows.map { it.cwd })
    }

    @Test
    fun aCutTextLosesOnlyItsBrokenEnd() {
        assertEquals("a\nb", jsonText("a\\nb"))
        assertEquals("a", jsonText("a\\"))
        assertEquals("a", jsonText("a\\u00"))
        assertEquals("a\\", jsonText("a\\\\"))
        assertEquals("\uD83D\uDE00", jsonText("\\ud83d\\ude00"))
        assertEquals("caf", jsonText("caf\uFFFD"))
        assertEquals("", jsonText(""))
    }
}
