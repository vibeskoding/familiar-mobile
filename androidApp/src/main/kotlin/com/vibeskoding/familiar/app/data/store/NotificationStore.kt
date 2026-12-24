package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.feature.records.PostedNotification

/** What was announced for each session, so that the same state is not announced twice. */
internal class NotificationStore(database: FamiliarDatabase) {
    private val queries = database.notificationQueries

    fun record(computerId: Long, sessionId: String, posted: PostedNotification) {
        queries.insertNotification(computerId, sessionId, posted.kind, posted.postedAtMs)
    }

    fun last(computerId: Long, sessionId: String): PostedNotification? =
        queries.lastNotificationForSession(computerId, sessionId, ::PostedNotification).executeAsOneOrNull()
}
