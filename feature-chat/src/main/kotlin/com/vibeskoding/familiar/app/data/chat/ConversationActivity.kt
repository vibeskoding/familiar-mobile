package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.AgentCount
import com.vibeskoding.familiar.core.transcript.ConversationEntry
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.core.transcript.agentCount
import com.vibeskoding.familiar.core.transcript.turnStateOf
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.transcript.AgentsNow
import com.vibeskoding.familiar.host.transcript.LiveConversation
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** Tells the other features what a conversation does, from the session list and the conversations that are followed. */
class ConversationActivity(
    private val conversations: LiveConversations,
    private val agents: () -> SessionAgents,
    private val sessions: () -> SessionDirectory,
) : SessionActivityFeed {
    override fun turn(session: SessionRef): Flow<TurnState> = flow {
        val rows = sessions().session(session).map { it?.row }
        emitAll(combine(rows, conversations.proof(session), ::turnOf).distinctUntilChanged())
    }

    override fun context(session: SessionRef): Flow<ContextUse?> =
        conversations.of(session).map { (it as? LiveConversation.Open)?.progress?.context }.distinctUntilChanged()

    override fun agents(session: SessionRef): Flow<AgentCount?> = flow {
        emitAll(agents().of(session).map { (it as? AgentsNow.Known)?.runs?.let(::agentCount) }.distinctUntilChanged())
    }

    override fun newItems(session: SessionRef): Flow<TranscriptItem> = flow {
        var seen: Seen? = null
        conversations.of(session).collect { live ->
            val before = seen
            if (live is LiveConversation.Open && before != null) {
                live.entries.writtenFrom(before.startIn(live)).forEach { emit(it.item) }
            }
            seen = live.seenAfter(before)
        }
    }
}

/** How far new items were told: until the byte [end] of the [opening], or of a transcript that did not exist yet. */
private data class Seen(val opening: Long?, val end: Long) {
    fun startIn(live: LiveConversation.Open): Long =
        if (opening == null || opening == live.opening) end else live.newFrom
}

private fun LiveConversation.seenAfter(before: Seen?): Seen? = when (this) {
    LiveConversation.Loading -> before

    is LiveConversation.Failed -> if (isUnwritten) Seen(opening = null, end = 0L) else before

    // Until everything written so far is here, a line may be older than the collection.
    is LiveConversation.Open -> if (before != null || isCurrent) Seen(opening, mark.end) else null
}

private fun turnOf(row: SessionRow?, proof: ConversationProof): TurnState = when (proof) {
    ConversationProof.NotFollowed -> turnStateOf(row, progress = null)

    // An early "idle" would let a message be typed before new items have their starting point.
    ConversationProof.Incomplete -> TurnState.Unknown

    is ConversationProof.Whole -> turnStateOf(row, proof.progress)
}

/** The drawn lines from the byte [offset] on. O(lines found), since new lines are at the end. */
private fun List<ConversationEntry>.writtenFrom(offset: Long): List<ConversationEntry.Said> =
    subList(indexOfLast { it.offset < offset } + 1, size).filterIsInstance<ConversationEntry.Said>()
