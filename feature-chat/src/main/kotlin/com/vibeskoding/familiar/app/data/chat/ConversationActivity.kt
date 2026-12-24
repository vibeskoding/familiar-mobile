package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.core.transcript.turnStateOf
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.transcript.LiveConversation
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** Tells the other features what a conversation does, from the session list and the conversations that are followed. */
class ConversationActivity(
    private val conversations: LiveConversations,
    private val sessions: () -> SessionDirectory,
) : SessionActivityFeed {
    override fun turn(session: SessionRef): Flow<TurnState> = flow {
        val rows = sessions().session(session).map { it?.row }
        combine(rows, conversations.progressIfFollowed(session), ::turnStateOf).distinctUntilChanged().collect(::emit)
    }

    override fun context(session: SessionRef): Flow<ContextUse?> =
        conversations.of(session).map { (it as? LiveConversation.Open)?.progress?.context }.distinctUntilChanged()

    override fun newItems(session: SessionRef): Flow<TranscriptItem> = flow {
        var opening: Long? = null
        var seen = 0L
        conversations.of(session).collect { live ->
            // Until everything written so far is here, a line may be older than the collection.
            if (live is LiveConversation.Open && (opening != null || live.isCurrent)) {
                if (opening == null) seen = live.mark.end else if (opening != live.opening) seen = live.newFrom
                opening = live.opening
                live.entries.writtenFrom(seen).forEach { emit(it.item) }
                seen = live.mark.end
            }
        }
    }
}

/** The drawn lines from the byte [offset] on. O(lines found), since new lines are at the end. */
private fun List<ConversationEntry>.writtenFrom(offset: Long): List<ConversationEntry.Said> =
    subList(indexOfLast { it.offset < offset } + 1, size).filterIsInstance<ConversationEntry.Said>()
