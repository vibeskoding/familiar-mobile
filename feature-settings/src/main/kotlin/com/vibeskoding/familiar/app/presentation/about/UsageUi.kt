package com.vibeskoding.familiar.app.presentation.about

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.report.UsageCounters

/**
 * The person's own numbers as About shows them (US-080.1). A count of something done is null until the app has counted
 * one, so the page never says "0" of a thing that nothing counts.
 */
@Immutable
data class UsageUi(
    val daysLastWeek: Int,
    val daysUsed: Long,
    val crashFreeDays: Long,
    val messagesSent: Long?,
    val cardsAnswered: Long?,
    val sessionsOpened: Long?,
)

internal fun usageUi(counters: UsageCounters, today: Long) = UsageUi(
    daysLastWeek = counters.daysInLastWeek(today),
    daysUsed = counters.daysUsed,
    crashFreeDays = counters.crashFreeDays,
    messagesSent = counters.messagesSent.takeIf { it > 0 },
    cardsAnswered = counters.cardsAnswered.takeIf { it > 0 },
    sessionsOpened = counters.sessionsOpened.takeIf { it > 0 },
)
