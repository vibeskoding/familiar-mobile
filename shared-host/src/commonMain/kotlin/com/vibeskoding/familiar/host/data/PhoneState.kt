package com.vibeskoding.familiar.host.data

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow

/**
 * Small documents a feature keeps on the phone: held messages, archive marks, groups, mutes, drafts. Each feature owns
 * the [namespace][entries] named after it and builds its own repository on top. Never for secrets or for content of
 * the computer's files. Writes to one call are one transaction.
 */
public interface PhoneState {
    /** Every key and value of [namespace]; emits now and after every change. */
    public fun entries(namespace: String): Flow<Outcome<Map<String, String>, RepositoryError>>

    /** Applies [changes] to [namespace] in one transaction; a null value removes the key. */
    public suspend fun write(namespace: String, changes: Map<String, String?>): Outcome<Unit, RepositoryError>
}
