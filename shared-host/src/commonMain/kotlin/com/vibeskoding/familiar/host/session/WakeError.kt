package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.host.agent.HostError

/** Why a session was not continued. In every case nothing was sent to it. */
public sealed interface WakeError {
    /** The folder of the session does not exist any more (US-051.2). */
    public data object FolderGone : WakeError

    /** Another program on the computer, such as an editor or a terminal, runs the session. */
    public data object HeldElsewhere : WakeError

    /**
     * The computer started a copy instead of continuing the session. [isRemoved] is false when the copy was kept,
     * because it holds something or this launch did not make it. The session is never launched again (US-051.4).
     */
    public data class Copied(val isRemoved: Boolean) : WakeError

    /** The computer could not be used, or its command failed. */
    public data class Host(val cause: HostError) : WakeError
}
