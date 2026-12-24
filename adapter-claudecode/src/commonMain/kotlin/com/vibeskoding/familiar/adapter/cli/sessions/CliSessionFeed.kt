package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.session.SessionFeed
import com.vibeskoding.familiar.host.session.SessionListError
import com.vibeskoding.familiar.host.session.SessionReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val MILLIS_PER_SECOND = 1000L

/** The session list from the user's own command and the times of the conversation files, over one channel. */
public object CliSessionFeed : SessionFeed {
    override fun follow(link: HostLink, known: List<SessionRow>): Flow<Outcome<SessionReading, SessionListError>> =
        flow {
            val ledger = SessionLedger(known)
            val since = known.maxOfOrNull { it.lastActivity ?: 0L } ?: 0L
            link.follow(feedScript(since / MILLIS_PER_SECOND)).collect { line ->
                when (line) {
                    is Outcome.Failure -> emit(Outcome.Failure(SessionListError.Transport(line.error)))
                    is Outcome.Success -> ledger.take(line.value)?.let { emit(it) }
                }
            }
        }
}
