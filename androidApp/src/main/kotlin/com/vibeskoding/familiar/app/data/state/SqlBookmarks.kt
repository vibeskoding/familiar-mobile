package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.BookmarkStore
import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.records.Bookmark
import com.vibeskoding.familiar.host.records.Bookmarks
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** [Bookmarks] in the local store. */
internal class SqlBookmarks(private val store: LocalStore, private val clock: WallClock) : Bookmarks {
    private val writes = MutableStateFlow(0L)

    override fun keysOf(session: SessionRef): Flow<Outcome<Set<String>, RepositoryError>> = writes.map {
        store.use { database -> BookmarkStore(database).keysOf(session.computerId, session.sessionId.value) }
    }

    override suspend fun add(session: SessionRef, messageKey: String): Outcome<Unit, RepositoryError> =
        change { it.add(session.computerId, session.sessionId.value, messageKey, clock.nowMillis()) }

    override suspend fun remove(session: SessionRef, messageKey: String): Outcome<Unit, RepositoryError> =
        change { it.remove(session.computerId, session.sessionId.value, messageKey) }

    override suspend fun page(beforeId: Long?, limit: Int): Outcome<List<Bookmark>, RepositoryError> =
        store.use { database ->
            BookmarkStore(database).page(beforeId, limit.toLong()).mapNotNull { row ->
                SessionId.parse(row.session_id).getOrNull()?.let { id ->
                    Bookmark(row.id, SessionRef(row.computer_id, id), row.message_key, row.created_at_ms)
                }
            }
        }

    /** Makes every collector read again, after a change that another class made. */
    fun changed() {
        writes.update { it + 1 }
    }

    private suspend fun change(work: (BookmarkStore) -> Unit): Outcome<Unit, RepositoryError> =
        store.use { work(BookmarkStore(it)) }.also { changed() }
}
