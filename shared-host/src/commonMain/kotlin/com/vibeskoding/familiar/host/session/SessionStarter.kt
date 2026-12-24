package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.HostLink

/** A session that a person asked for: [prompt] is passed on unchanged, and [folder] is an absolute path. */
public data class StartRequest(val computerId: Long, val folder: String, val prompt: String)

/** A session that runs. [rest] is the end of a prompt too long for one command; it goes to the session as a message. */
public data class StartedSession(val sessionId: SessionId, val rest: String)

/** Why no new session is open. */
public sealed interface StartError {
    public data object NoPrompt : StartError

    public data object FolderGone : StartError

    /** The command refused and said why; a folder that nobody trusted yet on the computer is one reason. */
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
