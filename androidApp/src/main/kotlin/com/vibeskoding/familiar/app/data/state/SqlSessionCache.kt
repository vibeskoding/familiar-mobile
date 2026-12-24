package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.SessionCacheStore
import com.vibeskoding.familiar.app.feature.records.CachedSession
import com.vibeskoding.familiar.app.feature.records.SessionCache
import com.vibeskoding.familiar.app.feature.records.SessionCursor
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.time.WallClock

/** [SessionCache] in the local store. */
internal class SqlSessionCache(private val store: LocalStore, private val clock: WallClock) : SessionCache {
    override suspend fun replace(computerId: Long, sessions: List<CachedSession>): Outcome<Unit, RepositoryError> =
        store.use { SessionCacheStore(it).replace(computerId, sessions, clock.nowMillis()) }

    override suspend fun page(
        computerId: Long,
        after: SessionCursor?,
        limit: Int,
    ): Outcome<List<CachedSession>, RepositoryError> = store.use { database ->
        SessionCacheStore(database).page(computerId, after, limit.toLong()).map { row ->
            CachedSession(row.session_id, row.title, row.state, row.folder, row.last_activity_at_ms)
        }
    }
}
