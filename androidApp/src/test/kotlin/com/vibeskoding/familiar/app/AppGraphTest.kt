package com.vibeskoding.familiar.app

import android.content.Context
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Platform
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.records.PhoneRecords
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AppGraphTest {
    private val platform = object : Platform {
        override val context: Context get() = throw NeedsPhone()
        override val scope: CoroutineScope = TestScope()
        override val clock: WallClock = WallClock { 0L }
        override val phoneState: PhoneState = InMemoryPhoneState()
        override val settings: SettingsStore = InMemorySettings()
        override val records: PhoneRecords get() = error("no feature may read a table while the graph is built")
        override val computers: ComputerRepository = FakeComputers()
    }

    private val session = SessionRef(1L, assertNotNull(SessionId.parse("s-1").getOrNull()))

    private val everyDestination = listOf(
        Destination.Sessions,
        Destination.Search,
        Destination.NewSession,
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
        Destination.Settings,
        Destination.About,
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

    private class NeedsPhone : IllegalStateException("only a phone has a context")
}
