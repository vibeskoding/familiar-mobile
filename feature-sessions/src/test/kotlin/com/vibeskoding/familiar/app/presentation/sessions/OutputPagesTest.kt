package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.session.ChangeError
import com.vibeskoding.familiar.host.session.RecentOutput
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val ESCAPE = "\u001b"

@OptIn(ExperimentalCoroutinesApi::class)
class OutputPagesTest {
    private var answer: Outcome<String, ChangeError> = Outcome.Success("")
    private val output = RecentOutput { answer }
    private val session =
        SessionEntry(SessionRef(1, checkNotNull(SessionId.parse("a").getOrNull())), "desk", SessionRow())

    @Test
    fun theWordsAreShownWithoutTheirControlSequences() = runTest {
        val pages = OutputPages(output, backgroundScope)
        answer = Outcome.Success("$ESCAPE[32mdone$ESCAPE[0m $ESCAPE[2Jnow 😀\r\n\n")
        pages.open(session)
        assertEquals(OutputPage(session, OutputState.Reading), pages.page.value)
        runCurrent()

        assertEquals<OutputState?>(OutputState.Shown("done now 😀"), pages.page.value?.state)
    }

    @Test
    fun nothingPrintedAndARefusalAreToldApart() = runTest {
        val pages = OutputPages(output, backgroundScope)
        answer = Outcome.Success("$ESCAPE[0m \n\n")
        pages.open(session)
        runCurrent()
        assertEquals<OutputState?>(OutputState.Empty, pages.page.value?.state)

        answer = Outcome.Failure(ChangeError.Refused("no"))
        pages.open(session)
        runCurrent()
        assertEquals<OutputState?>(OutputState.Unread(ChangeProblem.Refused("no")), pages.page.value?.state)
    }

    @Test
    fun aClosedPageStaysClosed() = runTest {
        val pages = OutputPages(output, backgroundScope)
        pages.open(session)
        pages.close()
        runCurrent()

        assertNull(pages.page.value)
    }
}
