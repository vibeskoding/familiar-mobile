package com.vibeskoding.familiar.host.terminal

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import kotlinx.coroutines.flow.Flow

/** Why the phone did not type into a session. Nothing was typed unless [Uncertain]. */
public sealed interface TypeError {
    /** A dialog or an unknown screen is open, so a key could answer it. */
    public data object NotAtPrompt : TypeError

    /** The session is held by another program and the phone may only read it. */
    public data object HeldElsewhere : TypeError

    /** The session's screens are not known for this version of the computer's program. */
    public data object UnknownScreen : TypeError

    /** The connection was lost after the keys left; the message may or may not have arrived. Never retried. */
    public data object Uncertain : TypeError

    /** The computer could not be used. */
    public data class Host(val cause: HostError) : TypeError
}

/** A dialog of the computer's program the phone walks through, with every screen checked before every key. */
public sealed interface GuardedFlow {
    /** Switch to the permission mode with this [key]; only modes the session itself offers. */
    public data class SwitchMode(val key: String) : GuardedFlow

    /** Go back to before the prompt with this transcript uuid. */
    public data class Rewind(val messageUuid: String) : GuardedFlow

    /** Continue from the prompt with this transcript uuid in a new session. */
    public data class Fork(val messageUuid: String) : GuardedFlow

    /** Stop one agent of the session. */
    public data class StopAgent(val agentId: String) : GuardedFlow

    /** Stop one background shell task of the session. */
    public data class StopTask(val taskId: String) : GuardedFlow

    /** Let the running command or agent go on in the background. */
    public data object SendToBackground : GuardedFlow

    /** Trust the folder the session asks about; the person confirmed it with the biometric check. */
    public data object TrustFolder : GuardedFlow
}

/** The only way any feature types into a session. It attaches when it must act and detaches after. */
public interface SessionTerminal {
    /** Types [text] as one bracketed paste and submits it. It never answers a dialog. */
    public suspend fun submit(session: SessionRef, text: String): Outcome<Unit, TypeError>

    /** Stops the turn that runs now. */
    public suspend fun interrupt(session: SessionRef): Outcome<Unit, TypeError>

    /** Runs [flow]; every key needs a recognised screen, and it stops at the first one that is not. */
    public suspend fun perform(session: SessionRef, flow: GuardedFlow): Outcome<Unit, TypeError>

    /** Reply lines on the screen that the transcript does not hold yet; empty when there are none (DEC-187). */
    public fun liveReply(session: SessionRef): Flow<List<String>>
}
