package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.db.Approval_log
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.db.Notification_log
import com.vibeskoding.familiar.app.data.store.db.Session_cache

/** The one way to build the database object: it wires the adapters of the closed-set columns. */
internal object StoreDatabase {
    fun create(driver: SqlDriver): FamiliarDatabase = FamiliarDatabase(
        driver = driver,
        approval_logAdapter = Approval_log.Adapter(
            decisionAdapter = CodedAdapter(ApprovalDecision.entries),
            auth_methodAdapter = CodedAdapter(AuthMethod.entries),
        ),
        notification_logAdapter = Notification_log.Adapter(kindAdapter = CodedAdapter(NotificationKind.entries)),
        session_cacheAdapter = Session_cache.Adapter(stateAdapter = CodedAdapter(SessionState.entries)),
    )
}
