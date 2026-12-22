package com.vibeskoding.familiar.core.session

import kotlin.test.Test
import kotlin.test.assertEquals

class StateOfTest {
    private fun background(
        state: String? = null,
        status: String? = null,
        waitingFor: String? = null,
        pid: Long? = null,
    ) = SessionRow(
        kind = SessionRow.KIND_BACKGROUND,
        state = state,
        status = status,
        waitingFor = waitingFor,
        pid = pid,
    )

    @Test
    fun theEightStatesKeepTheirWireKeys() {
        assertEquals(
            listOf("panel", "waiting", "working", "done", "stopped", "saved", "interrupted", "rewound"),
            SessionState.entries.map { it.key },
        )
    }

    @Test
    fun noRowIsASavedConversation() {
        assertEquals(SessionState.Saved, stateOf(null))
        assertEquals(SessionState.Saved, stateOf(SessionRow()))
    }

    @Test
    fun aPanelMarkBeatsEveryOtherField() {
        assertEquals(SessionState.Panel, stateOf(SessionRow(inPanel = true, endState = "failed", rewoundTo = "x")))
        assertEquals(SessionState.Panel, stateOf(background(state = "blocked").copy(inOtherWindow = true)))
    }

    @Test
    fun rawBlockedIsWaitingWithOrWithoutAProcess() {
        assertEquals(SessionState.Waiting, stateOf(background(state = "blocked", pid = 1)))
        assertEquals(SessionState.Waiting, stateOf(background(state = "blocked")))
    }

    @Test
    fun rawFailedAndStoppedAreStopped() {
        assertEquals(SessionState.Stopped, stateOf(background(state = "failed", pid = 7)))
        assertEquals(SessionState.Stopped, stateOf(background(state = "stopped", pid = 7)))
    }

    @Test
    fun waitingBeatsWorkingAndDone() {
        assertEquals(SessionState.Waiting, stateOf(background(state = "working", status = "waiting")))
        assertEquals(SessionState.Waiting, stateOf(background(state = "done", waitingFor = "dialog")))
    }

    @Test
    fun anEmptyWaitingForIsNotWaiting() {
        assertEquals(SessionState.Done, stateOf(background(state = "done", waitingFor = "")))
    }

    @Test
    fun busyBeatsADoneState() {
        assertEquals(SessionState.Working, stateOf(background(state = "done", status = "busy")))
        assertEquals(SessionState.Working, stateOf(background(state = "working")))
    }

    @Test
    fun doneIsDoneWithOrWithoutAProcess() {
        assertEquals(SessionState.Done, stateOf(background(state = "done", pid = 9)))
        assertEquals(SessionState.Done, stateOf(background(state = "done")))
    }

    @Test
    fun anUnknownOrMissingStateFallsBackToTheProcess() {
        for (state in listOf(null, "", "new-thing", "DONE")) {
            assertEquals(SessionState.Working, stateOf(background(state = state, pid = 1)), "state=$state with pid")
            assertEquals(SessionState.Stopped, stateOf(background(state = state)), "state=$state without pid")
        }
    }

    @Test
    fun aZeroProcessIdIsNoProcess() {
        assertEquals(SessionState.Stopped, stateOf(background(pid = 0)))
        assertEquals(false, SessionRow(pid = 0).hasProcess)
        assertEquals(true, SessionRow(pid = 1).hasProcess)
        assertEquals(false, SessionRow().hasProcess)
    }

    @Test
    fun onlyAPositiveSafeIntegerIsAProcessId() {
        val maxSafe = 9_007_199_254_740_991L
        for (pid in listOf(1L, 2L, 4242L, maxSafe - 1, maxSafe)) {
            assertEquals(true, SessionRow(pid = pid).hasProcess, "pid=$pid")
            assertEquals(SessionState.Working, stateOf(background(pid = pid)), "pid=$pid")
        }
        for (pid in listOf(0L, -1L, Long.MIN_VALUE, maxSafe + 1, Long.MAX_VALUE)) {
            assertEquals(false, SessionRow(pid = pid).hasProcess, "pid=$pid")
            assertEquals(SessionState.Stopped, stateOf(background(pid = pid)), "pid=$pid")
        }
    }

