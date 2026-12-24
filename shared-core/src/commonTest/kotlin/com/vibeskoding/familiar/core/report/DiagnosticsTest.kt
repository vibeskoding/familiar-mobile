package com.vibeskoding.familiar.core.report

import com.vibeskoding.familiar.core.connection.BackgroundStop
import com.vibeskoding.familiar.core.connection.StopReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiagnosticsTest {
    private val names = listOf(
        "contents.txt",
        "app.txt",
        "computers.txt",
        "connection-health.txt",
        "problems.txt",
        "log.txt",
    )

    private fun text(input: DiagnosticsInput, name: String) = Diagnostics.files(input).single { it.name == name }.text

    @Test
    fun anEmptyPhoneStillGivesEveryDocumentedFile() {
        val input = DiagnosticsInput("Familiar 1.0", 0, emptyList(), emptyList(), emptyList())
        assertEquals(names, Diagnostics.files(input).map { it.name })
        assertEquals("Nothing recorded.", text(input, "log.txt"))
        assertTrue(names.drop(1).all { it in text(input, "contents.txt") })
    }

    @Test
    fun itSaysWhatHappenedWithTimesInUtcAndComputersAsNumbers() {
        val input = DiagnosticsInput(
            environment = "Familiar 1.0",
            computers = 2,
            stops = listOf(BackgroundStop(0, null, StopReason.System, 5)),
            problems = listOf(
                Problem(ProblemCode.SendFailed, null, ProblemReason.Offline, 2, 0, 1_000, listOf(ReportAction.Send)),
            ),
            log = listOf(JournalLine(0, JournalKind.Action, action = ReportAction.Send)),
        )
        assertTrue("Computer 2:" in text(input, "computers.txt"))
        assertTrue("to unknown, reason system" in text(input, "connection-health.txt"))
        assertEquals(
            "send.failed, error offline, count 2, first 1970-01-01T00:00:00Z, last 1970-01-01T00:00:01Z, " +
                "after composer.send",
            text(input, "problems.txt"),
        )
        assertEquals("1970-01-01T00:00:00Z action composer.send", text(input, "log.txt"))
    }

    @Test
    fun theLogStopsAtItsNewestLinesAndStaysSmall() {
        val log = List(JournalText.MAX_LINES + 1) {
            JournalLine(it.toLong(), JournalKind.Problem, ProblemCode.SideQuestionFailed, ProblemReason.NotFound)
        }
        val files = Diagnostics.files(DiagnosticsInput("Familiar", 1, emptyList(), emptyList(), log))
        assertEquals(JournalText.MAX_LINES, files.single { it.name == "log.txt" }.text.lines().size)
        // Two megabytes is the limit of the whole archive (TE-68), before it is compressed.
        assertTrue(files.sumOf { it.text.length } < 2 * 1024 * 1024)
    }
}
