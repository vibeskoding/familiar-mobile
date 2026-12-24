package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.CacheEraser
import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.feature.records.ApprovalLog
import com.vibeskoding.familiar.app.feature.records.Bookmarks
import com.vibeskoding.familiar.app.feature.records.EventLedger
import com.vibeskoding.familiar.app.feature.records.PhoneRecords
import com.vibeskoding.familiar.app.feature.records.SessionCache
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.time.WallClock

/** The shared tables of the local store. */
internal class SqlPhoneRecords(private val store: LocalStore, clock: WallClock) : PhoneRecords {
    private val marks = SqlBookmarks(store, clock)

    override val approvals: ApprovalLog = SqlApprovalLog(store)
    override val sessions: SessionCache = SqlSessionCache(store, clock)
    override val events: EventLedger = SqlEventLedger(store, clock)
    override val bookmarks: Bookmarks = marks

    override suspend fun clearCache(computerId: Long?): Outcome<Unit, RepositoryError> = store.use { database ->
        val eraser = CacheEraser(database)
        if (computerId == null) eraser.clearAll() else eraser.clearComputer(computerId)
    }.also { marks.changed() }
}
