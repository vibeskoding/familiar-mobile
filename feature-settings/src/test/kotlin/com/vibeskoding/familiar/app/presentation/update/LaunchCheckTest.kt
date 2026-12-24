package com.vibeskoding.familiar.app.presentation.update

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class LaunchCheckTest {
    private val events = mutableListOf<String>()
    private val updates = FakeUpdates()

    @Test
    fun nothingIsAskedBeforeTheSetUpIsDone() = runTest {
        val isDone = MutableStateFlow(false)
        val start = launch { LaunchCheck(isDone, updates) { events += "plan" }.start() }
        runCurrent()
        assertEquals(emptyList(), updates.asked + events)
        isDone.value = true
        start.join()
        assertEquals(listOf("check"), updates.asked)
        assertEquals(listOf("plan"), events)
    }
}