    @Test
    fun aContinuedRecordWithANegativePidIsRewound() {
        val row = background(state = "stopped", pid = -1).copy(rewoundTo = "x", continued = true)
        assertEquals(SessionState.Rewound, stateOf(row))
    }

    @Test
    fun aSavedConversationFollowsItsEndState() {
        val expected = mapOf(
            "done" to SessionState.Done,
            "failed" to SessionState.Stopped,
            "waiting" to SessionState.Waiting,
            "interrupted" to SessionState.Interrupted,
        )
        for ((endState, state) in expected) assertEquals(state, stateOf(SessionRow(endState = endState)), endState)
    }

    @Test
    fun anUnknownOrInheritedEndStateIsSaved() {
        val unknown =
            listOf(null, "", "other", "DONE", "Done", " done", "stopped", "constructor", "toString", "__proto__") +
                "hasOwnProperty"
        for (endState in unknown) {
            assertEquals(
                SessionState.Saved,
                stateOf(SessionRow(endState = endState)),
                "endState=$endState",
            )
        }
    }

    @Test
    fun theEndStateAndRewindAreIgnoredForABackgroundSession() {
        assertEquals(SessionState.Done, stateOf(background(state = "done").copy(endState = "failed")))
        assertEquals(SessionState.Stopped, stateOf(background(state = "stopped").copy(rewoundTo = "x")))
    }

    @Test
    fun aRewoundMarkBeatsTheEndStateButAnEmptyOneIsNoMark() {
        assertEquals(SessionState.Rewound, stateOf(SessionRow(endState = "failed", rewoundTo = "0b3f1c52")))
        assertEquals(SessionState.Stopped, stateOf(SessionRow(endState = "failed", rewoundTo = "")))
    }

    @Test
    fun aKindThatIsNotBackgroundIsASavedOrInteractiveRow() {
        assertEquals(SessionState.Saved, stateOf(SessionRow(kind = "interactive", pid = 9, status = "busy")))
        assertEquals(SessionState.Saved, stateOf(SessionRow(kind = "Background", state = "working")))
    }

    @Test
    fun aContinuedJobRecordWithoutAProcessIsRewound() {
        for (state in listOf("stopped", "failed", "done", null)) {
            val row = background(state = state).copy(rewoundTo = "0b3f1c52", continued = true)
            assertEquals(SessionState.Rewound, stateOf(row), "state=$state")
        }
        val zeroPid = background(state = "stopped", pid = 0).copy(rewoundTo = "x", continued = true)
        assertEquals(SessionState.Rewound, stateOf(zeroPid))
    }

    @Test
    fun aContinuedJobRecordThatIsLiveKeepsItsState() {
        val continued = background(state = "stopped").copy(rewoundTo = "x", continued = true)
        assertEquals(SessionState.Stopped, stateOf(continued.copy(pid = 4242)))
        assertEquals(SessionState.Working, stateOf(continued.copy(state = "working")))
        assertEquals(SessionState.Working, stateOf(continued.copy(state = null, status = "busy")))
        assertEquals(SessionState.Waiting, stateOf(continued.copy(status = "waiting")))
        assertEquals(SessionState.Waiting, stateOf(continued.copy(state = "blocked")))
        assertEquals(SessionState.Waiting, stateOf(continued.copy(waitingFor = "dialog")))
    }

    @Test
    fun theContinuedMarkNeedsANonEmptyRewoundToAndAPanelBeatsIt() {
        val stopped = background(state = "stopped")
        assertEquals(SessionState.Stopped, stateOf(stopped.copy(continued = true)))
        assertEquals(SessionState.Stopped, stateOf(stopped.copy(rewoundTo = "", continued = true)))
        assertEquals(SessionState.Stopped, stateOf(stopped.copy(rewoundTo = "x")))
        assertEquals(SessionState.Panel, stateOf(stopped.copy(rewoundTo = "x", continued = true, inPanel = true)))
    }

    @Test
    fun theContinuedMarkChangesNothingForASavedConversation() {
        assertEquals(SessionState.Rewound, stateOf(SessionRow(endState = "failed", rewoundTo = "x", continued = true)))
        assertEquals(SessionState.Stopped, stateOf(SessionRow(endState = "failed", continued = true)))
    }
}
