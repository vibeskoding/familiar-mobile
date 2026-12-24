package com.vibeskoding.familiar.app.presentation.update

import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.host.fake.FakeComputers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class LaunchCheckTest {
    private val events = mutableListOf<String>()
    private val updates = FakeUpdates()
    private val desk = NewComputer("Desk", SshAddress("desk.lan", 22, "user"))

    @Test
    fun nothingIsAskedBeforeTheFirstComputerIsThere() = runTest {
        val computers = FakeComputers()
        val start = launch { LaunchCheck(computers, updates) { events += "plan" }.start() }
        runCurrent()
        assertEquals(emptyList(), updates.asked + events)
        computers.add(desk)
        start.join()
        assertEquals(listOf("check"), updates.asked)
        assertEquals(listOf("plan"), events)
    }
}
