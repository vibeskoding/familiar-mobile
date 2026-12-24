package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.core.session.SessionRow

/**
 * One row for each conversation: the entries of the agent list with the facts of their conversation, then every saved
 * conversation the agent list does not name. Several jobs of one conversation become one row that counts the others. A
 * process in [panels] is one an editor window started; a panel that has no conversation yet is left out.
 * O(listed log listed + saved) time, O(listed + saved) space.
 */
internal fun mergedRows(
    listed: List<SessionRow>,
    saved: Map<String, SavedFacts>,
    panels: Set<Long>,
): List<SessionRow> {
    val live = newestPerConversation(listed)
        .map { it.copy(inOtherWindow = it.kind != SessionRow.KIND_BACKGROUND && it.pid in panels) }
        .filterNot { it.inOtherWindow && it.sessionId !in saved }
        .map { row -> row.withFacts(saved[row.sessionId]) }
    val named = live.mapNotNullTo(mutableSetOf()) { it.sessionId }
    val rest = saved.values.filter { it.sessionId !in named }
        .map { SessionRow(sessionId = it.sessionId, cwd = it.folder).withFacts(it) }
    return withRewound(live + rest)
}

private fun SessionRow.withFacts(facts: SavedFacts?): SessionRow = if (facts == null) {
    this
} else {
    copy(
        cwd = cwd ?: facts.folder,
        title = facts.title,
        lastActivity = facts.lastActivity,
        forkedFrom = facts.forkedFrom,
        endState = facts.endState,
    )
}

/** Which entry of a conversation the list shows: one with a process, else the newest. */
private val SHOWN_ORDER = compareBy<SessionRow>({ it.hasProcess }, { it.startedAt ?: Long.MIN_VALUE })

/** The entry the list shows for one conversation of which [jobs] are listed. */
internal fun shownOf(jobs: List<SessionRow>): SessionRow? = jobs.maxWithOrNull(SHOWN_ORDER)

/** Keeps the shown entry of each conversation; entries without an id all stay. */
private fun newestPerConversation(listed: List<SessionRow>): List<SessionRow> {
    val (named, unnamed) = listed.partition { it.sessionId != null }
    return named.groupBy { it.sessionId }.values.map { jobs ->
        val isAttached = jobs.any { it.attachedElsewhere }
        jobs.maxWith(SHOWN_ORDER).copy(olderJobs = jobs.size - 1, attachedElsewhere = isAttached)
    } + unnamed
}

/**
 * Marks each conversation that a newer listed one was forked from. An original that was used again after the fork, or
 * that has a process, is not marked; of several forks the newest one counts.
 */
private fun withRewound(rows: List<SessionRow>): List<SessionRow> {
    val newestFork = rows.filter { it.forkedFrom != null }
        .groupBy { it.forkedFrom }
        .mapValues { (_, forks) -> forks.maxBy { it.lastActivity ?: Long.MIN_VALUE } }
    return rows.map { row ->
        val fork = newestFork[row.sessionId]?.takeIf { it.sessionId != row.sessionId && !row.hasProcess }
        val isNewer = (fork?.lastActivity ?: Long.MIN_VALUE) > (row.lastActivity ?: Long.MAX_VALUE)
        if (fork != null && isNewer) row.copy(rewoundTo = fork.sessionId) else row
    }
}
