package com.vibeskoding.familiar.core.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionBusyTest {
    private val job = SessionRow(kind = SessionRow.KIND_BACKGROUND, pid = 7)

    @Test
    fun onlyAProcessThatWorksOrWaitsIsBusy() {
        val expected = mapOf(
            job.copy(status = "busy") to true,
            job.copy(status = "waiting") to true,
            job.copy(status = "idle", waitingFor = "dialog open") to true,
            job.copy(status = "idle", state = "working") to false,
            job.copy(status = "idle", state = "blocked") to false,
            job.copy(status = "newer word") to false,
            job.copy(state = "working") to true,
            job.copy(state = "done") to false,
            job.copy(status = "busy", pid = null) to false,
            job.copy(status = "busy", pid = 0) to false,
        )
        expected.forEach { (row, isBusy) -> assertEquals(isBusy, isBusy(row), "$row") }
    }

    @Test
    fun aSessionInAnotherProgramIsHeldElsewhere() {
        assertTrue(isHeldElsewhere(SessionRow(kind = "interactive", pid = 7)))
        assertTrue(isHeldElsewhere(job.copy(inPanel = true)))
        assertTrue(isHeldElsewhere(SessionRow(inOtherWindow = true)))
        assertFalse(isHeldElsewhere(job))
        assertFalse(isHeldElsewhere(SessionRow(kind = "interactive")))
    }
}
