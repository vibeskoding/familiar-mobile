package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.HostEventStore
import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.NotificationStore
import com.vibeskoding.familiar.app.feature.records.EventLedger
import com.vibeskoding.familiar.app.feature.records.HostEvent
import com.vibeskoding.familiar.app.feature.records.NotificationKind
import com.vibeskoding.familiar.app.feature.records.PostedNotification
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.time.WallClock

/** [EventLedger] in the local store. */
internal class SqlEventLedger(private val store: LocalStore, private val clock: WallClock) : EventLedger {
    override suspend fun accept(
        computerId: Long,
        events: List<HostEvent>,
        newOffset: Long,
    ): Outcome<List<HostEvent>, RepositoryError> =
        store.use { HostEventStore(it).accept(computerId, events, newOffset, clock.nowMillis()) }

    override suspend fun offset(computerId: Long): Outcome<Long, RepositoryError> =
        store.use { HostEventStore(it).offset(computerId) }

    override suspend fun notified(session: SessionRef, kind: NotificationKind): Outcome<Unit, RepositoryError> {
        val posted = PostedNotification(kind, clock.nowMillis())
        return store.use { NotificationStore(it).record(session.computerId, session.sessionId.value, posted) }
    }

    override suspend fun lastNotification(session: SessionRef): Outcome<PostedNotification?, RepositoryError> =
        store.use { NotificationStore(it).last(session.computerId, session.sessionId.value) }
}
