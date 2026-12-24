package com.vibeskoding.familiar.app.data.composer

import com.vibeskoding.familiar.core.compose.OutboxState

/** Stores the messages of one session: what changed from `before` to `after`. False when it was not stored. */
internal fun interface OutboxKeeper {
    suspend fun save(before: OutboxState, after: OutboxState): Boolean
}
