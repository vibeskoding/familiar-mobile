package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * How many messages the person has sent from this phone while this was watched; [this] are those not in the transcript
 * yet. What is there at the start was not sent now, and one that waited and goes out later is not sent again
 * (US-140.6). O(n) for each list.
 */
internal fun Flow<List<OutgoingPrompt>>.sentCounts(): Flow<Int> = flow {
    var known: Set<String>? = null
    var count = 0
    collect { messages ->
        val ids = messages.mapTo(HashSet(), OutgoingPrompt::id)
        count += known?.let { before -> ids.count { it !in before } } ?: 0
        known = ids
        emit(count)
    }
}
