package com.vibeskoding.familiar.app.feature.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow

/** One bookmarked message; [id] is the cursor for the page that follows it. */
data class Bookmark(val id: Long, val session: SessionRef, val messageKey: String, val createdAtMs: Long)

/** The bookmarked messages (US-146): keys only, never the text. */
interface Bookmarks {
    /** The keys of the bookmarked messages of [session]; emits now and after every change. */
    fun keysOf(session: SessionRef): Flow<Outcome<Set<String>, RepositoryError>>

    suspend fun add(session: SessionRef, messageKey: String): Outcome<Unit, RepositoryError>

    suspend fun remove(session: SessionRef, messageKey: String): Outcome<Unit, RepositoryError>

    /** At most [limit] bookmarks of every session, newest first, older than [beforeId]; the first page when null. */
    suspend fun page(beforeId: Long?, limit: Int): Outcome<List<Bookmark>, RepositoryError>
}
