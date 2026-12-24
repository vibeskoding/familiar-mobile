package com.vibeskoding.familiar.app.feature.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError

/** The tables of the phone's store that features share. Small documents of one feature go to `PhoneState` instead. */
interface PhoneRecords {
    val approvals: ApprovalLog
    val sessions: SessionCache
    val events: EventLedger
    val bookmarks: Bookmarks

    /**
     * "Clear cache" (US-082): removes what the computer can give again, of [computerId] or of every computer when it is
     * null. Computers, pinned keys, the approval history and the preferences stay.
     */
    suspend fun clearCache(computerId: Long?): Outcome<Unit, RepositoryError>
}
