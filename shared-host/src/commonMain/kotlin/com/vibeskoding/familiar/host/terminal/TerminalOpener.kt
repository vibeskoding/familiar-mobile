package com.vibeskoding.familiar.host.terminal

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.terminal.TerminalScreen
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

    /**
     * A program started in [folder], an absolute path, only so that the person can answer whether they trust it: a
     * session cannot start in the background before that (US-043). The program ends with its terminal.
     */
    public data class Folder(override val computerId: Long, val folder: String) : TerminalPlace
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

/** What the screen of a program says about whether it may work in its folder. */
public enum class FolderTrust {
    /** The screen says nothing about it. */
    Unknown,

    /** The program asks whether the person trusts the folder. */
    Asked,

    /** The program takes messages, so nothing is left to answer. */
    Settled,
}

/** The terminal of one [TerminalPlace]. */
public interface PlaceTerminal : TerminalChannel {
    /**
     * Once [output] has completed: true when the program ended by itself, false when the connection under it broke. The
     * stream alone looks the same in both cases.
     */
    public suspend fun hasEnded(): Boolean

    /** What [screen], drawn from [output], says about the trust in the folder. It is only read; no key follows. */
    public fun folderTrust(screen: TerminalScreen): FolderTrust

    /**
     * True once [screen] is the program's own screen and not only a line printed before it. Until then no key of the
     * person is sent: it would reach a question that is not drawn yet.
     */
    public fun showsProgram(screen: TerminalScreen): Boolean

    /** After [hasEnded]: true when the session itself is over, false when it was only left or nobody knows. */
    public suspend fun isSessionOver(): Boolean
}

/** Opens the real screen of the computer's program for the person to use. */
public interface TerminalOpener {
    /** Opens [place] with the [size] of the view; the caller closes it. Closing never stops a session. */
    public suspend fun open(place: TerminalPlace, size: TerminalSize): Outcome<PlaceTerminal, OpenError>
}
