package com.vibeskoding.familiar.host.fake

import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.ContextUse
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.ApprovalDesk
import com.vibeskoding.familiar.host.session.SessionDirectory
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** A session list a test sets through [current]. */
public class FakeSessionDirectory(entries: List<SessionEntry> = emptyList()) : SessionDirectory {
    public val current: MutableStateFlow<List<SessionEntry>> = MutableStateFlow(entries)

    override fun sessions(): Flow<List<SessionEntry>> = current

    override fun session(ref: SessionRef): Flow<SessionEntry?> = current.map { all -> all.find { it.ref == ref } }

    override suspend fun refresh(): Unit = Unit
}

/** Activity a test sets through [turnState]; every session shares it. */
public class FakeActivityFeed(
    public val turnState: MutableStateFlow<TurnState> = MutableStateFlow(TurnState.Unknown),
    private val use: ContextUse? = null,
    private val items: List<TranscriptItem> = emptyList(),
) : SessionActivityFeed {
    override fun turn(session: SessionRef): Flow<TurnState> = turnState

    override fun context(session: SessionRef): Flow<ContextUse?> = flowOf(use)

    override fun newItems(session: SessionRef): Flow<TranscriptItem> = items.asFlow()
}

/** Open requests a test sets through [current]; a denied one is recorded in [denied] and leaves the list. */
public class FakeApprovalDesk(decisions: List<PendingDecision> = emptyList()) : ApprovalDesk {
    public val current: MutableStateFlow<List<PendingDecision>> = MutableStateFlow(decisions)

    public val denied: MutableList<String> = mutableListOf()

    override fun pending(): Flow<List<PendingDecision>> = current

    override suspend fun deny(decisionId: String): Outcome<Unit, HostError> {
        denied += decisionId
        current.update { all -> all.filterNot { it.id == decisionId } }
        return Outcome.Success(Unit)
    }
}
