package com.vibeskoding.familiar.core.session

/**
 * One row of the session list: the fields of an entry of the agent list the host prints as JSON, plus the annotations
 * the app adds ([inPanel], [inOtherWindow], [endState], [rewoundTo], [continued]).
 *
 * Every text field is untrusted data from the host and is kept as received: an unknown value is not an error, it falls
 * through to a default in [stateOf]. A field that is absent is `null`.
 */
public data class SessionRow(
    /** Short id the host uses for a background session. */
    val id: String? = null,
    /** Conversation id; the CLI needs a canonical UUID where it resumes by this id. */
    val sessionId: String? = null,
    val cwd: String? = null,
    val name: String? = null,
    /** Start time, milliseconds since the epoch. */
    val startedAt: Long? = null,
    /** [KIND_BACKGROUND] for a session the host's supervisor runs; anything else is a saved or interactive one. */
    val kind: String? = null,
    /** Raw run state of a background session (`working`, `done`, `failed`, `stopped`, `blocked` or a newer value). */
    val state: String? = null,
    /** Raw activity (`busy`, `idle`, `waiting`). */
    val status: String? = null,
    /** What the session waits for; any non-empty text means it waits. */
    val waitingFor: String? = null,
    /** Process id; `null` or `0` means no process. */
    val pid: Long? = null,
    /** The session is open in a chat panel of this window. */
    val inPanel: Boolean = false,
    /** The session is open in a chat panel of another window. */
    val inOtherWindow: Boolean = false,
    /** How a saved conversation ended (`done`, `failed`, `waiting`, `interrupted`). */
    val endState: String? = null,
    /** Id of the conversation this one was rewound or forked into; non-empty marks the original as rewound. */
    val rewoundTo: String? = null,
    /**
     * [rewoundTo] names the session the host moved this conversation to after compacting it, not a rewind or a fork.
     * Together with [rewoundTo] and no process, it makes a stopped or done job record of the old session read as
     * [SessionState.Rewound] in [stateOf].
     */
    val continued: Boolean = false,
) {
    /** True when the row names a process. */
    public val hasProcess: Boolean get() = pid != null && pid != NO_PID

    public companion object {
        /** The [kind] of a background session. */
        public const val KIND_BACKGROUND: String = "background"

        private const val NO_PID: Long = 0L
    }
}
