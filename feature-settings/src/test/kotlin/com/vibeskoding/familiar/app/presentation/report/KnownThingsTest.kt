package com.vibeskoding.familiar.app.presentation.report

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.report.redact.Redactor
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.FakeSessionDirectory
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KnownThingsTest {
    private val computer = Computer(1, "Studio desktop", SshAddress("studio.lan", 22, "zainab"))

    private val session = SessionRef(1, assertIs<Outcome.Success<SessionId>>(SessionId.parse("a")).value)

    private fun entry(folder: String, title: String) =
        SessionEntry(session, "Studio desktop", SessionRow(cwd = folder, title = title))

    private suspend fun shown(text: String): String {
        val sessions = FakeSessionDirectory(
            listOf(
                entry("/srv/acme-billing", "Fix Zephyr invoice rounding"),
                entry("/srv/work/", "Tidy"),
            ),
        )
        val known = knownThings(FakeComputers(computer), sessions, listOf("Galaxy of Zainab"))
        return Redactor(assertNotNull(known)).redact(text).text
    }

    @Test
    fun computersProjectsTitlesAndThePhoneAreHidden() = runTest {
        listOf(
            "Studio desktop",
            "studio.lan",
            "zainab",
            "acme-billing",
            "Fix Zephyr invoice rounding",
            "invoice rounding",
            "Galaxy of Zainab",
        ).forEach { name ->
            assertFalse(name in shown("about $name today"), name)
        }
    }

    @Test
    fun computersThatCannotBeReadGiveNoNamesAtAll() = runTest {
        val computers = FakeComputers(computer)
        computers.stored.value = Outcome.Failure(RepositoryError.Unavailable("locked"))
        assertNull(knownThings(computers, FakeSessionDirectory(), emptyList()))
    }

    @Test
    fun plainWordsStayReadable() = runTest {
        val text = "the work is rounding off the invoice"
        assertTrue("work" in shown(text))
        assertTrue("rounding" in shown(text))
    }
}
