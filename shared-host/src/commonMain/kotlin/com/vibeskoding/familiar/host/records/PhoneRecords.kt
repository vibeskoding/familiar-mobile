package com.vibeskoding.familiar.host.records

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError

/** The tables of the phone's store that features share. Small documents of one feature go to `PhoneState` instead. */
public interface PhoneRecords {
    public val approvals: ApprovalLog
    public val sessions: SessionCache
    public val events: EventLedger
    public val bookmarks: Bookmarks

    /** How many bytes [clearCache] would free, of [computerId] or of every computer when it is null (US-082.1). */
    public suspend fun cacheSizeBytes(computerId: Long?): Outcome<Long, RepositoryError>

    /**
     * "Clear cache" (US-082): removes what the computer can give again, of [computerId] or of every computer when it is
     * null. Computers, pinned keys, the approval history and the preferences stay.
     */
    public suspend fun clearCache(computerId: Long?): Outcome<Unit, RepositoryError>
}
