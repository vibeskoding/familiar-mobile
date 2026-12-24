package com.vibeskoding.familiar.core.report

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProblemLogTest {
    private val start = 1_800_000_000_000L

    private fun problem(
        at: Long = start,
        code: ProblemCode = ProblemCode.SendFailed,
        state: ProblemState? = null,
        error: ProblemReason? = null,
        actions: List<ReportAction> = emptyList(),
    ) = Problem(code, state, error, count = 1, at, at, actions)

    @Test
    fun theSameProblemWithinAMinuteIsNotCountedAgain() {
        val once = ProblemLog().record(problem())
        assertEquals(once, once.record(problem(start + 59_999)))
        val twice = once.record(problem(start + 60_000)).problems.single()
        assertEquals(2, twice.count)
        assertEquals(start, twice.firstAtMillis)
        assertEquals(start + 60_000, twice.lastAtMillis)
    }

    @Test
    fun anotherStateOrErrorIsAnotherProblem() {
        val log = ProblemLog().record(problem())
            .record(problem(state = ProblemState.Working))
            .record(problem(error = ProblemReason.Timeout))
            .record(problem(code = ProblemCode.StartFailed))
        assertEquals(4, log.problems.size)
    }

    @Test
    fun theFortyFirstEntryReplacesTheOldest() {
        val kinds = ProblemCode.entries.flatMap { code -> ProblemReason.entries.map { code to it } }.take(41)
        val log = kinds.foldIndexed(ProblemLog()) { index, all, (code, error) ->
            all.record(problem(start + index, code, error = error))
        }
        assertEquals(40, log.problems.size)
        assertEquals(kinds.drop(1), log.problems.map { it.code to it.error })
    }

    @Test
    fun anEntryIsGoneOneMillisecondAfterSevenDays() {
        val log = ProblemLog().record(problem())
        val week = 7L * 24 * 60 * 60 * 1_000
        assertEquals(1, log.keptAt(start + week).problems.size)
        assertEquals(0, log.keptAt(start + week + 1).problems.size)
        assertEquals(0, log.keptAt(start - week - 1).problems.size)
    }

    @Test
    fun everyEntryIsReadBackAsItWasWritten() {
        val every = ProblemCode.entries.mapIndexed { index, code ->
            problem(
                at = start + index,
                code = code,
                state = ProblemState.entries.getOrNull(index % 3),
                error = ProblemReason.entries.getOrNull(index % 7),
                actions = ReportAction.entries.take(index % 5),
            )
        }
        assertEquals(ProblemLog(every), ProblemLogText.read(ProblemLogText.write(ProblemLog(every))))
        assertEquals(ProblemLog(), ProblemLogText.read(ProblemLogText.write(ProblemLog())))
    }

    @Test
    fun aLineWithAnythingOutsideTheCatalogueIsDropped() {
        val good = listOf("send.failed", "working", "timeout", "2", "10", "20", "composer.send").joinToString("\t")
        assertEquals(1, ProblemLogText.read(good).problems.size)
        listOf(
            good.replace("send.failed", "my secret prompt"),
            good.replace("working", "/home/user/work"),
            good.replace("timeout", "because of ghp_x"),
            good.replace("\t2\t", "\t0\t"),
            good.replace("\t2\t", "\t99999999999\t"),
            good.replace("10\t20", "20\t10"),
            good.replace("20", "soon"),
            good.substringBeforeLast('\t'),
            "$good\textra",
            "",
        ).forEach { assertEquals(emptyList(), ProblemLogText.read(it).problems, it) }
    }

    @Test
    fun anUnknownActionIsDroppedAndTheProblemStays() {
        val line = listOf("send.failed", "", "", "1", "10", "10", "composer.send,rm -rf,card.answer").joinToString("\t")
        val read = ProblemLogText.read(line).problems.single()
        assertEquals(listOf(ReportAction.Send, ReportAction.AnswerCard), read.actions)
    }

    @Test
    fun theKeysAreUniqueAndFitTheStoredForm() {
        val lists = listOf(ProblemCode.entries, ProblemState.entries, ProblemReason.entries, ReportAction.entries)
        lists.forEach { values -> assertEquals(values.size, values.map { it.key }.toSet().size) }
        assertTrue(lists.flatten().all { Regex("[a-zA-Z.-]{1,60}").matches(it.key) })
    }
}
