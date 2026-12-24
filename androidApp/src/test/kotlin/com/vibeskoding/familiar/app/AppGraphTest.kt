package com.vibeskoding.familiar.app

import android.content.Context
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Platform
import com.vibeskoding.familiar.app.feature.records.PhoneRecords
import com.vibeskoding.familiar.app.presentation.support.FakeComputers
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.data.SettingsStore
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AppGraphTest {
    private val platform = object : Platform {
        override val context: Context get() = error("no feature may read the context while the graph is built")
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

    @Test
    fun readingEveryPortEndsWithoutACycle() {
        val graph = AppGraph(platform)
        val ports = with(graph) { listOf(connections, sessions, activity, terminal, prompts, approvals, personCheck) }
        assertEquals(ports.size, ports.toSet().size)
    }

    @Test
    fun homeIsNeverRemovedFromTheBackStack() {
        val stack = BackStack(Destination.Sessions)
        stack.open(Destination.Settings)
        stack.open(Destination.Settings)
        stack.back()
        stack.back()
        assertEquals<Destination>(Destination.Sessions, stack.current)
    }
}
