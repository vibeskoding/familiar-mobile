package com.vibeskoding.familiar.app.presentation.about

import com.vibeskoding.familiar.app.adapter.report.zipOf
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.report.JournalKind
import com.vibeskoding.familiar.core.report.JournalLine
import com.vibeskoding.familiar.core.report.UsageCounters
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.zip.ZipInputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiagnosticsSourceTest {
    private val computers = FakeComputers()

    private fun source(environment: String) = DiagnosticsSource(
        environment = { environment },
        computers = computers,
        stops = flowOf(emptyList()),
        problems = flowOf(emptyList()),
        log = { listOf(JournalLine(0, JournalKind.Opened)) },
    )

    private fun entries(bytes: ByteArray): Map<String, String> = ZipInputStream(bytes.inputStream()).use { zip ->
        generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes().decodeToString() }
    }

    @Test
    fun theArchiveHoldsTheDocumentedFilesAndNoNameOfAComputer() = runTest {
        computers.add(NewComputer("Zanzibar-box", SshAddress("zanzibar.example.net", 22, "quillon")))
        // A canary that would only get out through a phone whose name holds these words.
        val files = source("Familiar 1.0 on zanzibar.example.net of quillon").files().orEmpty()
        val zip = entries(zipOf(files))
        assertEquals(files.map { it.name }, zip.keys.toList())
        val all = zip.values.joinToString("\n")
        assertFalse("zanzibar" in all.lowercase(), all)
        assertFalse("quillon" in all, all)
        assertTrue("Computer 1:" in all)
        assertTrue("app.opened" in zip.getValue("log.txt"))
    }

    @Test
    fun nothingLeavesWhenTheComputersCannotBeRead() = runTest {
        computers.stored.value = Outcome.Failure(RepositoryError.Unavailable("locked"))
        assertNull(source("Familiar 1.0").files())
    }

    @Test
    fun aNumberShowsOnlyOnceSomethingWasCounted() {
        val none = usageUi(UsageCounters(), today = 100)
        assertNull(none.messagesSent)
        assertNull(none.cardsAnswered)
        assertNull(none.sessionsOpened)
        val some = usageUi(UsageCounters(daysUsed = 2, recentDays = listOf(99, 100), messagesSent = 3), today = 100)
        assertEquals(2, some.daysLastWeek)
        assertEquals(3, some.messagesSent)
    }
}
