package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val NAMESPACE = "background-off"
private const val ACCEPTED = "accepted"

/**
 * The computers whose person wants them to stay without background sessions, so that the list explains it no more
 * (US-228.3). It is only about that explanation and changes nothing on the computer.
 */
public class BackgroundChoice(private val phoneState: PhoneState) {
    public fun accepted(): Flow<Set<Long>> = phoneState.entries(NAMESPACE)
        .map { kept -> kept.getOrNull().orEmpty().keys.mapNotNullTo(mutableSetOf()) { it.toLongOrNull() } }
        .distinctUntilChanged()

    public suspend fun accept(computerId: Long) {
        phoneState.write(NAMESPACE, mapOf("$computerId" to ACCEPTED))
    }

    /** The person wants to know about it again. */
    public suspend fun reconsider(computerId: Long) {
        phoneState.write(NAMESPACE, mapOf("$computerId" to null))
    }
}
