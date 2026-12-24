package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val NAMESPACE = "computers.setup"
private const val DONE = "done"
private const val YES = "1"

/**
 * Whether the person has been through the "Set up Familiar" wizard to its last step (US-010). What must not happen
 * before the person has read that step, such as the first look for an update (US-073.5), waits for [isDone].
 */
public class SetupProgress(private val store: PhoneState) {
    /** Emits now and when it changes; it stays true for as long as the app has its data. */
    public val isDone: Flow<Boolean> =
        store.entries(NAMESPACE).map { read -> DONE in read.getOrNull().orEmpty() }.distinctUntilChanged()

    /** The person has read the Done step and goes on to the app. */
    public suspend fun finish(): Outcome<Unit, RepositoryError> = store.write(NAMESPACE, mapOf(DONE to YES))
}
