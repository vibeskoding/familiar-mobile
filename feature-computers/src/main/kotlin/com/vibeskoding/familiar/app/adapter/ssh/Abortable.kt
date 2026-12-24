package com.vibeskoding.familiar.app.adapter.ssh

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Runs the blocking [block] on [dispatcher]. A blocking socket call does not notice a cancelled coroutine, so on
 * cancellation [abort] closes what the block waits for; the call returns only after the block has ended.
 */
internal suspend fun <T> abortable(
    dispatcher: CoroutineDispatcher,
    abort: () -> Unit,
    block: suspend CoroutineScope.() -> T,
): T = coroutineScope {
    val work = async(dispatcher, block = block)
    try {
        work.await()
    } catch (cancelled: CancellationException) {
        withContext(NonCancellable + dispatcher) { abort() }
        throw cancelled
    }
}
