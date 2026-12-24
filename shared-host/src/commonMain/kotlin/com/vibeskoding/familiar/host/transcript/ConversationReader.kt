package com.vibeskoding.familiar.host.transcript

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.host.agent.HostError

/** Where the next older page ends; only the reader that made it can read it. */
public data class PageCursor(val path: String, val end: Long)

/**
 * A run of a conversation, oldest first. [results] are the tool results found in it by the id of their call, which may
 * be on an older page. [earlier] is where to go on, or `null` at the start of the conversation.
 */
public data class ConversationPage(
    val entries: List<ConversationEntry>,
    val results: Map<String, ToolResult>,
    val earlier: PageCursor?,
)

/** Reads a conversation backwards from its end, page by page, without touching the session. Nothing is stored. */
public interface ConversationReader {
    /** The newest page. */
    public suspend fun latest(session: SessionRef): Outcome<ConversationPage, HostError>

    /** The page just before [cursor]. */
    public suspend fun earlier(session: SessionRef, cursor: PageCursor): Outcome<ConversationPage, HostError>
}
