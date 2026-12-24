package com.vibeskoding.familiar.app

import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AppGraphTest {
    private val platform = GraphPlatform(TestScope())

    private val session = SessionRef(1L, assertNotNull(SessionId.parse("s-1").getOrNull()))

    private val everyDestination = listOf(
        Destination.Sessions,
        Destination.Search,
        Destination.NewSession,
        Destination.Project(1L, "/p"),
        Destination.Chat(session),
        Destination.Agents(session),
        Destination.Terminal(session),
        Destination.AgentTerminal(1L),
        Destination.FolderTerminal(1L, "/p"),
        Destination.Files(session),
        Destination.FileView(session, "/p/a.txt"),
        Destination.Changes(session),
        Destination.Decision("d-1"),
        Destination.ApprovalHistory,
        Destination.Computers,
        Destination.AddComputer,
        Destination.ComputerDetails(1L),
        Destination.ComputerCards(1L),
        Destination.Settings,
        Destination.About,
        Destination.Report(),
    )

    @Test
    fun everyDestinationHasExactlyOneOwner() {
        val features = AppGraph(platform).features
        assertEquals(
            everyDestination.associateWith { 1 },
            everyDestination.associateWith { place -> features.count { it.owns(place) } },
        )
    }

    /** A port that is built on Android ends where it reads the context; one that waits for itself never ends. */
    @Test
    fun readingEveryPortEndsWithoutACycle() {
        val ports: List<AppGraph.() -> Any?> = listOf(
            { connections },
            { sessions },
            { activity },
            { terminal },
            { prompts },
            { approvals },
            { personCheck },
            { appLocker },
            { problems },
            { updates },
        )
        ports.forEachIndexed { index, read ->
            val failure = runCatching { AppGraph(platform).read() }.exceptionOrNull()
            assertTrue(failure == null || failure is NeedsPhone, "port $index: $failure")
        }
    }
}
