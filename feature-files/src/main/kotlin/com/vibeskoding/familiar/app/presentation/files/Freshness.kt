package com.vibeskoding.familiar.app.presentation.files

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Several tool results in a row cause one refresh. */
private val SETTLE: Duration = 500.milliseconds

/** Changes from outside the session show after at most this long while the screen is in view. */
private val REFRESH_EVERY: Duration = 10.seconds

/** Calls [load] after each burst of [activity] and at a steady pace, for as long as it runs. */
internal suspend fun refreshAlong(activity: Flow<Unit>, load: () -> Unit): Unit = coroutineScope {
    launch {
        activity.collectLatest {
            delay(SETTLE)
            load()
        }
    }
    while (true) {
        delay(REFRESH_EVERY)
        load()
    }
}
