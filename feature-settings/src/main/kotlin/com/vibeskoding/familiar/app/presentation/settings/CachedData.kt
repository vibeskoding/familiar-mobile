package com.vibeskoding.familiar.app.presentation.settings

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.records.PhoneRecords
import com.vibeskoding.familiar.host.repository.RepositoryError

/** What the phone keeps of a computer and can get again (US-082); a null id means every computer. */
interface CachedData {
    suspend fun sizeBytes(computerId: Long?): Outcome<Long, RepositoryError>

    suspend fun clear(computerId: Long?): Outcome<Unit, RepositoryError>
}

internal class RecordedCache(private val records: PhoneRecords) : CachedData {
    override suspend fun sizeBytes(computerId: Long?) = records.cacheSizeBytes(computerId)

    override suspend fun clear(computerId: Long?) = records.clearCache(computerId)
}
