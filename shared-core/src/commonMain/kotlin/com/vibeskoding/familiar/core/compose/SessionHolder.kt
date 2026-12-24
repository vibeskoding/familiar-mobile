package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.SessionRow

/** Who else runs a session, so that the phone can only read it: a second writer would split the conversation. */
public enum class SessionHolder {
    /** A chat panel of the editor (US-049). */
    Editor,

    /** Another program, such as a terminal the session was started in (US-050). */
    OtherProgram,
}

/**
 * Who holds the session of [row], or null when a message may go to it. A background session is never held: every
 * client, the phone too, only attaches to it. A session without a process is started by the message.
 */
public fun holderOf(row: SessionRow): SessionHolder? = when {
    row.inPanel || row.inOtherWindow -> SessionHolder.Editor
    row.hasProcess && row.kind != SessionRow.KIND_BACKGROUND -> SessionHolder.OtherProgram
    else -> null
}
