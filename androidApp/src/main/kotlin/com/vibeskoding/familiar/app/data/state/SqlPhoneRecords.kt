package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.CacheEraser
import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.StoreRetention
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.records.ApprovalLog
import com.vibeskoding.familiar.host.records.Bookmarks
import com.vibeskoding.familiar.host.records.EventLedger
import com.vibeskoding.familiar.host.records.PhoneRecords
import com.vibeskoding.familiar.host.records.SessionCache
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.time.WallClock

/** The shared tables of the local store. */
internal class SqlPhoneRecords(private val store: LocalStore, private val clock: WallClock) : PhoneRecords {
    private val marks = SqlBookmarks(store, clock)

    override val approvals: ApprovalLog = SqlApprovalLog(store)
    override val sessions: SessionCache = SqlSessionCache(store, clock)
    override val events: EventLedger = SqlEventLedger(store, clock)
    override val bookmarks: Bookmarks = marks

    /** Removes the event and notification rows past their time, in small batches so that no write waits long. */
    suspend fun purgeExpired() {
        do {
            val removed = store.use { StoreRetention(it).purgeExpiredBatch(clock.nowMillis()) }.getOrNull() ?: 0L
        } while (removed > 0L)
    }

    override suspend fun cacheSizeBytes(computerId: Long?): Outcome<Long, RepositoryError> = store.use { database ->
        val eraser = CacheEraser(database)
        if (computerId == null) eraser.sizeOfAll() else eraser.sizeOf(computerId)
    }

    override suspend fun clearCache(computerId: Long?): Outcome<Unit, RepositoryError> = store.use { database ->
        val eraser = CacheEraser(database)
        if (computerId == null) eraser.clearAll() else eraser.clearComputer(computerId)
    }.also { marks.changed() }
}
