package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.db.Approval_log
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.db.Notification_log
import com.vibeskoding.familiar.app.data.store.db.Session_cache
import com.vibeskoding.familiar.core.session.SessionState

/** The one way to build the database object: it wires the adapters of the closed-set columns. */
internal object StoreDatabase {
    fun create(driver: SqlDriver): FamiliarDatabase = FamiliarDatabase(
        driver = driver,
        approval_logAdapter = Approval_log.Adapter(
            decisionAdapter = codedAdapter(ApprovalDecision.entries),
            auth_methodAdapter = codedAdapter(AuthMethod.entries),
        ),
        notification_logAdapter = Notification_log.Adapter(kindAdapter = codedAdapter(NotificationKind.entries)),
        session_cacheAdapter = Session_cache.Adapter(stateAdapter = CodedAdapter(SessionState.entries) { it.key }),
    )
}
