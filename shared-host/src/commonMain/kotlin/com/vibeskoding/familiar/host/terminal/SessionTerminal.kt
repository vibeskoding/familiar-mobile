package com.vibeskoding.familiar.host.terminal

import com.vibeskoding.familiar.core.driver.PromptTarget
import com.vibeskoding.familiar.core.driver.RewindScope
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import kotlinx.coroutines.flow.Flow

/**
 * Why the phone did not do what was asked. Unless it is [Uncertain], a message was not submitted and nothing of it is
 * left on the computer, so it may be sent again after every other error and never by itself after that one.
 */
public sealed interface TypeError {
    /** A dialog or an unknown screen is open, so a key could answer it. */
    public data object NotAtPrompt : TypeError

    /** A turn runs. It could open a dialog under the submit key, so a message waits until the turn ends. */
    public data object TurnRuns : TypeError

    /** The session is held by another program and the phone may only read it. */
    public data object HeldElsewhere : TypeError

    /** The session's screens are not known for this version of the computer's program. */
    public data object UnknownScreen : TypeError

    /** The message box on the computer holds text the phone did not put there. It is kept; nothing was typed. */
    public data class TypedElsewhere(val draft: String) : TypeError

    /** The session does not offer this choice, for example a mode it was not started with. */
    public data object NotOffered : TypeError

    /**
     * The switch can pass [mode], which lets more run than the mode before and the one asked for, and the person did
     * not agree to it. No key was pressed.
     */
    public data class PassesLooserMode(val mode: SessionMode) : TypeError

    /** The text is empty once the characters a terminal must not receive are removed. */
    public data object NothingToType : TypeError

    /** The keys left, but the screen did not show their effect; they may have worked. Never retried by itself. */
    public data object Uncertain : TypeError

    /** The computer could not be used. */
    public data class Host(val cause: HostError) : TypeError
}

/** The [mode] a session's screen showed when the phone last looked at it, and the process [pid] that showed it. */
public data class SeenMode(val mode: SessionMode, val pid: Long)

/** What a version of the program must be proven for, to show or hide a control before its target is known. */
public enum class GuardedAction {
    /** [SessionTerminal.submit] of a text that runs as a shell command; every other action is a [GuardedFlow]. */
    RunCommand,
    SwitchMode,
    Rewind,
    Fork,
    StopAgent,
    StopTask,
    SendToBackground,
    TakeBack,
    TrustFolder,
}

/** A dialog of the computer's program the phone walks through, with every screen checked before every key. */
public sealed interface GuardedFlow {
    /** The kind, as [SessionTerminal.offered] lists it. */
    public val action: GuardedAction

    /**
     * Switch to [mode]; [TypeError.NotOffered] when the session does not have it. The program steps through its modes,
     * so a switch can pass a looser one. It is refused with [TypeError.PassesLooserMode] until [agreedToPass] is the
     * mode that error names, which the person confirmed by its name.
     */
    public data class SwitchMode(val mode: SessionMode, val agreedToPass: SessionMode? = null) : GuardedFlow {
        override val action: GuardedAction get() = GuardedAction.SwitchMode
    }

    /** Go back to before [prompt] and restore [scope]. */
    public data class Rewind(val prompt: PromptTarget, val scope: RewindScope) : GuardedFlow {
        override val action: GuardedAction get() = GuardedAction.Rewind
    }

    /** Continue from [prompt] in a new session. */
    public data class Fork(val prompt: PromptTarget) : GuardedFlow {
        override val action: GuardedAction get() = GuardedAction.Fork
    }

    /** Stop one agent of the session. */
    public data class StopAgent(val agentId: String) : GuardedFlow {
        override val action: GuardedAction get() = GuardedAction.StopAgent
    }

    /** Stop one background shell task of the session. */
    public data class StopTask(val taskId: String) : GuardedFlow {
        override val action: GuardedAction get() = GuardedAction.StopTask
    }

    /** Let the running command or agent go on in the background. */
    public data object SendToBackground : GuardedFlow {
        override val action: GuardedAction get() = GuardedAction.SendToBackground
    }

    /** Withdraw [text], a message the program holds in its own queue behind the running turn. */
    public data class TakeBack(val text: String) : GuardedFlow {
        override val action: GuardedAction get() = GuardedAction.TakeBack
    }

    /** Trust the folder the session asks about; the person confirmed it with the biometric check. */
    public data object TrustFolder : GuardedFlow {
        override val action: GuardedAction get() = GuardedAction.TrustFolder
    }
}

/**
 * The only way any feature types into a session. It attaches when it must act and detaches after. Every call comes from
 * a person's action (the one exception is the auto-compact setting), and calls for one session run one after the other.
 */
public interface SessionTerminal {
    /**
     * The flows proven for the program version of [session]'s computer; empty while the version is not known. A control
     * whose action is missing here is hidden, and [perform] refuses it with [TypeError.UnknownScreen].
     */
    public fun offered(session: SessionRef): Flow<Set<GuardedAction>>

    /**
     * Types [text] as one bracketed paste and submits it. It never answers a dialog, and while a turn runs it types
     * nothing ([TypeError.TurnRuns]). Just before the submit key the session list is read once more: unless the same
     * process still runs this conversation and is idle, the text is taken out of the box again. Success means the
     * message box took it and is empty again; the transcript confirms it.
     *
     * [unanswered] is the last prompt of the transcript when it has neither a reply nor an interrupt marker, else null:
     * the program may have put that text back into its box. Exactly that text, or [text] itself from an earlier try, is
     * cleared first; any other text there is someone's draft and gives [TypeError.TypedElsewhere].
     *
     * A text that would run as a shell command is typed only where [GuardedAction.RunCommand] is offered, and a side
     * question never: it would enter the conversation. Both give [TypeError.UnknownScreen].
     *
     * [onProgress] gets the share of the text that is written, from 0 to 1, never falling. Cancelling the call before
     * the submit key is written ends the paste without that key, so the message is not sent.
     */
    public suspend fun submit(
        session: SessionRef,
        text: String,
        unanswered: String? = null,
        onProgress: (Float) -> Unit = {},
    ): Outcome<Unit, TypeError>

    /** Stops the turn that runs now; success without a key when none runs. */
    public suspend fun interrupt(session: SessionRef): Outcome<Unit, TypeError>

    /**
     * The mode the screen of [session] showed at the end of the last action of the phone, or null when none was seen
     * then. It reads nothing by itself, so a switch on the computer is not noticed, and it says nothing about another
     * process than [SeenMode.pid]: a session that is started again starts in its own mode.
     */
    public fun seenMode(session: SessionRef): Flow<SeenMode?>

    /** The mode the session's screen shows now. It only reads. */
    public suspend fun mode(session: SessionRef): Outcome<SessionMode, TypeError>

    /** Runs [flow]; every key needs a recognised screen, and it stops at the first one that is not. */
    public suspend fun perform(session: SessionRef, flow: GuardedFlow): Outcome<Unit, TypeError>

    /** Reply lines on the screen that the transcript does not hold yet; empty when there are none (DEC-187). */
    public fun liveReply(session: SessionRef): Flow<List<String>>
}
