package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.core.session.SessionRow

/**
 * The last session list of one computer. [rows] is null while none was ever read, [readAtMillis] says when it was, and
 * [problem] why the newest read failed; an older list stays. Only an [isComplete] list holds every saved conversation.
 */
public data class ComputerSessions(
    val computerId: Long,
    val rows: List<SessionRow>? = null,
    val readAtMillis: Long? = null,
    val isComplete: Boolean = false,
    val problem: SessionListError? = null,
    /** Why the computer has no background sessions; null when it has them or nothing was read yet. */
    val backgroundOff: BackgroundOff? = null,
)

/**
 * The session lists the phone keeps for the next start: titles, states, folders and times, never the text of a
 * message (US-018.2). A list that cannot be read back is left out.
 */
public interface SessionListCache {
    /** The list kept for [computerId], or null when there is none. It says whether a new reading may build on it. */
    public suspend fun load(computerId: Long): ComputerSessions?

    /** Keeps [list] instead of the one before. */
    public suspend fun save(list: ComputerSessions)
}
