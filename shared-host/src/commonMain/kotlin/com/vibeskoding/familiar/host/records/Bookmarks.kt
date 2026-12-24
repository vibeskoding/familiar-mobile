package com.vibeskoding.familiar.host.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow

/** One bookmarked message; [id] is the cursor for the page that follows it. */
public data class Bookmark(
    public val id: Long,
    public val session: SessionRef,
    public val messageKey: String,
    public val createdAtMs: Long,
)

/** The bookmarked messages (US-146): keys only, never the text. */
public interface Bookmarks {
    /** The keys of the bookmarked messages of [session]; emits now and after every change. */
    public fun keysOf(session: SessionRef): Flow<Outcome<Set<String>, RepositoryError>>

    public suspend fun add(session: SessionRef, messageKey: String): Outcome<Unit, RepositoryError>

    public suspend fun remove(session: SessionRef, messageKey: String): Outcome<Unit, RepositoryError>

    /** At most [limit] bookmarks of every session, newest first, older than [beforeId]; the first page when null. */
    public suspend fun page(beforeId: Long?, limit: Int): Outcome<List<Bookmark>, RepositoryError>
}
