package com.vibeskoding.familiar.app.data.store

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.db.Approval_log
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.db.Notification_log
import com.vibeskoding.familiar.app.data.store.db.Session_cache
import com.vibeskoding.familiar.app.feature.records.ApprovalDecision
import com.vibeskoding.familiar.app.feature.records.AuthMethod
import com.vibeskoding.familiar.app.feature.records.NotificationKind
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionState
import com.vibeskoding.familiar.host.repository.RepositoryError

/** The one way to build the database object: it wires the adapters of the closed-set columns. */
internal object StoreDatabase {
    /** Opens the app's own file; a file of a newer build stays untouched and is reported as unavailable. */
    fun open(context: Context): Outcome<FamiliarDatabase, RepositoryError> =
        when (val opened = AndroidStoreDriver.open(context)) {
            is StoreOpenResult.Opened -> Outcome.Success(create(opened.driver))

            is StoreOpenResult.StoreDowngradeDetected ->
                Outcome.Failure(RepositoryError.Unavailable("written by version ${opened.fileVersion}"))
        }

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
