package com.vibeskoding.familiar.host.transcript

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.ConversationSignal
import com.vibeskoding.familiar.core.transcript.LineLink
import com.vibeskoding.familiar.core.transcript.ToolResult
import com.vibeskoding.familiar.host.agent.HostError
import kotlinx.coroutines.flow.Flow

/** Where the next older page ends; only the reader that made it can read it. */
public data class PageCursor(val path: String, val end: Long)

/**
 * A run of a conversation, oldest first. [results] are the tool results found in it by the id of their call, which may
 * be in an older run. [signals] say what the run proves about the turn, and [links] how its lines hang together.
 */
public data class ConversationLines(
    val entries: List<ConversationEntry>,
    val results: Map<String, ToolResult>,
    val signals: List<ConversationSignal> = emptyList(),
    val links: List<LineLink> = emptyList(),
)

/** [lines] and where to go on before them, or `null` at the start of the conversation. */
public data class ConversationPage(val lines: ConversationLines, val earlier: PageCursor?)

/**
 * How far a conversation was followed: every line before the byte [end] of [path]. [file] and [head], the start of
 * the text, tell the same conversation from a replaced one.
 */
public data class TailMark(val path: String, val file: String, val end: Long, val head: String)

/** What following a conversation brings. [mark] is where to go on after it. */
public sealed interface ConversationUpdate {
    public val mark: TailMark

    /**
     * The newest page; everything read before is void. [continues] when it is the same conversation as before and only
     * too much was written meanwhile to read it all.
     */
    public data class Opened(val page: ConversationPage, val continues: Boolean, override val mark: TailMark) :
        ConversationUpdate

    /**
     * What was written since; empty when following works again and nothing was. [isCurrent] unless more is known to
     * follow at once.
     */
    public data class Grown(val lines: ConversationLines, val isCurrent: Boolean, override val mark: TailMark) :
        ConversationUpdate
}

/** Reads a conversation without touching the session. Nothing is stored. */
public interface ConversationReader {
    /**
     * Follows [session] until the collection ends: first [ConversationUpdate.Opened], or what was written after [from],
     * then every new line. A failure does not end the flow: it says that nothing new can be seen, and the next update
     * that it can again.
     */
    public fun follow(session: SessionRef, from: TailMark? = null): Flow<Outcome<ConversationUpdate, HostError>>

    /** The page just before [cursor]. */
    public suspend fun earlier(session: SessionRef, cursor: PageCursor): Outcome<ConversationPage, HostError>

    /** The first lines of the conversation, as many as one read holds, up to [cursor]. */
    public suspend fun beginning(session: SessionRef, cursor: PageCursor): Outcome<ConversationLines, HostError>
}
