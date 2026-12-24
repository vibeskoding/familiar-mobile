package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SetupProgressTest {
    @Test
    fun theSetUpIsDoneOnlyAfterItsLastStepAndStaysSo() = runTest {
        val store = InMemoryPhoneState()
        val progress = SetupProgress(store)
        assertFalse(progress.isDone.first())
        progress.finish()
        assertTrue(progress.isDone.first())
        assertTrue(SetupProgress(store).isDone.first())
    }
}
