package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.host.transport.ConnectError
import kotlinx.coroutines.flow.Flow

/**
 * Notes in [recorder] why a computer was not reached, as codes only: no name, address or message (DEC-178). The same
 * reason again is one entry until the computer was reached in between. O(computers) for each change.
 */
public suspend fun recordProblems(problems: Flow<Map<Long, ConnectError>>, recorder: ProblemRecorder) {
    var before = emptyMap<Long, ConnectError>()
    problems.collect { now ->
        now.filter { (id, error) -> before[id]?.let(::reasonOf) != reasonOf(error) }.values
            .mapNotNull(::reasonOf)
            .forEach { (code, reason) -> recorder.problem(code, error = reason) }
        before = now
    }
}

/** The entry for [error]; null for a first contact, which is a question to the person and no problem. */
private fun reasonOf(error: ConnectError): Pair<ProblemCode, ProblemReason?>? = when (error) {
    is ConnectError.UnverifiedIdentity -> null

    is ConnectError.IdentityChanged -> ProblemCode.HostKeyChanged to null

    ConnectError.SignInRefused, ConnectError.PhoneKeyUnavailable -> ProblemCode.ConnectionLost to ProblemReason.Auth

    ConnectError.Interrupted -> ProblemCode.ConnectionLost to ProblemReason.Closed

    ConnectError.NoRoute -> ProblemCode.ConnectionLost to ProblemReason.Offline

    ConnectError.UnknownName -> ProblemCode.ConnectionLost to ProblemReason.NotFound

    ConnectError.TimedOut -> ProblemCode.ConnectionLost to ProblemReason.Timeout

    ConnectError.Refused, ConnectError.NotSsh, is ConnectError.NoSafeAlgorithm,
    -> ProblemCode.ConnectionLost to ProblemReason.Refused
}
