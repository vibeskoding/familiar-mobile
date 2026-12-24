package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.session.SessionListError
import kotlin.test.Test
import kotlin.test.assertEquals

class ListProblemTest {
    @Test
    fun everyReasonOfAMissingListIsNamed() {
        val problems = mapOf(
            SessionListError.CommandNotFound to ListProblem.NoCommand,
            SessionListError.CommandFailed(2, "no") to ListProblem.CommandFailed(2, "no"),
            SessionListError.UnexpectedOutput to ListProblem.NotAList,
            SessionListError.Transport(HostError.TimedOut) to ListProblem.TooSlow,
            SessionListError.Transport(HostError.Rejected("long")) to ListProblem.NotAList,
        )
        for ((error, problem) in problems) assertEquals(problem, problemOf(error))
    }
}
