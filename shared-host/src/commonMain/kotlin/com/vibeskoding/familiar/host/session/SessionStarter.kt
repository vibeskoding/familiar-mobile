package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.BackgroundOff
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink

/**
 * A session that a person asked for: [prompt] is passed on unchanged, and [folder] is an absolute path. Without a
 * [name] the session is called what the agent calls it.
 */
public data class StartRequest(val computerId: Long, val folder: String, val prompt: String, val name: String = "")

/**
 * A session that runs. [rest] is the end of a prompt too long for one command; it goes to the session as a message.
 * [asksFirst] is true when the session waits for a person right after its start, as in a folder that nobody trusted
 * yet: only its own screen shows that question.
 */
public data class StartedSession(val sessionId: SessionId, val rest: String, val asksFirst: Boolean = false)

/** Why no new session is open. */
public sealed interface StartError {
    public data object NoPrompt : StartError

    public data object FolderGone : StartError

    /** Nobody trusted the folder on the computer yet. Only a person answers that question, in the terminal. */
    public data object NotTrusted : StartError

    /** The computer has no background sessions, for this [reason]. */
    public data class NoBackground(val reason: BackgroundOff) : StartError

    /** The command refused and said why. */
    public data class Refused(val message: String) : StartError

    /** The command started a session, but the list of the computer does not name it yet. */
    public data object NotFound : StartError

    /**
     * The computer could not be used. A connection that broke during the start leaves open whether a session runs, so
     * nothing starts it again by itself.
     */
    public data class Host(val cause: HostError) : StartError
}

/** Starts new sessions on a computer; the agent adapter implements it. */
public fun interface SessionStarter {
    public suspend fun start(link: HostLink, request: StartRequest): Outcome<StartedSession, StartError>
}
