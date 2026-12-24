package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.app.support.TestComputer
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.host.fake.FakeSessionTerminal
import com.vibeskoding.familiar.host.fake.InMemorySettings
import com.vibeskoding.familiar.host.terminal.SessionTerminal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveRepliesTest {
    private val session = TestComputer().session
    private val settings = InMemorySettings()
    private var asked = 0

    private val terminal = object : SessionTerminal by FakeSessionTerminal() {
        override fun liveReply(session: SessionRef): Flow<List<String>> = flow {
            asked++
            emit(listOf("first line"))
        }
    }

    @Test
    fun theLinesComeWhileThePersonWantsThemAndTheTerminalIsNotAskedOtherwise() = runTest {
        val seen = mutableListOf<List<String>>()
        val reading = launch { liveReplies(settings, terminal, session).collect(seen::add) }
        advanceUntilIdle()
        settings.set(Settings.showLiveReply, false)
        advanceUntilIdle()

        assertEquals(listOf(listOf("first line"), emptyList()), seen)
        assertEquals(1, asked)
        reading.cancel()
    }
}
