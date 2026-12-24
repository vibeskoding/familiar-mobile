package com.vibeskoding.familiar.core.report

/** One problem with how often it happened. [actions] are the last ones before it, oldest first. */
public data class Problem(
    val code: ProblemCode,
    val state: ProblemState?,
    val error: ProblemError?,
    val count: Int,
    val firstAtMillis: Long,
    val lastAtMillis: Long,
    val actions: List<ReportAction>,
)

/**
 * The record of problems, newest last (US-210.2). It fills by itself, so it has technical bounds: [MAX_PROBLEMS]
 * entries of at most [KEPT_MILLIS]. Every operation is O([MAX_PROBLEMS]).
 */
public data class ProblemLog(val problems: List<Problem> = emptyList()) {
    /** Counts [happened]; the same problem within [REPEAT_MILLIS] of the last count changes nothing. */
    public fun record(happened: Problem): ProblemLog {
        val now = happened.lastAtMillis
        val kept = keptAt(now).problems
        val known = kept.firstOrNull { it.isSameAs(happened) }
        if (known != null && now - known.lastAtMillis < REPEAT_MILLIS) return ProblemLog(kept)
        val entry = if (known == null) {
            happened
        } else {
            happened.copy(count = known.count + happened.count, firstAtMillis = known.firstAtMillis)
        }
        return ProblemLog((kept - setOfNotNull(known) + entry).takeLast(MAX_PROBLEMS))
    }

    /** Without the entries older than [KEPT_MILLIS], or as far in the future after the clock was set back. */
    public fun keptAt(nowMillis: Long): ProblemLog =
        ProblemLog(problems.filter { nowMillis - it.lastAtMillis in -KEPT_MILLIS..KEPT_MILLIS })

    private fun Problem.isSameAs(other: Problem) =
        code == other.code && state == other.state && error == other.error

    public companion object {
        public const val MAX_PROBLEMS: Int = 40

        /** 7 days. */
        public const val KEPT_MILLIS: Long = 7L * 24 * 60 * 60 * 1_000

        /** A minute. */
        public const val REPEAT_MILLIS: Long = 60_000

        /** How many actions before a problem are kept. */
        public const val MAX_ACTIONS: Int = 8
    }
}
