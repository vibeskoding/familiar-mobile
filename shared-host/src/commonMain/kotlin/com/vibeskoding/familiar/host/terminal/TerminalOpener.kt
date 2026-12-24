package com.vibeskoding.familiar.host.terminal

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError

/** What a terminal view shows. */
public sealed interface TerminalPlace {
    /** The computer it runs on. */
    public val computerId: Long

    /** The own screen of [session]. */
    public data class Session(val session: SessionRef) : TerminalPlace {
        override val computerId: Long get() = session.computerId
    }

    /** The program's own list of the sessions of one computer. */
    public data class AgentView(override val computerId: Long) : TerminalPlace
}

/** Why a [TerminalPlace] has no terminal. */
public sealed interface OpenError {
    /** Another window on the computer holds the session; a second one would disturb it. */
    public data object HeldElsewhere : OpenError

    /** The session has no running process to attach to. */
    public data object NotRunning : OpenError

    /** The computer could not be used. */
    public data class Host(val cause: HostError) : OpenError
}

/** The terminal of one [TerminalPlace]. */
public interface PlaceTerminal : TerminalChannel {
    /**
     * Once [output] has completed: true when the program ended by itself, false when the connection under it broke. The
     * stream alone looks the same in both cases.
     */
    public suspend fun hasEnded(): Boolean
}

/** Opens the real screen of the computer's program for the person to use. */
public interface TerminalOpener {
    /** Attaches to [place] with the [size] of the view; the caller closes it. Closing never stops a session. */
    public suspend fun open(place: TerminalPlace, size: TerminalSize): Outcome<PlaceTerminal, OpenError>
}
