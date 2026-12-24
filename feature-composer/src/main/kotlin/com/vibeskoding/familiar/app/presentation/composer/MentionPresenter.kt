package com.vibeskoding.familiar.app.presentation.composer

import com.vibeskoding.familiar.core.compose.searchMentions
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.composer.MentionListing
import com.vibeskoding.familiar.host.composer.MentionSource
import com.vibeskoding.familiar.host.session.SessionDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest

/** Finds files of a session to mention. The search runs on [work] and starts again with every letter. */
internal class MentionPresenter(
    private val session: SessionRef,
    private val source: () -> MentionSource,
    private val sessions: () -> SessionDirectory,
    private val work: CoroutineDispatcher,
) {
    /** The folder of the session, or null while the computer has not named it. */
    suspend fun folder(): String? = sessions().session(session).first()?.row?.cwd

    /** The picker for as long as it is open; [query] is what was typed so far. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun state(query: Flow<String>): Flow<MentionState> =
        combine(listing(), query, ::Pair).mapLatest { (listing, typed) -> stateOf(listing, typed) }.flowOn(work)

    private fun listing(): Flow<MentionListing> = flow {
        val folder = folder()
        emitAll(
            if (folder == null) {
                flowOf(MentionListing.Failed(HostError.NotFound(session.sessionId)))
            } else {
                source().list(session.computerId, folder)
            },
        )
    }

    private fun stateOf(listing: MentionListing, typed: String): MentionState = when (listing) {
        is MentionListing.Failed -> MentionState(loading = false, failed = true)
        is MentionListing.Found -> MentionState(searchMentions(listing.entries, typed), loading = !listing.complete)
    }
}
