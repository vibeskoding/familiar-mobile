package com.vibeskoding.familiar.core.report

private const val DAYS_OF_A_WEEK = 7
private const val LIST = ","

/**
 * The person's own numbers (US-080). They stay on the phone; nothing sends them. A day is a count of days since the
 * epoch in the phone's time zone. Its size does not grow with use: only the days of the last week are listed.
 */
public data class UsageCounters(
    public val daysUsed: Long = 0,
    public val recentDays: List<Long> = emptyList(),
    public val crashDays: Long = 0,
    public val lastCrashDay: Long? = null,
    public val messagesSent: Long = 0,
    public val cardsAnswered: Long = 0,
    public val sessionsOpened: Long = 0,
) {
    public val crashFreeDays: Long get() = (daysUsed - crashDays).coerceAtLeast(0)

    /** How many of the seven days that end with [today] had a use. */
    public fun daysInLastWeek(today: Long): Int = recentDays.count { isInWeek(it, today) }

    public fun used(today: Long): UsageCounters {
        if (today in recentDays) return this
        return copy(daysUsed = daysUsed + 1, recentDays = recentDays.filter { isInWeek(it, today) } + today)
    }

    /** The app ended unexpectedly; more than once on one day counts once. */
    public fun crashed(today: Long): UsageCounters =
        if (lastCrashDay == today) this else copy(crashDays = crashDays + 1, lastCrashDay = today)

    public fun did(action: ReportAction): UsageCounters = when (action) {
        ReportAction.Send -> copy(messagesSent = messagesSent + 1)
        ReportAction.AnswerCard -> copy(cardsAnswered = cardsAnswered + 1)
        ReportAction.OpenSession -> copy(sessionsOpened = sessionsOpened + 1)
        ReportAction.NewChat -> this
    }

    public fun toText(): String = listOf(
        daysUsed,
        recentDays.joinToString(LIST),
        crashDays,
        lastCrashDay ?: "",
        messagesSent,
        cardsAnswered,
        sessionsOpened,
    ).joinToString(";")

    private fun isInWeek(day: Long, today: Long) = today - day in 0 until DAYS_OF_A_WEEK

    public companion object {
        private const val FIELDS = 7

        /** Counters that cannot be read start again at zero. */
        public fun read(text: String?): UsageCounters {
            val fields = text?.split(';')?.takeIf { it.size == FIELDS } ?: return UsageCounters()
            val (days, recent, crashes, crashDay, sent) = fields
            return UsageCounters(
                daysUsed = days.toLongOrNull() ?: 0,
                recentDays = recent.split(LIST).mapNotNull(String::toLongOrNull),
                crashDays = crashes.toLongOrNull() ?: 0,
                lastCrashDay = crashDay.toLongOrNull(),
                messagesSent = sent.toLongOrNull() ?: 0,
                cardsAnswered = fields[5].toLongOrNull() ?: 0,
                sessionsOpened = fields[6].toLongOrNull() ?: 0,
            )
        }
    }
}
