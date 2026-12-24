package com.vibeskoding.familiar.host.transcript

import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentCount
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** What other features may know about a conversation; its reader and its window stay inside the chat feature. */
public interface SessionActivityFeed {
    /** The latest proven state; [TurnState.Unknown] until one is. */
    public fun turn(session: SessionRef): Flow<TurnState>

    /** How full the context is, or null while the computer does not say. */
    public fun context(session: SessionRef): Flow<ContextUse?>

    /** Items the transcript gains from the collection on; a sent prompt is confirmed by seeing it here. */
    public fun newItems(session: SessionRef): Flow<TranscriptItem>

    /** How many agents the session has, or null while that is not known. Zero is known: it never started one. */
    public fun agents(session: SessionRef): Flow<AgentCount?> = flowOf(null)
}
