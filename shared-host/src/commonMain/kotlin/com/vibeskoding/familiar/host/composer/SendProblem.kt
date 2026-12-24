package com.vibeskoding.familiar.host.composer

import com.vibeskoding.familiar.host.session.WakeError
import com.vibeskoding.familiar.host.terminal.TypeError

/** Why the last message was not typed, beyond what the state of the session says. */
public sealed interface SendProblem {
    /** The message could not be stored on the phone first, so it was not typed: a restart could send it twice. */
    public data object NotStored : SendProblem

    /** The computer's program did not take it. */
    public data class Refused(val error: TypeError) : SendProblem

    /** No process runs the session, and none could be started for it. */
    public data class NotStarted(val error: WakeError) : SendProblem
}
